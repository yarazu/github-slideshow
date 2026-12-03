package de.acf.animation;

import de.acf.animation.camera.Camera;
import de.acf.core.timeline.Staging;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CameraTest {

    @Test
    void cameraCenterIsDrawnInTheMiddleOfTheFrame() {
        Camera camera = new Camera(700, 900, 1.3);
        Point2D p = camera.transform().transform(new Point2D.Double(700, 900), null);
        assertThat(p.getX()).isCloseTo(Staging.FRAME_WIDTH / 2, within(1e-9));
        assertThat(p.getY()).isCloseTo(Staging.FRAME_HEIGHT / 2, within(1e-9));
    }

    @Test
    void clampedCameraNeverShowsAreasOutsideTheWorld() {
        for (Camera raw : new Camera[] {new Camera(-500, -500, 1), new Camera(5000, 5000, 1.4),
                new Camera(810, 960, 0.5)}) {
            Camera camera = raw.clamped();
            Point2D topLeft = inverse(camera, 0, 0);
            Point2D bottomRight = inverse(camera, Staging.FRAME_WIDTH, Staging.FRAME_HEIGHT);
            assertThat(topLeft.getX()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(topLeft.getY()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(bottomRight.getX()).isLessThanOrEqualTo(Staging.WORLD_WIDTH + 1e-6);
            assertThat(bottomRight.getY()).isLessThanOrEqualTo(Staging.FRAME_HEIGHT + 1e-6);
        }
    }

    private static Point2D inverse(Camera camera, double x, double y) {
        try {
            return camera.transform().inverseTransform(new Point2D.Double(x, y), null);
        } catch (java.awt.geom.NoninvertibleTransformException e) {
            throw new AssertionError(e);
        }
    }
}
