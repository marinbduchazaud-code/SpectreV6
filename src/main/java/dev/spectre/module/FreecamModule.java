package dev.spectre.module;

import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;

public class FreecamModule extends Module {
    public FreecamModule() {
        super("Freecam", "Detached camera, your body stays put");
    }

    @Override public boolean isEnabled() { return Freecam.isEnabled(); }

    @Override
    public void setEnabled(Minecraft mc, boolean on) {
        if (on) Freecam.enable(mc);
        else Freecam.disable(mc);
    }

    @Override public void reset() { Freecam.reset(Minecraft.getInstance()); }
}
