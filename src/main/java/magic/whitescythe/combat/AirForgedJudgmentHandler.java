package magic.whitescythe.combat;

import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.entity.CrystalPillarEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * Shift + Right-Click skill: Air-Forged Judgment (Tier 3: Transcendent).
 * - Expands a glowing white-cyan crystal ring + temporary Crystal Pillars around the wielder,
 *   slowing nearby foes and executing a wide AoE judgment cleave.
 * - Recall Burst: if blade crystals were detached (spentCubes > 0), recalls all of them back
 *   to the scythe for +20% bonus damage per recalled crystal!
 */
public final class AirForgedJudgmentHandler {
    private static final DustParticleOptions WHITE_RING =
            new DustParticleOptions(new Vector3f(0.96f, 0.99f, 1.0f), 1.6f);
    private static final DustParticleOptions CYAN_RING =
            new DustParticleOptions(new Vector3f(0.48f, 0.88f, 1.0f), 1.4f);

    private AirForgedJudgmentHandler() {}

    public static void cast(ServerLevel level, Player player, int recalledCubes) {
        double baseDamage = WhiteScytheConfig.AIR_FORGED_JUDGMENT_DAMAGE.get();
        double recallBonusPct = WhiteScytheConfig.RECALL_BURST_BONUS_PER_CUBE.get();
        double damage = baseDamage * (1.0 + Math.max(0, recalledCubes) * recallBonusPct);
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

        if (recalledCubes > 0) {
            // Extra Recall Burst harmonic chime + inward light convergence streams
            level.playSound(null, origin.x, origin.y, origin.z,
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.25f, 1.3f);
            level.playSound(null, origin.x, origin.y, origin.z,
                    SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 1.6f);

            for (int c = 0; c < recalledCubes; c++) {
                double angle = (Math.PI * 2.0 * c) / recalledCubes;
                for (int step = 1; step <= 6; step++) {
                    double frac = step / 6.0;
                    double rx = origin.x + Math.cos(angle) * (radius * frac);
                    double rz = origin.z + Math.sin(angle) * (radius * frac);
                    level.sendParticles(ParticleTypes.END_ROD, rx, origin.y + 1.0 + (1.0 - frac) * 0.6, rz,
                            1, 0.05, 0.05, 0.05, 0.01);
                }
            }

            int pctInt = (int) Math.round(recalledCubes * recallBonusPct * 100.0);
            player.displayClientMessage(
                    Component.translatable("message.white_scythe.recall_burst", recalledCubes, pctInt)
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true);
        }

        // Inner & outer crystal rings
        spawnRing(level, origin.add(0.0, 0.25, 0.0), radius * 0.55, 28, CYAN_RING);
        spawnRing(level, origin.add(0.0, 0.9, 0.0), radius, 48, WHITE_RING);
        spawnRing(level, origin.add(0.0, 1.5, 0.0), radius * 0.85, 36, CYAN_RING);

        // Temporary glowing crystal pillars erupting around the perimeter (pure entity, zero block griefing)
        CrystalPillarEntity.spawnRing(level, origin, radius * 0.88, 8, 2.4f + recalledCubes * 0.15f);

        for (int i = 0; i < 8; i++) {
            double angle = (Math.PI * 2.0 * i) / 8.0;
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
                e -> SkillTargeting.canAffect(player, e)
                        && e.position().distanceToSqr(origin) <= radius * radius
                        && SkillTargeting.canReach(level, player.getEyePosition(), e));

        for (LivingEntity target : targets) {
            if (!SkillTargeting.hurtInFull(target, level.damageSources().indirectMagic(player, player), (float) damage)) {
                continue;
            }
            if (slownessTicks > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slownessTicks, 1));
            }

            Vec3 away = target.position().subtract(origin);
            if (away.lengthSqr() > 1.0e-4) {
                Vec3 push = away.normalize().scale(0.55 + recalledCubes * 0.08);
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
