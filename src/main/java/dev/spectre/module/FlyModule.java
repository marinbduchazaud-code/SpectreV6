package dev.spectre.module;

import dev.spectre.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Abilities;

public class FlyModule extends Module {
    public FlyModule() {
        super("Fly", "Creative-style flight (servers may kick you)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        Abilities a = mc.player.getAbilities();
        a.mayfly = true;
        a.flying = true;
        a.setFlyingSpeed(Config.flySpeed);
    }

    @Override
    protected void onDisable(Minecraft mc) {
        if (mc.player == null) return;
        Abilities a = mc.player.getAbilities();
        a.setFlyingSpeed(0.05f);
        if (!mc.player.isCreative() && !mc.player.isSpectator()) {
            a.mayfly = false;
            a.flying = false;
        }
    }
}
