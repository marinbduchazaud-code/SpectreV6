package dev.spectre;

import dev.spectre.module.HudModule;
import dev.spectre.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Meteor-style HUD editor: drag any HUD panel with the left mouse button, positions are saved.
 * Dragging is polled from the mouse state each frame, so it does not depend on input event signatures.
 */
public class HudEditorScreen extends Screen {
    private static boolean open;

    private HudModule dragging;
    private int offX, offY;
    private boolean wasDown;

    public HudEditorScreen() {
        super(Component.literal("HUD Editor"));
    }

    public static boolean isOpen() {
        return open;
    }

    @Override
    protected void init() {
        open = true;
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(this.width / 2 - 102, this.height / 2 - 10, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Reset positions"), b -> {
            for (HudModule m : ModuleManager.hudElements()) m.resetPosition();
            Config.save();
        }).bounds(this.width / 2 + 2, this.height / 2 - 10, 100, 20).build());
    }

    @Override
    public void removed() {
        open = false;
        for (HudModule m : ModuleManager.hudElements()) m.savePosition();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);

        Minecraft mc = Minecraft.getInstance();
        List<HudModule> els = ModuleManager.hudElements().stream()
                .filter(m -> m.isEnabled() && m.w > 0 && m.h > 0).toList();

        boolean down = mc.mouseHandler.isLeftPressed();
        if (down && !wasDown && dragging == null) {
            for (int i = els.size() - 1; i >= 0; i--) {
                HudModule m = els.get(i);
                if (mouseX >= m.bx && mouseX <= m.bx + m.w && mouseY >= m.y && mouseY <= m.y + m.h) {
                    dragging = m;
                    offX = mouseX - m.bx;
                    offY = mouseY - m.y;
                    break;
                }
            }
        }
        if (down && dragging != null) {
            int nl = Mth.clamp(mouseX - offX, 0, Math.max(0, this.width - dragging.w));
            int nt = Mth.clamp(mouseY - offY, 0, Math.max(0, this.height - dragging.h));
            dragging.moveTo(nl, nt);
        }
        if (!down && dragging != null) {
            dragging.savePosition();
            dragging = null;
        }
        wasDown = down;

        // frames + names
        for (HudModule m : els) {
            int color = (m == dragging) ? 0xFFFFFF55 : 0xFF55FFFF;
            int x1 = m.bx - 1, y1 = m.y - 1, x2 = m.bx + m.w + 1, y2 = m.y + m.h + 1;
            g.fill(x1, y1, x2, y1 + 1, color);
            g.fill(x1, y2 - 1, x2, y2, color);
            g.fill(x1, y1, x1 + 1, y2, color);
            g.fill(x2 - 1, y1, x2, y2, color);
            g.drawString(mc.font, m.name, x1, y1 - 10, color, true);
        }

        String hint = "Drag the panels with the left mouse button - ESC to save and close";
        g.drawString(mc.font, hint, this.width / 2 - mc.font.width(hint) / 2, 8, 0xFFFFFFFF, true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
