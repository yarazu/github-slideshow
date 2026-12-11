package de.acf.animation.motion;

import de.acf.animation.pose.Channel;
import de.acf.core.story.Emotion;

import java.util.List;

/**
 * Körperhaltung zu jeder Emotion (Körperebene): wird zur Pose addiert, damit sich Gefühle nicht
 * nur im Gesicht zeigen. {@link #tremble(Emotion)} ist die Stärke des Zitterns (verängstigt).
 */
public final class EmotionBody {

    /** Kanäle, die eine Emotion als Haltung verändert. */
    public static final List<Channel> CHANNELS = List.of(Channel.SHOULDER_L, Channel.SHOULDER_R, Channel.ELBOW_L,
            Channel.ELBOW_R, Channel.HEAD_TILT, Channel.HEAD_BOB, Channel.BODY_LEAN);

    private EmotionBody() {
    }

    /** Haltung für Figuren mit Armen und Beinen. */
    public static double value(Emotion emotion, Channel channel) {
        return switch (emotion) {
            case SAD -> switch (channel) {
                case SHOULDER_L, SHOULDER_R -> -5;
                case HEAD_BOB -> 16;
                case HEAD_TILT -> 6;
                default -> 0;
            };
            case ANGRY -> switch (channel) {
                case SHOULDER_L, SHOULDER_R -> 12;
                case ELBOW_L, ELBOW_R -> 38;
                case HEAD_BOB -> 6;
                default -> 0;
            };
            case SCARED -> switch (channel) {
                case SHOULDER_L, SHOULDER_R -> 28;
                case ELBOW_L, ELBOW_R -> 100;
                case HEAD_BOB -> 12;
                case HEAD_TILT -> -3;
                default -> 0;
            };
            case CONFUSED -> switch (channel) {
                case HEAD_TILT -> 10;
                default -> 0;
            };
            case HAPPY -> switch (channel) {
                case HEAD_TILT -> -2;
                default -> 0;
            };
            case NEUTRAL, SURPRISED -> 0;
        };
    }

    /** Haltung für Drohnen (nur Neigung). */
    public static double droneValue(Emotion emotion, Channel channel) {
        if (channel != Channel.HEAD_TILT) {
            return 0;
        }
        return switch (emotion) {
            case SAD -> 9;
            case CONFUSED -> 14;
            case ANGRY -> -6;
            default -> 0;
        };
    }

    public static double tremble(Emotion emotion) {
        return emotion == Emotion.SCARED ? 1 : 0;
    }
}
