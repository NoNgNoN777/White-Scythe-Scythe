package magic.whitescythe.entity;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.SkillTargeting;
import magic.whitescythe.config.WhiteScytheConfig;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/**
 * A detached glowing crystal cube from the White Scythe blade that flies
 * to the marked target and detonates for escalating magic damage.
 * Stage 1 (3 hits):  +8.0  (hero_cube_5_tip — smallest)
 * Stage 2 (6 hits):  +12.0 (hero_cube_4_lower)
 * Stage 3 (9 hits):  +16.0 (hero_cube_3_mid)
 * Stage 4 (12 hits): +20.0 (hero_cube_2_upper)
 * Stage 5 (15 hits): +24.0 Special Finisher (hero_cube_1_shoulder — largest core cube, wide AoE)
 */
public class JudgmentCubeEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_TIER =
            SynchedEntityData.defineId(JudgmentCubeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SCALE =
            SynchedEntityData.defineId(JudgmentCubeEntity.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions WHITE_DUST =
            new DustParticleOptions(new Vector3f(0.96f, 0.99f, 1.0f), 1.35f);
    private static final DustParticleOptions CYAN_DUST =
            new DustParticleOptions(new Vector3f(0.50f, 0.88f, 1.0f), 1.25f);

    private UUID ownerUuid;
    private int targetEntityId = -1;
    private Vec3 fallbackTargetPos = Vec3.ZERO;
    private float bonusDamage = 8.0f;
    private int flightTicks = 0;
    private int maxFlightTicks = 8;

    public JudgmentCubeEntity(EntityType<? extends JudgmentCubeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static JudgmentCubeEntity launch(ServerLevel level, Player owner, LivingEntity target,
                                            int tier, float damage) {
        JudgmentCubeEntity cube = new JudgmentCubeEntity(WhiteScytheCore.JUDGMENT_CUBE.get(), level);
        Vec3 look = owner.getLookAngle().normalize();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() > 1.0e-4) {
            right = right.normalize();
        } else {
            right = new Vec3(1.0, 0.0, 0.0);
        }

        // Start near the wielder's scythe blade
        Vec3 startPos = owner.getEyePosition()
                .add(look.scale(1.1))
                .add(right.scale(0.45))
                .add(0.0, 0.25, 0.0);
        cube.setPos(startPos.x, startPos.y, startPos.z);

        cube.ownerUuid = owner.getUUID();
        cube.targetEntityId = target.getId();
        cube.fallbackTargetPos = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        cube.bonusDamage = damage;
        cube.maxFlightTicks = switch (tier) {
            case 1 -> 6;
            case 2 -> 7;
            case 3 -> 8;
            case 4 -> 9;
            default -> 11;
        };

        float scale = switch (tier) {
            case 1 -> 0.32f;
            case 2 -> 0.44f;
            case 3 -> 0.58f;
            case 4 -> 0.76f;
            default -> 1.02f;
        };
        cube.setTier(tier);
        cube.setCubeScale(scale);

        level.addFreshEntity(cube);

        // Layered crystal detach + air-forged launch sound
        level.playSound(null, startPos.x, startPos.y, startPos.z,
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                0.85f + tier * 0.12f, 1.65f - tier * 0.14f);
        level.playSound(null, startPos.x, startPos.y, startPos.z,
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS,
                0.65f + tier * 0.08f, 1.45f - tier * 0.1f);
        if (tier >= 4) {
            level.playSound(null, startPos.x, startPos.y, startPos.z,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85f, 1.25f + (tier == 5 ? 0.25f : 0.0f));
        }
        return cube;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TIER, 1);
        builder.define(DATA_SCALE, 0.34f);
    }

    public int getTier() {
        return this.entityData.get(DATA_TIER);
    }

    public void setTier(int tier) {
        this.entityData.set(DATA_TIER, Math.max(1, Math.min(5, tier)));
    }

    public float getCubeScale() {
        return this.entityData.get(DATA_SCALE);
    }

    public void setCubeScale(float scale) {
        this.entityData.set(DATA_SCALE, scale);
    }

    @Override
    public void tick() {
        super.tick();
        this.flightTicks++;

        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.END_ROD,
                    this.getX(), this.getY(), this.getZ(), 0.0, 0.01, 0.0);
            return;
        }

        ServerLevel serverLevel = (ServerLevel) this.level();
        Entity targetEntity = this.targetEntityId >= 0 ? serverLevel.getEntity(this.targetEntityId) : null;
        Vec3 goal = this.fallbackTargetPos;
        if (targetEntity instanceof LivingEntity living && living.isAlive()) {
            goal = living.position().add(0.0, living.getBbHeight() * 0.55, 0.0);
            this.fallbackTargetPos = goal;
        }

        // Smooth curved homing step toward target
        int remaining = Math.max(1, this.maxFlightTicks - this.flightTicks + 1);
        Vec3 current = this.position();
        Vec3 delta = goal.subtract(current);
        double arcLift = Math.sin((double) this.flightTicks / Math.max(1, this.maxFlightTicks) * Math.PI) * (0.28 + getTier() * 0.1);
        Vec3 nextPos = current.add(delta.scale(1.0 / remaining)).add(0.0, arcLift * 0.25, 0.0);
        this.setPos(nextPos.x, nextPos.y, nextPos.z);

        // Trail particles
        serverLevel.sendParticles(CYAN_DUST, nextPos.x, nextPos.y, nextPos.z, 2, 0.08, 0.08, 0.08, 0.0);
        serverLevel.sendParticles(WHITE_DUST, nextPos.x, nextPos.y, nextPos.z, 1, 0.05, 0.05, 0.05, 0.0);

        if (this.flightTicks >= this.maxFlightTicks || nextPos.distanceToSqr(goal) <= 0.45) {
            detonate(serverLevel, goal, targetEntity instanceof LivingEntity le ? le : null);
            this.discard();
        }
    }

    private void detonate(ServerLevel level, Vec3 pos, LivingEntity primaryTarget) {
        int tier = getTier();
        Player owner = this.ownerUuid != null ? level.getPlayerByUUID(this.ownerUuid) : null;

        // Escalating layered sound effects across Stages 1 -> 5
        float crystalPitch = Math.max(0.62f, 1.55f - (tier - 1) * 0.21f);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f + tier * 0.16f, crystalPitch);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8f + tier * 0.12f, crystalPitch + 0.12f);

        if (tier == 1) {
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.8f);
        } else if (tier == 2) {
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9f, 1.4f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.45f);
        } else if (tier == 3) {
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55f, 1.6f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.25f, 1.2f);
        } else if (tier == 4) {
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0f, 1.15f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.1f, 1.35f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.95f);
        } else {
            // Stage 5 (15th hit — FINAL JUDGMENT SPECIAL FINISHER!)
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.0f, 1.25f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.95f, 1.05f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.6f, 0.78f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.56f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.25f, 1.35f);
        }

        // Explosion radius scales with crystal stage (1..5)
        double aoeRadius = switch (tier) {
            case 1 -> 1.6;
            case 2 -> 2.2;
            case 3 -> 2.8;
            case 4 -> 3.6;
            default -> WhiteScytheConfig.PASSIVE_STAGE5_AOE_RADIUS.get();
        };

        // Visual burst
        int shardCount = 14 + tier * 11;
        double spread = 0.35 + tier * 0.20;
        level.sendParticles(WHITE_DUST, pos.x, pos.y, pos.z, shardCount, spread, spread, spread, 0.0);
        level.sendParticles(CYAN_DUST, pos.x, pos.y, pos.z, shardCount, spread * 1.15, spread, spread * 1.15, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 8 + tier * 6, spread, spread, spread, 0.12 + tier * 0.035);
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 6 + tier * 5, spread, spread, spread, 0.08);
        if (tier >= 2) {
            level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (tier >= 4) {
            // Stage 4 shockwave ring
            int pts = (tier >= 5) ? 48 : 28;
            for (int i = 0; i < pts; i++) {
                double angle = (Math.PI * 2.0 * i) / pts;
                double rx = pos.x + Math.cos(angle) * aoeRadius;
                double rz = pos.z + Math.sin(angle) * aoeRadius;
                level.sendParticles(WHITE_DUST, rx, pos.y, rz, 1, 0.05, 0.12, 0.05, 0.0);
                if (i % 2 == 0) {
                    level.sendParticles(CYAN_DUST,
                            pos.x + Math.cos(angle) * (aoeRadius * 0.55),
                            pos.y + 0.5,
                            pos.z + Math.sin(angle) * (aoeRadius * 0.55),
                            1, 0.05, 0.1, 0.05, 0.0);
                }
            }
        }
        if (tier >= 5) {
            // Stage 5 Special Finisher: Flash + towering pillar of white-cyan light + temporary crystal pillars
            level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
            for (int h = 0; h < 12; h++) {
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + h * 0.45, pos.z,
                        2, 0.25, 0.05, 0.25, 0.02);
            }
            CrystalPillarEntity.spawnRing(level, new Vec3(pos.x, Math.floor(pos.y), pos.z),
                    Math.min(aoeRadius * 0.85, 4.2), 6, 2.3f);
        }

        // Apply magic damage
        AABB box = new AABB(pos, pos).inflate(aoeRadius, aoeRadius * 0.75, aoeRadius);
        if (owner == null) {
            return; // The wielder left while the crystal was in flight
        }
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> SkillTargeting.canAffect(owner, e)
                        && SkillTargeting.canReach(level, pos, e)
                        && e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).distanceToSqr(pos) <= aoeRadius * aoeRadius);

        // The marked target is always hit: it was struck on purpose, whatever it is and wherever it moved
        if (primaryTarget != null && primaryTarget.isAlive() && !targets.contains(primaryTarget)) {
            targets.add(primaryTarget);
        }

        for (LivingEntity target : targets) {
            boolean isPrimary = (target == primaryTarget);
            float dmg = (tier >= 5 || isPrimary) ? this.bonusDamage : this.bonusDamage * 0.65f;
            boolean hurt = SkillTargeting.hurtInFull(target, level.damageSources().indirectMagic(this, owner), dmg);
            if (hurt && tier >= 5) {
                Vec3 push = target.position().subtract(pos);
                if (push.lengthSqr() > 1.0e-4) {
                    push = push.normalize().scale(0.75);
                    target.push(push.x, 0.38, push.z);
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.ownerUuid = tag.getUUID("Owner");
        }
        setTier(tag.getInt("Tier"));
        setCubeScale(tag.contains("Scale") ? tag.getFloat("Scale") : 0.34f);
        this.bonusDamage = tag.getFloat("Damage");
        this.flightTicks = tag.getInt("FlightTicks");
        this.maxFlightTicks = Math.max(1, tag.getInt("MaxFlightTicks"));
        // The target's entity id does not survive a reload, so the crystal finishes at the last known spot
        this.fallbackTargetPos = tag.contains("GoalX")
                ? new Vec3(tag.getDouble("GoalX"), tag.getDouble("GoalY"), tag.getDouble("GoalZ"))
                : this.position();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
        tag.putInt("Tier", getTier());
        tag.putFloat("Scale", getCubeScale());
        tag.putFloat("Damage", this.bonusDamage);
        tag.putInt("FlightTicks", this.flightTicks);
        tag.putInt("MaxFlightTicks", this.maxFlightTicks);
        tag.putDouble("GoalX", this.fallbackTargetPos.x);
        tag.putDouble("GoalY", this.fallbackTargetPos.y);
        tag.putDouble("GoalZ", this.fallbackTargetPos.z);
    }
}
