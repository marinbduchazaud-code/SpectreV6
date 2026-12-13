package dev.spectre.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spectre.Config;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;

/** While you hold left click, clicks repeat at the configured CPS. You still aim and hold the button yourself. */
public class AutoClickerModule extends Module {
    private int counter;

    public AutoClickerModule() {
        super("AutoClicker", "Repeats left click while held (CPS in config)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        if (!mc.options.keyAttack.isDown()) {
            counter = 0;
            return;
        }
        int interval = Math.max(1, Math.round(20f / Config.cps));
        if (++counter < interval) return;
        counter = 0;

        if (mc.hitResult instanceof EntityHitResult hit && mc.gameMode != null) {
            // Direct attack: vanilla blocks repeated clicks for 10 ticks after swinging at air
            mc.gameMode.attack(mc.player, hit.getEntity());
            mc.player.swing(InteractionHand.MAIN_HAND);
        } else {
            KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_LEFT));
        }
    }
}
