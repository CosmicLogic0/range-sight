package com.cosmiclogic.rangesight.paper;

import java.util.ArrayList;
import java.util.List;

/**
 * A round range cut at one height (1.11.0): exactly which blocks are in range there, and the edge around them. No game
 * code, so it is unit tested. Same math as the Range Sight mod.
 */
final class BlockSlice {

    /** One line of blocks in range: {@link #from} to {@link #to} (both in range). Nothing if from > to. */
    private static final class Row {
        final int from;
        final int to;

        Row(int from, int to) {
            this.from = from;
            this.to = to;
        }

        boolean empty() {
            return from > to;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final int left;
    /** How many blocks are in range at this height. */
    int blocks;
    /** The widest part of them. */
    int width;
    /** The edge as lines along whole blocks: x1, z1, x2, z2. */
    final List<int[]> lines = new ArrayList<>();

    /** The blocks whose middle is at most {@code radius} from cx, cz, when {@code dy} of the distance is up or down. */
    BlockSlice(double cx, double cz, double radius, double dy) {
        left = (int) Math.floor(cx - radius);
        int last = (int) Math.floor(cx + radius);
        for (int x = left; x <= last; x++) {
            double dx = x + 0.5 - cx;
            double rest = radius * radius - dy * dy - dx * dx;
            if (rest < 0) {
                rows.add(new Row(0, -1));
                continue;
            }
            double half = Math.sqrt(rest);
            Row row = new Row((int) Math.ceil(cz - half - 0.5 - 1e-9), (int) Math.floor(cz + half - 0.5 + 1e-9));
            rows.add(row);
            int n = row.to - row.from + 1;
            blocks += n;
            width = Math.max(width, n);
        }
        edge();
    }

    private void line(int x1, int z1, int x2, int z2) {
        lines.add(new int[]{x1, z1, x2, z2});
    }

    /** The staircase around the blocks. Straight parts become one line, however long they are. */
    private void edge() {
        Row none = new Row(0, -1);
        int lowStart = 0;
        int highStart = 0;
        for (int i = 0; i <= rows.size(); i++) {
            Row before = i == 0 ? none : rows.get(i - 1);
            Row now = i == rows.size() ? none : rows.get(i);
            int x = left + i;
            boolean lowChanged = before.empty() != now.empty() || !now.empty() && before.from != now.from;
            boolean highChanged = before.empty() != now.empty() || !now.empty() && before.to != now.to;
            if (lowChanged) {
                if (!before.empty()) {
                    line(left + lowStart, before.from, x, before.from);
                }
                lowStart = i;
            }
            if (highChanged) {
                if (!before.empty()) {
                    line(left + highStart, before.to + 1, x, before.to + 1);
                }
                highStart = i;
            }
            if (before.empty() && now.empty()) {
                continue;
            }
            if (before.empty() || now.empty()) {
                Row one = before.empty() ? now : before;
                line(x, one.from, x, one.to + 1);
                continue;
            }
            if (before.from != now.from) {
                line(x, before.from, x, now.from);
            }
            if (before.to != now.to) {
                line(x, before.to + 1, x, now.to + 1);
            }
        }
    }
}
