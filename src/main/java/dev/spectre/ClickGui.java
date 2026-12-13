package dev.spectre;

import dev.spectre.module.Category;
import dev.spectre.module.Module;
import dev.spectre.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SPECTRE ClickGUI: category sidebar, searchable module cards, settings panel on the right.
 * Mouse clicks come from the Screen events (1.21.9+ MouseButtonEvent) and are consumed once per frame.
 */
public class ClickGui extends Screen {
    private static final int SIDE = 78;
    private static final int RIGHT = 118;
    private static final int CARD_H = 28;
    private static final int GAP = 6;

    private static final int C_BORDER = 0xFF2A2C33;
    private static final int C_PANEL = 0xF0101216;
    private static final int C_SIDE = 0xF00A0B0E;
    private static final int C_CARD = 0xFF181A1F;
    private static final int C_CARD_HOVER = 0xFF20232A;
    private static final int C_TEXT = 0xFFF2F2F2;
    private static final int C_DIM = 0xFF8C8F98;

    private static Category cat = Category.COMBAT;
    private static Module selected;

    private final Map<Module, Float> anim = new HashMap<>();
    private EditBox search;
    private int scroll;
    private float openT;
    private boolean clickL, clickR, heldL;
    private Setting.Num dragging;
    private int dragX, dragW;
    private int px, py, pw, ph;

    public ClickGui() {
        super(Component.literal("Spectre"));
    }

