package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** While you hold left click, your view is nudged toward the nearest target inside your aimFov cone. */
public class AimAssistModule extends Module {
    public AimAssistModule() {
        super("AimAssist", "Smoothly pulls your aim toward targets while attacking");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null || Freecam.isEnabled()) return;
        if (!mc.options.keyAttack.isDown()) return;

        LivingEntity target = Targeting.find(mc, Config.auraRange + 1.5, Config.aimFov);
        if (target == null) return;

        float[] r = Targeting.rotationsTo(mc, target);
        float s = Config.aimSpeed;
        float dyaw = Mth.clamp(Mth.wrapDegrees(r[0] - mc.player.getYRot()), -s, s);
        float dpitch = Mth.clamp(r[1] - mc.player.getXRot(), -s, s);
        mc.player.setYRot(mc.player.getYRot() + dyaw);
        mc.player.setXRot(Mth.clamp(mc.player.getXRot() + dpitch, -90f, 90f));
    }
}
