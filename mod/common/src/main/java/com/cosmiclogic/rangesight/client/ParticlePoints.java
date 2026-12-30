package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns outlines into evenly spaced particle points (when the look is "particles" or "both").
 * Nearest outlines first (the huge mob spawning spheres and the player's own range last); stops at the particle budget so big bases can't lag the game.
 */
public final class ParticlePoints {

    /** Receives one point. */
    public interface Sink {
        void point(double x, double y, double z, int argb);
    }

    private ParticlePoints() {
    }

    /** Returns how many points were made. */
    public static int make(List<RangeShape> shapes, RangeConfig c, double playerY, Sink sink) {
        int budget = c.particleMax;
        double spacing = Math.max(0.25, c.particleSpacing);
        int made = 0;
        List<RangeShape> order = new ArrayList<>();
        List<RangeShape> last = new ArrayList<>();
        for (RangeShape shape : shapes) {
            (shape.type == RangeType.MOB_SPAWN || shape.type == RangeType.CUSTOM ? last : order).add(shape);
        }
        order.addAll(last);
        for (RangeShape shape : order) {
            made += along(shape.segments, spacing, shape.color, sink, budget - made);
            if (c.playerRing && made < budget) {
                made += along(shape.playerRing(playerY + 0.05), spacing, shape.color, sink, budget - made);
            }
            if (made >= budget) {
                break;
            }
        }
        return made;
    }

    private static int along(double[] seg, double spacing, int argb, Sink sink, int budget) {
        int made = 0;
        double carry = 0; // keeps the spacing even across the small pieces of a ring
        for (int i = 0; i + 5 < seg.length && made < budget; i += 6) {
            double dx = seg[i + 3] - seg[i];
            double dy = seg[i + 4] - seg[i + 1];
            double dz = seg[i + 5] - seg[i + 2];
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double at = carry;
            while (at <= len && made < budget) {
                double t = len < 1e-6 ? 0 : at / len;
                sink.point(seg[i] + dx * t, seg[i + 1] + dy * t, seg[i + 2] + dz * t, argb);
                made++;
                at += spacing;
            }
            carry = at - len;
        }
        return made;
    }
}
