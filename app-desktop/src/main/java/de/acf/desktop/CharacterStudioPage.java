package de.acf.desktop;

import de.acf.animation.scene.Backgrounds;
import de.acf.audio.piper.PiperVoiceCatalog;
import de.acf.core.AcfException;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BodyType;
import de.acf.core.character.BottomStyle;
import de.acf.core.character.CharacterLibrary;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;
import de.acf.core.character.HairStyle;
import de.acf.core.character.TopStyle;
import de.acf.persistence.CharacterPresetRepository;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Character Studio: eigene Figuren aus Vektorteilen zusammenstellen, mit Live-Vorschau und
 * Animations-Test, speichern (jede Änderung = neue Version), duplizieren und löschen.
 * Mitgelieferte Figuren sind schreibgeschützt und lassen sich duplizieren.
 */
final class CharacterStudioPage implements Page {

    private static final Logger LOG = LoggerFactory.getLogger(CharacterStudioPage.class);
    private static final int FPS = 15;
    /** Breite der Vorschau auf dem Bildschirm (gerendert wird in {@link FigurePreview#WIDTH}). */
    private static final double PREVIEW_WIDTH = 288;

    /** Eintrag der Figurenliste. */
    record Entry(CharacterPreset preset, boolean builtIn, CharacterPresetRepository.Origin origin) {
    }

    private final AppServices services;
    private final Node view;

    private final ListView<Entry> list = new ListView<>();
    private final Button create = new Button("Neue Figur");
    private final Button duplicate = new Button("Duplizieren");
    private final Button delete = new Button("Löschen");
    private final Button importButton = new Button("Importieren …");

    private final TextField name = new TextField();
    private final TextField description = new TextField();
    private final TextField personality = new TextField();
    private final ComboBox<Choice<BodyType>> body = Choice.combo("koerperform",
            java.util.Arrays.stream(BodyType.values()).map(v -> Choice.of(v.label(), v)).toList());
    private final ComboBox<Choice<AgeGroup>> age = Choice.combo("alter",
            java.util.Arrays.stream(AgeGroup.values()).map(v -> Choice.of(v.label(), v)).toList());
    private final ComboBox<Choice<HairStyle>> hair = Choice.combo("frisur",
            java.util.Arrays.stream(HairStyle.values()).map(v -> Choice.of(v.label(), v)).toList());
    private final ComboBox<Choice<TopStyle>> top = Choice.combo("oberteil",
            java.util.Arrays.stream(TopStyle.values()).map(v -> Choice.of(v.label(), v)).toList());
    private final ComboBox<Choice<BottomStyle>> bottom = Choice.combo("unterteil",
            java.util.Arrays.stream(BottomStyle.values()).map(v -> Choice.of(v.label(), v)).toList());
    private final Map<String, ColorPicker> colors = new LinkedHashMap<>();
    private final ColorPicker subtitle = new ColorPicker();
    private final ComboBox<String> voice = new ComboBox<>();
    private final Slider scale = new Slider(0.8, 1.2, 1.0);
    private final Label scaleValue = new Label();
    private final Button save = new Button("Speichern");
    private final Button revert = new Button("Änderungen verwerfen");
    private final Label status = Ui.muted("");
    private final Label message = Ui.note(Ui.Tone.INFO, "");
    private final GridPane form = new GridPane();

    private final ImageView preview = new ImageView();
    private final ToggleGroup motions = new ToggleGroup();
    private final ComboBox<Choice<String>> background = Choice.combo("vorschau-hintergrund",
            Backgrounds.IDS.stream().map(id -> Choice.of(Backgrounds.describe(id), id)).toList());
    private final ToggleButton play = new ToggleButton("▶ Abspielen");

    private CharacterLibrary library = CharacterLibrary.builtIns();
    private Entry current;
    /** Stand des Editors beim Laden/Speichern (für „ungespeicherte Änderungen“). */
    private CharacterPreset loaded;
    private boolean filling;
    private boolean isNew;

