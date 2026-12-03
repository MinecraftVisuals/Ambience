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
    // A particle lives roughly 3 seconds (~65 ticks), so the number of particles
    // you see at once is about (spawns per tick x 65). Raise numbers for denser,
    // lower them if your FPS drops.

    // NEAR particles: a dense cloud around you (also works inside caves).
    /** New particles per tick (20 ticks = 1 second) near the player. */
    private static final int NEAR_SPAWNS_PER_TICK = 12;
    /** How far from the player the near particles can appear (blocks). */
    private static final double NEAR_RADIUS = 24.0;
    /** Vertical range relative to the player's feet (blocks). */
    private static final double NEAR_MIN_HEIGHT = -3.0;
    private static final double NEAR_MAX_HEIGHT = 8.0;

    // MID particles: a thick band of particles following the terrain, from the
    // edge of the near cloud out to MID_MAX_RADIUS. This is what fills the gap
    // between "right next to you" and "far away".
    /** Clusters spawned per tick in the mid band. */
    private static final int MID_CLUSTERS_PER_TICK = 8;
    /** How far the mid band reaches (blocks). */
    private static final double MID_MAX_RADIUS = 96.0;

    // FAR particles: a lighter band out to the edge of your render distance.
    /** Clusters spawned per tick in the far band. */
    private static final int FAR_CLUSTERS_PER_TICK = 10;
    /** Never spawn further than this (blocks). Your render distance also limits it. */
    private static final double FAR_MAX_RADIUS = 192.0;

    // CLUSTERS: mid and far particles spawn in little groups so there are
    // never lonely single particles with big gaps between them.
    /** Particles per cluster. */
    private static final int CLUSTER_SIZE = 6;
    /** How tightly a cluster is packed (blocks). Smaller = tighter groups. */
    private static final double CLUSTER_SPREAD = 4.0;

    /** Height above the ground surface where mid/far particles appear (blocks). */
    private static final double MIN_HEIGHT_ABOVE_GROUND = 0.5;
    private static final double MAX_HEIGHT_ABOVE_GROUND = 8.0;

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

            double renderRadius = client.options.renderDistance().get() * 16.0;
            double midMax = Math.min(MID_MAX_RADIUS, renderRadius);
            double farMax = Math.min(FAR_MAX_RADIUS, renderRadius);

            for (int i = 0; i < MID_CLUSTERS_PER_TICK; i++) {
                spawnClusterOnTerrain(client, level, random, NEAR_RADIUS, midMax);
            }

            if (farMax > midMax) {
                for (int i = 0; i < FAR_CLUSTERS_PER_TICK; i++) {
                    spawnClusterOnTerrain(client, level, random, midMax, farMax);
                }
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

    /**
     * Picks a random spot on the terrain between minRadius and maxRadius from the player
     * and spawns a small group of particles packed around it.
     */
    private static void spawnClusterOnTerrain(Minecraft client, ClientLevel level, ThreadLocalRandom random,
                                              double minRadius, double maxRadius) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        // Picking the radius this way spreads clusters evenly over the ring's area.
        double radius = Math.sqrt(minRadius * minRadius
                + random.nextDouble() * (maxRadius * maxRadius - minRadius * minRadius));
        double centerX = client.player.getX() + Math.cos(angle) * radius;
        double centerZ = client.player.getZ() + Math.sin(angle) * radius;

        int blockX = Mth.floor(centerX);
        int blockZ = Mth.floor(centerZ);

        // Skip spots where the chunk isn't loaded yet, so we never read a fake ground height.
        if (!level.hasChunk(blockX >> 4, blockZ >> 4)) {
            return;
        }

        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
        double centerY = ground + MIN_HEIGHT_ABOVE_GROUND
                + random.nextDouble() * (MAX_HEIGHT_ABOVE_GROUND - MIN_HEIGHT_ABOVE_GROUND);

        for (int i = 0; i < CLUSTER_SIZE; i++) {
            double x = centerX + (random.nextDouble() - 0.5) * 2.0 * CLUSTER_SPREAD;
            double y = centerY + (random.nextDouble() - 0.5) * CLUSTER_SPREAD;
            double z = centerZ + (random.nextDouble() - 0.5) * 2.0 * CLUSTER_SPREAD;

            // "Always visible" skips the vanilla 32-block particle distance limit,
            // which is what lets particles show up far away.
            level.addAlwaysVisibleParticle(FuchsiaAmbience.FUCHSIA_GLOW, x, y, z,
                    drift(random), drift(random) - DRIFT_SPEED * 0.2, drift(random));
        }
    }

    private static double drift(ThreadLocalRandom random) {
        return (random.nextDouble() - 0.5) * DRIFT_SPEED;
    }
}
