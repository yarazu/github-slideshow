package de.acf.animation;

import de.acf.animation.motion.CharacterAnimator;
import de.acf.animation.motion.Movement;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.animation.rig.CharacterRig;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;
import de.acf.core.timeline.Timeline;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CharacterAnimationTest {

    private final Timeline timeline = TestScenes.timeline();
    private final Map<String, CharacterRig> rigs = TestScenes.rigs();

    private CharacterAnimator animator(int scene, String id) {
        SceneTiming timing = timeline.scenes().get(scene);
        return CharacterAnimator.forScene(timing, rigs, TestScenes.clips(timeline), 1).stream()
                .filter(a -> a.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void entranceFromLeftWalksIntoThePicture() {
        CharacterAnimator max = animator(0, "max");
        double start = max.sceneStart();
        double home = Staging.worldX(0.4);
        assertThat(max.poseAt(start).get(Channel.X)).isLessThan(Staging.worldX(0));
        Movement.Walk walk = max.movement().walks().get(0);
        assertThat(max.poseAt(start + walk.end()).get(Channel.X)).isCloseTo(home, within(1e-6));
        // Die Beine bewegen sich während des Gehens.
        double mid = start + walk.end() / 2;
        assertThat(max.poseAt(mid).get(Channel.HIP_L)).isNotEqualTo(max.poseAt(mid + 0.25).get(Channel.HIP_L));
    }

    @Test
    void walkActionMovesToTheTargetPosition() {
        CharacterAnimator max = animator(0, "max");
        LineTiming walkLine = timeline.scenes().get(0).lines().get(1);
        assertThat(max.poseAt(walkLine.end() + 0.5).get(Channel.X)).isCloseTo(Staging.worldX(0.6), within(1e-6));
    }

    @Test
    void fallEndsStandingOnTheGround() {
        CharacterAnimator max = animator(1, "max");
        double start = max.sceneStart();
        assertThat(max.poseAt(start).get(Channel.Y)).isLessThan(0);
        assertThat(max.poseAt(start + Staging.FALL_LANDING).get(Channel.Y)).isCloseTo(Staging.GROUND_Y, within(1e-6));
        assertThat(max.poseAt(start + Staging.FALL_DURATION + 0.5).get(Channel.SQUASH)).isCloseTo(1, within(1e-6));
    }

    @Test
    void mouthMovesOnlyWhileTheCharacterSpeaks() {
        CharacterAnimator nova = animator(1, "nova");
        LineTiming novaLine = timeline.scenes().get(1).lines().get(0);
        LineTiming maxLine = timeline.scenes().get(1).lines().get(1);
        double maxOpen = 0;
        for (double t = novaLine.start(); t < novaLine.end(); t += 1.0 / 30) {
            maxOpen = Math.max(maxOpen, nova.poseAt(t).get(Channel.MOUTH_OPEN));
        }
        assertThat(maxOpen).isGreaterThan(0.3);
        double whileListening = 0;
        for (double t = maxLine.start() + 0.2; t < maxLine.end(); t += 1.0 / 30) {
            whileListening = Math.max(whileListening, nova.poseAt(t).get(Channel.MOUTH_OPEN));
        }
        assertThat(whileListening).isLessThan(0.05);
    }

    @Test
    void charactersBlinkFromTimeToTime() {
        CharacterAnimator max = animator(0, "max");
        double minEye = 1;
        for (double t = max.sceneStart(); t < timeline.scenes().get(0).end(); t += 1.0 / 30) {
            minEye = Math.min(minEye, max.poseAt(t).get(Channel.EYE_OPEN));
        }
        assertThat(minEye).isLessThan(0.3);
    }

    @Test
    void sameInputGivesSameImageAndBlinkChangesTheImage() {
        CharacterRig rig = rigs.get("max");
        Pose open = new Pose().set(Channel.X, 540).set(Channel.Y, Staging.GROUND_Y);
        Pose closed = open.copy().set(Channel.EYE_OPEN, 0);
        BufferedImage a = draw(rig, open);
        BufferedImage b = draw(rig, open);
        BufferedImage c = draw(rig, closed);
        assertThat(TestScenes.differingPixels(a, b)).isZero();
        assertThat(TestScenes.differingPixels(a, c)).isGreaterThan(100);
        assertThat(TestScenes.distinctColors(a)).isGreaterThan(20);
    }

    @Test
    void sceneAnimatorsCoverAllPlacedCharacters() {
        List<CharacterAnimator> animators = CharacterAnimator.forScene(timeline.scenes().get(1), rigs,
                TestScenes.clips(timeline), 1);
        assertThat(animators).extracting(CharacterAnimator::id).containsExactlyInAnyOrder("max", "nova");
    }

    private static BufferedImage draw(CharacterRig rig, Pose pose) {
        BufferedImage image = TestScenes.canvas();
        Graphics2D g = TestScenes.graphics(image);
        try {
            rig.draw(g, pose, Staging.GROUND_Y);
        } finally {
            g.dispose();
        }
        return image;
    }
}
