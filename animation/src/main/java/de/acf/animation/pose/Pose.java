package de.acf.animation.pose;

import java.util.Arrays;

/**
 * Momentaufnahme aller {@link Channel}-Werte einer Figur. Veränderlich, nicht threadsicher;
 * pro Bild wird eine neue Pose berechnet.
 */
public final class Pose {

    private static final Channel[] CHANNELS = Channel.values();

    private final double[] values;

    public Pose() {
        values = new double[CHANNELS.length];
        for (Channel channel : CHANNELS) {
            values[channel.ordinal()] = channel.rest();
        }
    }

    private Pose(double[] values) {
        this.values = values;
    }

    public double get(Channel channel) {
        return values[channel.ordinal()];
    }

    public Pose set(Channel channel, double value) {
        values[channel.ordinal()] = value;
        return this;
    }

    public Pose add(Channel channel, double delta) {
        values[channel.ordinal()] += delta;
        return this;
    }

    /** Mischt den aktuellen Wert mit {@code target}: weight 0 = unverändert, 1 = target. */
    public Pose blend(Channel channel, double target, double weight) {
        double current = get(channel);
        return set(channel, current + (target - current) * weight);
    }

    public Pose copy() {
        return new Pose(values.clone());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Pose pose && Arrays.equals(values, pose.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }
}
