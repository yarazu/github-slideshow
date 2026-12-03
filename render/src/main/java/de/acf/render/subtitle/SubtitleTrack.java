package de.acf.render.subtitle;

import de.acf.animation.draw.Draw;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.Timeline;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Alle Untertitel eines Videos, berechnet aus den gemessenen Zeiten der Dialogzeilen.
 * Lange Zeilen werden umbrochen und – wenn sie mehr als zwei Zeilen brauchen – an Satzgrenzen
 * in mehrere Einträge geteilt; die Zeit wird nach Textlänge aufgeteilt.
 */
public final class SubtitleTrack {

    private final List<SubtitleCue> cues;

    private SubtitleTrack(List<SubtitleCue> cues) {
        this.cues = List.copyOf(cues);
    }

    /**
     * @param timeline Zeitplan mit gemessenen Zeiten
     * @param colors   Untertitelfarbe je Figuren-Kennung
     */
    public static SubtitleTrack build(Timeline timeline, Map<String, Color> colors) {
        Graphics2D g = SubtitleStyle.measuringGraphics();
        try {
            Font font = SubtitleStyle.font();
            Function<String, Double> width = text -> Draw.textWidth(g, text, font);
            List<SubtitleCue> cues = new ArrayList<>();
            for (LineTiming line : timeline.lines()) {
                List<List<String>> chunks = split(line.line().text(), width, SubtitleStyle.maxTextWidth());
                int total = chunks.stream().mapToInt(SubtitleTrack::characters).sum();
                double cursor = line.start();
                int used = 0;
                for (List<String> chunk : chunks) {
                    used += characters(chunk);
                    double end = line.start() + line.duration() * used / Math.max(1, total);
                    Color color = colors.getOrDefault(line.speaker(), Color.WHITE);
                    cues.add(new SubtitleCue(cues.size() + 1, cursor, end, chunk, line.speaker(), color));
                    cursor = end;
                }
            }
            return new SubtitleTrack(cues);
        } finally {
            g.dispose();
        }
    }

    public List<SubtitleCue> cues() {
        return cues;
    }

