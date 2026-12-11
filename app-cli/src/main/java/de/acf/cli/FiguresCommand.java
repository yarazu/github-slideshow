package de.acf.cli;

import de.acf.core.AcfException;
import de.acf.core.character.CharacterLibrary;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;
import de.acf.persistence.CharacterPresetRepository;
import de.acf.persistence.Database;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Parameters;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;

/** {@code acf figuren liste|importieren}: Figuren anzeigen und aus JSON-Dateien übernehmen. */
@Command(name = "figuren", mixinStandardHelpOptions = true, sortOptions = false,
        description = "Zeigt die Figuren (mitgelieferte und eigene) und importiert Figuren aus JSON-Dateien.",
        commandListHeading = "%nBefehle:%n")
final class FiguresCommand implements Callable<Integer> {

    private final CliContext context;

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    private FiguresCommand(CliContext context) {
        this.context = context;
    }

    static CommandLine commandLine(CliContext context) {
        CommandLine commandLine = new CommandLine(new FiguresCommand(context));
        commandLine.addSubcommand("liste", new ListFigures(context));
        commandLine.addSubcommand("importieren", new ImportFigures(context));
        return commandLine;
    }

    @Override
    public Integer call() {
        spec.commandLine().usage(context.console());
        return Main.INPUT_ERROR;
    }

    @Command(name = "liste", mixinStandardHelpOptions = true, description = "Listet alle Figuren.")
    static final class ListFigures implements Callable<Integer> {

        private final CliContext context;

        @Mixin
        DatabaseOptions databaseOptions;

        ListFigures(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            try (Database db = databaseOptions.open(context)) {
                CharacterLibrary library = new CharacterPresetRepository(db).library();
                for (CharacterPreset preset : library.all()) {
                    console.println(String.format("%-14s %-16s v%-3d %s%s", preset.id(), preset.name(),
                            preset.presetVersion(), preset.appearanceSummary(),
                            library.isBuiltIn(preset.id()) ? " (mitgeliefert)" : ""));
                }
                return Main.OK;
            } catch (AcfException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
        }
    }

    @Command(name = "importieren", mixinStandardHelpOptions = true,
            description = "Übernimmt Figuren aus JSON-Dateien (z. B. demo/m5-figuren/figur-*.json). Eine "
                    + "vorhandene Figur mit gleicher Kennung bekommt eine neue Version.")
    static final class ImportFigures implements Callable<Integer> {

        private final CliContext context;

        @Parameters(paramLabel = "DATEI", arity = "1..*", description = "Figuren-Dateien (JSON)")
        List<Path> files;

        @Mixin
        DatabaseOptions databaseOptions;

        ImportFigures(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            try (Database db = databaseOptions.open(context)) {
                CharacterPresetRepository repo = new CharacterPresetRepository(db);
                for (Path file : files) {
                    CharacterPreset preset = CharacterPresets.read(file);
                    CharacterPreset saved = repo.save(preset, CharacterPresetRepository.Origin.STUDIO, Instant.now());
                    console.println("Importiert: " + saved.name() + " (" + saved.id() + ", Version "
                            + saved.presetVersion() + ")");
                }
                return Main.OK;
            } catch (AcfException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.INPUT_ERROR;
            }
        }
    }
}
