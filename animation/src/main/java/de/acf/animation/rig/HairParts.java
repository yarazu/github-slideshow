package de.acf.animation.rig;

import de.acf.animation.draw.Draw;
import de.acf.core.character.HairStyle;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;

/**
 * Frisuren als Vektorteile im Kopfraum (Kopfmitte bei {@code (0, cy)}, Kopfbreite ±138).
 * Jede Frisur hat einen vorderen Teil (über dem Gesicht) und optional einen hinteren Teil
 * (hinter Kopf und Körper, z. B. lange Haare oder Dutt). Farben: Haarfarbe und Schattierung.
 */
final class HairParts {

    private HairParts() {
    }

    /** Teil hinter Kopf und Körper. */
    static void drawBack(Graphics2D g, HairStyle style, double cy, HumanBuild.Colors c, double ow) {
        switch (style) {
            case LONG -> {
                Path2D.Double back = new Path2D.Double();
                back.moveTo(-150, cy - 60);
                back.curveTo(-192, cy + 80, -182, cy + 250, -150, cy + 292);
                back.quadTo(0, cy + 322, 150, cy + 292);
                back.curveTo(182, cy + 250, 192, cy + 80, 150, cy - 60);
                back.curveTo(130, cy - 170, -130, cy - 170, -150, cy - 60);
                back.closePath();
                Draw.fillOutlined(g, back, c.hairShade(), c.outline(), ow);
            }
            case BUN -> {
                Shape bun = Draw.circle(0, cy - 186, 60);
                Draw.fillOutlined(g, bun, c.hair(), c.outline(), ow);
                Shape clip = g.getClip();
                g.clip(bun);
                g.setColor(c.hairShade());
                g.fill(Draw.ellipse(-26, cy - 170, 70, 90));
                g.setClip(clip);
                Draw.stroke(g, new QuadCurve2D.Double(-34, cy - 196, 0, cy - 222, 34, cy - 196), c.hairShade(), 6);
            }
            case CURLY -> {
                Area volume = ring(cy - 10, 166, 50, 150, 390, 13);
                fillHair(g, volume, c.hairShade(), c, ow);
            }
            default -> {
            }
        }
    }

    /** Teil über dem Gesicht (nach Kopf und Ohren gezeichnet). */
    static void drawFront(Graphics2D g, HairStyle style, double cy, double turn, HumanBuild.Colors c, double ow) {
        switch (style) {
            case SPIKY -> spiky(g, cy, c, ow);
            case SHORT -> {
                Path2D.Double h = new Path2D.Double();
                h.moveTo(-143, cy - 6);
                h.curveTo(-152, cy - 112, -100, cy - 174, 0, cy - 174);
                h.curveTo(100, cy - 174, 152, cy - 112, 143, cy - 6);
                h.curveTo(134, cy - 60, 118, cy - 92, 86, cy - 104);
                h.quadTo(20, cy - 116, -36, cy - 76);
                h.quadTo(-70, cy - 58, -96, cy - 86);
                h.curveTo(-120, cy - 70, -136, cy - 44, -143, cy - 6);
                h.closePath();
                fillHair(g, h, c.hair(), c, ow);
                Draw.stroke(g, new QuadCurve2D.Double(-56, cy - 172, -50, cy - 130, -40, cy - 96), c.hairShade(), 6);
                shine(g, h, cy);
            }
            case LONG -> {
                Path2D.Double h = new Path2D.Double();
                h.moveTo(0, cy - 172);
                h.curveTo(110, cy - 174, 160, cy - 100, 152, cy + 20);
                h.lineTo(152, cy + 150);
                h.quadTo(138, cy + 162, 122, cy + 148);
                h.curveTo(130, cy + 40, 124, cy - 40, 96, cy - 92);
                h.quadTo(50, cy - 124, 4, cy - 100);
                h.quadTo(-50, cy - 124, -96, cy - 92);
                h.curveTo(-124, cy - 40, -130, cy + 40, -122, cy + 148);
                h.quadTo(-138, cy + 162, -152, cy + 150);
                h.lineTo(-152, cy + 20);
                h.curveTo(-160, cy - 100, -110, cy - 174, 0, cy - 172);
                h.closePath();
                fillHair(g, h, c.hair(), c, ow);
                Draw.stroke(g, new QuadCurve2D.Double(4, cy - 168, 2, cy - 134, 4, cy - 102), c.hairShade(), 5);
                shine(g, h, cy);
            }
            case CURLY -> {
                Area curls = ring(cy - 10, 150, 42, 192, 348, 10);
                curls.add(new Area(Draw.ellipse(0, cy - 120, 230, 110)));
                fillHair(g, curls, c.hair(), c, ow);
                Shape clip = g.getClip();
                g.clip(curls);
                g.setColor(c.hairShade());
                g.setStroke(Draw.round(5));
                for (int i = 0; i < 7; i++) {
                    double angle = Math.toRadians(200 + i * 23);
                    double x = Math.cos(angle) * 140;
                    double y = cy - 10 + Math.sin(angle) * 140;
                    g.draw(new java.awt.geom.Arc2D.Double(x - 18, y - 18, 36, 36, 30, 220,
                            java.awt.geom.Arc2D.OPEN));
                }
                g.setClip(clip);
            }
            case BUN -> {
                Path2D.Double h = new Path2D.Double();
                h.moveTo(-143, cy - 8);
                h.curveTo(-152, cy - 120, -92, cy - 170, 0, cy - 170);
                h.curveTo(92, cy - 170, 152, cy - 120, 143, cy - 8);
                h.curveTo(130, cy - 72, 92, cy - 112, 0, cy - 114);
                h.curveTo(-92, cy - 112, -130, cy - 72, -143, cy - 8);
                h.closePath();
                fillHair(g, h, c.hair(), c, ow);
                for (int side = -1; side <= 1; side += 2) {
                    Draw.stroke(g, new QuadCurve2D.Double(side * 40, cy - 116, side * 30, cy - 150, 0, cy - 166),
                            c.hairShade(), 5);
                }
                shine(g, h, cy);
            }
            case BALD -> {
                for (int side = -1; side <= 1; side += 2) {
                    Path2D.Double tuft = new Path2D.Double();
                    tuft.moveTo(side * 116, cy - 74);
                    tuft.quadTo(side * 156, cy - 70, side * 150, cy + 6);
                    tuft.quadTo(side * 146, cy + 34, side * 132, cy + 30);
                    tuft.quadTo(side * 128, cy - 20, side * 116, cy - 74);
                    tuft.closePath();
                    fillHair(g, tuft, c.hair(), c, ow * 0.8);
                }
                g.setColor(Draw.alpha(Color.WHITE, 0.35));
                g.fill(Draw.ellipse(-36 + turn * 10, cy - 116, 74, 30));
            }
        }
    }

