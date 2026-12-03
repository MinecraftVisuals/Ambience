package com.fuchsiaambience;

import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.EndRodParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

public class FuchsiaAmbienceClient implements ClientModInitializer {

    // ---- Easy settings to tweak -------------------------------------------

    // NEAR particles: a denser cloud around you (also works inside caves).
    /** New particles per tick (20 ticks = 1 second) near the player. */
    private static final int NEAR_SPAWNS_PER_TICK = 3;
    /** How far from the player the near particles can appear (blocks). */
    private static final double NEAR_RADIUS = 24.0;
    /** Vertical range relative to the player's feet (blocks). */
    private static final double NEAR_MIN_HEIGHT = -3.0;
    private static final double NEAR_MAX_HEIGHT = 8.0;

    // FAR particles: spread over the whole loaded map, following the terrain.
    /** New particles per tick across the whole map. Lower this if your FPS drops. */
    private static final int FAR_SPAWNS_PER_TICK = 40;
    /** Never spawn further than this (blocks). Your render distance also limits it. */
    private static final double FAR_MAX_RADIUS = 512.0;
    /** Height above the ground surface where far particles appear (blocks). */
    private static final double FAR_MIN_HEIGHT_ABOVE_GROUND = 0.5;
    private static final double FAR_MAX_HEIGHT_ABOVE_GROUND = 12.0;

    /** How fast particles start drifting. Higher = they travel further. */
    private static final double DRIFT_SPEED = 0.03;
    // -----------------------------------------------------------------------

    @Override
    public void onInitializeClient() {
        // Gives the particle end-rod style movement. The look comes from our own texture.
        ParticleFactoryRegistry.getInstance().register(FuchsiaAmbience.FUCHSIA_GLOW, EndRodParticle.Provider::new);

        // Forces chat text size to 84% a few seconds after launch and after every join.
        ChatScaleEnforcer.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientLevel level = client.level;
            if (level == null || client.player == null || client.isPaused()) {
                return;
            }

            ThreadLocalRandom random = ThreadLocalRandom.current();

            for (int i = 0; i < NEAR_SPAWNS_PER_TICK; i++) {
                spawnNearPlayer(client, level, random);
            }

            double farRadius = Math.min(client.options.renderDistance().get() * 16.0, FAR_MAX_RADIUS);
            for (int i = 0; i < FAR_SPAWNS_PER_TICK; i++) {
                spawnOnTerrain(client, level, random, farRadius);
            }
        });
    }

    private static void spawnNearPlayer(Minecraft client, ClientLevel level, ThreadLocalRandom random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        // sqrt makes the particles spread evenly across the circle instead of bunching at the middle
        double radius = NEAR_RADIUS * Math.sqrt(random.nextDouble());
        double x = client.player.getX() + Math.cos(angle) * radius;
        double z = client.player.getZ() + Math.sin(angle) * radius;
        double y = client.player.getY() + NEAR_MIN_HEIGHT + random.nextDouble() * (NEAR_MAX_HEIGHT - NEAR_MIN_HEIGHT);

        level.addParticle(FuchsiaAmbience.FUCHSIA_GLOW, x, y, z,
                drift(random), drift(random) - DRIFT_SPEED * 0.2, drift(random));
    }

    private static void spawnOnTerrain(Minecraft client, ClientLevel level, ThreadLocalRandom random, double maxRadius) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double radius = maxRadius * Math.sqrt(random.nextDouble());
        double x = client.player.getX() + Math.cos(angle) * radius;
        double z = client.player.getZ() + Math.sin(angle) * radius;

        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);

        // Skip spots where the chunk isn't loaded yet, so we never read a fake ground height.
        if (!level.hasChunk(blockX >> 4, blockZ >> 4)) {
            return;
        }

        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
        double y = ground + FAR_MIN_HEIGHT_ABOVE_GROUND
                + random.nextDouble() * (FAR_MAX_HEIGHT_ABOVE_GROUND - FAR_MIN_HEIGHT_ABOVE_GROUND);

        // "Always visible" skips the vanilla 32-block particle distance limit,
        // which is what lets particles show up far away.
        level.addAlwaysVisibleParticle(FuchsiaAmbience.FUCHSIA_GLOW, x, y, z,
                drift(random), drift(random) - DRIFT_SPEED * 0.2, drift(random));
    }

    private static double drift(ThreadLocalRandom random) {
        return (random.nextDouble() - 0.5) * DRIFT_SPEED;
    }
}
