package com.fuchsiaambience;

import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.particle.EndRodParticle;

public class FuchsiaAmbienceClient implements ClientModInitializer {

    // ---- Easy settings to tweak -------------------------------------------
    /** Chance each tick (20 ticks = 1 second) that a new particle appears. 0.35 = about 7 per second. */
    private static final double SPAWN_CHANCE_PER_TICK = 0.35;
    /** How far from the player particles can appear (blocks, horizontal). */
    private static final double MIN_RADIUS = 3.0;
    private static final double MAX_RADIUS = 16.0;
    /** Vertical range relative to the player's feet (blocks). */
    private static final double MIN_HEIGHT = -2.0;
    private static final double MAX_HEIGHT = 6.0;
    /** How fast particles start drifting. Higher = they travel further. */
    private static final double DRIFT_SPEED = 0.03;
    // -----------------------------------------------------------------------

    @Override
    public void onInitializeClient() {
        // Gives the particle end-rod style movement. The look comes from our own texture.
        ParticleFactoryRegistry.getInstance().register(FuchsiaAmbience.FUCHSIA_GLOW, EndRodParticle.Provider::new);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null || client.isPaused()) {
                return;
            }

            ThreadLocalRandom random = ThreadLocalRandom.current();
            if (random.nextDouble() >= SPAWN_CHANCE_PER_TICK) {
                return;
            }

            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = MIN_RADIUS + random.nextDouble() * (MAX_RADIUS - MIN_RADIUS);
            double x = client.player.getX() + Math.cos(angle) * radius;
            double z = client.player.getZ() + Math.sin(angle) * radius;
            double y = client.player.getY() + MIN_HEIGHT + random.nextDouble() * (MAX_HEIGHT - MIN_HEIGHT);

            double vx = (random.nextDouble() - 0.5) * DRIFT_SPEED;
            double vy = (random.nextDouble() - 0.3) * DRIFT_SPEED;
            double vz = (random.nextDouble() - 0.5) * DRIFT_SPEED;

            client.level.addParticle(FuchsiaAmbience.FUCHSIA_GLOW, x, y, z, vx, vy, vz);
        });
    }
}
