package de.acf.animation.rig;

import de.acf.animation.draw.Draw;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.core.character.CharacterPreset;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;

/**
 * Menschliche Cartoon-Figur aus Einzelteilen: Beine (Oberschenkel, Unterschenkel, Schuh),
 * Oberkörper mit T-Shirt, Arme (Oberarm, Unterarm, Hand), Hals, Kopf mit Ohren,
 * Haaren, Augen, Brauen, Nase und Mund.
 *
 * <p>Drehpunkte: Hüftgelenke, Knie, Schultern, Ellbogen, Halsansatz (Kopfneigung)
 * und Hüftmitte (Oberkörperneigung). Ursprung des Rig-Raums ist die Mitte zwischen
 * den Fußsohlen, y zeigt nach unten.
 */
public final class HumanRig implements CharacterRig {

    static final double HIP_HEIGHT = 352;
    static final double HIP_SPREAD = 46;
    static final double THIGH = 160;
    static final double SHIN = 152;
    static final double LEG_WIDTH = 62;
    static final double NECK_BASE = 300;
    static final double SHOULDER_X = 104;
    static final double SHOULDER_Y = 262;
    static final double UPPER_ARM = 132;
    static final double FOREARM = 120;
    static final double ARM_WIDTH = 44;
    static final double SLEEVE_LENGTH = 66;
    static final double SLEEVE_WIDTH = 58;
    static final double HAND_RADIUS = 29;
    static final double HEAD_CENTER = 167;
    /** Abstand Fußsohle bis Gesichtsmitte. */
    public static final double FACE_HEIGHT = HIP_HEIGHT + NECK_BASE + HEAD_CENTER;
    /** Beinlänge (Oberschenkel + Schienbein) für die Schrittweite beim Gehen. */
    public static final double LEG_LENGTH = THIGH + SHIN;

    private final double scale;
    private final double ow;
    private final Color outline;
    private final Color skin;
    private final Color skinShade;
    private final Color hair;
    private final Color hairShade;
    private final Color shirt;
    private final Color shirtShade;
    private final Color pants;
    private final Color pantsShade;
    private final Color shoes;
    private final Color shoeSole;
    private final Color eyeWhite;
    private final Color pupil;
    private final Color mouth;
    private final Color tongue;
    private final Color teeth;
    private final Color blush;

    public HumanRig(CharacterPreset preset) {
        scale = preset.scale();
        ow = preset.outlineWidth();
        outline = color(preset, "outline");
        skin = color(preset, "skin");
        skinShade = color(preset, "skinShade");
        hair = color(preset, "hair");
        hairShade = color(preset, "hairShade");
        shirt = color(preset, "shirt");
        shirtShade = color(preset, "shirtShade");
        pants = color(preset, "pants");
        pantsShade = color(preset, "pantsShade");
        shoes = color(preset, "shoes");
        shoeSole = color(preset, "shoeSole");
        eyeWhite = color(preset, "eyeWhite");
        pupil = color(preset, "pupil");
        mouth = color(preset, "mouth");
        tongue = color(preset, "tongue");
        teeth = color(preset, "teeth");
        blush = color(preset, "blush");
    }

    private static Color color(CharacterPreset preset, String key) {
        return Draw.hex(preset.color(key));
    }

    @Override
    public double faceHeight() {
        return FACE_HEIGHT * scale;
    }

    @Override
    public double scale() {
        return scale;
    }

    @Override
    public boolean canWalk() {
        return true;
    }

