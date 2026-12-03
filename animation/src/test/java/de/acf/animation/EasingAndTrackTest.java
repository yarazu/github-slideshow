package de.acf.animation;

import de.acf.animation.easing.Easing;
import de.acf.animation.keyframe.Track;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class EasingAndTrackTest {

    @Test
    void everyEasingStartsAtZeroEndsAtOneAndIsClamped() {
        for (Easing easing : Easing.values()) {
            assertThat(easing.apply(0)).as(easing.name()).isZero();
            assertThat(easing.apply(1)).as(easing.name()).isEqualTo(1);
            assertThat(easing.apply(-3)).as(easing.name()).isZero();
            assertThat(easing.apply(7)).as(easing.name()).isEqualTo(1);
            assertThat(easing.apply(0.5)).as(easing.name()).isBetween(-0.5, 1.5);
        }
        assertThat(Easing.LINEAR.apply(0.25)).isEqualTo(0.25);
        assertThat(Easing.EASE_IN_QUAD.apply(0.5)).isLessThan(0.5);
        assertThat(Easing.EASE_OUT_QUAD.apply(0.5)).isGreaterThan(0.5);
    }

    @Test
    void smoothstepAndLerp() {
        assertThat(Easing.smoothstep(0, 1, -1)).isZero();
        assertThat(Easing.smoothstep(0, 1, 0.5)).isEqualTo(0.5);
        assertThat(Easing.smoothstep(0, 1, 2)).isEqualTo(1);
        assertThat(Easing.lerp(10, 20, 0.25)).isEqualTo(12.5);
    }

    @Test
    void trackInterpolatesBetweenKeyframes() {
        Track track = Track.builder(0)
                .key(1, 10, Easing.LINEAR)
                .hold(3)
                .key(4, 0, Easing.EASE_IN_OUT_SINE)
                .build();
        assertThat(track.valueAt(-1)).isZero();
        assertThat(track.valueAt(0.5)).isCloseTo(5, within(1e-9));
        assertThat(track.valueAt(2)).isEqualTo(10);
        assertThat(track.valueAt(3.5)).isCloseTo(5, within(1e-9));
        assertThat(track.valueAt(9)).isZero();
        assertThat(track.startTime()).isZero();
        assertThat(track.endTime()).isEqualTo(4);
    }

    @Test
    void transitionHoldsUntilItsStart() {
        Track track = Track.builder(1).transition(2, 0.5, 3, Easing.LINEAR).build();
        assertThat(track.valueAt(1.9)).isEqualTo(1);
        assertThat(track.valueAt(2.25)).isCloseTo(2, within(1e-9));
        assertThat(track.valueAt(2.5)).isEqualTo(3);
        assertThat(Track.constant(4).valueAt(100)).isEqualTo(4);
    }

    @Test
    void keyframesMustBeAscending() {
        assertThatThrownBy(() -> Track.builder(0).key(2, 1, Easing.LINEAR).key(1, 0, Easing.LINEAR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aufsteigend");
    }
}
