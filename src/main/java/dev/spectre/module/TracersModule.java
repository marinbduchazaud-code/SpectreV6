package dev.spectre.module;

import dev.spectre.BlockEsp;
import net.minecraft.client.Minecraft;

public class TracersModule extends Module {
    public TracersModule() {
        super("Tracers", "Lines from your crosshair to players and hostile mobs");
    }

    @Override public boolean isEnabled() { return BlockEsp.isTracers(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.setTracers(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}
