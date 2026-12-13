package dev.spectre.module;

import dev.spectre.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared target selection for the combat modules. Friends are never targeted. */
final class Targeting {
    private Targeting() {}

    static boolean valid(Minecraft mc, Entity e) {
        if (mc.player == null || e == mc.player || !(e instanceof LivingEntity le) || !le.isAlive()) return false;
        if (e instanceof ArmorStand || e.isSpectator()) return false;
        if (e instanceof Player) {
            if (AntiBotModule.active() && mc.getConnection() != null
                    && mc.getConnection().getPlayerInfo(e.getUUID()) == null) return false;
            return !Config.friends.contains(e.getName().getString().toLowerCase());
        }
        return e instanceof Enemy;
    }

    /** {yaw, pitch} needed to look at the center of the entity. */
    static float[] rotationsTo(Minecraft mc, Entity e) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 t = e.getBoundingBox().getCenter();
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new float[]{yaw, pitch};
    }

    static LivingEntity find(Minecraft mc, double range, double fov) {
        if (mc.level == null || mc.player == null) return null;
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!valid(mc, e)) continue;
            double d = mc.player.distanceTo(e);
            if (d > range || d >= bestDist) continue;
            if (!mc.player.hasLineOfSight(e)) continue;
            if (fov < 180) {
                float[] r = rotationsTo(mc, e);
                double dyaw = Mth.wrapDegrees(r[0] - mc.player.getYRot());
                double dpitch = r[1] - mc.player.getXRot();
                if (Math.hypot(dyaw, dpitch) > fov) continue;
            }
            best = (LivingEntity) e;
            bestDist = d;
        }
        return best;
    }
}
