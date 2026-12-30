package com.cosmiclogic.rangesight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.resources.language.I18n;

import java.util.Arrays;
import java.util.List;

/** Draws the HUD laid out by {@link HudLayout} (Minecraft 1.18.2: a PoseStack and GuiComponent.fill). */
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
        PoseStack pose = (PoseStack) context;
        List<HudLayout.Op> ops = HudLayout.build(config, RangeClient.stats(), RangeClient.types(), HudDraw::translate,
                mc.font::width, mc.font.lineHeight, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        if (ops.isEmpty()) {
            return;
        }
        float s = HudLayout.scale(config);
        pose.pushPose();
        pose.scale(s, s, 1f);
        for (HudLayout.Op op : ops) {
            if (op.isText()) {
                mc.font.drawShadow(pose, op.text, op.x1, op.y1, op.argb);
            } else {
                GuiComponent.fill(pose, op.x1, op.y1, op.x2, op.y2, op.argb);
            }
        }
        pose.popPose();
        frames++;
    }

    static String translate(Object[] keyAndArgs) {
        return I18n.get((String) keyAndArgs[0], Arrays.copyOfRange(keyAndArgs, 1, keyAndArgs.length));
    }
}
