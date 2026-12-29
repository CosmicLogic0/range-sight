package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import com.cosmiclogic.rangesight.SectionArea;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The area Minecraft counts as a village (1.5.0): the 16-block sections with a claimed bed, workstation or bell and the
 * ones around them. A raid starts when someone with Bad Omen is inside it. Only the server knows it, so this works in
 * single player and on LAN worlds you host. The server is asked on its own thread; the answer is drawn from then on.
 */
final class VillageScan {

    /** Sections above and below the player that are looked at. */
    private static final int LAYERS = 4;

    private static final class Found {
        final Object level;
        final Set<Long> cells;
        final int[] window;

        Found(Object level, Set<Long> cells, int[] window) {
            this.level = level;
            this.cells = cells;
            this.window = window;
        }
    }

    private static volatile Found found;
    private static volatile boolean asking;

    private VillageScan() {
    }

    static void add(Minecraft mc, RangeConfig config, List<RangeShape> out) {
        final IntegratedServer server = mc.getSingleplayerServer();
        if (!config.isEnabled(RangeType.VILLAGE) || server == null || mc.level == null || mc.player == null) {
            found = null;
            return;
        }
        final ServerLevel level = server.getLevel(mc.level.dimension());
        if (level == null) {
            return;
        }
        if (!asking) {
            asking = true;
            final BlockPos at = mc.player.blockPosition();
            final int r = config.scanChunks;
            server.execute(() -> {
                try {
                    look(level, at.getX() >> 4, at.getY() >> 4, at.getZ() >> 4, r);
                } finally {
                    asking = false;
                }
            });
        }
        Found f = found;
        if (f != null && f.level == level) {
            for (SectionArea area : SectionArea.split(f.cells, f.window)) {
                out.add(RangeShape.area(RangeType.VILLAGE, config.color(RangeType.VILLAGE), area));
            }
        }
    }

    /** Server thread. */
    private static void look(ServerLevel level, int px, int py, int pz, int r) {
        int[] window = {px - r, py - LAYERS, pz - r, px + r, py + LAYERS, pz + r};
        Set<Long> cells = new HashSet<>();
        for (int x = window[0]; x <= window[3]; x++) {
            for (int z = window[2]; z <= window[5]; z++) {
                for (int y = window[1]; y <= window[4]; y++) {
                    if (level.isVillage(new BlockPos(x * 16 + 8, y * 16 + 8, z * 16 + 8))) {
                        cells.add(SectionArea.pack(x, y, z));
                    }
                }
            }
        }
        Found before = found;
        found = new Found(level, cells, window);
        if (!cells.equals(before == null || before.level != level ? Collections.<Long>emptySet() : before.cells)) {
            RangeClient.rescanSoon(); // show it now, not at the next scan
        }
    }
}
