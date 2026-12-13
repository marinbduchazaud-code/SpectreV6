package dev.spectre.module;

import dev.spectre.BlockEsp;
import net.minecraft.client.Minecraft;

public class BlockEspModule extends Module {
    public BlockEspModule() {
        super("Block ESP", "Highlights chosen blocks through walls");
    }

    @Override public boolean isEnabled() { return BlockEsp.isEnabled(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.set(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}
