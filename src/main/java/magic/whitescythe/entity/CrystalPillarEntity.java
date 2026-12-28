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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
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
            pillars.add(spawn(level, center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius,
                    angle, height, lean, i * 2 + level.random.nextInt(2), ticks, true));
        }
        return pillars;
    }

    private static CrystalPillarEntity spawn(ServerLevel level, double x, double y, double z, double angle, float height,
                                             double lean, int delay, int ticks, boolean planted) {
        CrystalPillarEntity pillar = new CrystalPillarEntity(WhiteScytheCore.CRYSTAL_PILLAR.get(), level);
        pillar.setPos(x, y, z);
        double floor = Ground.heightAt(level, pillar, x, y, z, 3.0);
        if (!Double.isNaN(floor)) {
            pillar.setPos(x, floor, z);
        }
        pillar.setYRot((float) (Math.toDegrees(angle) + 90.0));
        pillar.entityData.set(DATA_HEIGHT, height);
        pillar.entityData.set(DATA_TILT_X, (float) (Math.sin(angle) * lean));
        pillar.entityData.set(DATA_TILT_Z, (float) (-Math.cos(angle) * lean));
        pillar.entityData.set(DATA_DELAY, delay);
        pillar.entityData.set(DATA_PLANTED, planted);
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

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if (this.tickCount > getDelay() && this.random.nextInt(isPlanted() ? 14 : 5) == 0) {
                double h = getPillarHeight() * this.level().random.nextDouble();
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX() + (this.level().random.nextDouble() - 0.5) * 0.35,
                        this.getY() + h,
                        this.getZ() + (this.level().random.nextDouble() - 0.5) * 0.35,
                        0.0, 0.03, 0.0);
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
