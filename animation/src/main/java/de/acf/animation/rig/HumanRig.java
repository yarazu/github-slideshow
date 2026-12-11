package de.acf.animation.rig;

import de.acf.animation.draw.Draw;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BottomStyle;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.HairStyle;
import de.acf.core.character.TopStyle;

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
 * Menschliche Cartoon-Figur aus parametrisierbaren Vektorteilen: Beine mit Unterteil (lange
 * Hose, kurze Hose, Rock) und Schuhen, Oberkörper mit Oberteil (T-Shirt, Kapuzenpulli, Hemd,
 * Ringelpulli), Arme, Hals, Kopf mit Ohren, Frisur ({@link HairParts}), Augen, Brauen, Nase
 * und Mund. Körperform und Altersdarstellung bestimmen die Maße ({@link HumanBuild}).
 *
 * <p>Drehpunkte: Hüftgelenke, Knie, Schultern, Ellbogen, Halsansatz (Kopfneigung) und
 * Hüftmitte (Oberkörperneigung). Ursprung des Rig-Raums ist die Mitte zwischen den
 * Fußsohlen, y zeigt nach unten. Die Zeichnung hängt nur von Preset und Pose ab (kein
 * Zufall), deshalb sieht eine Figur in jeder Szene gleich aus.
 */
public final class HumanRig implements CharacterRig {

    /** Beinlänge der Standardfigur (Erwachsen, normal) für Figuren ohne Beine. */
    public static final double DEFAULT_LEG_LENGTH = 312;

    static final double SLEEVE_LENGTH = 66;
    /** Wert von {@link Channel#LIFT_L}/{@link Channel#LIFT_R} im Sitzen. */
    public static final double SIT_LIFT = 1.8;

    private final double scale;
    private final double ow;
    private final HumanBuild b;
    private final HumanBuild.Colors c;
    private final HairStyle hairStyle;
    private final TopStyle top;
    private final BottomStyle bottom;
    private final boolean senior;

    public HumanRig(CharacterPreset preset) {
        this(preset, 1);
    }

    /**
     * @param shading Stärke der Schattierung (0 = flach, 1 = normal, &gt; 1 = kräftiger)
     */
    public HumanRig(CharacterPreset preset, double shading) {
        scale = preset.scale();
        ow = preset.outlineWidth();
        b = HumanBuild.of(preset, shading);
        c = b.colors();
        hairStyle = preset.hairStyle();
        top = preset.top();
        bottom = preset.bottom();
        senior = preset.age() == AgeGroup.SENIOR;
    }

    @Override
    public double faceHeight() {
        return b.faceHeight() * scale;
    }

    @Override
    public double legLength() {
        return b.legLength();
    }

    @Override
    public double thighLength() {
        return b.thigh();
    }

    @Override
    public double seatHeight() {
        return (b.hipHeight() - b.thigh() * 0.42 * SIT_LIFT - 30) * scale;
    }

    @Override
    public double seatWidth() {
        return (2 * b.hipSpread() + b.legWidth() * 2.2) * 1.5 * scale;
    }

    @Override
    public double scale() {
        return scale;
    }

    @Override
    public boolean canWalk() {
        return true;
    }

