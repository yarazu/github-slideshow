package de.acf.desktop;

import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.CostLedger;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.key.ApiKeys;
import de.acf.ai.story.CostEstimate;
import de.acf.ai.story.LengthTarget;
import de.acf.ai.story.StoryGenerator;
import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import de.acf.core.story.AnimationStyle;
import de.acf.core.task.CancellationToken;
import de.acf.core.character.CharacterLibrary;
import de.acf.persistence.CharacterPresetRepository;
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.TopicCheck;
import de.acf.render.VideoPipeline;
import de.acf.render.encode.EncoderSettings;
import de.acf.render.qa.QaReport;
import de.acf.render.workflow.StoryCatalogs;
import de.acf.render.workflow.VideoWorkflow;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Video Generator: Formular, Kostenschätzung vor dem Start, Fortschritt je Pipeline-Schritt,
 * Abbrechen (beendet auch FFmpeg und die Anfrage an Claude) und das fertige Video zum
 * Abspielen. Der Lauf selbst läuft immer in einem eigenen Thread, nie im UI-Thread.
 */
final class GeneratorPage implements Page {

    /** Videotyp → Genre im Prompt. */
    record VideoType(String genre, boolean custom) {
    }

    /** Modus: Aufwand des Modells und x264-Einstellungen. */
    enum Mode {
        FAST("Schnell", "low", "veryfast", 23,
                "Claude mit Aufwand „low“, schnellere Kodierung (x264 veryfast, CRF 23)."),
        STANDARD("Standard", "medium", EncoderSettings.DEFAULT_PRESET, EncoderSettings.DEFAULT_CRF,
                "Claude mit Aufwand „medium“, Kodierung x264 " + EncoderSettings.DEFAULT_PRESET + ", CRF "
                        + EncoderSettings.DEFAULT_CRF + "."),
        HIGH("Hohe Qualität", "high", "slow", 18,
                "Claude mit Aufwand „high“ (mehr Denk-Tokens, teurer), Kodierung x264 slow, CRF 18.");

        final String label;
        final String effort;
        final String preset;
        final int crf;
        final String description;

        Mode(String label, String effort, String preset, int crf, String description) {
            this.label = label;
            this.effort = effort;
            this.preset = preset;
            this.crf = crf;
            this.description = description;
        }

        VideoPipeline.Settings settings() {
            VideoPipeline.Settings d = VideoPipeline.Settings.defaults();
            return new VideoPipeline.Settings(d.threads(), crf, preset, d.seed(), d.label(), d.detail());
        }
    }

    private static final DateTimeFormatter FOLDER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final String STORY_STEP = "STORY";
    private static final String SAMPLE_STEP = "SAMPLE";

    private final AppServices services;
    private final Consumer<Area> navigate;
    private final Node view;

    // Formular
    private final ToggleGroup sourceGroup = new ToggleGroup();
    private final RadioButton sourceAi = new RadioButton("Claude (KI) schreibt die Story aus dem Thema");
    private final RadioButton sourceFile = new RadioButton("Story-Datei (JSON)");
    private final RadioButton sourceSample = new RadioButton("Beispielgeschichte – lokaler Test ohne KI-Anbieter");
    private final Label keyInfo = Ui.muted("");
    private final Hyperlink keyLink = new Hyperlink("Schlüssel unter „Integrationen“ hinterlegen");
    private final TextField topic = new TextField();
    private final TextField storyFile = new TextField();
    private final Button chooseFile = new Button("Datei wählen …");
    private final ComboBox<Choice<VideoType>> type = Choice.combo("videotyp", List.of(
            Choice.of("Cartoon Story", new VideoType("Cartoon-Geschichte (Abenteuer)", false)),
            Choice.of("Comedy Cartoon", new VideoType("comedy", false)),
            Choice.of("Animated Explainer", new VideoType("Erklärvideo", false)),
            Choice.of("Mystery Story", new VideoType("mystery", false)),
            Choice.of("Educational Cartoon", new VideoType("Lern-Cartoon für Kinder", false)),
            Choice.of("Eigener Stil …", new VideoType(null, true))));
    private final TextField customType = new TextField();
    private final Spinner<Integer> length = new Spinner<>(LengthTarget.MIN_SECONDS, LengthTarget.MAX_SECONDS, 90, 10);
    private final ComboBox<Choice<String>> language = Choice.combo("sprache", List.of(
            Choice.of("Deutsch", "de"), Choice.later("Englisch"), Choice.later("Weitere Sprachen")));
    private final ComboBox<Choice<String>> format = Choice.combo("format", List.of(
            Choice.of("9:16 Hochformat (Shorts, Reels, TikTok)", "9:16"), Choice.later("16:9 Querformat"),
            Choice.later("1:1 Quadrat")));
    private final ComboBox<Choice<String>> resolution = Choice.combo("aufloesung", List.of(
            Choice.of("1080 × 1920 (Full HD), 30 fps", "1080p"), Choice.later("720 × 1280"),
            Choice.later("2160 × 3840 (4K)")));
    private final ComboBox<Choice<AnimationStyle>> style = Choice.combo("stil", List.of(
            new Choice<>("Wie in der Story (sonst Modern Cartoon)", null, true),
            Choice.of(AnimationStyle.MODERN.label(), AnimationStyle.MODERN),
            Choice.of(AnimationStyle.MINIMALIST.label(), AnimationStyle.MINIMALIST),
            Choice.of(AnimationStyle.COMIC.label(), AnimationStyle.COMIC),
            Choice.later("Storytelling Animation"), Choice.later("Explainer Animation")));
    private final ComboBox<Choice<Mode>> mode = Choice.combo("modus", List.of(
            Choice.of(Mode.FAST.label, Mode.FAST), Choice.of(Mode.STANDARD.label, Mode.STANDARD),
            Choice.of(Mode.HIGH.label, Mode.HIGH)));
    private final Label modeInfo = Ui.muted("");
    private final TextField project = new TextField(ProjectRepository.DEFAULT);
    private final TextField outputRoot = new TextField();
    private final CheckBox allowDuplicate = new CheckBox("Ähnliches oder gleiches Thema trotzdem erzeugen");
    private final Button start = new Button("Video erzeugen");
    private final Button cancel = new Button("Abbrechen");
    private final Label formError = Ui.note(Ui.Tone.ERROR, "");
    private final VBox form;