    private final ScheduledExecutorService renderer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "acf-figurenvorschau");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicReference<FigurePreview> animation = new AtomicReference<>();
    private final AtomicReference<BufferedImage> pendingFrame = new AtomicReference<>();
    private ScheduledFuture<?> loop;
    private long loopStart;

    CharacterStudioPage(AppServices services) {
        this.services = services;

        list.setId("figurenliste");
        list.setPrefWidth(230);
        list.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Entry item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.preset().name() + (item.builtIn() ? "  · mitgeliefert"
                        : "  · v" + item.preset().presetVersion()));
            }
        });
        list.getSelectionModel().selectedItemProperty().addListener((o, old, now) -> {
            if (now != null && now != current) {
                select(now);
            }
        });
        create.setId("figur-neu");
        create.setOnAction(e -> createNew());
        duplicate.setId("figur-duplizieren");
        duplicate.setOnAction(e -> duplicateCurrent());
        delete.setId("figur-loeschen");
        delete.getStyleClass().add("danger");
        delete.setOnAction(e -> deleteCurrent());
        importButton.setId("figur-importieren");
        importButton.setOnAction(e -> chooseImport());
        FlowPane listButtons = new FlowPane(8, 8, create, duplicate, delete, importButton);
        for (Node button : listButtons.getChildren()) {
            ((Button) button).setMinWidth(Button.USE_PREF_SIZE);
        }
        VBox left = Ui.card("Figuren", list, listButtons);
        left.setMinWidth(200);
        left.setMaxWidth(200);
        VBox.setVgrow(list, Priority.ALWAYS);
        list.setPrefHeight(420);

        name.setId("figur-name");
        description.setId("figur-beschreibung");
        description.setPromptText("Aussehen in einem Satz (für den Story-Prompt)");
        personality.setId("figur-persoenlichkeit");
        personality.setPromptText("z. B. neugierig, mutig, etwas vorlaut");
        for (String key : List.of("skin", "hair", "top", "bottom", "shoes", "eyes")) {
            ColorPicker picker = new ColorPicker();
            picker.setId("farbe-" + key);
            picker.setMaxWidth(Double.MAX_VALUE);
            colors.put(key, picker);
        }
        subtitle.setId("farbe-untertitel");
        voice.setId("figur-stimme");
        voice.setMaxWidth(Double.MAX_VALUE);
        scale.setId("figur-groesse");
        scale.setMajorTickUnit(0.1);
        scale.setBlockIncrement(0.05);
        save.setId("figur-speichern");
        save.getStyleClass().add("accent");
        save.setOnAction(e -> saveCurrent());
        revert.setOnAction(e -> {
            if (current != null) {
                fill(loaded);
            }
        });
        message.setId("studio-meldung");
        Ui.show(message, false);
        status.setId("figur-status");

        form.setHgap(12);
        form.setVgap(8);
        form.getColumnConstraints().setAll(new ColumnConstraints(118),
                new ColumnConstraints(160, 260, Double.MAX_VALUE));
        form.getColumnConstraints().get(1).setHgrow(Priority.ALWAYS);
        int row = 0;
        form.addRow(row++, label("Name"), name);
        form.addRow(row++, label("Beschreibung"), description);
        form.addRow(row++, label("Persönlichkeit"), personality);
        form.addRow(row++, label("Körperform"), body);
        form.addRow(row++, label("Alter"), age);
        form.addRow(row++, label("Hautfarbe"), colors.get("skin"));
        form.addRow(row++, label("Frisur"), hair);
        form.addRow(row++, label("Haarfarbe"), colors.get("hair"));
        form.addRow(row++, label("Oberteil"), top);
        form.addRow(row++, label("Farbe Oberteil"), colors.get("top"));
        form.addRow(row++, label("Unterteil"), bottom);
        form.addRow(row++, label("Farbe Unterteil"), colors.get("bottom"));
        form.addRow(row++, label("Schuhe"), colors.get("shoes"));
        form.addRow(row++, label("Augen"), colors.get("eyes"));
        form.addRow(row++, label("Stimme"), voice);
        form.addRow(row++, label("Untertitel"), subtitle);
        HBox scaleRow = new HBox(8, scale, scaleValue);
        scaleRow.setAlignment(Pos.CENTER_LEFT);
        form.addRow(row, label("Größe"), scaleRow);
        save.setMinWidth(Button.USE_PREF_SIZE);
        revert.setMinWidth(Button.USE_PREF_SIZE);
        HBox formButtons = new HBox(8, save, revert);
        VBox editor = Ui.card("Aussehen und Stimme", status, form, formButtons, message,
                Ui.muted("Die Stimme ist fest pro Figur. Jede gespeicherte Änderung erhöht die Version; Videos "
                        + "merken sich, mit welcher Version sie erzeugt wurden."));
        HBox.setHgrow(editor, Priority.ALWAYS);

        preview.setId("figur-vorschau");
        preview.setFitWidth(PREVIEW_WIDTH);
        preview.setFitHeight(PREVIEW_WIDTH * 16 / 9.0);
        preview.setPreserveRatio(true);
        FlowPane motionButtons = new FlowPane(6, 6);
        for (FigurePreview.Motion motion : FigurePreview.Motion.values()) {
            ToggleButton button = new ToggleButton(motion.emotion() ? "Emotion: " + motion.label : motion.label);
            button.setId("test-" + motion.name().toLowerCase(Locale.ROOT));
            button.setUserData(motion);
            button.setToggleGroup(motions);
            motionButtons.getChildren().add(button);
        }
        motions.getToggles().get(0).setSelected(true);
        motions.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) {
                old.setSelected(true);
            } else {
                refreshPreview();
            }
        });
        motionButtons.setPrefWrapLength(PREVIEW_WIDTH);
        play.setId("vorschau-abspielen");
        play.setMinWidth(Button.USE_PREF_SIZE);
        HBox.setHgrow(background, Priority.ALWAYS);
        background.setMaxWidth(Double.MAX_VALUE);
        background.setMinWidth(120);
        play.setOnAction(e -> {
            play.setText(play.isSelected() ? "■ Anhalten" : "▶ Abspielen");
            refreshPreview();
        });
        background.valueProperty().addListener((o, a, b) -> refreshPreview());
        VBox previewCard = Ui.card("Vorschau und Animations-Test", preview, new HBox(8, play, background),
                motionButtons, Ui.muted("Gerendert mit der Video-Engine. Beim Sprechen bewegt sich der Mund nach "
                        + "einem Testsignal (ohne Ton)."));
        previewCard.setMinWidth(PREVIEW_WIDTH + 38);
        previewCard.setMaxWidth(PREVIEW_WIDTH + 38);

        HBox columns = new HBox(16, left, editor, previewCard);
        view = Ui.page("Character Studio", "Eigene Figuren für deine Videos. Claude kann sie in Geschichten "
                + "besetzen; fehlt eine passende Figur, legt der Character Director eine neue an.", columns);
        view.setId("seite-character_studio");

        // Jede Änderung im Formular aktualisiert die Vorschau sofort.
        name.textProperty().addListener((o, a, b) -> changed());
        description.textProperty().addListener((o, a, b) -> changed());
        personality.textProperty().addListener((o, a, b) -> changed());
        for (ComboBox<?> combo : List.of(body, age, hair, top, bottom)) {
            combo.valueProperty().addListener((o, a, b) -> changed());
        }
        colors.values().forEach(p -> p.valueProperty().addListener((o, a, b) -> changed()));
        subtitle.valueProperty().addListener((o, a, b) -> changed());
        voice.valueProperty().addListener((o, a, b) -> changed());
        scale.valueProperty().addListener((o, a, b) -> {
            scaleValue.setText(String.format(Locale.GERMANY, "%.2f", b.doubleValue()));
            changed();
        });
    }

    private static Label label(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-label");
        return label;
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void shown() {
        voice.getItems().setAll(voices());
        reload(current == null ? null : current.preset().id());
    }

    @Override
    public void hidden() {
        stopLoop();
    }

    // ------------------------------------------------------------------ Liste

    private List<String> voices() {
        Path dir;
        try {
            dir = services.tools().voices();
        } catch (AcfException e) {
            dir = services.config().toolsDir().resolve("voices");
        }
        try {
            List<String> names = new PiperVoiceCatalog(dir, dir).names("de");
            if (!names.isEmpty()) {
                return names;
            }
        } catch (RuntimeException e) {
            LOG.warn("Stimmen nicht lesbar: {}", e.getMessage());
        }
        return List.of("thorsten", "kerstin");
    }

    /** Lädt die Liste neu und wählt die Figur {@code selectId} (oder die erste). */
    private void reload(String selectId) {
        services.load(() -> new CharacterPresetRepository(services.database()).list(), stored -> {
            List<Entry> entries = new ArrayList<>();
            CharacterLibrary builtIns = CharacterLibrary.builtIns();
            builtIns.all().forEach(p -> entries.add(new Entry(p, true, null)));
            stored.forEach(s -> entries.add(new Entry(s.preset(), false, s.origin())));
            library = CharacterLibrary.of(stored.stream().map(CharacterPresetRepository.StoredPreset::preset)
                    .toList());
            list.getItems().setAll(entries);
            Entry select = entries.stream().filter(e -> e.preset().id().equals(selectId)).findFirst()
                    .orElse(entries.get(0));
            current = null;
            list.getSelectionModel().select(select);
            select(select);
        }, e -> Ui.setNote(message, Ui.Tone.ERROR, "Figuren konnten nicht geladen werden: " + e.getMessage()));
    }

    private void select(Entry entry) {
        if (current != null && entry != current && dirty()
                && !Dialogs.confirm(window(), "Ungespeicherte Änderungen",
                "Die Änderungen an „" + current.preset().name() + "“ sind noch nicht gespeichert. Verwerfen?",
                "Verwerfen")) {
            list.getSelectionModel().select(current);
            return;
        }
        current = entry;
        isNew = false;
        loaded = entry.preset();
        fill(entry.preset());
        Ui.show(message, false);
    }

    private javafx.stage.Window window() {
        return view.getScene() == null ? null : view.getScene().getWindow();
    }

    // ------------------------------------------------------------------ Editor

    private void fill(CharacterPreset preset) {
        filling = true;
        try {
            name.setText(preset.name());
            description.setText(preset.description());
            personality.setText(preset.personality());
            boolean human = preset.human();
            if (human) {
                select(body, preset.body());
                select(age, preset.age());
                select(hair, preset.hairStyle());
                select(top, preset.top());
                select(bottom, preset.bottom());
                for (Map.Entry<String, ColorPicker> picker : colors.entrySet()) {
                    picker.getValue().setValue(Color.web(preset.color(picker.getKey())));
                }
            }
            subtitle.setValue(Color.web(preset.subtitleColor()));
            if (!voice.getItems().contains(preset.voice())) {
                voice.getItems().add(preset.voice());
            }
            voice.setValue(preset.voice());
            scale.setValue(preset.scale());
            scaleValue.setText(String.format(Locale.GERMANY, "%.2f", preset.scale()));
        } finally {
            filling = false;
        }
        boolean builtIn = current != null && current.builtIn();
        boolean editable = !builtIn && human(preset);
        form.setDisable(!editable);
        save.setDisable(!editable);
        revert.setDisable(!editable);
        delete.setDisable(builtIn || isNew);
        duplicate.setDisable(!human(preset) || isNew);
        updateStatus();
        refreshPreview();
    }

    private static boolean human(CharacterPreset preset) {
        return preset.human();
    }

    private static <T> void select(ComboBox<Choice<T>> combo, T value) {
        combo.getItems().stream().filter(c -> c.value() == value).findFirst().ifPresent(combo::setValue);
    }

    private void updateStatus() {
        if (current == null) {
            status.setText("");
            return;
        }
        CharacterPreset preset = current.preset();
        String text;
        if (isNew) {
            text = "Neue Figur – noch nicht gespeichert.";
        } else if (current.builtIn()) {
            text = preset.human() ? "Mitgelieferte Figur (schreibgeschützt). Zum Ändern „Duplizieren“."
                    : "Mitgelieferte Drohne (schreibgeschützt). Drohnen lassen sich noch nicht bearbeiten oder "
                    + "duplizieren (noch nicht implementiert).";
        } else {
            text = "Kennung „" + preset.id() + "“, Version " + preset.presetVersion() + ", "
                    + current.origin().label() + (dirty() ? " – ungespeicherte Änderungen" : "");
        }
        status.setText(text);
    }

    /** Figur aus dem Formular (ohne Prüfung). */
    private CharacterPreset fromForm() {
        CharacterPreset base = current.preset();
        if (!base.human()) {
            return base;
        }
        Map<String, String> colorMap = new LinkedHashMap<>(base.colors());
        colors.forEach((key, picker) -> colorMap.put(key, hex(picker.getValue())));
        return new CharacterPreset(CharacterPreset.FORMAT_VERSION, base.presetVersion(), base.id(),
                name.getText() == null ? "" : name.getText().strip(),
                CharacterPreset.RIG_HUMAN, text(description), text(personality),
                voice.getValue() == null ? "" : voice.getValue(), hex(subtitle.getValue()),
                Math.round(scale.getValue() * 100) / 100.0, base.outlineWidth(), body.getValue().value(),
                age.getValue().value(), hair.getValue().value(), top.getValue().value(), bottom.getValue().value(),
                colorMap);
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().strip();
    }

    static String hex(Color color) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255));
    }

    private boolean dirty() {
        return current != null && !current.builtIn() && (isNew || !fromForm().equals(loaded));
    }

    private void changed() {
        if (filling || current == null) {
            return;
        }
        updateStatus();
        refreshPreview();
    }

    private void createNew() {
        if (current != null && dirty() && !Dialogs.confirm(window(), "Ungespeicherte Änderungen",
                "Die Änderungen an „" + current.preset().name() + "“ sind noch nicht gespeichert. Verwerfen?",
                "Verwerfen")) {
            return;
        }
        CharacterPreset template = new CharacterPreset(CharacterPreset.FORMAT_VERSION, 1, "neue-figur",
                "Neue Figur", CharacterPreset.RIG_HUMAN, "", "", voices().get(0), "#FFD166", 1.0, 7,
                BodyType.AVERAGE, AgeGroup.ADULT, HairStyle.SHORT, TopStyle.HOODIE, BottomStyle.PANTS,
                Map.of("skin", "#E8B996", "hair", "#3B2A20", "top", "#4C9F70", "bottom", "#3A3F58",
                        "shoes", "#F2F2F2", "eyes", "#2A211C"));
        current = new Entry(template, false, CharacterPresetRepository.Origin.STUDIO);
        isNew = true;
        loaded = template;
        list.getSelectionModel().clearSelection();
        fill(template);
        name.requestFocus();
        name.selectAll();
        Ui.setNote(message, Ui.Tone.INFO, "Neue Figur: Name und Aussehen wählen, dann „Speichern“.");
    }

    private void saveCurrent() {
        if (current == null || current.builtIn()) {
            return;
        }
        CharacterPreset preset = fromForm();
        if (isNew) {
            preset = preset.copyAs(library.freeId(preset.name()), preset.name());
        }
        List<String> errors = CharacterPresets.validate(preset);
        if (!errors.isEmpty()) {
            Ui.setNote(message, Ui.Tone.ERROR, "Nicht gespeichert: " + String.join(" ", errors));
            return;
        }
        CharacterPreset toSave = preset;
        services.load(() -> new CharacterPresetRepository(services.database()).save(toSave,
                        current.origin() == null ? CharacterPresetRepository.Origin.STUDIO : current.origin(),
                        services.clock().instant()),
                saved -> {
                    isNew = false;
                    current = null;
                    reload(saved.id());
                    Ui.setNote(message, Ui.Tone.SUCCESS, "Gespeichert: " + saved.name() + ", Version "
                            + saved.presetVersion() + ".");
                },
                e -> Ui.setNote(message, Ui.Tone.ERROR, "Speichern fehlgeschlagen: " + e.getMessage()));
    }

    private void duplicateCurrent() {
        if (current == null || !current.preset().human()) {
            return;
        }
        CharacterPreset source = current.builtIn() || !dirty() ? current.preset() : fromForm();
        String newName = shorten(source.name() + " (Kopie)");
        CharacterPreset copy = source.copyAs(library.freeId(newName), newName);
        services.load(() -> new CharacterPresetRepository(services.database()).save(copy,
                        CharacterPresetRepository.Origin.STUDIO, services.clock().instant()),
                saved -> {
                    current = null;
                    reload(saved.id());
                    Ui.setNote(message, Ui.Tone.SUCCESS, "Kopie angelegt: " + saved.name() + ".");
                },
                e -> Ui.setNote(message, Ui.Tone.ERROR, "Duplizieren fehlgeschlagen: " + e.getMessage()));
    }

    private void chooseImport() {
        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle("Figur importieren");
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Figur (JSON)", "*.json"));
        java.io.File file = chooser.showOpenDialog(window());
        if (file != null) {
            importFile(file.toPath());
        }
    }

    /**
     * Importiert eine Figur aus einer JSON-Datei (z. B. aus {@code demo/m5-figuren/}). Ist die
     * Kennung schon vergeben, bekommt die Figur eine neue.
     */
    void importFile(Path file) {
        CharacterPreset preset;
        try {
            preset = CharacterPresets.read(file);
        } catch (AcfException e) {
            Ui.setNote(message, Ui.Tone.ERROR, "Import fehlgeschlagen: " + e.getMessage());
            return;
        }
        if (!preset.human()) {
            Ui.setNote(message, Ui.Tone.ERROR, "Import fehlgeschlagen: Drohnen lassen sich noch nicht importieren.");
            return;
        }
        CharacterPreset toSave = library.find(preset.id()).isPresent()
                ? preset.copyAs(library.freeId(preset.name()), preset.name()) : preset.copyAs(preset.id(), preset.name());
        services.load(() -> new CharacterPresetRepository(services.database()).save(toSave,
                        CharacterPresetRepository.Origin.STUDIO, services.clock().instant()),
                saved -> {
                    current = null;
                    reload(saved.id());
                    Ui.setNote(message, Ui.Tone.SUCCESS, "Importiert: " + saved.name() + " (Kennung „" + saved.id()
                            + "“).");
                },
                e -> Ui.setNote(message, Ui.Tone.ERROR, "Import fehlgeschlagen: " + e.getMessage()));
    }

    private static String shorten(String text) {
        return text.length() > 40 ? text.substring(0, 40) : text;
    }

    private void deleteCurrent() {
        if (current == null || current.builtIn() || isNew) {
            return;
        }
        CharacterPreset preset = current.preset();
        int stories;
        try {
            stories = new CharacterPresetRepository(services.database()).storyCount(preset.id());
        } catch (AcfException e) {
            Ui.setNote(message, Ui.Tone.ERROR, e.getMessage());
            return;
        }
        String usage = stories == 0 ? "Sie wird in keiner gespeicherten Story verwendet."
                : "Sie kommt in " + stories + " gespeicherten Story/Storys vor; diese lassen sich danach nicht mehr "
                + "neu rendern (fertige Videos bleiben erhalten).";
        if (!Dialogs.confirm(window(), "Figur löschen", "„" + preset.name() + "“ wirklich löschen? " + usage,
                "Löschen")) {
            return;
        }
        services.load(() -> new CharacterPresetRepository(services.database()).delete(preset.id()), deleted -> {
            current = null;
            reload(null);
            Ui.setNote(message, Ui.Tone.SUCCESS, "„" + preset.name() + "“ gelöscht.");
        }, e -> Ui.setNote(message, Ui.Tone.ERROR, "Löschen fehlgeschlagen: " + e.getMessage()));
    }

    // ------------------------------------------------------------------ Vorschau

    private FigurePreview.Motion motion() {
        return (FigurePreview.Motion) motions.getSelectedToggle().getUserData();
    }

    /** Baut die Vorschau neu (im Hintergrund) und zeigt ein Standbild bzw. startet die Wiederholung. */
    private void refreshPreview() {
        if (current == null) {
            return;
        }
        CharacterPreset preset;
        try {
            preset = CharacterPresets.validated(fromForm());
        } catch (AcfException e) {
            // Unvollständige Eingabe (z. B. leerer Name): Vorschau mit Platzhalternamen
            preset = fromForm().copyAs(current.preset().id(), "Vorschau");
        }
        CharacterPreset shown = preset;
        FigurePreview.Motion motion = motion();
        String bg = background.getValue().value();
        boolean animate = play.isSelected();
        renderer.execute(() -> {
            try {
                FigurePreview built = new FigurePreview(shown, motion, bg);
                animation.set(built);
                if (!animate) {
                    show(built.render(motion.stillTime()));
                }
            } catch (RuntimeException e) {
                LOG.warn("Vorschau fehlgeschlagen", e);
                Fx.later(() -> Ui.setNote(message, Ui.Tone.ERROR, "Vorschau nicht möglich: " + e.getMessage()));
            }
        });
        if (animate) {
            startLoop();
        } else {
            stopLoop();
        }
    }

    private void startLoop() {
        if (loop != null) {
            return;
        }
        loopStart = System.nanoTime();
        loop = renderer.scheduleAtFixedRate(() -> {
            FigurePreview current = animation.get();
            if (current != null) {
                try {
                    show(current.render((System.nanoTime() - loopStart) / 1e9));
                } catch (RuntimeException e) {
                    LOG.warn("Vorschau fehlgeschlagen", e);
                }
            }
        }, 0, 1000 / FPS, TimeUnit.MILLISECONDS);
    }

    private void stopLoop() {
        if (loop != null) {
            loop.cancel(false);
            loop = null;
        }
        if (play.isSelected()) {
            play.setSelected(false);
            play.setText("▶ Abspielen");
        }
    }

    /** Übergibt ein Bild an den UI-Thread (überspringt Bilder, wenn die Anzeige nicht nachkommt). */
    private void show(BufferedImage image) {
        if (pendingFrame.getAndSet(image) == null) {
            Fx.later(() -> {
                BufferedImage latest = pendingFrame.getAndSet(null);
                if (latest != null) {
                    preview.setImage(toFx(latest));
                }
            });
        }
    }

    static WritableImage toFx(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        WritableImage fx = new WritableImage(w, h);
        int[] data = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        fx.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbPreInstance(), data, 0, w);
        return fx;
    }

    /** Für Tests: aktuell angezeigtes Vorschaubild. */
    javafx.scene.image.Image previewImage() {
        return preview.getImage();
    }

    Optional<Entry> currentEntry() {
        return Optional.ofNullable(current);
    }
}
