package dev.spectre;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spectre.module.Category;
import dev.spectre.module.Module;
import dev.spectre.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class SpectreClient implements ClientModInitializer {
    public static final String MOD_ID = "spectre";

    @Override
    public void onInitializeClient() {
        Config.load();
        ModuleManager.init();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        KeyMapping espKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.spectre.esp", InputConstants.Type.KEYSYM, InputConstants.KEY_B, category));
        KeyMapping freecamKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.spectre.freecam", InputConstants.Type.KEYSYM, InputConstants.KEY_V, category));
        KeyMapping guiKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.spectre.gui", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));

        KeyMapping hudKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("Spectre HUD Editor", InputConstants.Type.KEYSYM, -1, category));

        // One rebindable key per module (unbound by default, Zoom starts on C). Options > Controls > Spectre.
        Map<KeyMapping, Module> moduleKeys = new LinkedHashMap<>();
        for (Module m : ModuleManager.all()) {
            if (m.category == Category.HUD) continue;
            int def = m.name.equals("Zoom") ? InputConstants.KEY_C : -1;
            KeyMapping k = KeyBindingHelper.registerKeyBinding(
                    new KeyMapping("Spectre " + m.name, InputConstants.Type.KEYSYM, def, category));
            moduleKeys.put(k, m);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (Map.Entry<KeyMapping, Module> e : moduleKeys.entrySet()) {
                while (e.getKey().consumeClick()) {
                    if (client.screen == null && client.player != null) e.getValue().toggle(client);
                }
            }
            while (hudKey.consumeClick()) {
                if (client.screen == null && client.level != null) client.setScreen(new HudEditorScreen());
            }
            while (espKey.consumeClick()) BlockEsp.toggle(client);
            while (freecamKey.consumeClick()) Freecam.toggle(client);
            while (guiKey.consumeClick()) {
                if (client.screen == null && client.level != null) client.setScreen(new ClickGui());
            }
            Freecam.tick(client);
            BlockEsp.tick(client);
            ModuleManager.tick(client);
        });

        WorldRenderEvents.BEFORE_TRANSLUCENT.register(BlockEsp::render);
        ClientCommandRegistrationCallback.EVENT.register(Commands::register);

        // Meteor-style HUD: watermark, coordinates, info, armor, module list
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), (graphics, deltaTracker) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!Config.showHud || mc.options.hideGui || mc.level == null) return;
            ModuleManager.renderHud(graphics, mc);
        });

        // Logo on the main menu
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen) {
                ScreenEvents.afterRender(screen).register((scr, graphics, mouseX, mouseY, tickDelta) -> TitleLogo.draw(graphics));
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ModuleManager.resetAll());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> BlockEsp.close());
    }

    /** Small status line above the hotbar. */
    public static void status(Minecraft mc, String message) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(message), true);
    }

    /** Returns true if cheats are allowed in the current world. */
    public static boolean allowed(Minecraft mc) {
        if (!Config.singleplayerOnly || mc.getSingleplayerServer() != null) return true;
        status(mc, "Spectre is limited to singleplayer (see config/spectre.json)");
        return false;
    }
}