    @Override
    public void draw(Graphics2D target, Pose p, double groundY) {
        Graphics2D g = (Graphics2D) target.create();
        try {
            drawShadow(g, p, groundY);
            g.translate(p.get(Channel.X), p.get(Channel.Y));
            g.scale(scale, scale);
            double squash = p.get(Channel.SQUASH);
            g.scale(1 + (1 - squash) * 0.7, squash);
            g.translate(0, p.get(Channel.LIFT));

            double hipY = -HIP_HEIGHT;
            drawLegs(g, p, hipY);

            g.translate(0, hipY);
            g.rotate(Math.toRadians(p.get(Channel.BODY_LEAN)));
            double breath = p.get(Channel.BREATH);
            double neckY = -NECK_BASE * breath;
            ArmGeometry left = arm(p, -1, breath);
            ArmGeometry right = arm(p, 1, breath);

            drawNeck(g, neckY);
            drawArmTube(g, left);
            drawArmTube(g, right);
            drawShirt(g, breath, neckY, left, right);
            drawHand(g, left);
            drawHand(g, right);

            g.translate(0, neckY + p.get(Channel.HEAD_BOB));
            g.rotate(Math.toRadians(p.get(Channel.HEAD_TILT)));
            drawHead(g, p);
        } finally {
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ Schatten

    private void drawShadow(Graphics2D g, Pose p, double groundY) {
        double feetY = p.get(Channel.Y) + p.get(Channel.LIFT) * scale;
        double height = Math.max(0, groundY - feetY);
        double f = Math.max(0.25, 1 - height / 900);
        g.setColor(new Color(0, 0, 0, (int) (60 * f)));
        g.fill(Draw.ellipse(p.get(Channel.X), groundY - 4, 270 * scale * f, 40 * scale * f));
    }

    // ------------------------------------------------------------------ Beine

    private void drawLegs(Graphics2D g, Pose p, double hipY) {
        drawLeg(g, -1, p.get(Channel.HIP_L), p.get(Channel.KNEE_L), p.get(Channel.LIFT_L), hipY);
        drawLeg(g, 1, p.get(Channel.HIP_R), p.get(Channel.KNEE_R), p.get(Channel.LIFT_R), hipY);
    }

    private void drawLeg(Graphics2D g, int side, double hipAngle, double kneeAngle, double lift, double hipY) {
        double hx = side * HIP_SPREAD;
        double hy = hipY + 10;
        double a1 = Math.toRadians(hipAngle);
        double thigh = THIGH * (1 - 0.42 * clamp01(lift));
        double kx = hx + side * Math.sin(a1) * thigh;
        double ky = hy + Math.cos(a1) * thigh;
        double a2 = a1 + Math.toRadians(kneeAngle);
        double ax = kx + side * Math.sin(a2) * SHIN;
        double ay = ky + Math.cos(a2) * SHIN;
        // Hosenbein endet etwas oberhalb des Knöchels, der Schuh deckt den Rest ab.
        double cuffX = kx + side * Math.sin(a2) * (SHIN - 18);
        double cuffY = ky + Math.cos(a2) * (SHIN - 18);
        Path2D leg = Draw.polyline(hx, hy, kx, ky, cuffX, cuffY);
        Draw.tube(g, leg, LEG_WIDTH, pants, outline, ow);
        // Innenschatten des Hosenbeins
        g.setColor(Draw.alpha(pantsShade, 0.9));
        g.setStroke(Draw.round(LEG_WIDTH * 0.28));
        double shadeOffset = -side * LEG_WIDTH * 0.3;
        g.draw(Draw.polyline(hx + shadeOffset, hy + 30, kx + shadeOffset, ky, cuffX + shadeOffset, cuffY - 10));
        drawShoe(g, side, ax, ay, a2);
    }

    private void drawShoe(Graphics2D g, int side, double ankleX, double ankleY, double shinAngle) {
        Graphics2D s = (Graphics2D) g.create();
        try {
            s.translate(ankleX, ankleY);
            s.rotate(side * shinAngle * -0.35);
            double cx = side * 16;
            Shape shoe = Draw.roundRect(cx - 56, -26, 112, 56, 48);
            s.setColor(shoes);
            s.fill(shoe);
            Shape clip = s.getClip();
            s.clip(shoe);
            s.setColor(shoeSole);
            s.fill(new Rectangle2D.Double(cx - 60, 16, 120, 20));
            s.setColor(Draw.alpha(Color.WHITE, 0.7));
            s.fill(Draw.ellipse(cx + side * 18, -10, 34, 14));
            s.setClip(clip);
            s.setColor(outline);
            s.setStroke(Draw.round(ow));
            s.draw(shoe);
        } finally {
            s.dispose();
        }
    }

    // ------------------------------------------------------------------ Oberkörper und Arme

    private record ArmGeometry(int side, double sx, double sy, double ex, double ey,
                               double wx, double wy, double upperAngle, double foreAngle) {
    }

    private ArmGeometry arm(Pose p, int side, double breath) {
        double shoulder = side < 0 ? p.get(Channel.SHOULDER_L) : p.get(Channel.SHOULDER_R);
        double elbow = side < 0 ? p.get(Channel.ELBOW_L) : p.get(Channel.ELBOW_R);
        double a1 = Math.toRadians(shoulder);
        double a2 = a1 + Math.toRadians(elbow);
        double sx = side * SHOULDER_X;
        double sy = -SHOULDER_Y * breath;
        double ex = sx + side * Math.sin(a1) * UPPER_ARM;
        double ey = sy + Math.cos(a1) * UPPER_ARM;
        double wx = ex + side * Math.sin(a2) * FOREARM;
        double wy = ey + Math.cos(a2) * FOREARM;
        return new ArmGeometry(side, sx, sy, ex, ey, wx, wy, a1, a2);
    }

    private void drawArmTube(Graphics2D g, ArmGeometry a) {
        Path2D path = Draw.polyline(a.sx(), a.sy(), a.ex(), a.ey(), a.wx(), a.wy());
        Draw.tube(g, path, ARM_WIDTH, skin, outline, ow);
    }

    private Line2D sleeve(ArmGeometry a) {
        return new Line2D.Double(a.sx(), a.sy(),
                a.sx() + a.side() * Math.sin(a.upperAngle()) * SLEEVE_LENGTH,
                a.sy() + Math.cos(a.upperAngle()) * SLEEVE_LENGTH);
    }

    private void drawShirt(Graphics2D g, double breath, double neckY, ArmGeometry left, ArmGeometry right) {
        Shape torso = torsoShape(breath);
        Line2D sleeveL = sleeve(left);
        Line2D sleeveR = sleeve(right);
        // Erst alle Konturen, dann alle Flächen: T-Shirt und Ärmel verschmelzen zu einer Silhouette.
        g.setColor(outline);
        g.setStroke(Draw.round(2 * ow));
        g.draw(torso);
        g.setStroke(Draw.round(SLEEVE_WIDTH + 2 * ow));
        g.draw(sleeveL);
        g.draw(sleeveR);
        g.setColor(shirt);
        g.fill(torso);
        g.setStroke(Draw.round(SLEEVE_WIDTH));
        g.draw(sleeveL);
        g.draw(sleeveR);

        Shape clip = g.getClip();
        g.clip(torso);
        g.setColor(shirtShade);
        g.fill(Draw.ellipse(-128, -130 * breath, 120, 380));
        g.setColor(Draw.alpha(shirtShade, 0.85));
        g.fill(Draw.ellipse(0, neckY + 6, 150, 42));
        g.setClip(clip);

        // Kragen, Saum, Brusttasche
        Draw.stroke(g, new QuadCurve2D.Double(-36, neckY - 2, 0, neckY + 26, 36, neckY - 2), shirtShade, 7);
        Draw.stroke(g, new QuadCurve2D.Double(-94, 12, 0, 24, 94, 12), shirtShade, 5);
        double pocketY = -205 * breath;
        Draw.stroke(g, Draw.roundRect(28, pocketY, 46, 44, 10), shirtShade, 5);
        // Ärmelsaum
        for (ArmGeometry a : new ArmGeometry[] {left, right}) {
            double hemX = a.sx() + a.side() * Math.sin(a.upperAngle()) * (SLEEVE_LENGTH - 4);
            double hemY = a.sy() + Math.cos(a.upperAngle()) * (SLEEVE_LENGTH - 4);
            double nx = Math.cos(a.upperAngle()) * a.side();
            double ny = -Math.sin(a.upperAngle());
            double half = SLEEVE_WIDTH / 2 - 3;
            Draw.stroke(g, new Line2D.Double(hemX - nx * half, hemY - ny * half,
                    hemX + nx * half, hemY + ny * half), shirtShade, 5);
        }
    }

    private Shape torsoShape(double breath) {
        double b = breath;
        Path2D.Double t = new Path2D.Double();
        t.moveTo(-98, 26);
        t.quadTo(-104, -110 * b, -110, -200 * b);
        t.quadTo(-120, -262 * b, -96, -290 * b);
        t.quadTo(-62, -306 * b, -34, -304 * b);
        t.quadTo(0, -286 * b, 34, -304 * b);
        t.quadTo(62, -306 * b, 96, -290 * b);
        t.quadTo(120, -262 * b, 110, -200 * b);
        t.quadTo(104, -110 * b, 98, 26);
        t.quadTo(0, 38, -98, 26);
        t.closePath();
        return t;
    }

    private void drawHand(Graphics2D g, ArmGeometry a) {
        double hx = a.wx() + a.side() * Math.sin(a.foreAngle()) * 10;
        double hy = a.wy() + Math.cos(a.foreAngle()) * 10;
        Ellipse2D hand = Draw.circle(hx, hy, HAND_RADIUS);
        Draw.fillOutlined(g, hand, skin, outline, ow);
        // Daumen zeigt zur Körpermitte
        double tx = hx - a.side() * Math.cos(a.foreAngle()) * 20;
        double ty = hy + Math.sin(a.foreAngle()) * 20 * a.side() * a.side() - 6;
        Draw.fillOutlined(g, Draw.ellipse(tx, ty, 20, 24), skin, outline, ow * 0.8);
        g.setColor(skin);
        g.fill(Draw.circle(hx, hy, HAND_RADIUS - ow / 2));
    }

    private void drawNeck(Graphics2D g, double neckY) {
        Shape neck = Draw.roundRect(-31, neckY - 44, 62, 80, 20);
        Draw.fillOutlined(g, neck, skin, outline, ow);
        g.setColor(Draw.alpha(skinShade, 0.9));
        g.fill(Draw.ellipse(0, neckY - 6, 58, 24));
    }

    // ------------------------------------------------------------------ Kopf

    private void drawHead(Graphics2D g, Pose p) {
        double cy = -HEAD_CENTER;
        double turn = p.get(Channel.FACE_TURN);

        for (int side = -1; side <= 1; side += 2) {
            double earX = side * 138 - turn * 8;
            Shape ear = Draw.ellipse(earX, cy + 6, 46, 66);
            Draw.fillOutlined(g, ear, skin, outline, ow);
            g.setColor(skinShade);
            g.fill(Draw.ellipse(earX + side * 2, cy + 8, 20, 36));
        }

        Shape head = headShape(cy);
        g.setColor(skin);
        g.fill(head);
        Shape clip = g.getClip();
        g.clip(head);
        g.setColor(Draw.alpha(skinShade, 0.55));
        g.fill(Draw.ellipse(-158 + turn * 10, cy + 30, 120, 330));
        g.fill(Draw.ellipse(0, cy + 176, 260, 70));
        g.setClip(clip);
        g.setColor(outline);
        g.setStroke(Draw.round(ow));
        g.draw(head);

        drawHair(g, cy);
        drawBlush(g, p, cy, turn);
        drawEyes(g, p, cy, turn);
        drawNose(g, cy, turn);
        drawMouth(g, p, cy, turn);
        drawBrows(g, p, cy, turn);
    }

    private Shape headShape(double cy) {
        Path2D.Double h = new Path2D.Double();
        h.moveTo(0, cy - 153);
        h.curveTo(95, cy - 153, 138, cy - 95, 138, cy - 10);
        h.curveTo(138, cy + 85, 85, cy + 153, 0, cy + 153);
        h.curveTo(-85, cy + 153, -138, cy + 85, -138, cy - 10);
        h.curveTo(-138, cy - 95, -95, cy - 153, 0, cy - 153);
        h.closePath();
        return h;
    }

    private void drawHair(Graphics2D g, double cy) {
        Path2D.Double h = new Path2D.Double();
        h.moveTo(-141, cy - 20);
        h.curveTo(-152, cy - 80, -142, cy - 125, -118, cy - 150);
        h.quadTo(-148, cy - 172, -162, cy - 194);
        h.quadTo(-122, cy - 186, -98, cy - 180);
        h.quadTo(-108, cy - 214, -94, cy - 242);
        h.quadTo(-70, cy - 214, -44, cy - 198);
        h.quadTo(-40, cy - 236, -16, cy - 264);
        h.quadTo(2, cy - 228, 18, cy - 202);
        h.quadTo(32, cy - 238, 62, cy - 250);
        h.quadTo(66, cy - 214, 80, cy - 190);
        h.quadTo(108, cy - 206, 140, cy - 206);
        h.quadTo(124, cy - 178, 128, cy - 150);
        h.quadTo(156, cy - 140, 170, cy - 116);
        h.curveTo(150, cy - 100, 150, cy - 60, 141, cy - 20);
        h.curveTo(128, cy - 70, 100, cy - 96, 60, cy - 98);
        h.quadTo(40, cy - 84, 18, cy - 72);
        h.quadTo(6, cy - 98, -26, cy - 104);
        h.quadTo(-48, cy - 86, -70, cy - 76);
        h.quadTo(-84, cy - 100, -112, cy - 96);
        h.curveTo(-132, cy - 80, -140, cy - 50, -141, cy - 20);
        h.closePath();

        g.setColor(hair);
        g.fill(h);
        Shape clip = g.getClip();
        g.clip(h);
        g.setColor(hairShade);
        g.fill(Draw.ellipse(-150, cy - 90, 120, 260));
        g.setColor(Draw.alpha(hairShade, 0.9));
        g.setStroke(Draw.round(6));
        g.draw(new QuadCurve2D.Double(-40, cy - 110, -30, cy - 160, -10, cy - 200));
        g.draw(new QuadCurve2D.Double(30, cy - 112, 44, cy - 160, 60, cy - 196));
        g.draw(new QuadCurve2D.Double(90, cy - 120, 104, cy - 150, 124, cy - 168));
        g.setColor(Draw.alpha(Color.WHITE, 0.18));
        g.setStroke(Draw.round(12));
        g.draw(new QuadCurve2D.Double(-70, cy - 168, -20, cy - 200, 40, cy - 186));
        g.setClip(clip);
        g.setColor(outline);
        g.setStroke(Draw.round(ow));
        g.draw(h);
    }

    private void drawEyes(Graphics2D g, Pose p, double cy, double turn) {
        double wide = clamp01(p.get(Channel.EYE_WIDE));
        double open = clamp01(p.get(Channel.EYE_OPEN));
        double squint = clamp01(p.get(Channel.EYE_SQUINT));
        double lookX = clamp(p.get(Channel.LOOK_X), -1, 1);
        double lookY = clamp(p.get(Channel.LOOK_Y), -1, 1);
        double w = 58 * (1 + 0.16 * wide);
        double h = 74 * (1 + 0.2 * wide);
        for (int side = -1; side <= 1; side += 2) {
            double ex = turn * 24 + side * 50;
            double ey = cy - 4;
            Ellipse2D eye = Draw.ellipse(ex, ey, w, h);
            if (open < 0.12) {
                g.setColor(skin);
                g.fill(eye);
                Draw.stroke(g, new QuadCurve2D.Double(ex - w / 2, ey + 4, ex, ey + 16, ex + w / 2, ey + 4),
                        outline, 6);
                continue;
            }
            g.setColor(eyeWhite);
            g.fill(eye);
            double pr = 16 * (1 - 0.25 * wide);
            double px = ex + lookX * (w / 2 - pr - 5);
            double py = ey + 6 + lookY * (h / 2 - pr - 8);
            g.setColor(pupil);
            g.fill(Draw.circle(px, py, pr));
            g.setColor(Color.WHITE);
            g.fill(Draw.circle(px - pr * 0.35, py - pr * 0.4, pr * 0.38));

            Shape clip = g.getClip();
            g.clip(eye);
            if (open < 1) {
                double lidY = ey - h / 2 + h * (1 - open);
                g.setColor(skin);
                g.fill(new Rectangle2D.Double(ex - w, ey - h, 2 * w, lidY - (ey - h)));
                Draw.stroke(g, new Line2D.Double(ex - w, lidY, ex + w, lidY), outline, 5);
            }
            if (squint > 0.01) {
                Ellipse2D cheek = Draw.ellipse(ex, ey + h * (1.08 - 0.5 * squint), w * 1.7, h);
                g.setColor(skin);
                g.fill(cheek);
                Draw.stroke(g, cheek, outline, 5);
            }
            g.setClip(clip);
            Draw.stroke(g, eye, outline, ow * 0.8);
        }
    }

    private void drawBrows(Graphics2D g, Pose p, double cy, double turn) {
        double raise = clamp(p.get(Channel.BROW_RAISE), -1, 1.2);
        double tilt = clamp(p.get(Channel.BROW_TILT), -1, 1);
        double base = cy - 64 - 24 * raise;
        for (int side = -1; side <= 1; side += 2) {
            double outerX = turn * 24 + side * 84;
            double innerX = turn * 24 + side * 22;
            QuadCurve2D brow = new QuadCurve2D.Double(
                    outerX, base + 6,
                    (outerX + innerX) / 2, base - 12,
                    innerX, base + 14 * tilt);
            Draw.stroke(g, brow, hair, 13);
        }
    }

    private void drawNose(Graphics2D g, double cy, double turn) {
        double nx = turn * 32;
        double ny = cy + 34;
        g.setColor(skinShade);
        g.fill(Draw.ellipse(nx, ny, 32, 26));
        g.setColor(outline);
        g.setStroke(Draw.round(3.5));
        g.draw(new Arc2D.Double(nx - 16, ny - 13, 32, 26, 200, 140, Arc2D.OPEN));
        g.setColor(Draw.alpha(Color.WHITE, 0.5));
        g.fill(Draw.ellipse(nx - 5, ny - 5, 9, 7));
    }

    private void drawBlush(Graphics2D g, Pose p, double cy, double turn) {
        double amount = clamp01(p.get(Channel.BLUSH));
        if (amount <= 0.01) {
            return;
        }
        g.setColor(Draw.alpha(blush, 0.5 * amount));
        for (int side = -1; side <= 1; side += 2) {
            g.fill(Draw.ellipse(turn * 24 + side * 86, cy + 46, 50, 28));
        }
    }

    private void drawMouth(Graphics2D g, Pose p, double cy, double turn) {
        double open = clamp01(p.get(Channel.MOUTH_OPEN));
        double smile = clamp(p.get(Channel.SMILE), -1, 1);
        double round = clamp01(p.get(Channel.MOUTH_ROUND));
        double mx = turn * 28;
        double my = cy + 84;

        if (round > 0.5) {
            double w = 40 + 14 * open;
            double h = 32 + 50 * open;
            Ellipse2D o = Draw.ellipse(mx, my + h * 0.15, w, h);
            g.setColor(mouth);
            g.fill(o);
            Shape clip = g.getClip();
            g.clip(o);
            g.setColor(tongue);
            g.fill(Draw.ellipse(mx, my + h * 0.55, w * 0.8, h * 0.5));
            g.setClip(clip);
            Draw.stroke(g, o, outline, ow * 0.85);
            return;
        }

        double width = 76 + 26 * Math.max(0, smile);
        double cornerY = my - smile * 10;
        if (open < 0.06) {
            QuadCurve2D line = new QuadCurve2D.Double(mx - width / 2, cornerY,
                    mx, my + smile * 26, mx + width / 2, cornerY);
            Draw.stroke(g, line, outline, 7);
            return;
        }
        double h = 10 + 60 * open;
        Path2D.Double m = new Path2D.Double();
        m.moveTo(mx - width / 2, cornerY);
        m.quadTo(mx, cornerY - h * 0.12 + smile * 8, mx + width / 2, cornerY);
        m.quadTo(mx, cornerY + h * 1.7 + smile * 10, mx - width / 2, cornerY);
        m.closePath();
        g.setColor(mouth);
        g.fill(m);
        Shape clip = g.getClip();
        g.clip(m);
        if (h > 22) {
            g.setColor(teeth);
            g.fill(new Rectangle2D.Double(mx - width / 2, cornerY - h, width, h + h * 0.22));
        }
        g.setColor(tongue);
        g.fill(Draw.ellipse(mx, cornerY + h * 0.95, width * 0.62, h * 0.62));
        g.setClip(clip);
        Draw.stroke(g, m, outline, ow * 0.85);
    }

    private static double clamp01(double v) {
        return clamp(v, 0, 1);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