    @Override
    protected void init() {
        pw = Math.min(this.width - 16, 440);
        ph = Math.min(this.height - 16, 260);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;

        search = new EditBox(this.font, px + SIDE + 8, py + 8, 96, 14, Component.literal("Search"));
        search.setHint(Component.literal("Search..."));
        this.addRenderableWidget(search);

        clickL = false;
        clickR = false;
        heldL = false;
        openT = 0f;
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            clickL = true;
            heldL = true;
        } else if (event.button() == 1) {
            clickR = true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) heldL = false;
        return super.mouseReleased(event);
    }

    // Mouse wheel scrolls the module list (no @Override on purpose: a signature change just disables scrolling)
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY);
        return true;
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static String fit(Font f, String s, int max) {
        if (f.width(s) <= max) return s;
        while (s.length() > 1 && f.width(s + "..") > max) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    private void pill(GuiGraphics g, int x, int y, float a) {
        g.fill(x, y, x + 22, y + 10, mix(0xFF3A3D45, 0xFFE8E8E8, a));
        int kx = x + 1 + (int) (a * 12);
        g.fill(kx, y + 1, kx + 8, y + 9, mix(0xFF8C8F98, 0xFF101216, a));
    }

    private List<Module> visible() {
        String q = search.getValue().trim().toLowerCase();
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.all()) {
            if (q.isEmpty() ? m.category == cat : m.name.toLowerCase().contains(q)) out.add(m);
        }
        return out;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Font font = this.font;

        openT = Math.min(1f, openT + 0.12f);
        float e = 1f - (1f - openT) * (1f - openT);
        int y0 = py + (int) ((1f - e) * 14f);

        boolean dl = heldL;
        boolean cl = clickL;
        boolean cr = clickR;
        clickL = false;
        clickR = false;

        // ---- window
        g.fill(px - 1, y0 - 1, px + pw + 1, y0 + ph + 1, C_BORDER);
        g.fill(px, y0, px + pw, y0 + ph, C_PANEL);

        // ---- sidebar
        g.fill(px, y0, px + SIDE, y0 + ph, C_SIDE);
        g.fill(px + SIDE, y0, px + SIDE + 1, y0 + ph, C_BORDER);
        g.drawString(font, "SPECTRE", px + 10, y0 + 9, C_TEXT, false);
        g.drawString(font, "CLIENT V6", px + 10, y0 + 19, C_DIM, false);

        int cy = y0 + 38;
        for (Category c : Category.values()) {
            boolean sel = c == cat && search.getValue().isBlank();
            boolean hover = in(mx, my, px + 4, cy, SIDE - 8, 18);
            if (sel) {
                g.fill(px + 4, cy, px + SIDE - 4, cy + 18, 0xFF1D2026);
                g.fill(px + 4, cy + 3, px + 6, cy + 15, 0xFFFFFFFF);
            } else if (hover) {
                g.fill(px + 4, cy, px + SIDE - 4, cy + 18, 0xFF14161A);
            }
            g.drawString(font, c.label, px + 12, cy + 5, sel ? C_TEXT : C_DIM, false);
            if (cl && hover) {
                cat = c;
                scroll = 0;
                search.setValue("");
            }
            cy += 20;
        }

        boolean hudBtn = in(mx, my, px + 6, y0 + ph - 24, SIDE - 12, 16);
        g.fill(px + 6, y0 + ph - 24, px + SIDE - 6, y0 + ph - 8, hudBtn ? 0xFF2A2D35 : 0xFF1A1C21);
        g.drawString(font, "HUD Editor", px + 12, y0 + ph - 20, C_TEXT, false);
        if (cl && hudBtn) {
            mc.setScreen(new HudEditorScreen());
            return;
        }

        // ---- header
        int cx = px + SIDE + 8;
        int cw = pw - SIDE - RIGHT - 16;
        String q = search.getValue().trim();
        g.drawString(font, q.isEmpty() ? cat.label : "Search", cx, y0 + 8, C_TEXT, false);
        g.drawString(font, q.isEmpty() ? cat.subtitle : "All categories", cx, y0 + 19, C_DIM, false);
        search.setX(cx + cw - 96);
        search.setY(y0 + 8);

        // ---- module cards
        List<Module> list = visible();
        if (selected == null || !list.contains(selected)) {
            if (!list.isEmpty() && (selected == null || q.isEmpty())) selected = list.get(0);
        }
        int cardW = (cw - GAP) / 2;
        int areaTop = y0 + 38;
        int visRows = Math.max(1, (ph - 46) / (CARD_H + GAP));
        int totalRows = (list.size() + 1) / 2;
        int maxScroll = Math.max(0, totalRows - visRows);
        scroll = Mth.clamp(scroll, 0, maxScroll);

        int from = scroll * 2;
        int to = Math.min(list.size(), (scroll + visRows) * 2);
        for (int i = from; i < to; i++) {
            Module m = list.get(i);
            int idx = i - from;
            int x = cx + (idx % 2) * (cardW + GAP);
            int y = areaTop + (idx / 2) * (CARD_H + GAP);
            boolean hover = in(mx, my, x, y, cardW, CARD_H);
            boolean overPill = in(mx, my, x + cardW - 30, y + 6, 28, 16);

            float target = m.isEnabled() ? 1f : 0f;
            float a = anim.getOrDefault(m, target);
            a += (target - a) * 0.3f;
            anim.put(m, a);

            if (m == selected) g.fill(x - 1, y - 1, x + cardW + 1, y + CARD_H + 1, 0xFFE8E8E8);
            else g.fill(x - 1, y - 1, x + cardW + 1, y + CARD_H + 1, C_BORDER);
            g.fill(x, y, x + cardW, y + CARD_H, hover ? C_CARD_HOVER : C_CARD);

            g.drawString(font, fit(font, m.name, cardW - 40), x + 8, y + 6, C_TEXT, false);
            g.drawString(font, fit(font, m.description, cardW - 40), x + 8, y + 17, C_DIM, false);
            pill(g, x + cardW - 30, y + 9, a);

            if (hover) {
                if (cl) {
                    if (overPill) m.toggle(mc);
                    else selected = m;
                }
                if (cr) m.toggle(mc);
            }
        }
        if (list.isEmpty()) g.drawString(font, "No module found", cx, areaTop + 4, C_DIM, false);
        if (maxScroll > 0) {
            String sc = (scroll + 1) + " / " + (maxScroll + 1) + "  (mouse wheel)";
            g.drawString(font, sc, cx + (cw - font.width(sc)) / 2, y0 + ph - 11, C_DIM, false);
        }

        // ---- settings panel
        int rx = px + pw - RIGHT;
        g.fill(rx, y0, px + pw, y0 + ph, 0xF00C0D10);
        g.fill(rx, y0, rx + 1, y0 + ph, C_BORDER);
        if (selected != null) renderSettings(g, mc, font, mx, my, y0, rx, cl, cr, dl);

        super.render(g, mx, my, partial);
    }

    private void renderSettings(GuiGraphics g, Minecraft mc, Font font, int mx, int my, int y0, int rx,
                                boolean cl, boolean cr, boolean dl) {
        Module m = selected;
        int w = RIGHT - 16;
        int x = rx + 8;

        g.drawString(font, fit(font, m.name, w), x, y0 + 9, C_TEXT, false);
        g.drawString(font, fit(font, m.description, w), x, y0 + 20, C_DIM, false);
        g.fill(x, y0 + 32, x + w, y0 + 33, C_BORDER);
        g.drawString(font, "Settings", x, y0 + 38, C_DIM, false);

        int sy = y0 + 52;
        if (m.settings.isEmpty()) g.drawString(font, "No settings", x, sy, C_DIM, false);

        for (Setting s : m.settings) {
            if (sy > y0 + ph - 54) break;
            if (s instanceof Setting.Bool b) {
                g.drawString(font, fit(font, b.name, w - 30), x, sy + 2, C_TEXT, false);
                pill(g, x + w - 22, sy, b.get() ? 1f : 0f);
                if (cl && in(mx, my, x, sy - 2, w, 14)) b.toggle();
                sy += 18;
            } else if (s instanceof Setting.Num n) {
                g.drawString(font, fit(font, n.name, w - 36), x, sy, C_TEXT, false);
                String v = n.text();
                g.drawString(font, v, x + w - font.width(v), sy, C_DIM, false);
                int ty = sy + 14;
                if (cl && in(mx, my, x - 2, ty - 4, w + 4, 12)) {
                    dragging = n;
                    dragX = x;
                    dragW = w;
                }
                if (dragging == n && dl) {
                    double t = Mth.clamp((mx - dragX) / (double) dragW, 0.0, 1.0);
                    n.set(n.min + t * (n.max - n.min));
                }
                float frac = (float) ((n.get() - n.min) / (n.max - n.min));
                g.fill(x, ty, x + w, ty + 4, 0xFF2A2C33);
                g.fill(x, ty, x + (int) (w * frac), ty + 4, 0xFFE8E8E8);
                int kx = x + (int) (w * frac) - 2;
                g.fill(kx, ty - 2, kx + 4, ty + 6, 0xFFFFFFFF);
                sy += 28;
            } else if (s instanceof Setting.Mode md) {
                g.drawString(font, fit(font, md.name, w), x, sy, C_TEXT, false);
                boolean hover = in(mx, my, x, sy + 11, w, 14);
                g.fill(x, sy + 11, x + w, sy + 25, hover ? 0xFF2A2D35 : 0xFF1A1C21);
                String cur = md.current();
                g.drawString(font, cur, x + (w - font.width(cur)) / 2, sy + 15, C_TEXT, false);
                if (hover && cl) md.cycle(1);
                if (hover && cr) md.cycle(-1);
                sy += 32;
            }
        }
        if (dragging != null && !dl) {
            dragging = null;
            Config.save();
        }

        // enable button
        int by = y0 + ph - 26;
        boolean on = m.isEnabled();
        boolean hover = in(mx, my, x, by, w, 18);
        g.fill(x, by, x + w, by + 18, on ? (hover ? 0xFFFFFFFF : 0xFFE8E8E8) : (hover ? 0xFF2A2D35 : 0xFF1A1C21));
        String label = on ? "Enabled" : "Disabled";
        g.drawString(font, label, x + (w - font.width(label)) / 2, by + 5, on ? 0xFF101216 : C_TEXT, false);
        if (hover && cl) m.toggle(mc);
    }
}