    /** Der Eintrag, der zum Zeitpunkt {@code t} angezeigt wird, oder {@code null}. */
    public SubtitleCue cueAt(double t) {
        int low = 0;
        int high = cues.size() - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            SubtitleCue cue = cues.get(mid);
            if (t < cue.start()) {
                high = mid - 1;
            } else if (t >= cue.end()) {
                low = mid + 1;
            } else {
                return cue;
            }
        }
        return null;
    }

    /**
     * Teilt einen Text in Einträge mit höchstens {@link SubtitleStyle#MAX_LINES} Zeilen.
     * Kurze Sätze werden zusammengefasst; ein Satz, der allein nicht passt, wird in möglichst
     * gleich lange Stücke geteilt (bevorzugt nach Kommas), damit keine einzelnen Wörter übrig bleiben.
     */
    static List<List<String>> split(String text, Function<String, Double> width, double maxWidth) {
        List<List<String>> chunks = new ArrayList<>();
        List<String> pending = new ArrayList<>();
        for (String sentence : sentences(text)) {
            List<String> combined = new ArrayList<>(pending);
            combined.add(sentence);
            if (fits(String.join(" ", combined), width, maxWidth)) {
                pending = combined;
                continue;
            }
            if (!pending.isEmpty()) {
                chunks.add(wrap(String.join(" ", pending), width, maxWidth));
                pending = new ArrayList<>();
            }
            if (fits(sentence, width, maxWidth)) {
                pending.add(sentence);
            } else {
                for (String part : divide(sentence, width, maxWidth)) {
                    chunks.add(wrap(part, width, maxWidth));
                }
            }
        }
        if (!pending.isEmpty()) {
            chunks.add(wrap(String.join(" ", pending), width, maxWidth));
        }
        return chunks;
    }

    private static boolean fits(String text, Function<String, Double> width, double maxWidth) {
        return wrap(text, width, maxWidth).size() <= SubtitleStyle.MAX_LINES;
    }

    /**
     * Teilt einen zu langen Satz in die kleinstmögliche Zahl von Stücken, die jeweils in
     * {@link SubtitleStyle#MAX_LINES} Zeilen passen. Bewertet werden (in Pixeln): Abweichung jedes
     * Stücks von der mittleren Breite und Unterschied zwischen seinen beiden Zeilen; ein Schnitt
     * nach einem Komma wird bevorzugt.
     */
    static List<String> divide(String sentence, Function<String, Double> width, double maxWidth) {
        String[] words = sentence.strip().split("\\s+");
        int n = words.length;
        // Für jedes Stück m..i-1, das in einen Eintrag passt: Gesamtbreite und Zeilen-Unwucht.
        // Mehr Wörter brauchen nie weniger Zeilen, daher endet die Suche beim ersten Stück, das nicht passt.
        double[][] chunkWidth = new double[n + 1][n + 1];
        double[][] imbalance = new double[n + 1][n + 1];
        for (double[] row : chunkWidth) {
            Arrays.fill(row, Double.NaN);
        }
        double total = 0;
        for (int m = 0; m < n; m++) {
            for (int i = m + 1; i <= n; i++) {
                List<String> lines = wrap(join(words, m, i), width, maxWidth);
                if (lines.size() > SubtitleStyle.MAX_LINES && i > m + 1) {
                    break;
                }
                double w = 0;
                for (String line : lines) {
                    w += width.apply(line);
                }
                chunkWidth[m][i] = w;
                imbalance[m][i] = lines.size() == 2
                        ? Math.pow(width.apply(lines.get(0)) - width.apply(lines.get(1)), 2) : 0;
            }
            total += width.apply(words[m]);
        }
        for (int k = 2; k <= n; k++) {
            double target = total / k;
            // Ein Schnitt nach einem Komma darf die Stücke um bis zu ca. 30 % ungleicher machen.
            double bonus = 2 * Math.pow(target * 0.3, 2);
            double[][] cost = new double[k + 1][n + 1];
            int[][] previous = new int[k + 1][n + 1];
            for (double[] row : cost) {
                Arrays.fill(row, Double.POSITIVE_INFINITY);
            }
            cost[0][0] = 0;
            for (int j = 1; j <= k; j++) {
                for (int i = 1; i <= n; i++) {
                    for (int m = 0; m < i; m++) {
                        if (Double.isNaN(chunkWidth[m][i]) || cost[j - 1][m] == Double.POSITIVE_INFINITY) {
                            continue;
                        }
                        double deviation = chunkWidth[m][i] - target;
                        double candidate = cost[j - 1][m] + deviation * deviation + imbalance[m][i]
                                - (m > 0 && endsClause(words[m - 1]) ? bonus : 0);
                        if (candidate < cost[j][i]) {
                            cost[j][i] = candidate;
                            previous[j][i] = m;
                        }
                    }
                }
            }
            if (cost[k][n] < Double.POSITIVE_INFINITY) {
                List<String> parts = new ArrayList<>();
                int end = n;
                for (int j = k; j > 0; j--) {
                    int start = previous[j][end];
                    parts.add(0, join(words, start, end));
                    end = start;
                }
                return parts;
            }
        }
        return List.of(sentence);
    }

    private static boolean endsClause(String word) {
        return word.endsWith(",") || word.endsWith(";") || word.endsWith(":") || word.endsWith("–");
    }

    private static String join(String[] words, int from, int to) {
        return String.join(" ", Arrays.copyOfRange(words, from, to));
    }

    /** Zerlegt einen Text in Sätze (Satzzeichen bleiben am Satz). */
    static List<String> sentences(String text) {
        List<String> result = new ArrayList<>();
        for (String part : text.strip().split("(?<=[.!?…])\\s+")) {
            if (!part.isBlank()) {
                result.add(part.strip());
            }
        }
        return result;
    }

    /** Bricht Text wortweise in Zeilen um, die höchstens {@code maxWidth} breit sind. */
    static List<String> wrap(String text, Function<String, Double> width, double maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (width.apply(candidate) <= maxWidth || line.isEmpty()) {
                line = new StringBuilder(candidate);
            } else {
                lines.add(line.toString());
                line = new StringBuilder(word);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return balance(lines, width, maxWidth);
    }

    /**
     * Verteilt zwei Zeilen gleichmäßiger, damit keine einzelnen Wörter in der zweiten Zeile stehen.
     * Ein Umbruch nach einem Satzende (oder schwächer: nach einem Komma) wird bevorzugt.
     */
    private static List<String> balance(List<String> lines, Function<String, Double> width, double maxWidth) {
        if (lines.size() != 2) {
            return lines;
        }
        String[] words = (lines.get(0) + " " + lines.get(1)).split(" ");
        List<String> best = lines;
        double bestCost = Double.POSITIVE_INFINITY;
        for (int cut = 1; cut < words.length; cut++) {
            String first = join(words, 0, cut);
            String second = join(words, cut, words.length);
            double w1 = width.apply(first);
            double w2 = width.apply(second);
            if (w1 > maxWidth || w2 > maxWidth) {
                continue;
            }
            String last = words[cut - 1];
            double preference = last.matches(".*[.!?…]") ? 0.6 * maxWidth : endsClause(last) ? 0.2 * maxWidth : 0;
            double cost = Math.abs(w1 - w2) - preference;
            if (cost < bestCost) {
                best = List.of(first, second);
                bestCost = cost;
            }
        }
        return best;
    }

    private static int characters(List<String> lines) {
        return lines.stream().mapToInt(String::length).sum();
    }
}
