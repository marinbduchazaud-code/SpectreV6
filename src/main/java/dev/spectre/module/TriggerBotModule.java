package dev.spectre.module;

import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;

/** Hits automatically when your crosshair is on a valid target and the attack cooldown is full. */
public class TriggerBotModule extends Module {
    public TriggerBotModule() {
        super("TriggerBot", "Attacks what your crosshair is on, at full cooldown");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !Targeting.valid(mc, hit.getEntity())) return;
        if (mc.player.getAttackStrengthScale(0.5f) >= 1.0f) {
            mc.gameMode.attack(mc.player, hit.getEntity());
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }
}
