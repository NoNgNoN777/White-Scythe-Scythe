package magic.whitescythe.entity;

import magic.whitescythe.WhiteScytheCore;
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
 * Tier 1 (3 hits): +8.0  (small tip cube)
 * Tier 2 (6 hits): +12.0 (lower blade cube)
 * Tier 3 (9 hits): +16.0 (mid blade cube)
 * Tier 4 (12 hits): +20.0 Special Finisher (largest core shoulder cube, wide AoE)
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
            default -> 10;
        };

        float scale = switch (tier) {
            case 1 -> 0.34f;
            case 2 -> 0.48f;
            case 3 -> 0.66f;
            default -> 0.94f;
        };
        cube.setTier(tier);
        cube.setCubeScale(scale);

        level.addFreshEntity(cube);
        level.playSound(null, startPos.x, startPos.y, startPos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.85f + tier * 0.1f, 1.55f - tier * 0.14f);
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
        this.entityData.set(DATA_TIER, Math.max(1, Math.min(4, tier)));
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

        // Sound effects scaled by crystal size / tier
        float pitch = Math.max(0.55f, 1.45f - (tier - 1) * 0.24f);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f + tier * 0.2f, pitch);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85f + tier * 0.15f, pitch + 0.1f);

        if (tier >= 4) {
            // Special Finisher (12th hit — largest core crystal!)
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.85f, 1.35f);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.85f);
        }

        // Explosion radius scales with crystal tier
        double aoeRadius = switch (tier) {
            case 1 -> 1.6;
            case 2 -> 2.3;
            case 3 -> 3.1;
            default -> WhiteScytheConfig.PASSIVE_STAGE4_AOE_RADIUS.get();
        };

        // Visual burst
        int shardCount = 14 + tier * 12;
        double spread = 0.35 + tier * 0.22;
        level.sendParticles(WHITE_DUST, pos.x, pos.y, pos.z, shardCount, spread, spread, spread, 0.0);
        level.sendParticles(CYAN_DUST, pos.x, pos.y, pos.z, shardCount, spread * 1.15, spread, spread * 1.15, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 8 + tier * 6, spread, spread, spread, 0.12 + tier * 0.04);
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 6 + tier * 5, spread, spread, spread, 0.08);
        if (tier >= 2) {
            level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (tier >= 4) {
            // Shockwave ring + vertical pillar of light for the 12-hit Special Finisher
            level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
            for (int i = 0; i < 40; i++) {
                double angle = (Math.PI * 2.0 * i) / 40.0;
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
            for (int h = 0; h < 10; h++) {
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + h * 0.45, pos.z,
                        2, 0.22, 0.05, 0.22, 0.02);
            }
        }

        // Apply magic damage
        AABB box = new AABB(pos, pos).inflate(aoeRadius, aoeRadius * 0.75, aoeRadius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && (owner == null || !e.isAlliedTo(owner))
                        && e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).distanceToSqr(pos) <= aoeRadius * aoeRadius);

        // Ensure primary target is always hit even if slightly outside radius
        if (primaryTarget != null && primaryTarget.isAlive() && !targets.contains(primaryTarget)) {
            targets.add(primaryTarget);
        }

        for (LivingEntity target : targets) {
            boolean isPrimary = (target == primaryTarget);
            float dmg = (tier >= 4 || isPrimary) ? this.bonusDamage : this.bonusDamage * 0.65f;
            // Clear vanilla post-hit i-frames so the delayed crystal detonation always deals full bonus magic damage
            target.invulnerableTime = 0;
            if (owner != null) {
                target.hurt(level.damageSources().indirectMagic(this, owner), dmg);
            } else {
                target.hurt(level.damageSources().magic(), dmg);
            }
            if (tier >= 4) {
                Vec3 push = target.position().subtract(pos);
                if (push.lengthSqr() > 1.0e-4) {
                    push = push.normalize().scale(0.65);
                    target.push(push.x, 0.35, push.z);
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
    }
}