    // Kostenschätzung
    private final VBox costBox = new VBox(6);
    private PriceTable prices;
    private String pricesError;
    private List<String> recentTopics = List.of();
    private CharacterLibrary library = CharacterLibrary.builtIns();

    // Fortschritt
    private final VBox progressCard;
    private final Label progressTitle = new Label();
    private final Label elapsed = Ui.muted("");
    private final StepList steps = new StepList();
    private final TextArea log = new TextArea();
    private Timeline clock;

    // Ergebnis
    private final VBox resultCard = new VBox(10);
    private VideoPlayerPane player;

    // Laufender Auftrag
    private volatile Running running;

    /** Was die Kostenschätzung aus der Datenbank braucht. */
    private record EstimateInputs(List<String> topics, CharacterLibrary library) {
    }

    /** Ein laufender Auftrag. */
    private record Running(Thread thread, CancellationToken token, String description, Instant started) {
    }

    GeneratorPage(AppServices services, Consumer<Area> navigate) {
        this.services = services;
        this.navigate = navigate;

        sourceAi.setToggleGroup(sourceGroup);
        sourceFile.setToggleGroup(sourceGroup);
        sourceSample.setToggleGroup(sourceGroup);
        sourceAi.setId("quelle-ki");
        sourceFile.setId("quelle-datei");
        sourceSample.setId("quelle-beispiel");
        sourceAi.setSelected(true);
        keyLink.setOnAction(e -> navigate.accept(Area.INTEGRATIONS));
        topic.setId("thema");
        topic.setPromptText("z. B. Ein Roboter lernt Kochen");
        storyFile.setId("story-datei");
        storyFile.setPromptText("Pfad zur Story-Datei (.json)");
        chooseFile.setOnAction(e -> chooseStoryFile());
        customType.setId("eigener-stil");
        customType.setPromptText("eigener Stil bzw. Genre, z. B. Gruselkomödie");
        length.setId("laenge");
        length.setEditable(true);
        length.getEditor().setPrefColumnCount(5);
        project.setId("projekt");
        outputRoot.setId("ausgabeordner");
        outputRoot.setText(services.config().outputRoot().toString());
        Button chooseOutput = new Button("Ordner wählen …");
        chooseOutput.setOnAction(e -> chooseOutputRoot());
        allowDuplicate.setId("trotzdem");
        mode.getSelectionModel().select(1);
        start.setId("start");
        start.getStyleClass().addAll("accent", "large");
        start.setOnAction(e -> start());
        cancel.setId("abbrechen");
        cancel.getStyleClass().addAll("danger", "large");
        cancel.setOnAction(e -> cancelRun());
        cancel.setDisable(true);
        formError.setId("formular-fehler");
        Ui.show(formError, false);
        Tooltip.install(mode, new Tooltip("Schnell: Claude-Aufwand low, schnelle Kodierung\nStandard: medium\n"
                + "Hohe Qualität: Claude-Aufwand high, langsamere, bessere Kodierung"));

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(10);
        ColumnConstraints labels = new ColumnConstraints(130);
        ColumnConstraints fields = new ColumnConstraints(200, 520, Double.MAX_VALUE);
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().setAll(labels, fields);
        int row = 0;
        VBox sources = new VBox(6, sourceAi, new HBox(6, keyInfo, keyLink), sourceFile, sourceSample);
        grid.addRow(row++, label("Skriptquelle"), sources);
        grid.addRow(row++, label("Thema"), topic);
        HBox fileRow = new HBox(8, storyFile, chooseFile);
        HBox.setHgrow(storyFile, Priority.ALWAYS);
        grid.addRow(row++, label("Story-Datei"), fileRow);
        grid.addRow(row++, label("Videotyp"), new VBox(6, type, customType));
        HBox lengthRow = new HBox(8, length, Ui.muted("Sekunden (60–180, Toleranz ±15 %)"));
        lengthRow.setAlignment(Pos.CENTER_LEFT);
        grid.addRow(row++, label("Länge"), lengthRow);
        grid.addRow(row++, label("Sprache"), language);
        grid.addRow(row++, label("Format"), format);
        grid.addRow(row++, label("Auflösung"), resolution);
        grid.addRow(row++, label("Stil"), style);
        grid.addRow(row++, label("Modus"), new VBox(4, mode, modeInfo));
        grid.addRow(row++, label("Projekt"), project);
        HBox outputRow = new HBox(8, outputRoot, chooseOutput);
        HBox.setHgrow(outputRoot, Priority.ALWAYS);
        grid.addRow(row++, label("Ausgabeordner"), new VBox(4, outputRow,
                Ui.muted("Jeder Lauf bekommt einen eigenen Unterordner mit Datum und Uhrzeit.")));
        grid.addRow(row, label(""), allowDuplicate);

        HBox buttons = new HBox(12, start, cancel);
        buttons.setAlignment(Pos.CENTER_LEFT);
        form = Ui.card("Auftrag", grid);
        VBox costCard = Ui.card("Kostenschätzung vor dem Start", costBox);
        costBox.setId("kostenschaetzung");

        progressTitle.getStyleClass().add("card-title");
        log.setId("protokoll");
        log.setEditable(false);
        log.setWrapText(true);
        log.setPrefRowCount(6);
        HBox progressHead = new HBox(12, progressTitle, elapsed);
        progressHead.setAlignment(Pos.BASELINE_LEFT);
        progressCard = Ui.card(null, progressHead, steps, log);
        progressCard.setId("fortschritt");
        Ui.show(progressCard, false);
        resultCard.getStyleClass().add("card");
        resultCard.setId("ergebnis");
        Ui.show(resultCard, false);

        view = Ui.page("Video Generator", "Aus einem Thema ein fertiges 9:16-Video mit Stimme und Untertiteln.",
                form, costCard, formError, buttons, progressCard, resultCard);
        view.setId("seite-generator");

        sourceGroup.selectedToggleProperty().addListener((o, a, b) -> updateForm());
        topic.textProperty().addListener((o, a, b) -> updateCost());
        type.valueProperty().addListener((o, a, b) -> updateForm());
        customType.textProperty().addListener((o, a, b) -> updateCost());
        length.valueProperty().addListener((o, a, b) -> updateCost());
        mode.valueProperty().addListener((o, a, b) -> updateForm());
        updateForm();
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void shown() {
        updateKeyInfo();
        try {
            prices = services.prices();
            pricesError = null;
        } catch (AcfException e) {
            prices = null;
            pricesError = e.getMessage();
        }
        services.load(() -> new EstimateInputs(new TopicCheck(new StoryRepository(services.database()))
                        .recentTopics(20), new CharacterPresetRepository(services.database()).library()),
                inputs -> {
                    recentTopics = inputs.topics();
                    library = inputs.library();
                    updateCost();
                }, e -> updateCost());
        updateCost();
    }

    /** Beschreibung des laufenden Auftrags für das Dashboard. */
    String activeDescription() {
        Running current = running;
        if (current == null) {
            return "Keine – im Video Generator läuft gerade nichts.";
        }
        long seconds = java.time.Duration.between(current.started(), services.clock().instant()).toSeconds();
        return current.description() + " – läuft seit " + seconds / 60 + ":" + String.format("%02d", seconds % 60)
                + " min";
    }

    boolean isRunning() {
        return running != null;
    }

    /** Bricht einen laufenden Auftrag ab und wartet höchstens {@code millis} auf sein Ende. */
    void cancelAndWait(long millis) {
        Running current = running;
        if (current != null) {
            current.token().cancel();
            try {
                current.thread().join(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ------------------------------------------------------------------ Formular

    private static Label label(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-label");
        return label;
    }

    private VideoWorkflow.Source source() {
        if (sourceFile.isSelected()) {
            return VideoWorkflow.Source.FILE;
        }
        return sourceSample.isSelected() ? VideoWorkflow.Source.SAMPLE : VideoWorkflow.Source.AI;
    }

    private void updateForm() {
        VideoWorkflow.Source source = source();
        boolean ai = source == VideoWorkflow.Source.AI;
        topic.setDisable(!ai);
        storyFile.setDisable(source != VideoWorkflow.Source.FILE);
        chooseFile.setDisable(source != VideoWorkflow.Source.FILE);
        type.setDisable(!ai);
        length.setDisable(!ai);
        allowDuplicate.setDisable(!ai);
        boolean custom = type.getValue() != null && type.getValue().value().custom();
        Ui.show(customType, custom);
        customType.setDisable(!ai);
        Mode selected = mode.getValue().value();
        modeInfo.setText(ai ? selected.description : "Kodierung: x264 " + selected.preset + ", CRF " + selected.crf
                + ". Ohne KI spielt der Aufwand von Claude keine Rolle.");
        updateCost();
    }

    private void updateKeyInfo() {
        try {
            Optional<ApiKeys.Found> key = services.apiKeys().anthropic();
            keyInfo.setText(key.map(k -> "Schlüssel hinterlegt: " + ApiKeys.mask(k.key()))
                    .orElse("Kein Anthropic-Schlüssel hinterlegt."));
            Ui.show(keyLink, key.isEmpty());
        } catch (AcfException e) {
            keyInfo.setText("Schlüsselablage nicht lesbar: " + e.getMessage());
            Ui.show(keyLink, true);
        }
    }

    private String genre() {
        Choice<VideoType> choice = type.getValue();
        if (choice == null) {
            return null;
        }
        return choice.value().custom() ? customType.getText() : choice.value().genre();
    }

    /** Aktualisiert die Kostenschätzung (lokale Faustregel, ohne Anfrage an Claude). */
    private void updateCost() {
        costBox.getChildren().clear();
        if (source() != VideoWorkflow.Source.AI) {
            costBox.getChildren().add(Ui.note(Ui.Tone.SUCCESS, "Keine KI-Kosten: lokaler Lauf ohne KI-Anbieter "
                    + "(Sprachausgabe offline mit Piper, Rendern auf diesem Rechner)."));
            return;
        }
        if (prices == null) {
            costBox.getChildren().add(Ui.note(Ui.Tone.WARNING, "Keine Schätzung möglich: "
                    + (pricesError == null ? "Preistabelle nicht geladen." : pricesError)));
            return;
        }
        String model = de.acf.ai.anthropic.AnthropicSettings.DEFAULT_MODEL;
        CostEstimate.Estimate estimate;
        try {
            LengthTarget target = LengthTarget.of(length.getValue());
            String genre = genre();
            StoryGenerator.Request request = topic.getText() == null || topic.getText().isBlank()
                    ? CostEstimate.placeholderRequest(genre, target, recentTopics)
                    : new StoryGenerator.Request(topic.getText(), genre, target, recentTopics);
            estimate = CostEstimate.estimate(prices, AnthropicTextProvider.PROVIDER, model, StoryCatalogs.available(library),
                    request);
        } catch (IllegalArgumentException e) {
            costBox.getChildren().add(Ui.muted("Keine Schätzung: " + e.getMessage()));
            return;
        }
        if (estimate.typicalCost().isEmpty()) {
            costBox.getChildren().add(Ui.note(Ui.Tone.WARNING, "Für das Modell " + model + " steht kein Preis in "
                    + services.config().priceFile() + " – die Kosten werden nach dem Lauf als unbekannt ausgewiesen."));
            return;
        }
        Label typical = new Label("ca. " + Formats.money(estimate.typicalCost().get(), estimate.currency()));
        typical.getStyleClass().add("metric-value");
        typical.setId("kosten-typisch");
        costBox.getChildren().addAll(typical,
                Ui.text("Typischer Lauf ohne Längenkorrektur: ~" + Formats.integer(estimate.typicalInputTokens())
                        + " Eingabe- und ~" + Formats.integer(estimate.typicalOutputTokens())
                        + " Ausgabe-Tokens (Story und Denken) mit " + model + "."),
                Ui.text("Höchstens " + Formats.money(estimate.maxCost().orElse(0.0), estimate.currency()) + " ("
                        + estimate.maxCalls() + " Aufrufe mit zusammen höchstens "
                        + Formats.integer(estimate.maxOutputTokens()) + " Ausgabe-Tokens, wenn alle "
                        + "Korrekturrunden und Wiederholungen nötig sind)."),
                Ui.muted("Schätzung mit lokaler Faustregel (≈ " + (int) CostEstimate.CHARS_PER_TOKEN
                        + " Zeichen je Token), nicht exakt. Preise: " + services.config().priceFile() + " (Stand "
                        + prices.retrieved() + "). Die tatsächlichen Kosten stehen nach dem Lauf im Ergebnis und "
                        + "im Dashboard." + (mode.getValue().value() == Mode.HIGH
                        ? " Aufwand „high“ verbraucht meist mehr Denk-Tokens als geschätzt." : "")));
    }

    private void chooseStoryFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Story-Datei wählen");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Story (JSON)", "*.json"));
        File current = new File(storyFile.getText().isBlank() ? "samples" : storyFile.getText()).getAbsoluteFile();
        File dir = current.isDirectory() ? current : current.getParentFile();
        if (dir != null && dir.isDirectory()) {
            chooser.setInitialDirectory(dir);
        }
        File chosen = chooser.showOpenDialog(view.getScene().getWindow());
        if (chosen != null) {
            storyFile.setText(chosen.getPath());
        }
    }

    private void chooseOutputRoot() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Ausgabeordner wählen");
        File current = new File(outputRoot.getText()).getAbsoluteFile();
        if (current.isDirectory()) {
            chooser.setInitialDirectory(current);
        }
        File chosen = chooser.showDialog(view.getScene().getWindow());
        if (chosen != null) {
            outputRoot.setText(chosen.getPath());
        }
    }

    // ------------------------------------------------------------------ Start und Abbruch

    private void start() {
        if (running != null) {
            return;
        }
        Ui.show(formError, false);
        VideoWorkflow.Source source = source();
        Mode selectedMode = mode.getValue().value();
        Path outputDir;
        VideoWorkflow.Request request;
        try {
            if (outputRoot.getText() == null || outputRoot.getText().isBlank()) {
                throw new IllegalArgumentException("Bitte einen Ausgabeordner angeben.");
            }
            outputDir = Path.of(outputRoot.getText().strip())
                    .resolve(LocalDateTime.now(services.clock()).format(FOLDER));
            String storyPath = storyFile.getText() == null ? "" : storyFile.getText().strip();
            request = new VideoWorkflow.Request(source, project.getText() == null ? "" : project.getText().strip(),
                    source == VideoWorkflow.Source.AI ? topic.getText() : null, genre(),
                    source == VideoWorkflow.Source.AI ? length.getValue() : null,
                    storyPath.isEmpty() ? null : Path.of(storyPath), outputDir,
                    selectedMode.settings().withStyle(style.getValue().value()),
                    TopicCheck.DEFAULT_THRESHOLD, allowDuplicate.isSelected(), 20);
            request.validate();
        } catch (IllegalArgumentException e) {
            Ui.setNote(formError, Ui.Tone.ERROR, e.getMessage());
            return;
        }

        VideoWorkflow.AiConfig ai = null;
        if (source == VideoWorkflow.Source.AI) {
            Optional<ApiKeys.Found> key;
            try {
                key = services.apiKeys().anthropic();
            } catch (AcfException e) {
                Ui.setNote(formError, Ui.Tone.ERROR, "Die Schlüsselablage konnte nicht gelesen werden: "
                        + e.getMessage());
                return;
            }
            if (key.isEmpty()) {
                Ui.setNote(formError, Ui.Tone.ERROR, "Kein Anthropic-API-Schlüssel hinterlegt. Bitte unter "
                        + "„Integrationen“ einen Schlüssel eintragen – oder als Skriptquelle die Beispielgeschichte "
                        + "wählen (lokaler Test ohne KI-Anbieter).");
                return;
            }
            try {
                ai = new VideoWorkflow.AiConfig(services.anthropic(key.get().key(), selectedMode.effort,
                        java.time.Duration.ofMinutes(10)), services.prices());
            } catch (AcfException | IllegalArgumentException e) {
                Ui.setNote(formError, Ui.Tone.ERROR, e.getMessage());
                return;
            }
        }
        launch(request, ai, describe(request));
    }

    private static String describe(VideoWorkflow.Request request) {
        return switch (request.source()) {
            case AI -> "Thema „" + Formats.shorten(request.topic().strip(), 60) + "“";
            case FILE -> "Story-Datei " + request.storyFile().getFileName();
            case SAMPLE -> "Beispielgeschichte (lokaler Test ohne KI-Anbieter)";
        };
    }

    private void launch(VideoWorkflow.Request request, VideoWorkflow.AiConfig ai, String description) {
        clearResult();
        List<String[]> rows = new ArrayList<>();
        if (request.source() == VideoWorkflow.Source.AI) {
            rows.add(new String[]{STORY_STEP, "Story mit Claude schreiben"});
        } else if (request.source() == VideoWorkflow.Source.SAMPLE) {
            rows.add(new String[]{SAMPLE_STEP, "Beispielgeschichte laden"});
        }
        for (VideoPipeline.Step step : VideoPipeline.Step.values()) {
            rows.add(new String[]{step.name(), step.label()});
        }
        steps.reset(rows);
        log.clear();
        progressTitle.setText("Läuft: " + description);
        Ui.show(progressCard, true);
        setRunningUi(true);

        CancellationToken token = new CancellationToken();
        Instant started = services.clock().instant();
        FxWorkflowListener listener = new FxWorkflowListener();
        Thread thread = new Thread(() -> execute(request, ai, listener, token), "acf-generierung");
        thread.setDaemon(true);
        running = new Running(thread, token, description, started);
        startClock(started);
        thread.start();
    }

    /** Läuft im Arbeits-Thread. */
    private void execute(VideoWorkflow.Request request, VideoWorkflow.AiConfig ai, FxWorkflowListener listener,
                         CancellationToken token) {
        VideoWorkflow.Result result;
        try {
            ToolPaths tools = services.tools();
            Database db = services.database();
            result = new VideoWorkflow(db, tools, Clock.systemUTC()).run(request, ai, listener, token);
        } catch (PersistenceException e) {
            result = failure(VideoWorkflow.Outcome.FAILED, "Verlaufsdatenbank: " + e.getMessage());
        } catch (AcfException e) {
            result = failure(VideoWorkflow.Outcome.INPUT_ERROR, e.getMessage()
                    + "\nIn der Desktop-App: Programme in den Ordner tools/ legen oder die Umgebungsvariablen "
                    + "ACF_FFMPEG, ACF_FFPROBE, ACF_PIPER, ACF_VOICES setzen und die App neu starten "
                    + "(siehe Einstellungen).");
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(GeneratorPage.class).error("Unerwarteter Fehler", e);
            result = failure(VideoWorkflow.Outcome.FAILED, "Unerwarteter Fehler: " + e.getMessage()
                    + " (Details in logs/acf.log)");
        }
        VideoWorkflow.Result finalResult = result;
        Fx.later(() -> finished(finalResult));
    }

    private static VideoWorkflow.Result failure(VideoWorkflow.Outcome outcome, String error) {
        return new VideoWorkflow.Result(outcome, error, null, null, null, null, null, null, null);
    }

    private void cancelRun() {
        Running current = running;
        if (current != null) {
            current.token().cancel();
            cancel.setDisable(true);
            cancel.setText("Wird abgebrochen …");
            appendLog("Abbruch angefordert – laufende Programme werden beendet …");
        }
    }

    private void setRunningUi(boolean active) {
        form.setDisable(active);
        start.setDisable(active);
        cancel.setDisable(!active);
        cancel.setText("Abbrechen");
    }

    private void startClock(Instant started) {
        if (clock != null) {
            clock.stop();
        }
        Runnable update = () -> {
            long s = java.time.Duration.between(started, services.clock().instant()).toSeconds();
            elapsed.setText(String.format(Locale.ROOT, "Laufzeit %d:%02d min", s / 60, s % 60));
        };
        update.run();
        clock = new Timeline(new KeyFrame(Duration.seconds(1), e -> update.run()));
        clock.setCycleCount(Timeline.INDEFINITE);
        clock.play();
    }

    private void appendLog(String line) {
        log.appendText((log.getText().isEmpty() ? "" : "\n") + line);
    }

    // ------------------------------------------------------------------ Ergebnis

    private void finished(VideoWorkflow.Result result) {
        running = null;
        if (clock != null) {
            clock.stop();
        }
        setRunningUi(false);
        updateKeyInfo();
        switch (result.outcome()) {
            case SUCCEEDED, QA_FAILED -> steps.done(VideoPipeline.Step.QA.name(), null);
            case CANCELLED -> steps.stopRunning(StepList.State.CANCELLED, "abgebrochen");
            default -> steps.stopRunning(StepList.State.FAILED, "Fehler");
        }
        progressTitle.setText(switch (result.outcome()) {
            case SUCCEEDED -> "Fertig";
            case QA_FAILED -> "Fertig – QA nicht bestanden";
            case CANCELLED -> "Abgebrochen";
            case DUPLICATE -> "Nicht gestartet – ähnliches Thema";
            default -> "Fehlgeschlagen";
        });
        showResult(result);
        // Frühere Themen haben sich ggf. geändert (für die nächste Schätzung).
        shown();
    }

    private void clearResult() {
        if (player != null) {
            player.dispose();
            player = null;
        }
        resultCard.getChildren().clear();
        Ui.show(resultCard, false);
    }

    private void showResult(VideoWorkflow.Result result) {
        clearResult();
        Label title = new Label("Ergebnis");
        title.getStyleClass().add("card-title");
        resultCard.getChildren().add(title);
        Label outcome = Ui.note(tone(result.outcome()), message(result));
        outcome.setId("ergebnis-meldung");
        resultCard.getChildren().add(outcome);

        if (result.outcome() == VideoWorkflow.Outcome.DUPLICATE && !result.duplicates().isEmpty()) {
            VBox list = new VBox(4);
            for (TopicCheck.Match match : result.duplicates().subList(0, Math.min(5, result.duplicates().size()))) {
                list.getChildren().add(Ui.text("• „" + match.topic() + "“ – " + (match.exact() ? "gleiches Thema"
                        : String.format(Locale.GERMANY, "Ähnlichkeit %.0f %%", match.similarity() * 100))
                        + ", Story " + match.storyId() + " vom " + Formats.dateTime(match.createdAt())));
            }
            resultCard.getChildren().addAll(list, Ui.muted("Anderes Thema wählen oder „Ähnliches oder gleiches "
                    + "Thema trotzdem erzeugen“ ankreuzen und erneut starten."));
        }
        CostLedger ledger = result.ledger();
        if (ledger != null && !ledger.entries().isEmpty()) {
            String cost = ledger.hasUnpricedEntries() ? "unbekannt (Preis fehlt in der Preistabelle)"
                    : Formats.money(ledger.totalCost(), ledger.prices().currency());
            Label costs = Ui.text("KI-Kosten dieses Laufs: " + cost + " – " + ledger.entries().size()
                    + " Aufruf(e), " + Formats.integer(ledger.inputTokens()) + " Eingabe-, "
                    + Formats.integer(ledger.outputTokens()) + " Ausgabe-Tokens.");
            costs.setId("ergebnis-kosten");
            resultCard.getChildren().add(costs);
        }
        if (result.story() != null) {
            resultCard.getChildren().add(Ui.text(String.format(Locale.GERMANY,
                    "Story: „%s“, gemessene Sprechlänge %.1f s (%s, %d Korrekturrunde(n)).",
                    result.story().story().title(), result.story().measuredSeconds(),
                    result.story().withinTolerance() ? "in der Toleranz" : "außerhalb der Toleranz",
                    result.story().versions().size() - 1)));
        }
        VideoPipeline.Result video = result.video();
        if (video != null) {
            resultCard.getChildren().add(Ui.text(String.format(Locale.GERMANY,
                    "Video: %.1f s, %d × %d, %d fps, H.264 + AAC, Untertitel als SRT.", video.plannedDuration(),
                    VideoPipeline.WIDTH, VideoPipeline.HEIGHT, VideoPipeline.FPS)));
            resultCard.getChildren().add(qaList(video.qa()));
            player = new VideoPlayerPane(services.opener(), video.video(), video.report());
            resultCard.getChildren().add(player);
            resultCard.getChildren().add(Ui.muted("Technische Prüfungen ersetzen keine Sichtkontrolle – bitte das "
                    + "Video ansehen."));
        }
        if (result.warning() != null) {
            resultCard.getChildren().add(Ui.note(Ui.Tone.WARNING, result.warning()));
        }
        if (result.runId() != null) {
            resultCard.getChildren().add(Ui.muted("Gespeichert als Lauf " + result.runId()
                    + " im Verlauf (siehe Dashboard)."));
        }
        Ui.show(resultCard, true);
    }

    private static Node qaList(QaReport qa) {
        VBox box = new VBox(2);
        box.setId("qa-liste");
        Label head = new Label(qa.passed() ? "QA-Prüfung: bestanden" : "QA-Prüfung: nicht bestanden");
        head.getStyleClass().add(qa.passed() ? "step-done" : "step-failed");
        box.getChildren().add(head);
        for (QaReport.Item item : qa.items()) {
            Label line = Ui.text((item.passed() ? "✓ " : "✕ ") + item.name() + ": " + item.detail());
            line.getStyleClass().add(item.passed() ? "qa-ok" : "qa-fail");
            box.getChildren().add(line);
        }
        return box;
    }

    private static Ui.Tone tone(VideoWorkflow.Outcome outcome) {
        return switch (outcome) {
            case SUCCEEDED -> Ui.Tone.SUCCESS;
            case QA_FAILED, DUPLICATE -> Ui.Tone.WARNING;
            case CANCELLED -> Ui.Tone.INFO;
            default -> Ui.Tone.ERROR;
        };
    }

    private static String message(VideoWorkflow.Result result) {
        return switch (result.outcome()) {
            case SUCCEEDED -> "Video fertig – alle technischen Prüfungen bestanden.";
            case QA_FAILED -> "Video erzeugt, aber die QA-Prüfung ist nicht bestanden (Details unten).";
            case CANCELLED -> "Abgebrochen. Laufende Programme (FFmpeg, Piper, Anfrage an Claude) wurden beendet; "
                    + "es wurde kein Video gespeichert.";
            case DUPLICATE -> "Zu diesem Thema gibt es schon " + result.duplicates().size() + " Story/Storys. Es "
                    + "wurde nichts erzeugt und nichts an Claude gesendet.";
            case AI_ERROR -> "Fehler bei Claude: " + result.error();
            case INPUT_ERROR -> "Eingabe oder Einrichtung fehlerhaft: " + result.error();
            case FAILED -> "Fehlgeschlagen: " + result.error();
        };
    }

    // ------------------------------------------------------------------ Ereignisse aus dem Arbeits-Thread

    /**
     * Leitet Ereignisse in den UI-Thread. Fortschritt wird zusammengefasst, damit das Rendern
     * (viele Bilder pro Sekunde) die Oberfläche nicht überflutet.
     */
    private final class FxWorkflowListener implements VideoWorkflow.Listener {

        private final AtomicReference<Runnable> pendingProgress = new AtomicReference<>();
        private int aiSteps;

        private void coalesced(Runnable update) {
            if (pendingProgress.getAndSet(update) == null) {
                Fx.later(() -> {
                    Runnable latest = pendingProgress.getAndSet(null);
                    if (latest != null) {
                        latest.run();
                    }
                });
            }
        }

        @Override
        public void progress(VideoPipeline.Step step, int done, int total) {
            double fraction = total <= 0 ? -1 : (double) done / total;
            String detail = switch (step) {
                case SPEECH -> done + "/" + total + " Zeilen";
                case FRAMES -> Formats.integer(done) + "/" + Formats.integer(total) + " Bilder";
                default -> "";
            };
            coalesced(() -> steps.running(step.name(), fraction, detail));
        }

        @Override
        public void info(String message) {
            Fx.later(() -> appendLog(message));
        }

        @Override
        public void runStarted(long runId) {
            Fx.later(() -> appendLog("Lauf " + runId + " angelegt."));
        }

        @Override
        public void duplicates(List<TopicCheck.Match> matches, boolean proceeding) {
            Fx.later(() -> appendLog("Ähnliches Thema gefunden (" + matches.size() + " Treffer)"
                    + (proceeding ? " – wird bewusst trotzdem erzeugt." : ".")));
        }

        @Override
        public void history(List<String> avoidTopics) {
            Fx.later(() -> appendLog(avoidTopics.isEmpty() ? "Keine früheren Themen im Verlauf."
                    : avoidTopics.size() + " frühere(s) Thema/Themen gehen als „nicht wiederholen“ in den Prompt."));
        }

        @Override
        public void aiStep(String label) {
            int number = ++aiSteps;
            Fx.later(() -> {
                appendLog("[KI " + number + "] " + label);
                steps.running(STORY_STEP, -1, label);
            });
        }

        @Override
        public void speechProgress(int done, int total) {
            coalesced(() -> steps.running(STORY_STEP, total <= 0 ? -1 : (double) done / total,
                    "Länge messen: " + done + "/" + total + " Zeilen"));
        }

        @Override
        public void storyReady(StoryGenerator.Result result, Path storyFile) {
            Fx.later(() -> {
                steps.done(STORY_STEP, String.format(Locale.GERMANY, "%.1f s gemessen", result.measuredSeconds()));
                appendLog("Story gespeichert: " + storyFile);
            });
        }

        @Override
        public void costs(CostLedger ledger) {
            Fx.later(() -> appendLog(ledger.toText().strip()));
        }

        @Override
        public void renderStarting(Path storyFile) {
            Fx.later(() -> {
                steps.done(SAMPLE_STEP, null);
                appendLog("Rendere das Video aus " + storyFile + " …");
            });
        }
    }
}
