package magic.whitescythe.entity;

import magic.whitescythe.WhiteScytheCore;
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

/**
 * Temporary glowing crystal pillar that erupts from the ground during Stage 5 Final Judgment
 * and Shift + Right-Click (Air-Forged Judgment). Pure entity — never modifies world blocks.
 */
public class CrystalPillarEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TILT_X =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TILT_Z =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFETIME =
            SynchedEntityData.defineId(CrystalPillarEntity.class, EntityDataSerializers.INT);

    private static final DustParticleOptions WHITE_DUST =
            new DustParticleOptions(new Vector3f(0.95f, 0.99f, 1.0f), 1.15f);
    private static final DustParticleOptions CYAN_DUST =
            new DustParticleOptions(new Vector3f(0.50f, 0.88f, 1.0f), 1.05f);

    public CrystalPillarEntity(EntityType<? extends CrystalPillarEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void spawnRing(ServerLevel level, Vec3 center, double radius, int count, float baseHeight) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count + (level.random.nextDouble() - 0.5) * 0.22;
            double r = radius * (0.85 + level.random.nextDouble() * 0.25);
            double x = center.x + Math.cos(angle) * r;
            double z = center.z + Math.sin(angle) * r;
            double y = center.y;

            CrystalPillarEntity pillar = new CrystalPillarEntity(WhiteScytheCore.CRYSTAL_PILLAR.get(), level);
            pillar.setPos(x, y, z);
            pillar.setYRot((float) (Math.toDegrees(angle) + 90.0));
            pillar.entityData.set(DATA_HEIGHT, baseHeight * (0.82f + level.random.nextFloat() * 0.36f));
            // Slight outward lean for dramatic crystalline burst silhouette
            pillar.entityData.set(DATA_TILT_X, (float) (Math.sin(angle) * 14.0));
            pillar.entityData.set(DATA_TILT_Z, (float) (-Math.cos(angle) * 14.0));
            pillar.entityData.set(DATA_LIFETIME, 28 + level.random.nextInt(10));
            level.addFreshEntity(pillar);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_HEIGHT, 2.2f);
        builder.define(DATA_TILT_X, 0.0f);
        builder.define(DATA_TILT_Z, 0.0f);
        builder.define(DATA_LIFETIME, 32);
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

    public int getLifetime() {
        return this.entityData.get(DATA_LIFETIME);
    }

    @Override
    public void tick() {
        super.tick();
        int life = getLifetime();

        if (this.level().isClientSide) {
            if (this.tickCount % 5 == 0) {
                double h = getPillarHeight() * this.level().random.nextDouble();
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX() + (this.level().random.nextDouble() - 0.5) * 0.35,
                        this.getY() + h,
                        this.getZ() + (this.level().random.nextDouble() - 0.5) * 0.35,
                        0.0, 0.03, 0.0);
            }
            return;
        }

        if (this.tickCount >= life) {
            if (this.level() instanceof ServerLevel serverLevel) {
                double midY = this.getY() + getPillarHeight() * 0.5;
                serverLevel.sendParticles(WHITE_DUST, this.getX(), midY, this.getZ(), 6, 0.25, 0.5, 0.25, 0.0);
                serverLevel.sendParticles(CYAN_DUST, this.getX(), midY, this.getZ(), 5, 0.25, 0.5, 0.25, 0.0);
            }
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Height")) this.entityData.set(DATA_HEIGHT, tag.getFloat("Height"));
        if (tag.contains("TiltX")) this.entityData.set(DATA_TILT_X, tag.getFloat("TiltX"));
        if (tag.contains("TiltZ")) this.entityData.set(DATA_TILT_Z, tag.getFloat("TiltZ"));
        if (tag.contains("Lifetime")) this.entityData.set(DATA_LIFETIME, tag.getInt("Lifetime"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Height", getPillarHeight());
        tag.putFloat("TiltX", getTiltX());
        tag.putFloat("TiltZ", getTiltZ());
        tag.putInt("Lifetime", getLifetime());
    }
}
