package magic.whitescythe.combat;

import magic.whitescythe.config.WhiteScytheConfig;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Right-Click skill: White Crescent Slash.
 * Unleashes a white-cyan crescent energy wave forward that pierces foes and stops at the first wall.
 */
public final class CrescentSlashHandler {
    private static final DustParticleOptions WHITE_CRYSTAL =
            new DustParticleOptions(new Vector3f(0.95f, 0.98f, 1.0f), 1.35f);
    private static final DustParticleOptions CYAN_AURA =
            new DustParticleOptions(new Vector3f(0.55f, 0.90f, 1.0f), 1.15f);

    private CrescentSlashHandler() {}

    public static void cast(ServerLevel level, Player player) {
        double damage = WhiteScytheConfig.CRESCENT_SLASH_DAMAGE.get();

        Vec3 eyePos = player.getEyePosition().add(0.0, -0.25, 0.0);
        Vec3 forward = player.getLookAngle().normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0e-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();
        double range = Math.max(0.5, SkillTargeting.distanceToWall(level, eyePos, forward,
                WhiteScytheConfig.CRESCENT_SLASH_RANGE.get(), player));

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.15f, 1.25f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9f, 1.35f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.15f, 1.55f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.95f, 1.45f);

        Set<UUID> alreadyHit = new HashSet<>();
        int steps = Math.max(1, (int) Math.ceil(range * 2.0));
        double stepLen = range / steps;

        for (int i = 1; i <= steps; i++) {
            double dist = i * stepLen;
            Vec3 center = eyePos.add(forward.scale(dist));

            // Render a tilted crescent arc perpendicular to the travel direction
            double arcHalfWidth = 1.35 + (dist / range) * 0.65;
            for (int a = -4; a <= 4; a++) {
                double frac = a / 4.0; // -1 .. +1
                double bowForward = (1.0 - frac * frac) * 0.75;
                Vec3 pt = center
                        .add(right.scale(frac * arcHalfWidth))
                        .add(up.scale(frac * 0.28))
                        .add(forward.scale(bowForward));

                if ((i + Math.abs(a)) % 2 == 0) {
                    level.sendParticles(WHITE_CRYSTAL, pt.x, pt.y, pt.z, 1, 0.04, 0.04, 0.04, 0.0);
                } else {
                    level.sendParticles(CYAN_AURA, pt.x, pt.y, pt.z, 1, 0.05, 0.05, 0.05, 0.0);
                }
            }

            if (i % 4 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 2, 0.35, 0.15, 0.35, 0.02);
            }
            if (i % 6 == 0) {
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
            }

            // Hitbox sweep along the crescent
            AABB box = new AABB(center, center).inflate(1.45, 1.15, 1.45);
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> SkillTargeting.canAffect(player, e) && SkillTargeting.canReach(level, eyePos, e));

            for (LivingEntity target : targets) {
                if (alreadyHit.add(target.getUUID()) && SkillTargeting.hurtInFull(target,
                        level.damageSources().indirectMagic(player, player), (float) damage)) {
                    Vec3 kb = forward.scale(0.45).add(0.0, 0.15, 0.0);
                    target.push(kb.x, kb.y, kb.z);
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(),
                            6, 0.3, 0.3, 0.3, 0.12);
                    level.playSound(null, target.getX(), target.getY(), target.getZ(),
                            SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7f, 1.4f);
                }
            }
        }
    }
}
