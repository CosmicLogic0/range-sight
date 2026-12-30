package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;

import java.util.Arrays;
import java.util.List;

/**
 * Draws the HUD laid out by {@link HudLayout} (Minecraft 1.20.1 to 1.21.5: GuiGraphics with a PoseStack).
 * Other Minecraft versions have their own copy of this class.
 */
final class HudDraw {

    /** Frames the HUD was drawn (automatic test). */
    static int frames;

    private HudDraw() {
    }

    static void draw(Object context) {
        Minecraft mc = Minecraft.getInstance();
        RangeConfig config = RangeClient.config();
        if (config == null || !HudLayout.visible(config) || mc.options.hideGui || mc.player == null) {
            return;
        }
        GuiGraphics g = (GuiGraphics) context;
        List<HudLayout.Op> ops = HudLayout.build(config, RangeClient.stats(), RangeClient.types(), HudDraw::translate,
                mc.font::width, mc.font.lineHeight, g.guiWidth(), g.guiHeight());
        if (ops.isEmpty()) {
            return;
        }
        float s = HudLayout.scale(config);
        g.pose().pushPose();
        g.pose().scale(s, s, 1f);
        for (HudLayout.Op op : ops) {
            if (op.isText()) {
                g.drawString(mc.font, op.text, op.x1, op.y1, op.argb, true);
            } else {
                g.fill(op.x1, op.y1, op.x2, op.y2, op.argb);
            }
        }
        g.pose().popPose();
        frames++;
    }

    static String translate(Object[] keyAndArgs) {
        return I18n.get((String) keyAndArgs[0], Arrays.copyOfRange(keyAndArgs, 1, keyAndArgs.length));
    }
}
