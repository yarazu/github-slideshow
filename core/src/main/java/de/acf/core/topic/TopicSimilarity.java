package de.acf.core.topic;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lokaler Themenvergleich ohne KI: zuerst ein normalisierter Textvergleich, danach die
 * Trigramm-Ähnlichkeit (Jaccard-Index der Buchstaben-Dreiergruppen, wie {@code pg_trgm}).
 *
 * <p>Normalisierung: Kleinschreibung, Umlaute und ß ausgeschrieben (ä → ae, ß → ss),
 * Akzente entfernt, Satzzeichen zu Leerzeichen, häufige Füllwörter (Artikel,
 * Präpositionen) entfernt. So gelten „Ein Roboter lernt Kochen!“ und „roboter lernt kochen“
 * als gleich.
 */
public final class TopicSimilarity {

    /** Füllwörter, die für den Vergleich nicht zählen (nach der Normalisierung geschrieben). */
    private static final Set<String> STOPWORDS = Set.of(
            "der", "die", "das", "den", "dem", "des", "ein", "eine", "einer", "eines", "einem", "einen",
            "und", "oder", "im", "in", "ins", "am", "an", "auf", "aus", "bei", "mit", "von", "vom", "zum", "zur",
            "zu", "fuer", "ueber", "unter", "nach", "the", "a", "of", "and", "to");

    private TopicSimilarity() {
    }

    /** Normalisierte Form eines Themas; leer, wenn nichts Vergleichbares übrig bleibt. */
    public static String normalize(String topic) {
        String text = topic == null ? "" : topic.toLowerCase(Locale.ROOT)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
        text = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        text = text.replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
        if (text.isEmpty()) {
            return "";
        }
        List<String> words = Arrays.asList(text.split(" "));
        List<String> meaningful = words.stream().filter(w -> !STOPWORDS.contains(w)).toList();
        return String.join(" ", meaningful.isEmpty() ? words : meaningful);
    }

    /** Trigramme eines normalisierten Textes; jedes Wort wird vorne mit zwei, hinten mit einem Leerzeichen aufgefüllt. */
    static Set<String> trigrams(String normalized) {
        Set<String> result = new HashSet<>();
        if (normalized.isEmpty()) {
            return result;
        }
        for (String word : normalized.split(" ")) {
            String padded = "  " + word + " ";
            for (int i = 0; i + 3 <= padded.length(); i++) {
                result.add(padded.substring(i, i + 3));
            }
        }
        return result;
    }

    /**
     * Ähnlichkeit zweier Themen zwischen 0 (nichts gemeinsam) und 1 (normalisiert gleich).
     */
    public static double similarity(String a, String b) {
        String na = normalize(a);
        String nb = normalize(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return 0;
        }
        if (na.equals(nb)) {
            return 1;
        }
        Set<String> ta = trigrams(na);
        Set<String> tb = trigrams(nb);
        Set<String> common = ta.stream().filter(tb::contains).collect(Collectors.toSet());
        int union = ta.size() + tb.size() - common.size();
        return union == 0 ? 0 : common.size() / (double) union;
    }
}
