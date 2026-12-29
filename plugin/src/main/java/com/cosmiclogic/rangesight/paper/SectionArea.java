package com.cosmiclogic.rangesight.paper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * An area made of 16x16x16 chunk sections, the way Minecraft measures a village (1.5.0). Plain math (no Minecraft
 * classes), so it can be unit tested; the mod and the plugin use the same file.
 */
public final class SectionArea {

    private final Set<Long> cells;
    /** {minX, minY, minZ, maxX, maxY, maxZ} of the sections that were looked at, or null when all are known. */
    private final int[] window;
    /** Bounds in blocks. */
    public final int minX, minY, minZ, maxX, maxY, maxZ;

    SectionArea(Set<Long> cells, int[] window) {
        this.cells = cells;
        this.window = window;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (long c : cells) {
            int[] at = {x(c), y(c), z(c)};
            for (int i = 0; i < 3; i++) {
                b[i] = Math.min(b[i], at[i] * 16);
                b[i + 3] = Math.max(b[i + 3], at[i] * 16 + 16);
            }
        }
        minX = b[0];
        minY = b[1];
        minZ = b[2];
        maxX = b[3];
        maxY = b[4];
        maxZ = b[5];
    }

    // One long per section: 22 bits x, 22 bits z, 20 bits y.
    public static long pack(int x, int y, int z) {
        return (x & 0x3FFFFFL) << 42 | (z & 0x3FFFFFL) << 20 | y & 0xFFFFFL;
    }

    static int x(long c) {
        return (int) (c >> 42);
    }

    static int z(long c) {
        return (int) (c << 22 >> 42);
    }

    static int y(long c) {
        return (int) (c << 44 >> 44);
    }

    /** Minecraft's rule (1.14+): a section is village if it, or any of the 26 around it, has a claimed bed, workstation or bell. */
    public static Set<Long> around(Collection<Long> claimed) {
        Set<Long> out = new HashSet<>();
        for (long c : claimed) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        out.add(pack(x(c) + dx, y(c) + dy, z(c) + dz));
                    }
                }
            }
        }
        return out;
    }

    /** Splits sections into separate areas (touching ones, also at a corner, belong together). */
    public static List<SectionArea> split(Set<Long> cells, int[] window) {
        List<SectionArea> out = new ArrayList<>();
        Set<Long> left = new HashSet<>(cells);
        while (!left.isEmpty()) {
            Set<Long> area = new HashSet<>();
            ArrayDeque<Long> next = new ArrayDeque<>();
            Long first = left.iterator().next();
            left.remove(first);
            next.add(first);
            while (!next.isEmpty()) {
                Long c = next.poll();
                area.add(c);
                for (Long n : around(Arrays.asList(c))) {
                    if (left.remove(n)) {
                        next.add(n);
                    }
                }
            }
            out.add(new SectionArea(area, window));
        }
        return out;
    }

    public int size() {
        return cells.size();
    }

    /** Outside the window it isn't known, so the area is taken to go on: no made-up edge where the search stopped. */
    private boolean has(int x, int y, int z) {
        if (window != null) {
            x = Math.max(window[0], Math.min(window[3], x));
            y = Math.max(window[1], Math.min(window[4], y));
            z = Math.max(window[2], Math.min(window[5], z));
        }
        return cells.contains(pack(x, y, z));
    }

    private static int section(double block) {
        return (int) Math.floor(block / 16);
    }

    public boolean contains(double x, double y, double z) {
        return cells.contains(pack(section(x), section(y), section(z)));
    }

    /** Distance in blocks to the nearest part of the area (0 inside it). */
    public double distance(double x, double y, double z) {
        double best = Double.MAX_VALUE;
        for (long c : cells) {
            double dx = gap(x, x(c));
            double dy = gap(y, y(c));
            double dz = gap(z, z(c));
            best = Math.min(best, dx * dx + dy * dy + dz * dz);
        }
        return Math.sqrt(best);
    }

    private static double gap(double v, int section) {
        return Math.max(0, Math.max(section * 16 - v, v - section * 16 - 16));
    }

    /** The edges of the whole shape as x1,y1,z1,x2,y2,z2 lines (not the borders between its sections). */
    public double[] edges() {
        List<double[]> out = new ArrayList<>();
        Set<Long> done = new HashSet<>();
        for (long c : cells) {
            int[] at = {x(c), y(c), z(c)};
            for (int axis = 0; axis < 3; axis++) {
                int u = (axis + 1) % 3;
                int v = (axis + 2) % 3;
                for (int corner = 0; corner < 4; corner++) {
                    int[] p = at.clone(); // the edge starts at this corner and runs one section along the axis
                    p[u] += corner & 1;
                    p[v] += corner >> 1;
                    if (!done.add(pack(p[0], p[1], p[2]) * 3 + axis)) {
                        continue;
                    }
                    boolean[] in = new boolean[4];
                    int n = 0;
                    for (int i = 0; i < 4; i++) {
                        int[] q = p.clone();
                        q[u] -= i & 1;
                        q[v] -= i >> 1;
                        in[i] = has(q[0], q[1], q[2]);
                        n += in[i] ? 1 : 0;
                    }
                    boolean flat = n == 2 && in[0] != in[3]; // two side by side: the middle of a flat side
                    if (n == 0 || n == 4 || flat) {
                        continue;
                    }
                    double[] line = {p[0] * 16, p[1] * 16, p[2] * 16, p[0] * 16, p[1] * 16, p[2] * 16};
                    line[3 + axis] += 16;
                    out.add(line);
                }
            }
        }
        return join(out);
    }

    /** The outline at one height (empty above and below the area). */
    public double[] ring(double y) {
        List<double[]> out = new ArrayList<>();
        int layer = section(y);
        for (long c : cells) {
            if (y(c) != layer) {
                continue;
            }
            int x = x(c);
            int z = z(c);
            double x1 = x * 16;
            double z1 = z * 16;
            double x2 = x1 + 16;
            double z2 = z1 + 16;
            if (!has(x, layer, z - 1)) {
                out.add(new double[]{x1, y, z1, x2, y, z1});
            }
            if (!has(x + 1, layer, z)) {
                out.add(new double[]{x2, y, z1, x2, y, z2});
            }
            if (!has(x, layer, z + 1)) {
                out.add(new double[]{x2, y, z2, x1, y, z2});
            }
            if (!has(x - 1, layer, z)) {
                out.add(new double[]{x1, y, z2, x1, y, z1});
            }
        }
        return join(out);
    }

    private static double[] join(List<double[]> lines) {
        double[] out = new double[lines.size() * 6];
        for (int i = 0; i < lines.size(); i++) {
            System.arraycopy(lines.get(i), 0, out, i * 6, 6);
        }
        return out;
    }
}
