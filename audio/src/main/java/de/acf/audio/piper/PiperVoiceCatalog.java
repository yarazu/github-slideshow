package de.acf.audio.piper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.acf.core.AcfException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Findet Piper-Stimmen in einem Ordner. Erwartete Dateinamen wie in
 * https://huggingface.co/rhasspy/piper-voices: {@code <sprache>-<name>-<qualität>.onnx} plus
 * {@code .onnx.json}, z. B. {@code de_DE-thorsten-medium.onnx}. Ältere Stimmen
 * (Release v0.0.2, z. B. {@code de-thorsten-low.onnx}) werden ebenfalls erkannt.
 * Bei mehreren Qualitätsstufen gewinnt die beste (high, medium, low, x_low).
 */
public final class PiperVoiceCatalog {

    private static final Logger LOG = LoggerFactory.getLogger(PiperVoiceCatalog.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<String> QUALITY_ORDER = List.of("high", "medium", "low", "x_low");
    private static final String COMBINING_CEDILLA = "̧";

    private final Path voicesDir;
    private final Path workDir;

    /**
     * @param voicesDir Ordner mit den Stimmen
     * @param workDir   Arbeitsordner für korrigierte Konfigurationen
     */
    public PiperVoiceCatalog(Path voicesDir, Path workDir) {
        this.voicesDir = voicesDir;
        this.workDir = workDir;
    }

    /**
     * Namen aller installierten Stimmen einer Sprache (z. B. "kerstin", "thorsten"), sortiert;
     * leer, wenn der Ordner fehlt.
     */
    public List<String> names(String language) {
        if (!Files.isDirectory(voicesDir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(voicesDir)) {
            return files.filter(f -> f.getFileName().toString().endsWith(".onnx"))
                    .map(Candidate::of)
                    .filter(c -> c != null && c.matchesLanguage(language) && Files.isRegularFile(c.config()))
                    .map(Candidate::name).distinct().sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Stimmenordner konnte nicht gelesen werden: " + voicesDir, e);
        }
    }

    /**
     * Sucht eine Stimme.
     *
     * @param name     Name der Stimme, z. B. "thorsten"
     * @param language Sprachcode der Story, z. B. "de"
     * @throws AcfException mit Hinweis, wo die Stimme erhältlich ist
     */
    public PiperVoice resolve(String name, String language) {
        List<Candidate> candidates = new ArrayList<>();
        try (Stream<Path> files = Files.list(voicesDir)) {
            files.filter(f -> f.getFileName().toString().endsWith(".onnx")).forEach(model -> {
                Candidate c = Candidate.of(model);
                if (c != null && c.matches(name, language) && Files.isRegularFile(c.config())) {
                    candidates.add(c);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException("Stimmenordner konnte nicht gelesen werden: " + voicesDir, e);
        }
        Candidate best = candidates.stream()
                .min(Comparator.comparingInt(Candidate::rank).thenComparing(c -> c.model().toString()))
                .orElseThrow(() -> new AcfException("Piper-Stimme '" + name + "' für Sprache '" + language
                        + "' wurde in " + voicesDir + " nicht gefunden.\nBenötigt werden zwei Dateien, z. B. "
                        + language + "_DE-" + name + "-medium.onnx und " + language + "_DE-" + name
                        + "-medium.onnx.json (erhältlich unter https://huggingface.co/rhasspy/piper-voices)."));
        return load(best);
    }

    private PiperVoice load(Candidate candidate) {
        JsonNode config;
        try {
            config = JSON.readTree(candidate.config().toFile());
        } catch (IOException e) {
            throw new AcfException("Konfiguration der Stimme ist ungültig: " + candidate.config() + " ("
                    + e.getMessage() + ")", e);
        }
        int sampleRate = config.path("audio").path("sample_rate").asInt(0);
        if (sampleRate <= 0) {
            throw new AcfException("Konfiguration der Stimme enthält keine Abtastrate: " + candidate.config());
        }
        Path configToUse = candidate.config();
        boolean patched = false;
        if (needsCedillaPatch(config)) {
            configToUse = writePatchedConfig(candidate, (ObjectNode) config);
            patched = true;
            LOG.info("Stimme '{}': ältere Konfiguration erkannt, Aussprache von 'ch' (ç) wird korrigiert.",
                    candidate.name());
        }
        return new PiperVoice(candidate.name(), candidate.quality(), candidate.model(), configToUse, sampleRate,
                patched);
    }

    /**
     * Ältere Stimmen (Release v0.0.2) kennen nur das zusammengesetzte Zeichen "ç". Das aktuelle
     * Piper-Programm zerlegt es aber in "c" + U+0327 (kombinierende Cedille), sodass "ich" wie "ic"
     * klingt. Abhilfe: "c" auf die Kennung von "ç" abbilden (ein alleinstehendes "c" kommt in der
     * deutschen eSpeak-Lautschrift nicht vor).
     */
    static boolean needsCedillaPatch(JsonNode config) {
        JsonNode map = config.path("phoneme_id_map");
        return map.has("ç") && !map.has(COMBINING_CEDILLA);
    }

    private Path writePatchedConfig(Candidate candidate, ObjectNode config) {
        ObjectNode map = (ObjectNode) config.path("phoneme_id_map");
        map.set("c", map.get("ç").deepCopy());
        Path target = workDir.resolve("voices").resolve(candidate.config().getFileName());
        try {
            Files.createDirectories(target.getParent());
            JSON.writerWithDefaultPrettyPrinter().writeValue(target.toFile(), config);
        } catch (IOException e) {
            throw new UncheckedIOException("Korrigierte Stimmen-Konfiguration konnte nicht gespeichert werden: "
                    + target, e);
        }
        return target;
    }

    private record Candidate(Path model, Path config, String language, String name, String quality) {

        static Candidate of(Path model) {
            String base = model.getFileName().toString();
            base = base.substring(0, base.length() - ".onnx".length());
            int first = base.indexOf('-');
            int last = base.lastIndexOf('-');
            if (first <= 0 || last <= first) {
                return null;
            }
            return new Candidate(model, model.resolveSibling(model.getFileName() + ".json"),
                    base.substring(0, first), base.substring(first + 1, last), base.substring(last + 1));
        }

        boolean matches(String voiceName, String storyLanguage) {
            return name.equalsIgnoreCase(voiceName) && matchesLanguage(storyLanguage);
        }

        boolean matchesLanguage(String storyLanguage) {
            String lang = language.toLowerCase(Locale.ROOT);
            String wanted = storyLanguage.toLowerCase(Locale.ROOT);
            return lang.equals(wanted) || lang.startsWith(wanted + "_");
        }

        int rank() {
            int index = QUALITY_ORDER.indexOf(quality.toLowerCase(Locale.ROOT));
            return index < 0 ? QUALITY_ORDER.size() : index;
        }
    }
}
