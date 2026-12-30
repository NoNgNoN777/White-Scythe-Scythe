package magic.whitescythe.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shared rules for every White Scythe skill: who may be hit, what a wall stops, and how magic damage is dealt.
 */
public final class SkillTargeting {
    private SkillTargeting() {}

    /**
     * Skills never touch the wielder, allies, villagers, calm iron golems, allays, armor stands, owned pets,
     * or players the wielder may not fight (PvP off). A plain swing still deals normal melee damage.
     */
    public static boolean canAffect(Player owner, LivingEntity target) {
        return target.isAlive() && isValidCombatTarget(owner, target);
    }

    /**
     * Same protection rules as {@link #canAffect(Player, LivingEntity)} without requiring the target to still be alive,
     * so killing blows on real enemies still advance combo and detonate crystals while Armor Stands / villagers do not.
     */
    public static boolean isValidCombatTarget(Player owner, LivingEntity target) {
        if (target == owner || target.isSpectator() || target.isAlliedTo(owner)) {
            return false;
        }
        if (target instanceof AbstractVillager || target instanceof ArmorStand || target instanceof Allay) {
            return false;
        }
        if (target instanceof IronGolem golem && golem.getTarget() != owner) {
            return false;
        }
        if (target instanceof OwnableEntity pet && pet.getOwnerUUID() != null) {
            return false;
        }
        return !(target instanceof Player other) || owner.canHarmPlayer(other);
    }

    /** True when no solid block stands between {@code from} and the middle or the eyes of the target. */
    public static boolean canReach(Level level, Vec3 from, LivingEntity target) {
        return isClear(level, from, target.getBoundingBox().getCenter(), target)
                || isClear(level, from, target.getEyePosition(), target);
    }

    /** Distance from {@code from} along {@code direction} until a solid block, at most {@code range}. */
    public static double distanceToWall(Level level, Vec3 from, Vec3 direction, double range, Player owner) {
        HitResult hit = level.clip(new ClipContext(from, from.add(direction.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        return hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(from);
    }

    /**
     * Deals skill damage in full even if the target was just hit, then restores the target's prior
     * invulnerability timer so ongoing melee/environmental i-frames are not stripped.
     *
     * @return whether the target took the hit
     */
    public static boolean hurtInFull(LivingEntity target, DamageSource source, float damage) {
        int prevInvuln = target.invulnerableTime;
        target.invulnerableTime = 0;
        boolean hurt = target.hurt(source, damage);
        target.invulnerableTime = prevInvuln;
        return hurt;
    }

    private static boolean isClear(Level level, Vec3 from, Vec3 to, LivingEntity target) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target))
                .getType() == HitResult.Type.MISS;
    }
}
