package magic.whitescythe.entity;

import magic.whitescythe.ScytheSounds;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.Ground;
import magic.whitescythe.combat.SkillTargeting;
import magic.whitescythe.config.WhiteScytheConfig;
import magic.whitescythe.network.DomainStrikePayload;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Judgment Domain: the ground a Transcendent wielder claims with Shift + Right-Click. It stays where it was cast.
 * Foes inside are slowed, take more damage from every source ({@link #isJudged}) and erode every second for a share
 * of the wielder's current attack damage. It ends early when the wielder dies, leaves, or casts another one.
 * Pure entity: it never changes blocks.
 */
public class JudgmentDomainEntity extends Entity {
    /** Knocks nobody back, unlike the game's own magic damage, so foes are not shoved about every second. */
    public static final ResourceKey<DamageType> EROSION =
            ResourceKey.create(Registries.DAMAGE_TYPE, WhiteScytheCore.id("judgment_erosion"));

    public static final int FADE_TICKS = 20;
    public static final int RING_POINTS = 96;
    /** Where the renderer draws, as shares of the radius: border, inner dashes, drifting shards. */
    public static final float[] RINGS = {1.0f, 0.62f, 0.86f};
    public static final int SHARDS = 14;
    public static final int SHARD_FLIGHT_TICKS = 4;
    public static final int SHARD_REFORM_START = 5;
    public static final int SHARD_TOTAL_TICKS = 13;

    private static final float TAU = (float) (Math.PI * 2.0);

    private static final int PILLARS = 8;
    private static final double MAX_RADIUS = 10.0;
    private static final double DEPTH = 3.0;
    private static final double HEIGHT = 4.0;

    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(JudgmentDomainEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DATA_END_AT =
            SynchedEntityData.defineId(JudgmentDomainEntity.class, EntityDataSerializers.LONG);

    private static final DustParticleOptions CYAN_DUST =
            new DustParticleOptions(new Vector3f(0.50f, 0.88f, 1.0f), 0.9f);

    private final List<CrystalPillarEntity> pillars = new ArrayList<>();
    private final ShardStrike[] shardStrikes = new ShardStrike[SHARDS];
    private UUID ownerUuid;
    private ItemStack castStack = ItemStack.EMPTY;
    private float castAttackDamage = 15.0f;
    private boolean ended;
    private float[][] ground;

    public JudgmentDomainEntity(EntityType<? extends JudgmentDomainEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void plant(ServerLevel level, Player owner, ItemStack castStack) {
        for (JudgmentDomainEntity old : level.getEntities(WhiteScytheCore.JUDGMENT_DOMAIN.get(),
                domain -> owner.getUUID().equals(domain.ownerUuid))) {
            old.end();
        }

        float radius = WhiteScytheConfig.DOMAIN_RADIUS.get().floatValue();
        int ticks = WhiteScytheConfig.DOMAIN_DURATION_SECONDS.get() * 20;
        Vec3 pos = owner.position();
        double floor = Ground.heightAt(level, owner, pos.x, pos.y, pos.z, 6.0);

        JudgmentDomainEntity domain = new JudgmentDomainEntity(WhiteScytheCore.JUDGMENT_DOMAIN.get(), level);
        domain.setPos(pos.x, Double.isNaN(floor) ? pos.y : floor, pos.z);
        domain.ownerUuid = owner.getUUID();
        // Snapshot the casting scythe and attack damage so switching hotbar slots or casting from off-hand does not drop DoT to bare-hand damage
        domain.castStack = castStack.isEmpty() ? ItemStack.EMPTY : castStack.copy();
        double baseAttack = owner.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (!castStack.isEmpty() && owner.getMainHandItem() != castStack
                && castStack.getItem() instanceof magic.whitescythe.item.WhiteScytheItem scythe) {
            baseAttack = Math.max(baseAttack, scythe.getScytheTier().attackDamage);
        }
        domain.castAttackDamage = (float) Math.max(1.0, baseAttack);
        domain.entityData.set(DATA_RADIUS, radius);
        domain.entityData.set(DATA_END_AT, level.getGameTime() + ticks);
        level.addFreshEntity(domain);
        domain.pillars.addAll(CrystalPillarEntity.plantRing(level, domain.position(), radius, PILLARS, ticks));
    }

    /** True when any domain weakens this creature. */
    public static boolean isJudged(LivingEntity target) {
        double searchRadius = Math.max(MAX_RADIUS, WhiteScytheConfig.getOrDefault(WhiteScytheConfig.DOMAIN_RADIUS)) + 1.0;
        for (JudgmentDomainEntity domain : target.level().getEntitiesOfClass(JudgmentDomainEntity.class,
                target.getBoundingBox().inflate(searchRadius, HEIGHT + 1.0, searchRadius))) {
            Player owner = domain.getOwner();
            if (owner != null && domain.affects(owner, target)) {
                return true;
            }
        }
        return false;
    }

    private boolean affects(Player owner, LivingEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double dy = target.getY() - this.getY();
        return !this.ended && dx * dx + dz * dz <= getRadius() * getRadius() && dy >= -DEPTH && dy <= HEIGHT
                && SkillTargeting.canAffect(owner, target)
                && SkillTargeting.canReach(this.level(), this.position().add(0.0, 0.9, 0.0), target);
    }

    @Nullable
    private Player getOwner() {
        return this.ownerUuid == null ? null : this.level().getPlayerByUUID(this.ownerUuid);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            tickClient();
            return;
        }
        Player owner = getOwner();
        boolean expiring = level.getGameTime() >= getEndAt();
        if (!this.ended && owner != null && owner.isAlive() && !owner.isSpectator() && this.tickCount % 10 == 0) {
            boolean erode = this.tickCount % 20 == 0;
            List<Integer> struckIds = erode ? new ArrayList<>() : null;
            double r = getRadius();
            AABB area = new AABB(this.position(), this.position()).inflate(r, 0.0, r).expandTowards(0.0, HEIGHT, 0.0)
                    .expandTowards(0.0, -DEPTH, 0.0);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> affects(owner, e))) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), owner);
                if (erode && erode(level, owner, target) && struckIds.size() < SHARDS) {
                    struckIds.add(target.getId());
                }
            }
            if (struckIds != null && !struckIds.isEmpty()) {
                PacketDistributor.sendToPlayersTrackingEntity(this, new DomainStrikePayload(this.getId(), struckIds));
            }
        }
        if (expiring) {
            this.discard();
            return;
        }
        if (this.ended) {
            return;
        }
        if (owner == null || !owner.isAlive() || owner.isSpectator()) {
            end();
        }
    }

    private boolean erode(ServerLevel level, Player owner, LivingEntity target) {
        DamageSource source = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(EROSION), this, owner);
        // Use the snapshotted casting scythe and attack damage so switching slots or casting off-hand stays consistent
        ItemStack weapon = this.castStack.isEmpty() ? owner.getMainHandItem() : this.castStack;
        float attack = EnchantmentHelper.modifyDamage(level, weapon, target, source, this.castAttackDamage);
        float damage = attack * WhiteScytheConfig.DOMAIN_EROSION_RATIO.get().floatValue();
        if (damage > 0.0f && SkillTargeting.hurtInFull(target, source, damage)) {
            level.sendParticles(CYAN_DUST, target.getX(), target.getY(0.5), target.getZ(), 6, 0.3, 0.4, 0.3, 0.0);
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.4), target.getZ(),
                    3, 0.25, 0.3, 0.25, 0.02);
            return true;
        }
        return false;
    }

    /** Stops the effects now and lets the ring and its pillars fade out together. */
    private void end() {
        if (this.ended) {
            return;
        }
        this.ended = true;
        long endAt = Math.min(getEndAt(), this.level().getGameTime() + FADE_TICKS);
        this.entityData.set(DATA_END_AT, endAt);
        this.pillars.forEach(pillar -> pillar.endBy(endAt));
        if (this.level() instanceof ServerLevel level) {
            ScytheSounds.play(level, this.position(), ScytheSounds.JUDGMENT_MARK, 0.8f, 0.7f);
        }
    }

    // ------------------------------------------------------------------
    // Client: ground under the rings, drifting light, shard strikes
    // ------------------------------------------------------------------
    private void tickClient() {
        if (this.ground == null || this.tickCount % 40 == 0) {
            sampleGround();
        }
        if (this.tickCount % 3 == 0) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double r = getRadius() * Math.sqrt(this.random.nextDouble());
            this.level().addParticle(ParticleTypes.END_ROD, this.getX() + Math.cos(angle) * r,
                    this.getY() + 0.1 + this.random.nextDouble() * 0.5, this.getZ() + Math.sin(angle) * r,
                    0.0, 0.02, 0.0);
        }
        tickShardStrikes();
    }

    private void tickShardStrikes() {
        Level level = this.level();
        for (int i = 0; i < SHARDS; i++) {
            ShardStrike strike = this.shardStrikes[i];
            if (strike == null) {
                continue;
            }
            int elapsed = this.tickCount - strike.startTick;
            if (elapsed >= SHARD_TOTAL_TICKS) {
                this.shardStrikes[i] = null;
                continue;
            }
            if (elapsed <= SHARD_FLIGHT_TICKS) {
                Entity target = level.getEntity(strike.targetId);
                if (target != null && target.isAlive()) {
                    strike.lastGoalLocal = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0)
                            .subtract(this.position());
                }
                if (elapsed > 0 && elapsed < SHARD_FLIGHT_TICKS) {
                    Vec3 trail = this.position().add(strike.posAt(elapsed));
                    level.addParticle(ParticleTypes.END_ROD, trail.x, trail.y, trail.z, 0.0, 0.0, 0.0);
                } else if (elapsed == SHARD_FLIGHT_TICKS) {
                    Vec3 hit = this.position().add(strike.lastGoalLocal);
                    for (int p = 0; p < 3; p++) {
                        level.addParticle(CYAN_DUST,
                                hit.x + (this.random.nextDouble() - 0.5) * 0.35,
                                hit.y + (this.random.nextDouble() - 0.5) * 0.35,
                                hit.z + (this.random.nextDouble() - 0.5) * 0.35,
                                0.0, 0.0, 0.0);
                    }
                    level.addParticle(ParticleTypes.END_ROD, hit.x, hit.y, hit.z,
                            (this.random.nextDouble() - 0.5) * 0.12, 0.06, (this.random.nextDouble() - 0.5) * 0.12);
                    level.addParticle(ParticleTypes.END_ROD, hit.x, hit.y, hit.z,
                            (this.random.nextDouble() - 0.5) * 0.12, 0.02, (this.random.nextDouble() - 0.5) * 0.12);
                }
            }
        }
    }

    /** Assigns the closest idle floating shard to dart point-first into each struck target (client visual only). */
    public void triggerShardStrikes(List<Integer> targetIds) {
        if (!this.level().isClientSide || this.level().getGameTime() >= getEndAt() || targetIds.isEmpty()) {
            return;
        }
        if (this.ground == null) {
            sampleGround();
        }
        float age = this.tickCount;
        float ringRadius = getRadius() * RINGS[2];
        Vec3[] starts = new Vec3[SHARDS];
        boolean[] available = new boolean[SHARDS];
        for (int i = 0; i < SHARDS; i++) {
            ShardStrike existing = this.shardStrikes[i];
            if (existing != null && this.tickCount - existing.startTick < SHARD_TOTAL_TICKS) {
                continue;
            }
            if (shardGrow(i, age) < 0.4f) {
                continue;
            }
            float angle = shardAngle(i, age);
            float baseY = shardBaseY(angle);
            float r = shardRadius(i, ringRadius);
            starts[i] = new Vec3(Math.cos(angle) * r, baseY + shardHoverY(i, age), Math.sin(angle) * r);
            available[i] = true;
        }

        for (int targetId : targetIds) {
            Entity target = this.level().getEntity(targetId);
            if (target == null) {
                continue;
            }
            Vec3 goalLocal = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0).subtract(this.position());
            int bestIdx = -1;
            double bestDistSq = Double.MAX_VALUE;
            for (int i = 0; i < SHARDS; i++) {
                if (!available[i]) {
                    continue;
                }
                double distSq = starts[i].distanceToSqr(goalLocal);
                if (distSq < bestDistSq) {
                    bestDistSq = distSq;
                    bestIdx = i;
                }
            }
            if (bestIdx < 0) {
                break;
            }
            available[bestIdx] = false;
            Vec3 start = starts[bestIdx];
            double dist = start.distanceTo(goalLocal);
            double lift = Math.min(1.6, 0.45 + dist * 0.14);
            Vec3 horiz = new Vec3(-start.z, 0.0, start.x);
            Vec3 tangent = horiz.lengthSqr() > 1.0e-4 ? horiz.normalize() : Vec3.ZERO;
            Vec3 bend = start.lerp(goalLocal, 0.42)
                    .add(tangent.scale(Math.min(1.2, dist * 0.22)))
                    .add(0.0, lift, 0.0);
            this.shardStrikes[bestIdx] = new ShardStrike(this.tickCount, start, bend, targetId, goalLocal);
        }
    }

    @Nullable
    public ShardStrike getShardStrike(int index) {
        return this.shardStrikes[index];
    }

    public static float shardUneven(int index) {
        return (float) Math.sin(index * 12.9898f) * 0.5f;
    }

    public static float shardAngle(int index, float age) {
        float uneven = shardUneven(index);
        return TAU * (index + uneven * 0.55f) / SHARDS + age * 0.011f + (float) Math.sin(age * 0.013f + index * 1.7f) * 0.07f;
    }

    public static float shardRadius(int index, float ringRadius) {
        return ringRadius + shardUneven(index) * 0.7f;
    }

    public static float shardHoverY(int index, float age) {
        return 0.55f + shardUneven(index) * 0.3f + (float) Math.sin(age * 0.055f + index * 2.1f) * 0.12f;
    }

    public static float shardGrow(int index, float age) {
        return Math.max(0.0f, Math.min(1.0f, (age - 8.0f - index) / 10.0f));
    }

    /** Active client-only dart flight & reform state for one of the domain's floating crystal shards. */
    public static final class ShardStrike {
        public final int startTick;
        public final Vec3 startLocal;
        public final Vec3 bendLocal;
        public final int targetId;
        public Vec3 lastGoalLocal;

        ShardStrike(int startTick, Vec3 startLocal, Vec3 bendLocal, int targetId, Vec3 lastGoalLocal) {
            this.startTick = startTick;
            this.startLocal = startLocal;
            this.bendLocal = bendLocal;
            this.targetId = targetId;
            this.lastGoalLocal = lastGoalLocal;
        }

        public Vec3 posAt(float elapsed) {
            return posAt(elapsed, this.lastGoalLocal);
        }

        public Vec3 posAt(float elapsed, Vec3 goalLocal) {
            float t = Math.max(0.0f, Math.min(1.0f, elapsed / SHARD_FLIGHT_TICKS));
            float f = t * (0.45f + 0.55f * t);
            return this.startLocal.lerp(this.bendLocal, f).lerp(this.bendLocal.lerp(goalLocal, f), f);
        }
    }

    private void sampleGround() {
        float[][] sampled = new float[RINGS.length][RING_POINTS];
        for (int ring = 0; ring < RINGS.length; ring++) {
            for (int i = 0; i < RING_POINTS; i++) {
                double angle = Math.PI * 2.0 * (i + 0.5) / RING_POINTS;
                double r = getRadius() * RINGS[ring];
                sampled[ring][i] = (float) (Ground.heightAt(this.level(), this, this.getX() + Math.cos(angle) * r,
                        this.getY(), this.getZ() + Math.sin(angle) * r, DEPTH) - this.getY());
            }
        }
        this.ground = sampled;
    }

    /** Floor height at one of the {@link #RING_POINTS}, relative to this entity; NaN over a drop. */
    public float groundAt(int ring, int point) {
        return this.ground == null ? Float.NaN : this.ground[ring][Math.floorMod(point, RING_POINTS)];
    }

    /**
     * Base height for the floating crystal shards at any angle: follows real ground where present,
     * and smoothly transitions to the domain plane (0) over drops / open air so shards keep floating in mid-air.
     */
    public float shardBaseY(float angle) {
        if (this.ground == null) {
            return 0.0f;
        }
        float at = (float) (angle / (Math.PI * 2.0)) * RING_POINTS - 0.5f;
        int point = (int) Math.floor(at);
        float a = groundAt(2, point);
        float b = groundAt(2, point + 1);
        float ya = Float.isNaN(a) ? 0.0f : a;
        float yb = Float.isNaN(b) ? 0.0f : b;
        return ya + (yb - ya) * (at - point);
    }

    /** Floor height at any angle, blended between the two nearest points. */
    public float groundAt(int ring, float angle) {
        float at = (float) (angle / (Math.PI * 2.0)) * RING_POINTS - 0.5f;
        int point = (int) Math.floor(at);
        float a = groundAt(ring, point);
        float b = groundAt(ring, point + 1);
        if (Float.isNaN(a) || Float.isNaN(b)) {
            return Float.isNaN(a) ? b : a;
        }
        return a + (b - a) * (at - point);
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public long getEndAt() {
        return this.entityData.get(DATA_END_AT);
    }

    /** 1 while the domain stands, falling to 0 during its last second. */
    public float getFade(float partialTick) {
        return Math.max(0.0f, Math.min(1.0f,
                (getEndAt() - this.level().getGameTime() - partialTick) / FADE_TICKS));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 10.0f);
        builder.define(DATA_END_AT, 0L);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(getRadius() + 1.0, 0.0, getRadius() + 1.0)
                .expandTowards(0.0, HEIGHT + 1.0, 0.0)
                .expandTowards(0.0, -DEPTH, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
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
