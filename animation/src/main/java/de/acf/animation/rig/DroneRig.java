package de.acf.animation.rig;

import de.acf.animation.draw.Draw;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.core.character.CharacterPreset;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Schwebende Roboter-Drohne: runder Körper, Visier mit leuchtenden Augen,
 * Sprach-Balken als "Mund" (bewegen sich mit der Lautstärke), Antenne,
 * Rotoren und Düse. Bezugspunkt {@code Y} ist die Körpermitte.
 */
public final class DroneRig implements CharacterRig {

    private static final double RADIUS = 92;

    private final double scale;
    private final double ow;
    private final Color outline;
    private final Color body;
    private final Color bodyShade;
    private final Color visor;
    private final Color glow;
    private final Color accent;
    private final Color thruster;

    public DroneRig(CharacterPreset preset) {
        this(preset, 1);
    }

    /** @param shading Stärke der Schattierung (0 = flach, 1 = normal) */
    public DroneRig(CharacterPreset preset, double shading) {
        scale = preset.scale();
        ow = preset.outlineWidth();
        outline = Draw.hex(preset.color("outline"));
        body = Draw.hex(preset.color("body"));
        bodyShade = Draw.mix(body, Draw.hex(preset.color("bodyShade")), Math.min(1, shading));
        visor = Draw.hex(preset.color("visor"));
        glow = Draw.hex(preset.color("glow"));
        accent = Draw.hex(preset.color("accent"));
        thruster = Draw.hex(preset.color("thruster"));
    }

    @Override
    public double faceHeight() {
        return 0;
    }

    @Override
    public double scale() {
        return scale;
    }

    @Override
    public boolean canWalk() {
        return false;
    }

    @Override
    public void draw(Graphics2D target, Pose p, double groundY) {
        Graphics2D g = (Graphics2D) target.create();
        try {
            double x = p.get(Channel.X);
            double y = p.get(Channel.Y) + p.get(Channel.LIFT) * scale;
            g.setColor(new Color(0, 0, 0, 34));
            g.fill(Draw.ellipse(x, groundY - 4, 190 * scale, 28 * scale));

            g.translate(x, y);
            g.scale(scale, scale);
            g.rotate(Math.toRadians(p.get(Channel.HEAD_TILT)));
            double turn = p.get(Channel.FACE_TURN);
            double talk = clamp01(p.get(Channel.MOUTH_OPEN));

            drawThruster(g, talk);
            drawRotors(g);
            drawAntenna(g, talk);

            Ellipse2D shell = Draw.circle(0, 0, RADIUS);
            g.setPaint(new GradientPaint(-60, -70, body, 70, 80, bodyShade));
            g.fill(shell);
            Shape clip = g.getClip();
            g.clip(shell);
            g.setColor(Draw.alpha(Color.WHITE, 0.55));
            g.fill(Draw.ellipse(-38, -52, 60, 34));
            g.setColor(Draw.alpha(bodyShade, 0.8));
            g.setStroke(Draw.round(5));
            g.draw(new Arc2D.Double(-RADIUS * 1.4, 36, RADIUS * 2.8, 90, 20, 140, Arc2D.OPEN));
            g.setClip(clip);
            Draw.stroke(g, shell, outline, ow);

            g.setColor(accent);
            g.fill(Draw.circle(turn * 8, 66, 9));
            Draw.stroke(g, Draw.circle(turn * 8, 66, 9), outline, 3);

            drawVisor(g, p, turn, talk);
        } finally {
            g.dispose();
        }
    }

    private void drawThruster(Graphics2D g, double talk) {
        Draw.fillOutlined(g, Draw.roundRect(-30, RADIUS - 14, 60, 30, 16), bodyShade, outline, ow * 0.8);
        float radius = 62;
        Point2D center = new Point2D.Double(0, RADIUS + 34);
        g.setPaint(new RadialGradientPaint(center, radius, new float[] {0f, 1f},
                new Color[] {Draw.alpha(thruster, 0.75 + 0.2 * talk), Draw.alpha(thruster, 0)}));
        g.fill(Draw.ellipse(0, RADIUS + 34, 2 * radius * 0.7, 2 * radius));
    }

