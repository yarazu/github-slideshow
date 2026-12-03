package de.acf.animation.motion;

import de.acf.animation.pose.Channel;
import de.acf.core.story.Emotion;

import java.util.List;

/** Gesichtswerte (Brauen, Augen, Mund, Wangen) für jede Emotion. */
public final class EmotionFace {

    /** Kanäle, die eine Emotion festlegt. */
    public static final List<Channel> CHANNELS = List.of(
            Channel.BROW_RAISE, Channel.BROW_TILT, Channel.SMILE, Channel.MOUTH_ROUND,
            Channel.EYE_WIDE, Channel.EYE_SQUINT, Channel.BLUSH, Channel.MOUTH_OPEN);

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
            case SURPRISED -> switch (channel) {
                case BROW_RAISE -> 1.0;
                case BROW_TILT -> -0.35;
                case MOUTH_ROUND -> 1.0;
                case EYE_WIDE -> 1.0;
                case MOUTH_OPEN -> 0.35;
                default -> 0;
            };
        };
    }
}
