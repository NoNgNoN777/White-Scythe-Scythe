package magic.whitescythe.combat;

import magic.whitescythe.config.WhiteScytheConfig;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Shift + Right-Click skill: Air-Forged Judgment.
 * Expands a glowing white-cyan crystal ring around the wielder, slowing nearby foes
 * and executing a wide AoE judgment cleave.
 */
public final class AirForgedJudgmentHandler {
    private static final DustParticleOptions WHITE_RING =
            new DustParticleOptions(new Vector3f(0.96f, 0.99f, 1.0f), 1.6f);
    private static final DustParticleOptions CYAN_RING =
            new DustParticleOptions(new Vector3f(0.48f, 0.88f, 1.0f), 1.4f);

    private AirForgedJudgmentHandler() {}

    public static void cast(ServerLevel level, Player player) {
        double damage = WhiteScytheConfig.AIR_FORGED_JUDGMENT_DAMAGE.get();
        double radius = WhiteScytheConfig.AIR_FORGED_JUDGMENT_RADIUS.get();
        int slownessTicks = WhiteScytheConfig.AIR_FORGED_JUDGMENT_SLOWNESS_SECONDS.get() * 20;

        Vec3 origin = player.position();

        // Layered air-forged vortex + resonant crystalline cathedral chord + heavy cleave
        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.1f, 1.35f);
        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 0.95f, 1.15f);
        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.85f);
        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.1f, 1.35f);
        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.35f, 0.72f);
        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.1f, 0.95f);

        // Inner & outer crystal rings
        spawnRing(level, origin.add(0.0, 0.25, 0.0), radius * 0.55, 28, CYAN_RING);
        spawnRing(level, origin.add(0.0, 0.9, 0.0), radius, 48, WHITE_RING);
        spawnRing(level, origin.add(0.0, 1.5, 0.0), radius * 0.85, 36, CYAN_RING);

        // Floating crystal pillars around the perimeter
        for (int i = 0; i < 8; i++) {
            double angle = (Math.PI * 2.0 * i) / 8.0;
            double px = origin.x + Math.cos(angle) * radius;
            double pz = origin.z + Math.sin(angle) * radius;
            for (int h = 0; h < 4; h++) {
                level.sendParticles(ParticleTypes.END_ROD, px, origin.y + 0.3 + h * 0.55, pz,
                        1, 0.05, 0.05, 0.05, 0.01);
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    origin.x + Math.cos(angle) * (radius * 0.65),
                    origin.y + 1.0,
                    origin.z + Math.sin(angle) * (radius * 0.65),
                    1, 0.0, 0.0, 0.0, 0.0);
        }

        level.sendParticles(ParticleTypes.FLASH, origin.x, origin.y + 1.0, origin.z, 1, 0.0, 0.0, 0.0, 0.0);

        // Apply Slowness II + AoE judgment damage
        AABB area = new AABB(origin, origin).inflate(radius, 3.0, radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != player && e.isAlive() && !e.isAlliedTo(player)
                        && e.position().distanceToSqr(origin) <= radius * radius);

        for (LivingEntity target : targets) {
            if (slownessTicks > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slownessTicks, 1));
            }
            target.hurt(level.damageSources().indirectMagic(player, player), (float) damage);

            Vec3 away = target.position().subtract(origin);
            if (away.lengthSqr() > 1.0e-4) {
                Vec3 push = away.normalize().scale(0.55);
                target.push(push.x, 0.25, push.z);
            }

            level.sendParticles(WHITE_RING, target.getX(), target.getY(0.5), target.getZ(),
                    10, 0.35, 0.45, 0.35, 0.0);
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.6), target.getZ(),
                    8, 0.35, 0.4, 0.35, 0.06);
        }
    }

    private static void spawnRing(ServerLevel level, Vec3 center, double r, int points, DustParticleOptions dust) {
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0 * i) / points;
            double x = center.x + Math.cos(angle) * r;
            double z = center.z + Math.sin(angle) * r;
            level.sendParticles(dust, x, center.y, z, 1, 0.03, 0.03, 0.03, 0.0);
        }
    }
}