    private void drawRotors(Graphics2D g) {
        for (int side = -1; side <= 1; side += 2) {
            double armX = side * (RADIUS + 18);
            Draw.fillOutlined(g, Draw.roundRect(armX - 22, -14, 44, 22, 12), bodyShade, outline, ow * 0.8);
            Line2D mast = new Line2D.Double(armX, -14, armX, -34);
            Draw.stroke(g, mast, outline, 6);
            g.setColor(Draw.alpha(glow, 0.35));
            g.fill(Draw.ellipse(armX, -36, 92, 16));
            Draw.stroke(g, Draw.ellipse(armX, -36, 92, 16), Draw.alpha(outline, 0.6), 3);
        }
    }

    private void drawAntenna(Graphics2D g, double talk) {
        Draw.stroke(g, new Line2D.Double(0, -RADIUS + 4, 0, -RADIUS - 40), outline, 6);
        g.setColor(Draw.alpha(accent, 0.25 + 0.35 * talk));
        g.fill(Draw.circle(0, -RADIUS - 46, 24));
        Draw.fillOutlined(g, Draw.circle(0, -RADIUS - 46, 11), accent, outline, 4);
    }

    private void drawVisor(Graphics2D g, Pose p, double turn, double talk) {
        double vx = turn * 12;
        RoundRectangle2D plate = Draw.roundRect(vx - 76, -50, 152, 90, 58);
        Draw.fillOutlined(g, plate, visor, outline, ow * 0.9);
        Shape clip = g.getClip();
        g.clip(plate);
        g.setColor(Draw.alpha(Color.WHITE, 0.09));
        g.fill(Draw.ellipse(vx - 30, -46, 120, 40));

        double open = clamp01(p.get(Channel.EYE_OPEN));
        double wide = clamp01(p.get(Channel.EYE_WIDE));
        double happy = Math.max(clamp01(p.get(Channel.EYE_SQUINT)) * 2, p.get(Channel.SMILE) - 0.3);
        double look = Math.max(-1, Math.min(1, p.get(Channel.LOOK_X))) * 10;
        for (int side = -1; side <= 1; side += 2) {
            double ex = vx + side * 32 + look;
            double ey = -16;
            if (happy > 0.5 && open > 0.3) {
                QuadCurve2D arc = new QuadCurve2D.Double(ex - 14, ey + 6, ex, ey - 16, ex + 14, ey + 6);
                Draw.stroke(g, arc, Draw.alpha(glow, 0.35), 16);
                Draw.stroke(g, arc, glow, 7);
            } else {
                double w = 24 * (1 + 0.3 * wide);
                double h = Math.max(3, 32 * (1 + 0.3 * wide) * open);
                g.setColor(Draw.alpha(glow, 0.3));
                g.fill(Draw.ellipse(ex, ey, w + 14, h + 14));
                g.setColor(glow);
                g.fill(Draw.ellipse(ex, ey, w, h));
            }
        }
        double round = clamp01(p.get(Channel.MOUTH_ROUND));
        double mouthY = 22;
        if (round > 0.5) {
            double r = 7 + 9 * talk;
            Draw.stroke(g, Draw.circle(vx + look * 0.5, mouthY, r), glow, 5);
        } else {
            double[] factors = {0.55, 0.85, 1.0, 0.85, 0.55};
            g.setColor(glow);
            g.setStroke(Draw.round(7));
            for (int i = 0; i < factors.length; i++) {
                double bx = vx + look * 0.5 + (i - 2) * 13;
                double half = 2 + talk * 13 * factors[i];
                g.draw(new Line2D.Double(bx, mouthY - half, bx, mouthY + half));
            }
        }
        g.setClip(clip);
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
