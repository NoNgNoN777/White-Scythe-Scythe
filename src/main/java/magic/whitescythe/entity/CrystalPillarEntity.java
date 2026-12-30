package magic.whitescythe.entity;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.Ground;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Temporary glowing crystal pillar that erupts from the ground during Stage 5 Final Judgment
 * and Shift + Right-Click (Air-Forged Judgment), or stands as the border of a Judgment Domain.
 * Pure entity — never modifies world blocks.
 */
public class CrystalPillarEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TILT_X =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TILT_Z =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DATA_END_AT =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PLANTED =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FLOATING =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.BOOLEAN);

    private static final DustParticleOptions WHITE_DUST =
            new DustParticleOptions(new Vector3f(0.95f, 0.99f, 1.0f), 1.15f);
    private static final DustParticleOptions CYAN_DUST =
            new DustParticleOptions(new Vector3f(0.50f, 0.88f, 1.0f), 1.05f);

    public CrystalPillarEntity(EntityType<? extends CrystalPillarEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** A quick burst: pillars shoot up one after another, lean outward and dissolve within two seconds. */
    public static void spawnRing(ServerLevel level, Vec3 center, double radius, int count, float baseHeight) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count + (level.random.nextDouble() - 0.5) * 0.22;
            double r = radius * (0.85 + level.random.nextDouble() * 0.25);
            double x = center.x + Math.cos(angle) * r;
            double z = center.z + Math.sin(angle) * r;
            float height = baseHeight * (0.82f + level.random.nextFloat() * 0.36f);
            // Slight outward lean for dramatic crystalline burst silhouette
            spawn(level, x, center.y, z, angle, height, 14.0, level.random.nextInt(4),
                    28 + level.random.nextInt(10), false);
        }
    }

    /** The border of a Judgment Domain: uneven pillars that rise in turn around the ring and stay until it ends. */
    public static List<CrystalPillarEntity> plantRing(ServerLevel level, Vec3 center, double radius, int count, int ticks) {
        List<CrystalPillarEntity> pillars = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count + (level.random.nextDouble() - 0.5) * 0.12;
            float height = 2.1f + level.random.nextFloat() * 1.3f;
            double lean = 2.0 + level.random.nextDouble() * 7.0;
            CrystalPillarEntity pillar = spawn(level, center.x + Math.cos(angle) * radius, center.y,
                    center.z + Math.sin(angle) * radius, angle, height, lean,
                    i * 2 + level.random.nextInt(2), ticks, true);
            if (pillar != null) {
                pillars.add(pillar);
            }
        }
        return pillars;
    }

    @Nullable
    private static CrystalPillarEntity spawn(ServerLevel level, double x, double y, double z, double angle, float height,
                                             double lean, int delay, int ticks, boolean planted) {
        CrystalPillarEntity pillar = new CrystalPillarEntity(WhiteScytheCore.CRYSTAL_PILLAR.get(), level);
        pillar.setPos(x, y, z);
        double floor = Ground.heightAt(level, pillar, x, y, z, 3.0);
        boolean floating = false;
        if (!Double.isNaN(floor)) {
            pillar.setPos(x, floor, z);
        } else {
            BlockHitResult insideCheck = level.clip(new ClipContext(
                    new Vec3(x, y + 0.1, z), new Vec3(x, y - 3.0, z),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pillar));
            if (insideCheck.getType() == HitResult.Type.MISS) {
                // Open air (> 3 blocks drop): float intentionally with a pointed underside and support ring
                floating = true;
            } else if (insideCheck.isInside()) {
                // Inside a cliff/wall taller than 2.6 blocks: snap onto its top up to 4.2 blocks, else skip
                BlockHitResult topCheck = level.clip(new ClipContext(
                        new Vec3(x, y + 4.2, z), new Vec3(x, y + 0.1, z),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pillar));
                if (topCheck.getType() == HitResult.Type.BLOCK && !topCheck.isInside()) {
                    pillar.setPos(x, topCheck.getLocation().y, z);
                } else {
                    return null;
                }
            }
        }
        pillar.setYRot((float) (Math.toDegrees(angle) + 90.0));
        pillar.entityData.set(DATA_HEIGHT, height);
        pillar.entityData.set(DATA_TILT_X, (float) (Math.sin(angle) * lean));
        pillar.entityData.set(DATA_TILT_Z, (float) (-Math.cos(angle) * lean));
        pillar.entityData.set(DATA_DELAY, delay);
        pillar.entityData.set(DATA_PLANTED, planted);
        pillar.entityData.set(DATA_FLOATING, floating);
        pillar.entityData.set(DATA_END_AT, level.getGameTime() + ticks);
        level.addFreshEntity(pillar);
        return pillar;
    }

    /** Dissolves the pillar by this tick at the latest. */
    public void endBy(long tick) {
        this.entityData.set(DATA_END_AT, Math.min(getEndAt(), tick));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_HEIGHT, 2.2f);
        builder.define(DATA_TILT_X, 0.0f);
        builder.define(DATA_TILT_Z, 0.0f);
        builder.define(DATA_END_AT, 0L);
        builder.define(DATA_DELAY, 0);
        builder.define(DATA_PLANTED, false);
        builder.define(DATA_FLOATING, false);
    }

    public float getPillarHeight() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public float getTiltX() {
        return this.entityData.get(DATA_TILT_X);
    }

    public float getTiltZ() {
        return this.entityData.get(DATA_TILT_Z);
    }

    public long getEndAt() {
        return this.entityData.get(DATA_END_AT);
    }

    /** Ticks before the pillar breaks through the ground. */
    public int getDelay() {
        return this.entityData.get(DATA_DELAY);
    }

    /** Planted pillars stand still; the ones of a burst keep turning. */
    public boolean isPlanted() {
        return this.entityData.get(DATA_PLANTED);
    }

    /** True when spawned over open air (> 3 blocks drop), rendered with a lower tip, hover ring and upward particles. */
    public boolean isFloating() {
        return this.entityData.get(DATA_FLOATING);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(0.55, 0.0, 0.55)
                .expandTowards(0.0, getPillarHeight() + 0.6, 0.0)
                .expandTowards(0.0, isFloating() ? -1.1 : -0.25, 0.0);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if (this.tickCount > getDelay()) {
                if (this.random.nextInt(isPlanted() ? 14 : 5) == 0) {
                    double h = getPillarHeight() * this.level().random.nextDouble();
                    this.level().addParticle(ParticleTypes.END_ROD,
                            this.getX() + (this.level().random.nextDouble() - 0.5) * 0.35,
                            this.getY() + h,
                            this.getZ() + (this.level().random.nextDouble() - 0.5) * 0.35,
                            0.0, 0.03, 0.0);
                }
                if (isFloating() && this.level().getGameTime() < getEndAt() - 8
                        && this.random.nextInt(isPlanted() ? 5 : 3) == 0) {
                    double a = this.random.nextDouble() * Math.PI * 2.0;
                    double r = 0.15 + this.random.nextDouble() * 0.3;
                    this.level().addParticle(CYAN_DUST,
                            this.getX() + Math.cos(a) * r,
                            this.getY() - 0.52 + this.random.nextDouble() * 0.25,
                            this.getZ() + Math.sin(a) * r,
                            0.0, 0.04, 0.0);
                    if (this.random.nextInt(2) == 0) {
                        this.level().addParticle(ParticleTypes.END_ROD,
                                this.getX() + (this.random.nextDouble() - 0.5) * 0.25,
                                this.getY() - 0.62,
                                this.getZ() + (this.random.nextDouble() - 0.5) * 0.25,
                                0.0, 0.05, 0.0);
                    }
                }
            }
            return;
        }

        if (this.level().getGameTime() >= getEndAt()) {
            if (this.level() instanceof ServerLevel serverLevel) {
                double midY = this.getY() + getPillarHeight() * 0.5;
                serverLevel.sendParticles(WHITE_DUST, this.getX(), midY, this.getZ(), 6, 0.25, 0.5, 0.25, 0.0);
                serverLevel.sendParticles(CYAN_DUST, this.getX(), midY, this.getZ(), 5, 0.25, 0.5, 0.25, 0.0);
            }
            this.discard();
        }
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    // Never saved (see noSave on the entity type)
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
