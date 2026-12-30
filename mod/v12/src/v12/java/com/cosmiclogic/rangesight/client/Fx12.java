package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextFormatting;

import java.util.List;

/** 1.12.2 versions of the 1.2.0 extras: outline particles, the switch click, the HUD and message colors. */
final class Fx12 {

    static int particles;
    static int sounds;
    static int hudFrames;

    private Fx12() {
    }

    static void particle(Minecraft mc, String type, double x, double y, double z, int argb, float size, int lifetime) {
        EnumParticleTypes t;
        double a = 0;
        double b = 0;
        double c = 0;
        switch (type) {
            case "end_rod":
                t = EnumParticleTypes.END_ROD;
                break;
            case "flame":
                t = EnumParticleTypes.FLAME;
                break;
            case "happy_villager":
                t = EnumParticleTypes.VILLAGER_HAPPY;
                break;
            case "crit":
                t = EnumParticleTypes.CRIT;
                break;
            default:
                // 1.12 redstone dust: the "speed" is its color (0 red means "default red", so never pass exactly 0)
                t = EnumParticleTypes.REDSTONE;
                a = Math.max(0.0001, (argb >> 16 & 255) / 255.0);
                b = (argb >> 8 & 255) / 255.0;
                c = (argb & 255) / 255.0;
        }
        Particle p = mc.effectRenderer.spawnEffectParticle(t.getParticleID(), x, y, z, a, b, c);
        if (p != null) {
            p.setMaxAge(lifetime);
            if (t == EnumParticleTypes.REDSTONE) {
                p.multipleParticleScaleBy(size);
            }
            particles++;
        }
    }

    static void click(Minecraft mc, boolean on, int volume) {
        if (volume <= 0) {
            return;
        }
        mc.getSoundHandler().playSound(new PositionedSoundRecord(SoundEvents.UI_BUTTON_CLICK.getSoundName(), SoundCategory.MASTER,
                volume / 100f * 0.25f, on ? 1.2f : 0.8f, false, 0, ISound.AttenuationType.NONE, 0f, 0f, 0f));
        sounds++;
    }

    /** The HUD, laid out by {@link HudLayout} like on every other version. */
    static void hud(Minecraft mc, RangeConfig config, RangeStats stats, List<com.cosmiclogic.rangesight.RangeType> types) {
        if (!HudLayout.visible(config) || mc.gameSettings.hideGUI || mc.player == null) {
            return;
        }
        ScaledResolution res = new ScaledResolution(mc);
        List<HudLayout.Op> ops = HudLayout.build(config, stats, types, Fx12::translate, mc.fontRenderer::getStringWidth,
                mc.fontRenderer.FONT_HEIGHT, res.getScaledWidth(), res.getScaledHeight());
        if (ops.isEmpty()) {
            return;
        }
        float s = HudLayout.scale(config);
        GlStateManager.pushMatrix();
        GlStateManager.scale(s, s, 1f);
        for (HudLayout.Op op : ops) {
            if (op.isText()) {
                mc.fontRenderer.drawStringWithShadow(op.text, op.x1, op.y1, op.argb);
            } else {
                Gui.drawRect(op.x1, op.y1, op.x2, op.y2, op.argb);
            }
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
        hudFrames++;
    }

    static String translate(Object[] keyAndArgs) {
        return I18n.format((String) keyAndArgs[0], java.util.Arrays.copyOfRange(keyAndArgs, 1, keyAndArgs.length));
    }

    /** 1.12.2 text only has the 16 chat colors: the closest one to a color setting. */
    static TextFormatting nearest(int rgb) {
        TextFormatting best = TextFormatting.WHITE;
        long bestD = Long.MAX_VALUE;
        int[] codes = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
                0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
        TextFormatting[] names = {TextFormatting.BLACK, TextFormatting.DARK_BLUE, TextFormatting.DARK_GREEN, TextFormatting.DARK_AQUA,
                TextFormatting.DARK_RED, TextFormatting.DARK_PURPLE, TextFormatting.GOLD, TextFormatting.GRAY, TextFormatting.DARK_GRAY,
                TextFormatting.BLUE, TextFormatting.GREEN, TextFormatting.AQUA, TextFormatting.RED, TextFormatting.LIGHT_PURPLE,
                TextFormatting.YELLOW, TextFormatting.WHITE};
        for (int i = 0; i < codes.length; i++) {
            long dr = (rgb >> 16 & 255) - (codes[i] >> 16 & 255);
            long dg = (rgb >> 8 & 255) - (codes[i] >> 8 & 255);
            long db = (rgb & 255) - (codes[i] & 255);
            long d = dr * dr + dg * dg + db * db;
            if (d < bestD) {
                bestD = d;
                best = names[i];
            }
        }
        return best;
    }
}
