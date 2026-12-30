package magic.whitescythe.entity;

import magic.whitescythe.ScytheSounds;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/**
 * Orbital Judgment: one of the five crystals that circle a Transcendent wielder after the 15-hit finisher.
 * Every swing that lands sends one of them after the target. The crystals in orbit are the only record of the
 * Resonance buff, so what the player sees around them is always what the game applies.
 *
 * <p>Both sides move the crystal themselves. The client therefore draws it as smoothly as the player it follows.
 */
public class OrbitalCrystalEntity extends Entity {
    public static final int COUNT = 5;
    private static final int FLIGHT_TICKS = 6;
    private static final int APPEAR_STEP_TICKS = 3;
    private static final double MAX_TRAIL = 1.1;

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(OrbitalCrystalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INDEX =
            SynchedEntityData.defineId(OrbitalCrystalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TARGET =
            SynchedEntityData.defineId(OrbitalCrystalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_END_AT =
            SynchedEntityData.defineId(OrbitalCrystalEntity.class, EntityDataSerializers.LONG);

    private static final DustParticleOptions CYAN_DUST =
            new DustParticleOptions(new Vector3f(0.50f, 0.88f, 1.0f), 0.8f);

    private Vec3 anchor;
    private Vec3 flightStart;
    private Vec3 flightBend;
    private Vec3 lastGoal;
    private int flightTicks;

    public OrbitalCrystalEntity(EntityType<? extends OrbitalCrystalEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    // ------------------------------------------------------------------
    // Summon, look up, launch
    // ------------------------------------------------------------------

    /** Surrounds the wielder with a fresh set of crystals; leftovers of the previous set are replaced. */
    public static void summon(ServerLevel level, Player owner) {
        orbiting(owner).forEach(Entity::discard);
        long endAt = level.getGameTime() + WhiteScytheConfig.ORBITAL_DURATION_SECONDS.get() * 20L;
        for (int i = 0; i < COUNT; i++) {
            OrbitalCrystalEntity crystal = new OrbitalCrystalEntity(WhiteScytheCore.ORBITAL_CRYSTAL.get(), level);
            crystal.entityData.set(DATA_OWNER, owner.getId());
            crystal.entityData.set(DATA_INDEX, i);
            crystal.entityData.set(DATA_END_AT, endAt);
            crystal.followOwner(owner);
            level.addFreshEntity(crystal);
        }
        ScytheSounds.play(level, owner.position(), ScytheSounds.CRYSTAL_REFORM, 1.0f, 1.25f);
    }

    /**
     * Crystals circling this player right now, on either side. Crystals already on their way do not count.
     * On the server we scan the whole level so teleports/dashes never drop resonance; on the client we use a wide box.
     */
    public static List<OrbitalCrystalEntity> orbiting(Player owner) {
        if (owner.level() instanceof ServerLevel serverLevel) {
            return List.copyOf(serverLevel.getEntities(WhiteScytheCore.ORBITAL_CRYSTAL.get(),
                    crystal -> crystal.isAlive() && !crystal.isLaunched()
                            && crystal.entityData.get(DATA_OWNER) == owner.getId()));
        }
        return owner.level().getEntitiesOfClass(OrbitalCrystalEntity.class, owner.getBoundingBox().inflate(16.0),
                crystal -> crystal.isAlive() && !crystal.isLaunched()
                        && crystal.entityData.get(DATA_OWNER) == owner.getId());
    }

    /** Snaps any orbiting crystal that fell far behind (e.g. Ender Pearl, /tp, fast dash) back onto its owner. */
    public static void snapIfFar(ServerLevel level, Player owner) {
        double maxDistSq = 12.0 * 12.0;
        for (OrbitalCrystalEntity crystal : orbiting(owner)) {
            if (crystal.distanceToSqr(owner) > maxDistSq) {
                crystal.anchor = owner.position();
                crystal.followOwner(owner);
                crystal.hasImpulse = true;
            }
        }
    }

    public static boolean hasResonance(Player player) {
        return !orbiting(player).isEmpty();
    }

    /** Sends the crystal nearest to the target after it. Returns true if a crystal launched. */
    public static boolean launchOne(ServerLevel level, Player owner, LivingEntity target) {
        if (!SkillTargeting.canAffect(owner, target)) {
            return false;
        }
        OrbitalCrystalEntity chosen = orbiting(owner).stream()
                .min(Comparator.comparingDouble(crystal -> crystal.distanceToSqr(target)))
                .orElse(null);
        if (chosen == null) {
            return false;
        }
        chosen.entityData.set(DATA_TARGET, target.getId());
        ScytheSounds.play(level, chosen.position(), ScytheSounds.CRYSTAL_LAUNCH, 0.8f, 1.45f);
        return true;
    }

    // ------------------------------------------------------------------
    // Movement
    // ------------------------------------------------------------------
    @Override
    public void tick() {
        super.tick();
        Level level = this.level();
        Player owner = level.getEntity(this.entityData.get(DATA_OWNER)) instanceof Player player ? player : null;

        if (!level.isClientSide && (owner == null || !owner.isAlive() || owner.isSpectator())) {
            this.discard();
            return;
        }
        if (isLaunched()) {
            fly(owner);
        } else if (!level.isClientSide && level.getGameTime() >= getEndAt()) {
            this.discard();
        } else if (owner != null) {
            followOwner(owner);
            if (level.isClientSide && this.random.nextInt(14) == 0 && getScale(0.0f) > 0.5f) {
                level.addParticle(CYAN_DUST, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
            }
        }
    }

    /** The orbit trails the wielder a little, and every crystal drifts to its own rhythm. */
    private void followOwner(Player owner) {
        Vec3 center = owner.position();
        if (this.anchor == null || this.anchor.distanceToSqr(center) > 64.0) {
            this.anchor = center;
        }
        this.anchor = this.anchor.lerp(center, 0.45);
        Vec3 trail = this.anchor.subtract(center);
        if (trail.length() > MAX_TRAIL) {
            this.anchor = center.add(trail.normalize().scale(MAX_TRAIL));
        }

        int index = getIndex();
        double t = this.tickCount;
        double angle = Math.PI * 2.0 * index / COUNT + t * (Math.PI * 2.0 / 80.0) + Math.sin(t * 0.05 + index * 1.7) * 0.16;
        double radius = 1.25 + Math.sin(t * 0.07 + index * 2.4) * 0.12;
        double height = owner.getBbHeight() * 0.5 + Math.sin(t * 0.08 + index * 1.3) * 0.2;
        this.setPos(this.anchor.x + Math.cos(angle) * radius,
                this.anchor.y + height,
                this.anchor.z + Math.sin(angle) * radius);
    }

    private void fly(@Nullable Player owner) {
        Entity target = this.level().getEntity(this.entityData.get(DATA_TARGET));
        if (target != null && target.isAlive()) {
            this.lastGoal = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        }
        if (this.flightStart == null) {
            this.flightStart = this.position();
            if (this.lastGoal == null) {
                this.lastGoal = this.flightStart;
            }
            // Swing out of the orbit first, then curve into the target
            Vec3 outward = owner == null ? Vec3.ZERO
                    : this.flightStart.subtract(owner.position().add(0.0, owner.getBbHeight() * 0.5, 0.0));
            this.flightBend = this.flightStart.lerp(this.lastGoal, 0.35).add(outward.scale(0.7)).add(0.0, 0.45, 0.0);
        }

        this.flightTicks++;
        double f = Math.min(1.0, (double) this.flightTicks / FLIGHT_TICKS);
        f *= f * (1.6 - 0.6 * f) + (1.0 - f) * 0.5;
        Vec3 next = this.flightStart.lerp(this.flightBend, f).lerp(this.flightBend.lerp(this.lastGoal, f), f);
        this.setPos(next.x, next.y, next.z);

        if (this.level() instanceof ServerLevel level) {
            if (this.flightTicks >= FLIGHT_TICKS) {
                strike(level, owner, target);
                this.discard();
            }
        } else {
            this.level().addParticle(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    private void strike(ServerLevel level, @Nullable Player owner, @Nullable Entity target) {
        Vec3 pos = this.position();
        level.sendParticles(CYAN_DUST, pos.x, pos.y, pos.z, 10, 0.25, 0.25, 0.25, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 6, 0.1, 0.1, 0.1, 0.1);
        ScytheSounds.play(level, pos, ScytheSounds.crystalBurst(1), 0.8f, 1.35f);
        if (owner != null && target instanceof LivingEntity living && SkillTargeting.canAffect(owner, living)) {
            SkillTargeting.hurtInFull(living, level.damageSources().indirectMagic(this, owner),
                    WhiteScytheConfig.ORBITAL_DAMAGE.get().floatValue());
        }
    }

    /** The client moves the crystal itself, unless it does not know the wielder. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (!(this.level().getEntity(this.entityData.get(DATA_OWNER)) instanceof Player)) {
            super.lerpTo(x, y, z, yRot, xRot, steps);
        }
    }

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------
    public int getIndex() {
        return this.entityData.get(DATA_INDEX);
    }

    public long getEndAt() {
        return this.entityData.get(DATA_END_AT);
    }

    public boolean isLaunched() {
        return this.entityData.get(DATA_TARGET) >= 0;
    }

    /** Crystals grow in one after another and shrink away during their last half second. */
    public float getScale(float partialTick) {
        float grow = (this.tickCount + partialTick - getIndex() * APPEAR_STEP_TICKS) / 6.0f;
        float shrink = isLaunched() ? 1.0f : (getEndAt() - this.level().getGameTime() - partialTick) / 10.0f;
        float scale = Math.max(0.0f, Math.min(1.0f, Math.min(grow, shrink)));
        return scale * (2.0f - scale);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_INDEX, 0);
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_END_AT, 0L);
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0 * 64.0;
    }

    // Never saved (see noSave on the entity type)
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
