package dev.spectre.module;

import dev.spectre.BlockEsp;
import net.minecraft.client.Minecraft;

public class EntityEspModule extends Module {
    public EntityEspModule() {
        super("Entity ESP", "Boxes around players, mobs and dropped items");
    }

    @Override public boolean isEnabled() { return BlockEsp.isEntityEsp(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.setEntityEsp(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}
