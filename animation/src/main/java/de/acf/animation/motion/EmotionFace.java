package de.acf.animation.motion;

import de.acf.animation.pose.Channel;
import de.acf.core.story.Emotion;

import java.util.List;

/** Gesichtswerte (Brauen, Augen, Mund, Wangen) für jede Emotion. */
public final class EmotionFace {

    /** Kanäle, die eine Emotion festlegt. */
    public static final List<Channel> CHANNELS = List.of(
            Channel.BROW_RAISE, Channel.BROW_TILT, Channel.BROW_ASYM, Channel.SMILE, Channel.MOUTH_ROUND,
            Channel.EYE_WIDE, Channel.EYE_SQUINT, Channel.BLUSH, Channel.MOUTH_OPEN, Channel.LOOK_Y);

    private EmotionFace() {
    }

    public static double value(Emotion emotion, Channel channel) {
        return switch (emotion) {
            case NEUTRAL -> switch (channel) {
                case SMILE -> 0.15;
                default -> 0;
            };
            case HAPPY -> switch (channel) {
                case BROW_RAISE -> 0.3;
                case BROW_TILT -> -0.25;
                case SMILE -> 0.9;
                case EYE_SQUINT -> 0.4;
                case BLUSH -> 0.8;
                default -> 0;
            };
            case SAD -> switch (channel) {
                case BROW_RAISE -> 0.15;
                case BROW_TILT -> -0.95;
                case SMILE -> -0.85;
                case LOOK_Y -> 0.45;
                default -> 0;
            };
            case ANGRY -> switch (channel) {
                case BROW_RAISE -> -0.7;
                case BROW_TILT -> 1.0;
                case SMILE -> -0.55;
                case EYE_SQUINT -> 0.25;
                case BLUSH -> 0.55;
                case MOUTH_OPEN -> 0.08;
                default -> 0;
            };
            case SURPRISED -> switch (channel) {
                case BROW_RAISE -> 1.0;
                case BROW_TILT -> -0.35;
                case MOUTH_ROUND -> 1.0;
                case EYE_WIDE -> 1.0;
                case MOUTH_OPEN -> 0.35;
                default -> 0;
            };
            case SCARED -> switch (channel) {
                case BROW_RAISE -> 0.9;
                case BROW_TILT -> -0.9;
                case EYE_WIDE -> 1.0;
                case SMILE -> -0.7;
                case MOUTH_OPEN -> 0.3;
                default -> 0;
            };
            case CONFUSED -> switch (channel) {
                case BROW_ASYM -> 0.85;
                case BROW_TILT -> -0.2;
                case SMILE -> -0.2;
                case EYE_SQUINT -> 0.15;
                case LOOK_Y -> -0.45;
                default -> 0;
            };
        };
    }
}
