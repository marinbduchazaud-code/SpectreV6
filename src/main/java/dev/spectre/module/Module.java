package dev.spectre.module;

import dev.spectre.Setting;
import dev.spectre.SpectreClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public abstract class Module {
    public final String name;
    public final String description;
    protected boolean enabled;
    public Category category = Category.PLAYER;
    public final List<Setting> settings = new ArrayList<>();

    protected Setting.Bool bool(String n, boolean def) {
        Setting.Bool s = Setting.extraBool(name + "." + n, n, def);
        settings.add(s);
        return s;
    }

    protected Setting.Num num(String n, double def, double min, double max, double step) {
        Setting.Num s = Setting.extraNum(name + "." + n, n, def, min, max, step);
        settings.add(s);
        return s;
    }

    protected Setting.Mode mode(String n, int def, String... options) {
        Setting.Mode s = Setting.extraMode(name + "." + n, n, def, options);
        settings.add(s);
        return s;
    }

    protected Module(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public Module in(Category c) {
        this.category = c;
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggle(Minecraft mc) {
        setEnabled(mc, !isEnabled());
    }

    public void setEnabled(Minecraft mc, boolean on) {
        if (on == isEnabled()) return;
        if (on && !SpectreClient.allowed(mc)) return;
        enabled = on;
        if (on) onEnable(mc);
        else onDisable(mc);
        SpectreClient.status(mc, name + ": " + (on ? "ON" : "OFF"));
    }

    /** Silent reset when leaving a world. */
    public void reset() {
        enabled = false;
    }

    protected void onEnable(Minecraft mc) {}

    protected void onDisable(Minecraft mc) {}

    public void onTick(Minecraft mc) {}

    /** Optional on-screen drawing while enabled. */
    public void renderHud(GuiGraphics g, Minecraft mc) {}
}
