package net.succ.succsclaims.compat.sable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.succ.succsclaims.SuccsClaims;
import org.joml.Vector3d;

import java.lang.reflect.Method;

/**
 * Sable (the physics library behind Create Aeronautics) stores each ship's blocks in a far-away
 * "plot" of the world and draws them at the ship's real position. Block events on a ship report
 * plot coordinates, so before checking claims we turn them into the real world position:
 * {@code Sable.HELPER.getContaining(level, pos).logicalPose().transformPosition(center)}.
 * <p>
 * Called through reflection: the classes involved are in a library nested inside Sable's jar, so
 * we can't compile against them. If Sable is missing or its API changed, this does nothing.
 */
public final class SableCompat {
    private static final boolean AVAILABLE;
    private static Object helper;
    private static Method getContaining, logicalPose;
    /** Pose3dc.transformPosition(Vector3d), looked up from the first pose we see. */
    private static volatile Method transformPosition;

    static {
        boolean ok = false;
        if (ModList.get().isLoaded("sable")) {
            try {
                Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable");
                helper = sable.getField("HELPER").get(null);
                getContaining = helper.getClass().getMethod("getContaining", Level.class, Vec3i.class);
                logicalPose = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel").getMethod("logicalPose");
                ok = true;
                SuccsClaims.LOGGER.info("Sable found: claims also protect ship blocks");
            } catch (ReflectiveOperationException | RuntimeException e) {
                SuccsClaims.LOGGER.warn("Sable is installed but its API changed; ship blocks won't be claim-protected", e);
            }
        }
        AVAILABLE = ok;
    }

    private SableCompat() {}

    /** The real world position of pos if it's a block on a ship, otherwise pos itself. */
    public static BlockPos toWorld(Level level, BlockPos pos) {
        if (!AVAILABLE) return pos;
        try {
            Object subLevel = getContaining.invoke(helper, level, pos);
            if (subLevel == null) return pos;
            Object pose = logicalPose.invoke(subLevel);
            Method transform = transformPosition;
            if (transform == null) transformPosition = transform = pose.getClass().getMethod("transformPosition", Vector3d.class);
            Vector3d world = (Vector3d) transform.invoke(pose, new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
            return BlockPos.containing(world.x, world.y, world.z);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return pos;
        }
    }
}