    /** Ring aus Kreisen (Locken) um den Punkt {@code (0, centerY)} von {@code from}° bis {@code to}°. */
    private static Area ring(double centerY, double radius, double curl, double from, double to, int count) {
        Area area = new Area();
        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians(from + (to - from) * i / (count - 1));
            area.add(new Area(Draw.circle(Math.cos(angle) * radius, centerY + Math.sin(angle) * radius, curl)));
        }
        return area;
    }

    private static void fillHair(Graphics2D g, Shape shape, Color fill, HumanBuild.Colors c, double ow) {
        g.setColor(fill);
        g.fill(shape);
        g.setColor(c.outline());
        g.setStroke(Draw.round(ow));
        g.draw(shape);
    }

    private static void shine(Graphics2D g, Shape hair, double cy) {
        Shape clip = g.getClip();
        g.clip(hair);
        g.setColor(Draw.alpha(Color.WHITE, 0.18));
        g.setStroke(Draw.round(12));
        g.draw(new QuadCurve2D.Double(-70, cy - 150, -20, cy - 176, 40, cy - 164));
        g.setClip(clip);
    }

    /** Strubbelige Frisur der Figur Max (Meilenstein 1). */
    private static void spiky(Graphics2D g, double cy, HumanBuild.Colors c, double ow) {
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

        g.setColor(c.hair());
        g.fill(h);
        Shape clip = g.getClip();
        g.clip(h);
        g.setColor(c.hairShade());
        g.fill(Draw.ellipse(-150, cy - 90, 120, 260));
        g.setColor(Draw.alpha(c.hairShade(), 0.9));
        g.setStroke(Draw.round(6));
        g.draw(new QuadCurve2D.Double(-40, cy - 110, -30, cy - 160, -10, cy - 200));
        g.draw(new QuadCurve2D.Double(30, cy - 112, 44, cy - 160, 60, cy - 196));
        g.draw(new QuadCurve2D.Double(90, cy - 120, 104, cy - 150, 124, cy - 168));
        g.setColor(Draw.alpha(Color.WHITE, 0.18));
        g.setStroke(Draw.round(12));
        g.draw(new QuadCurve2D.Double(-70, cy - 168, -20, cy - 200, 40, cy - 186));
        g.setClip(clip);
        g.setColor(c.outline());
        g.setStroke(Draw.round(ow));
        g.draw(h);
    }
}
