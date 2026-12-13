package dev.spectre;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class Freecam {
    private static boolean enabled;

    public static double x, y, z, prevX, prevY, prevZ;
    public static float yaw, pitch;

    private Freecam() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean blocksInteraction() {
        return enabled && Config.freecamBlockInteractions;
    }

    public static void toggle(Minecraft mc) {
        if (enabled) disable(mc);
        else enable(mc);
    }

    public static void enable(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (!SpectreClient.allowed(mc)) return;

        Vec3 p = mc.player.getEyePosition();
        x = prevX = p.x;
        y = prevY = p.y;
        z = prevZ = p.z;
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();

        enabled = true;
        mc.smartCull = false; // lets you see through walls when the camera is inside terrain
        mc.levelRenderer.needsUpdate();
        SpectreClient.status(mc, "Freecam: ON");
    }

    public static void disable(Minecraft mc) {
        if (!enabled) return;
        enabled = false;
        mc.smartCull = true;
        mc.levelRenderer.needsUpdate();
        SpectreClient.status(mc, "Freecam: OFF");
    }

    /** Silent reset, used when leaving a world. */
    public static void reset(Minecraft mc) {
        enabled = false;
        mc.smartCull = true;
    }

    /** Called from EntityMixin instead of the vanilla look handling. */
    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15F;
        pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90f, 90f);
    }

    public static void tick(Minecraft mc) {
        if (!enabled) return;
        if (mc.player == null || mc.level == null) {
            reset(mc);
            return;
        }

        prevX = x;
        prevY = y;
        prevZ = z;

        Options o = mc.options;
        double forward = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double strafe = (o.keyRight.isDown() ? 1 : 0) - (o.keyLeft.isDown() ? 1 : 0);
        double vertical = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
        if (mc.screen != null) forward = strafe = vertical = 0;

        double yr = Math.toRadians(yaw);
        double dx = -Math.sin(yr) * forward - Math.cos(yr) * strafe;
        double dz = Math.cos(yr) * forward - Math.sin(yr) * strafe;

        Vec3 move = new Vec3(dx, vertical, dz);
        if (move.lengthSqr() > 0) {
            double speed = Config.freecamSpeed * (o.keySprint.isDown() ? 2.0 : 1.0);
            move = move.normalize().scale(speed);
        }
        x += move.x;
        y += move.y;
        z += move.z;
    }
}
