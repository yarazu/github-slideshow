package de.acf.audio.ffmpeg;

import java.util.List;
import java.util.Optional;

/**
 * Von FFprobe gemessene Eigenschaften einer Mediendatei.
 *
 * @param formatName Containerformat (z. B. "mov,mp4,m4a,3gp,3g2,mj2")
 * @param duration   Gesamtdauer in Sekunden (NaN, wenn unbekannt)
 * @param streams    alle Spuren der Datei
 */
public record MediaInfo(String formatName, double duration, List<Stream> streams) {

    /**
     * Eine Spur (Video, Audio oder Untertitel).
     *
     * @param codecType   "video", "audio", "subtitle", …
     * @param codecName   z. B. "h264", "aac", "pcm_s16le"
     * @param pixelFormat Pixelformat (nur Video)
     * @param width       Breite in Pixeln (nur Video)
     * @param height      Höhe in Pixeln (nur Video)
     * @param frameRate   Bildrate (nur Video, aus {@code avg_frame_rate})
     * @param frameCount  Anzahl Bilder laut Container (nur Video, -1 wenn unbekannt)
     * @param sampleRate  Abtastrate (nur Audio)
     * @param channels    Kanäle (nur Audio)
     * @param duration    Dauer der Spur in Sekunden (NaN, wenn unbekannt)
     */
    public record Stream(String codecType, String codecName, String pixelFormat, int width, int height,
                         double frameRate, long frameCount, int sampleRate, int channels, double duration) {
    }

    public MediaInfo {
        streams = List.copyOf(streams);
    }

    public Optional<Stream> firstVideo() {
        return streams.stream().filter(s -> "video".equals(s.codecType())).findFirst();
    }

    public Optional<Stream> firstAudio() {
        return streams.stream().filter(s -> "audio".equals(s.codecType())).findFirst();
    }

    public long count(String codecType) {
        return streams.stream().filter(s -> codecType.equals(s.codecType())).count();
    }
}