    private boolean longSleeves() {
        return top != TopStyle.TSHIRT;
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

            double hipY = -b.hipHeight();
            drawLegs(g, p, hipY);

            g.translate(0, hipY);
            g.rotate(Math.toRadians(p.get(Channel.BODY_LEAN) + b.hunch()));
            if (bottom == BottomStyle.SKIRT) {
                drawSkirt(g);
            }
            double breath = p.get(Channel.BREATH);
            double neckY = -b.neckBase() * breath;
            ArmGeometry left = arm(p, -1, breath);
            ArmGeometry right = arm(p, 1, breath);

            // Hinterer Teil der Frisur (lange Haare, Dutt) liegt hinter Hals und Körper.
            Graphics2D head = (Graphics2D) g.create();
            try {
                transformHead(head, p, neckY);
                HairParts.drawBack(head, hairStyle, -HumanBuild.HEAD_CENTER, c, ow);
            } finally {
                head.dispose();
            }
            if (top == TopStyle.HOODIE) {
                drawHood(g, neckY);
            }
            drawNeck(g, neckY);
            if (!longSleeves()) {
                drawArmTube(g, left);
                drawArmTube(g, right);
            }
            drawTop(g, breath, neckY, left, right);
            drawHand(g, left);
            drawHand(g, right);

            transformHead(g, p, neckY);
            drawHead(g, p);
        } finally {
            g.dispose();
        }
    }

    private void transformHead(Graphics2D g, Pose p, double neckY) {
        g.translate(0, neckY + p.get(Channel.HEAD_BOB));
        g.rotate(Math.toRadians(p.get(Channel.HEAD_TILT) - b.hunch() * 0.5));
        g.scale(b.headScale(), b.headScale());
    }

    // ------------------------------------------------------------------ Schatten

    private void drawShadow(Graphics2D g, Pose p, double groundY) {
        double feetY = p.get(Channel.Y) + p.get(Channel.LIFT) * scale;
        double height = Math.max(0, groundY - feetY);
        double f = Math.max(0.25, 1 - height / 900);
        double width = (b.hipSpread() * 2 + 178) * scale * f;
        g.setColor(new Color(0, 0, 0, (int) (60 * f)));
        g.fill(Draw.ellipse(p.get(Channel.X), groundY - 4, width, 40 * scale * f));
    }

    // ------------------------------------------------------------------ Beine und Unterteil

    private void drawLegs(Graphics2D g, Pose p, double hipY) {
        drawLeg(g, -1, p.get(Channel.HIP_L), p.get(Channel.KNEE_L), p.get(Channel.LIFT_L), hipY);
        drawLeg(g, 1, p.get(Channel.HIP_R), p.get(Channel.KNEE_R), p.get(Channel.LIFT_R), hipY);
    }

    private void drawLeg(Graphics2D g, int side, double hipAngle, double kneeAngle, double lift, double hipY) {
        double hx = side * b.hipSpread();
        double hy = hipY + 10;
        double a1 = Math.toRadians(hipAngle);
        // Anheben bis 1 (Gehen); bis 2 beim Sitzen (Oberschenkel zeigt zur Kamera, stark verkürzt)
        double thigh = b.thigh() * (1 - 0.42 * clamp(lift, 0, 2));
        double kx = hx + side * Math.sin(a1) * thigh;
        double ky = hy + Math.cos(a1) * thigh;
        double a2 = a1 + Math.toRadians(kneeAngle);
        double shin = b.shin();
        double ax = kx + side * Math.sin(a2) * shin;
        double ay = ky + Math.cos(a2) * shin;
        double cuffX = kx + side * Math.sin(a2) * (shin - 18);
        double cuffY = ky + Math.cos(a2) * (shin - 18);
        double w = b.legWidth();
        Path2D leg = Draw.polyline(hx, hy, kx, ky, cuffX, cuffY);

        if (bottom == BottomStyle.PANTS) {
            Draw.tube(g, leg, w, c.bottom(), c.outline(), ow);
            g.setColor(Draw.alpha(c.bottomShade(), 0.9));
            g.setStroke(Draw.round(w * 0.28));
            double shadeOffset = -side * w * 0.3;
            g.draw(Draw.polyline(hx + shadeOffset, hy + 30, kx + shadeOffset, ky, cuffX + shadeOffset, cuffY - 10));
        } else {
            // Kurze Hose bzw. Rock: Beine sind sichtbar (etwas schmaler als ein Hosenbein).
            Draw.tube(g, leg, w * 0.78, c.skin(), c.outline(), ow);
            if (bottom == BottomStyle.SHORTS) {
                double end = 0.62;
                Path2D shorts = Draw.polyline(hx, hy - 6, hx + (kx - hx) * end, hy + (ky - hy) * end);
                Draw.tube(g, shorts, w * 1.08, c.bottom(), c.outline(), ow);
                g.setColor(c.bottomShade());
                g.setStroke(Draw.round(w * 0.24));
                double shade = -side * w * 0.3;
                g.draw(new Line2D.Double(hx + shade, hy + 12, hx + (kx - hx) * end * 0.85 + shade,
                        hy + (ky - hy) * end * 0.85));
            }
        }
        drawShoe(g, side, ax, ay, a2);
    }

    /** Rock: Trapez von der Taille bis über die Knie, im Hüftraum (vor den Beinen). */
    private void drawSkirt(Graphics2D g) {
        double waist = 96 * b.torsoWidth() * (1 + 0.1 * b.belly());
        double hemY = 10 + b.thigh() * 0.78;
        double hem = waist + 46 + b.legWidth() * 0.3;
        Path2D.Double skirt = new Path2D.Double();
        skirt.moveTo(-waist, -6);
        skirt.lineTo(waist, -6);
        skirt.quadTo(hem * 0.92, hemY * 0.5, hem, hemY);
        skirt.quadTo(0, hemY + 14, -hem, hemY);
        skirt.quadTo(-hem * 0.92, hemY * 0.5, -waist, -6);
        skirt.closePath();
        Draw.fillOutlined(g, skirt, c.bottom(), c.outline(), ow);
        Shape clip = g.getClip();
        g.clip(skirt);
        g.setColor(c.bottomShade());
        g.setStroke(Draw.round(5));
        for (int i = -2; i <= 2; i++) {
            if (i != 0) {
                g.draw(new Line2D.Double(i * waist * 0.4, 10, i * hem * 0.42, hemY));
            }
        }
        g.setClip(clip);
    }

    private void drawShoe(Graphics2D g, int side, double ankleX, double ankleY, double shinAngle) {
        Graphics2D s = (Graphics2D) g.create();
        try {
            s.translate(ankleX, ankleY);
            s.rotate(side * shinAngle * -0.35);
            s.scale(b.shoeScale(), b.shoeScale());
            double cx = side * 16;
            Shape shoe = Draw.roundRect(cx - 56, -26, 112, 56, 48);
            s.setColor(c.shoes());
            s.fill(shoe);
            Shape clip = s.getClip();
            s.clip(shoe);
            s.setColor(c.shoeSole());
            s.fill(new Rectangle2D.Double(cx - 60, 16, 120, 20));
            s.setColor(Draw.alpha(Color.WHITE, 0.6));
            s.fill(Draw.ellipse(cx + side * 18, -10, 34, 14));
            s.setClip(clip);
            s.setColor(c.outline());
            s.setStroke(Draw.round(ow / b.shoeScale()));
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
        double sx = side * b.shoulderX();
        double sy = -b.shoulderY() * breath;
        double ex = sx + side * Math.sin(a1) * b.upperArm();
        double ey = sy + Math.cos(a1) * b.upperArm();
        double wx = ex + side * Math.sin(a2) * b.forearm();
        double wy = ey + Math.cos(a2) * b.forearm();
        return new ArmGeometry(side, sx, sy, ex, ey, wx, wy, a1, a2);
    }

    private void drawArmTube(Graphics2D g, ArmGeometry a) {
        Path2D path = Draw.polyline(a.sx(), a.sy(), a.ex(), a.ey(), a.wx(), a.wy());
        Draw.tube(g, path, b.armWidth(), c.skin(), c.outline(), ow);
    }

    /** Ärmel: kurz (T-Shirt) bis zur Mitte des Oberarms, lang bis zum Handgelenk. */
    private Shape sleeve(ArmGeometry a) {
        if (longSleeves()) {
            return Draw.polyline(a.sx(), a.sy(), a.ex(), a.ey(), a.wx(), a.wy());
        }
        double length = SLEEVE_LENGTH * Math.min(1, b.upperArm() / 132 * 1.1);
        return new Line2D.Double(a.sx(), a.sy(), a.sx() + a.side() * Math.sin(a.upperAngle()) * length,
                a.sy() + Math.cos(a.upperAngle()) * length);
    }

    private double sleeveWidth() {
        return longSleeves() ? b.armWidth() + 12 : b.armWidth() + 14;
    }

    private void drawTop(Graphics2D g, double breath, double neckY, ArmGeometry left, ArmGeometry right) {
        Shape torso = torsoShape(breath);
        Shape sleeveL = sleeve(left);
        Shape sleeveR = sleeve(right);
        double sw = sleeveWidth();
        // Erst alle Konturen, dann alle Flächen: Oberteil und Ärmel verschmelzen zu einer Silhouette.
        g.setColor(c.outline());
        g.setStroke(Draw.round(2 * ow));
        g.draw(torso);
        g.setStroke(Draw.round(sw + 2 * ow));
        g.draw(sleeveL);
        g.draw(sleeveR);
        g.setColor(c.top());
        g.fill(torso);
        g.setStroke(Draw.round(sw));
        g.draw(sleeveL);
        g.draw(sleeveR);

        double tw = b.torsoWidth();
        double th = b.torsoHeight();
        Shape clip = g.getClip();
        g.clip(torso);
        if (top == TopStyle.SWEATER) {
            g.setColor(c.topAccent());
            double stripe = 22 * th;
            for (double y = 4; y > -b.neckBase() - 20; y -= stripe * 2.4) {
                g.fill(new Rectangle2D.Double(-200, y - stripe, 400, stripe));
            }
        }
        g.setColor(c.topShade());
        g.fill(Draw.ellipse(-128 * tw, -130 * th * breath, 120 * tw, 380 * th));
        g.setColor(Draw.alpha(c.topShade(), 0.85));
        g.fill(Draw.ellipse(0, neckY + 6, 150 * tw, 42));
        g.setClip(clip);

        switch (top) {
            case TSHIRT -> {
                Draw.stroke(g, new QuadCurve2D.Double(-36, neckY - 2, 0, neckY + 26, 36, neckY - 2), c.topShade(), 7);
                Draw.stroke(g, new QuadCurve2D.Double(-94 * tw, 12, 0, 24, 94 * tw, 12), c.topShade(), 5);
                double pocketY = -205 * th * breath;
                Draw.stroke(g, Draw.roundRect(28 * tw, pocketY, 46, 44 * th, 10), c.topShade(), 5);
            }
            case HOODIE -> {
                // Bauchtasche und Kordeln
                Path2D.Double pocket = new Path2D.Double();
                double py = -96 * th;
                pocket.moveTo(-62 * tw, 4);
                pocket.lineTo(-48 * tw, py);
                pocket.lineTo(48 * tw, py);
                pocket.lineTo(62 * tw, 4);
                Draw.stroke(g, pocket, c.topShade(), 6);
                Draw.stroke(g, new Line2D.Double(-18, neckY + 14, -22, neckY + 92 * th), c.topAccent(), 6);
                Draw.stroke(g, new Line2D.Double(18, neckY + 14, 22, neckY + 92 * th), c.topAccent(), 6);
                Draw.stroke(g, new QuadCurve2D.Double(-94 * tw, 4, 0, 18, 94 * tw, 4), c.topShade(), 9);
            }
            case SHIRT -> {
                // Knopfleiste, Knöpfe, Kragen
                Draw.stroke(g, new Line2D.Double(0, neckY + 18, 0, 20), c.topShade(), 5);
                for (int i = 0; i < 4; i++) {
                    double y = neckY + 46 + i * (b.neckBase() - 60) / 4.0;
                    Draw.fillOutlined(g, Draw.circle(0, y, 6), Color.WHITE, c.topShade(), 2.5);
                }
                for (int side = -1; side <= 1; side += 2) {
                    Path2D.Double collar = new Path2D.Double();
                    collar.moveTo(0, neckY + 16);
                    collar.lineTo(side * 40, neckY - 4);
                    collar.lineTo(side * 30, neckY + 40);
                    collar.closePath();
                    Draw.fillOutlined(g, collar, c.top(), c.outline(), ow * 0.6);
                }
            }
            case SWEATER -> {
                Draw.stroke(g, new QuadCurve2D.Double(-40, neckY - 2, 0, neckY + 22, 40, neckY - 2), c.topShade(), 12);
                Draw.stroke(g, new QuadCurve2D.Double(-94 * tw, 10, 0, 22, 94 * tw, 10), c.topShade(), 10);
            }
        }
        for (ArmGeometry a : new ArmGeometry[] {left, right}) {
            drawCuff(g, a, sw);
        }
    }

    /** Saum am Ärmelende (kurz: am Oberarm, lang: am Handgelenk). */
    private void drawCuff(Graphics2D g, ArmGeometry a, double sw) {
        double angle = longSleeves() ? a.foreAngle() : a.upperAngle();
        double hemX;
        double hemY;
        if (longSleeves()) {
            hemX = a.wx() - a.side() * Math.sin(angle) * 10;
            hemY = a.wy() - Math.cos(angle) * 10;
        } else {
            double length = SLEEVE_LENGTH * Math.min(1, b.upperArm() / 132 * 1.1) - 4;
            hemX = a.sx() + a.side() * Math.sin(angle) * length;
            hemY = a.sy() + Math.cos(angle) * length;
        }
        double nx = Math.cos(angle) * a.side();
        double ny = -Math.sin(angle);
        double half = sw / 2 - 3;
        Draw.stroke(g, new Line2D.Double(hemX - nx * half, hemY - ny * half, hemX + nx * half, hemY + ny * half),
                c.topShade(), longSleeves() ? 8 : 5);
    }

    private Shape torsoShape(double breath) {
        double w = b.torsoWidth();
        double h = b.torsoHeight() * breath;
        double belly = 1 + 0.16 * b.belly();
        Path2D.Double t = new Path2D.Double();
        t.moveTo(-98 * w * (1 + 0.06 * b.belly()), 26);
        t.quadTo(-104 * w * belly, -110 * h, -110 * w, -200 * h);
        t.quadTo(-120 * w, -262 * h, -96 * w, -290 * h);
        t.quadTo(-62 * w, -306 * h, -34, -304 * h);
        t.quadTo(0, -286 * h, 34, -304 * h);
        t.quadTo(62 * w, -306 * h, 96 * w, -290 * h);
        t.quadTo(120 * w, -262 * h, 110 * w, -200 * h);
        t.quadTo(104 * w * belly, -110 * h, 98 * w * (1 + 0.06 * b.belly()), 26);
        t.quadTo(0, 38, -98 * w * (1 + 0.06 * b.belly()), 26);
        t.closePath();
        return t;
    }

    /** Kapuze des Kapuzenpullis: liegt hinter dem Hals auf den Schultern. */
    private void drawHood(Graphics2D g, double neckY) {
        Shape hood = Draw.roundRect(-74, neckY - 34, 148, 70, 60);
        Draw.fillOutlined(g, hood, c.topShade(), c.outline(), ow);
    }

    private void drawHand(Graphics2D g, ArmGeometry a) {
        double r = b.handRadius();
        double hx = a.wx() + a.side() * Math.sin(a.foreAngle()) * 10;
        double hy = a.wy() + Math.cos(a.foreAngle()) * 10;
        Ellipse2D hand = Draw.circle(hx, hy, r);
        Draw.fillOutlined(g, hand, c.skin(), c.outline(), ow);
        double tx = hx - a.side() * Math.cos(a.foreAngle()) * r * 0.7;
        double ty = hy + Math.sin(a.foreAngle()) * r * 0.7 - 6;
        Draw.fillOutlined(g, Draw.ellipse(tx, ty, r * 0.7, r * 0.83), c.skin(), c.outline(), ow * 0.8);
        g.setColor(c.skin());
        g.fill(Draw.circle(hx, hy, r - ow / 2));
    }

    private void drawNeck(Graphics2D g, double neckY) {
        Shape neck = Draw.roundRect(-31, neckY - 44, 62, 80, 20);
        Draw.fillOutlined(g, neck, c.skin(), c.outline(), ow);
        g.setColor(Draw.alpha(c.skinShade(), 0.9));
        g.fill(Draw.ellipse(0, neckY - 6, 58, 24));
    }

    // ------------------------------------------------------------------ Kopf

    private void drawHead(Graphics2D g, Pose p) {
        double cy = -HumanBuild.HEAD_CENTER;
        double turn = p.get(Channel.FACE_TURN);

        for (int side = -1; side <= 1; side += 2) {
            double earX = side * 138 - turn * 8;
            Shape ear = Draw.ellipse(earX, cy + 6, 46, 66);
            Draw.fillOutlined(g, ear, c.skin(), c.outline(), ow);
            g.setColor(c.skinShade());
            g.fill(Draw.ellipse(earX + side * 2, cy + 8, 20, 36));
        }

        Shape head = headShape(cy);
        g.setColor(c.skin());
        g.fill(head);
        Shape clip = g.getClip();
        g.clip(head);
        g.setColor(Draw.alpha(c.skinShade(), 0.55));
        g.fill(Draw.ellipse(-158 + turn * 10, cy + 30, 120, 330));
        g.fill(Draw.ellipse(0, cy + 176, 260, 70));
        g.setClip(clip);
        g.setColor(c.outline());
        g.setStroke(Draw.round(ow));
        g.draw(head);

        HairParts.drawFront(g, hairStyle, cy, turn, c, ow);
        if (senior) {
            drawWrinkles(g, cy, turn);
        }
        drawBlush(g, p, cy, turn);
        drawEyes(g, p, cy, turn);
        drawNose(g, cy, turn);
        drawMouth(g, p, cy, turn);
        drawBrows(g, p, cy, turn);
    }

    static Shape headShape(double cy) {
        Path2D.Double h = new Path2D.Double();
        h.moveTo(0, cy - 153);
        h.curveTo(95, cy - 153, 138, cy - 95, 138, cy - 10);
        h.curveTo(138, cy + 85, 85, cy + 153, 0, cy + 153);
        h.curveTo(-85, cy + 153, -138, cy + 85, -138, cy - 10);
        h.curveTo(-138, cy - 95, -95, cy - 153, 0, cy - 153);
        h.closePath();
        return h;
    }

    /** Falten für die Altersdarstellung „Senior“: Stirn, Augenwinkel, Mundfalten. */
    private void drawWrinkles(Graphics2D g, double cy, double turn) {
        Color line = Draw.alpha(Draw.mix(c.skinShade(), c.outline(), 0.35), 0.8);
        double x = turn * 24;
        Draw.stroke(g, new QuadCurve2D.Double(x - 54, cy - 96, x, cy - 104, x + 54, cy - 96), line, 4);
        Draw.stroke(g, new QuadCurve2D.Double(x - 40, cy - 112, x, cy - 118, x + 40, cy - 112), line, 4);
        for (int side = -1; side <= 1; side += 2) {
            double ex = x + side * 94;
            Draw.stroke(g, new Line2D.Double(ex, cy - 14, ex + side * 14, cy - 20), line, 3.5);
            Draw.stroke(g, new Line2D.Double(ex, cy - 4, ex + side * 15, cy - 2), line, 3.5);
            Draw.stroke(g, new QuadCurve2D.Double(x + side * 34, cy + 48, x + side * 54, cy + 74,
                    x + side * 50, cy + 100), line, 4);
        }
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
                g.setColor(c.skin());
                g.fill(eye);
                Draw.stroke(g, new QuadCurve2D.Double(ex - w / 2, ey + 4, ex, ey + 16, ex + w / 2, ey + 4),
                        c.outline(), 6);
                continue;
            }
            g.setColor(c.eyeWhite());
            g.fill(eye);
            double pr = 16 * (1 - 0.25 * wide);
            double px = ex + lookX * (w / 2 - pr - 5);
            double py = ey + 6 + lookY * (h / 2 - pr - 8);
            g.setColor(c.pupil());
            g.fill(Draw.circle(px, py, pr));
            g.setColor(Color.WHITE);
            g.fill(Draw.circle(px - pr * 0.35, py - pr * 0.4, pr * 0.38));

            Shape clip = g.getClip();
            g.clip(eye);
            if (open < 1) {
                double lidY = ey - h / 2 + h * (1 - open);
                g.setColor(c.skin());
                g.fill(new Rectangle2D.Double(ex - w, ey - h, 2 * w, lidY - (ey - h)));
                Draw.stroke(g, new Line2D.Double(ex - w, lidY, ex + w, lidY), c.outline(), 5);
            }
            if (squint > 0.01) {
                Ellipse2D cheek = Draw.ellipse(ex, ey + h * (1.08 - 0.5 * squint), w * 1.7, h);
                g.setColor(c.skin());
                g.fill(cheek);
                Draw.stroke(g, cheek, c.outline(), 5);
            }
            g.setClip(clip);
            Draw.stroke(g, eye, c.outline(), ow * 0.8);
        }
    }

    private void drawBrows(Graphics2D g, Pose p, double cy, double turn) {
        double raise = clamp(p.get(Channel.BROW_RAISE), -1, 1.2);
        double tilt = clamp(p.get(Channel.BROW_TILT), -1, 1);
        double asym = clamp(p.get(Channel.BROW_ASYM), -1, 1);
        for (int side = -1; side <= 1; side += 2) {
            double base = cy - 64 - 24 * raise + side * 20 * asym;
            double outerX = turn * 24 + side * 84;
            double innerX = turn * 24 + side * 22;
            QuadCurve2D brow = new QuadCurve2D.Double(
                    outerX, base + 6,
                    (outerX + innerX) / 2, base - 12,
                    innerX, base + 14 * tilt);
            Draw.stroke(g, brow, hairStyle == HairStyle.BALD ? c.hairShade() : c.hair(), senior ? 15 : 13);
        }
    }

    private void drawNose(Graphics2D g, double cy, double turn) {
        double nx = turn * 32;
        double ny = cy + 34;
        g.setColor(c.skinShade());
        g.fill(Draw.ellipse(nx, ny, 32, 26));
        g.setColor(c.outline());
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
        g.setColor(Draw.alpha(c.blush(), 0.5 * amount));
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
            g.setColor(c.mouth());
            g.fill(o);
            Shape clip = g.getClip();
            g.clip(o);
            g.setColor(c.tongue());
            g.fill(Draw.ellipse(mx, my + h * 0.55, w * 0.8, h * 0.5));
            g.setClip(clip);
            Draw.stroke(g, o, c.outline(), ow * 0.85);
            return;
        }

        double width = 76 + 26 * Math.max(0, smile);
        double cornerY = my - smile * 10;
        if (open < 0.06) {
            QuadCurve2D line = new QuadCurve2D.Double(mx - width / 2, cornerY,
                    mx, my + smile * 26, mx + width / 2, cornerY);
            Draw.stroke(g, line, c.outline(), 7);
            return;
        }
        double h = 10 + 60 * open;
        Path2D.Double m = new Path2D.Double();
        m.moveTo(mx - width / 2, cornerY);
        m.quadTo(mx, cornerY - h * 0.12 + smile * 8, mx + width / 2, cornerY);
        m.quadTo(mx, cornerY + h * 1.7 + smile * 10, mx - width / 2, cornerY);
        m.closePath();
        g.setColor(c.mouth());
        g.fill(m);
        Shape clip = g.getClip();
        g.clip(m);
        if (h > 22) {
            g.setColor(c.teeth());
            g.fill(new Rectangle2D.Double(mx - width / 2, cornerY - h, width, h + h * 0.22));
        }
        g.setColor(c.tongue());
        g.fill(Draw.ellipse(mx, cornerY + h * 0.95, width * 0.62, h * 0.62));
        g.setClip(clip);
        Draw.stroke(g, m, c.outline(), ow * 0.85);
    }

    static double clamp01(double v) {
        return clamp(v, 0, 1);
    }

    static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
