package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import com.mojang.math.Vector3f;

/**
 * Spawns one outline particle on this client only (Minecraft 1.18.2).
 * Each Minecraft version has its own copy of this class (the dust particle changed over time).
 */
final class Particles {

    /** Particles made (automatic test). */
    static int spawned;

    private Particles() {
    }

    static void spawn(Minecraft mc, String type, double x, double y, double z, int argb, float size, int lifetime) {
        float r = (argb >> 16 & 0xFF) / 255f;
        float g = (argb >> 8 & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        ParticleOptions options;
        switch (type) {
            case "end_rod":
                options = ParticleTypes.END_ROD;
                break;
            case "flame":
                options = ParticleTypes.FLAME;
                break;
            case "happy_villager":
                options = ParticleTypes.HAPPY_VILLAGER;
                break;
            case "crit":
                options = ParticleTypes.CRIT;
                break;
            default:
                options = new DustParticleOptions(new Vector3f(r, g, b), size);
        }
        Particle p = mc.particleEngine.createParticle(options, x, y, z, 0, 0, 0);
        if (p != null) {
            p.setLifetime(lifetime); // only dust takes the range's color; the other types keep their own look
            spawned++;
        }
    }
}
