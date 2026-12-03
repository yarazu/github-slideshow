package de.acf.audio;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Liest und schreibt unkomprimierte WAV-Dateien (RIFF/WAVE, PCM 16 Bit oder Float 32 Bit).
 * Mehrkanalige Dateien werden beim Lesen zu Mono gemischt; geschrieben wird 16-Bit-PCM mono.
 */
public final class WavFile {

    private static final int FORMAT_PCM = 1;
    private static final int FORMAT_FLOAT = 3;
    private static final int FORMAT_EXTENSIBLE = 0xFFFE;

    private WavFile() {
    }

    public static PcmAudio read(Path file) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException("WAV-Datei konnte nicht gelesen werden: " + file, e);
        }
        return parse(bytes, file.getFileName().toString());
    }

    static PcmAudio parse(byte[] bytes, String name) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (bytes.length < 12 || buffer.getInt(0) != 0x46464952 || buffer.getInt(8) != 0x45564157) {
            throw new IllegalArgumentException(name + " ist keine WAV-Datei (RIFF/WAVE-Kopf fehlt).");
        }
        int format = -1;
        int channels = 0;
        int sampleRate = 0;
        int bits = 0;
        int dataOffset = -1;
        int dataLength = 0;
        int position = 12;
        while (position + 8 <= bytes.length) {
            int id = buffer.getInt(position);
            int size = buffer.getInt(position + 4);
            int body = position + 8;
            if (id == 0x20746d66) { // "fmt "
                format = buffer.getShort(body) & 0xFFFF;
                channels = buffer.getShort(body + 2) & 0xFFFF;
                sampleRate = buffer.getInt(body + 4);
                bits = buffer.getShort(body + 14) & 0xFFFF;
                if (format == FORMAT_EXTENSIBLE && size >= 26) {
                    format = buffer.getShort(body + 24) & 0xFFFF;
                }
            } else if (id == 0x61746164) { // "data"
                dataOffset = body;
                // Manche Programme schreiben beim Streamen eine unbekannte Länge (0 oder 0xFFFFFFFF).
                long declared = size & 0xFFFFFFFFL;
                dataLength = (int) Math.min(declared == 0 ? Long.MAX_VALUE : declared, bytes.length - body);
                break;
            }
            position = body + size + (size & 1);
        }
        if (format < 0 || dataOffset < 0 || channels <= 0 || sampleRate <= 0) {
            throw new IllegalArgumentException(name + ": WAV-Datei ohne gültige Format- oder Datenangaben.");
        }
        boolean pcm16 = format == FORMAT_PCM && bits == 16;
        boolean float32 = format == FORMAT_FLOAT && bits == 32;
        if (!pcm16 && !float32) {
            throw new IllegalArgumentException(name + ": nicht unterstütztes WAV-Format (Format " + format
                    + ", " + bits + " Bit). Erwartet: PCM 16 Bit oder Float 32 Bit.");
        }
        int frameSize = channels * bits / 8;
        int frames = dataLength / frameSize;
        float[] samples = new float[frames];
        for (int i = 0; i < frames; i++) {
            double sum = 0;
            for (int c = 0; c < channels; c++) {
                int at = dataOffset + i * frameSize + c * bits / 8;
                sum += pcm16 ? buffer.getShort(at) / 32768.0 : buffer.getFloat(at);
            }
            samples[i] = (float) (sum / channels);
        }
        return new PcmAudio(sampleRate, samples);
    }

    /** Schreibt 16-Bit-PCM mono; Werte außerhalb -1..1 werden begrenzt. */
    public static void write(Path file, PcmAudio audio) {
        float[] samples = audio.samples();
        int dataLength = samples.length * 2;
        ByteBuffer buffer = ByteBuffer.allocate(44 + dataLength).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x46464952).putInt(36 + dataLength).putInt(0x45564157);
        buffer.putInt(0x20746d66).putInt(16).putShort((short) FORMAT_PCM).putShort((short) 1)
                .putInt(audio.sampleRate()).putInt(audio.sampleRate() * 2).putShort((short) 2).putShort((short) 16);
        buffer.putInt(0x61746164).putInt(dataLength);
        for (float s : samples) {
            double clamped = Math.max(-1, Math.min(1, s));
            buffer.putShort((short) Math.round(clamped * 32767));
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(file, buffer.array());
        } catch (IOException e) {
            throw new UncheckedIOException("WAV-Datei konnte nicht geschrieben werden: " + file, e);
        }
    }
}
