package magic.whitescythe.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finds the floor, so crystals and rings follow slopes and steps instead of floating or sinking. */
public final class Ground {
    private Ground() {}

    /** Height of the floor at (x, z) near {@code y}, or NaN when there is none within {@code down} blocks. */
    public static double heightAt(Level level, Entity context, double x, double y, double z, double down) {
        for (double up : new double[]{2.6, 1.3, 0.1}) {
            BlockHitResult hit = level.clip(new ClipContext(new Vec3(x, y + up, z), new Vec3(x, y - down, z),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
            if (hit.getType() == HitResult.Type.MISS) {
                return Double.NaN;
            }
            if (!hit.isInside()) {
                return hit.getLocation().y;
            }
            // Started inside a wall or a low ceiling: look again from further down
        }
        return Double.NaN;
    }
}
