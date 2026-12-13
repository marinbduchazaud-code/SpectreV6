package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

/** Looks at and hits the nearest valid target in range once the attack cooldown is full. */
public class KillAuraModule extends Module {
    public KillAuraModule() {
        super("KillAura", "Auto-attacks the nearest player/hostile mob in range (friends skipped)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (!mc.player.isAlive()) return;

        LivingEntity target = Targeting.find(mc, Config.auraRange, 180);
        if (target == null) return;

        float[] r = Targeting.rotationsTo(mc, target);
        mc.player.setYRot(r[0]);
        mc.player.setXRot(r[1]);

        if (mc.player.getAttackStrengthScale(0.5f) >= 1.0f) {
            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }
}
