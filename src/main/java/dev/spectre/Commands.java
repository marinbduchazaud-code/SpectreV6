package dev.spectre;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import dev.spectre.module.Module;
import dev.spectre.module.ModuleManager;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class Commands {
    private Commands() {}

    private static final SuggestionProvider<FabricClientCommandSource> ALL_BLOCKS =
            (ctx, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder);

    private static final SuggestionProvider<FabricClientCommandSource> TRACKED_BLOCKS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(Config.blocks, builder);

    private static final SuggestionProvider<FabricClientCommandSource> MODULE_NAMES =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    ModuleManager.all().stream().map(m -> m.name.replace(" ", "")).toList(), builder);

    public static void register(CommandDispatcher<FabricClientCommandSource> d, CommandBuildContext access) {
        d.register(literal("esp")
                .executes(c -> {
                    BlockEsp.toggle(c.getSource().getClient());
                    return 1;
                })
                .then(literal("add")
                        .then(argument("block", StringArgumentType.greedyString()).suggests(ALL_BLOCKS)
                                .executes(c -> add(c.getSource(), StringArgumentType.getString(c, "block")))))
                .then(literal("remove")
                        .then(argument("block", StringArgumentType.greedyString()).suggests(TRACKED_BLOCKS)
                                .executes(c -> remove(c.getSource(), StringArgumentType.getString(c, "block")))))
                .then(literal("list").executes(c -> {
                    c.getSource().sendFeedback(Component.literal("Tracked blocks (" + Config.blocks.size() + "): "
                            + String.join(", ", Config.blocks)));
                    return 1;
                }))
                .then(literal("clear").executes(c -> {
                    Config.blocks.clear();
                    Config.changed();
                    c.getSource().sendFeedback(Component.literal("Block list cleared."));
                    return 1;
                }))
                .then(literal("radius")
                        .then(argument("n", IntegerArgumentType.integer(4, 128)).executes(c -> {
                            Config.radius = IntegerArgumentType.getInteger(c, "n");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("ESP radius: " + Config.radius));
                            return 1;
                        }))));

        d.register(literal("spectre")
                .then(literal("list").executes(c -> {
                    for (Module m : ModuleManager.all()) {
                        c.getSource().sendFeedback(Component.literal(
                                (m.isEnabled() ? "[ON]  " : "[OFF] ") + m.name + " - " + m.description));
                    }
                    return 1;
                }))
                .then(literal("toggle")
                        .then(argument("module", StringArgumentType.greedyString()).suggests(MODULE_NAMES)
                                .executes(c -> {
                                    Module m = ModuleManager.find(StringArgumentType.getString(c, "module"));
                                    if (m == null) {
                                        c.getSource().sendError(Component.literal("Unknown module. Try /spectre list"));
                                        return 0;
                                    }
                                    m.toggle(c.getSource().getClient());
                                    return 1;
                                })))
                .then(literal("speed")
                        .then(argument("v", DoubleArgumentType.doubleArg(0.05, 3.0)).executes(c -> {
                            Config.speed = DoubleArgumentType.getDouble(c, "v");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Speed: " + Config.speed));
                            return 1;
                        })))
                .then(literal("range")
                        .then(argument("v", DoubleArgumentType.doubleArg(1.0, 6.0)).executes(c -> {
                            Config.auraRange = DoubleArgumentType.getDouble(c, "v");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Combat range: " + Config.auraRange));
                            return 1;
                        })))
                .then(literal("aimspeed")
                        .then(argument("v", DoubleArgumentType.doubleArg(0.5, 60.0)).executes(c -> {
                            Config.aimSpeed = (float) DoubleArgumentType.getDouble(c, "v");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Aim speed: " + Config.aimSpeed));
                            return 1;
                        })))
                .then(literal("friend")
                        .then(literal("add").then(argument("name", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            Config.friends.add(n.toLowerCase());
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Friend added: " + n));
                            return 1;
                        })))
                        .then(literal("remove").then(argument("name", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            Config.friends.remove(n.toLowerCase());
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Friend removed: " + n));
                            return 1;
                        })))
                        .then(literal("list").executes(c -> {
                            c.getSource().sendFeedback(Component.literal("Friends: " + String.join(", ", Config.friends)));
                            return 1;
                        })))
                .then(literal("jumpboost")
                        .then(argument("v", DoubleArgumentType.doubleArg(0.42, 3.0)).executes(c -> {
                            Config.jumpBoost = DoubleArgumentType.getDouble(c, "v");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("HighJump boost: " + Config.jumpBoost));
                            return 1;
                        })))
                .then(literal("cps")
                        .then(argument("n", IntegerArgumentType.integer(1, 20)).executes(c -> {
                            Config.cps = IntegerArgumentType.getInteger(c, "n");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("AutoClicker CPS: " + Config.cps));
                            return 1;
                        })))
                .then(literal("flyspeed")
                        .then(argument("v", DoubleArgumentType.doubleArg(0.01, 1.0)).executes(c -> {
                            Config.flySpeed = (float) DoubleArgumentType.getDouble(c, "v");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Fly speed: " + Config.flySpeed));
                            return 1;
                        }))));

        d.register(literal("wp")
                .then(literal("add")
                        .then(argument("name", StringArgumentType.greedyString()).executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            if (!Waypoints.add(c.getSource().getClient(), n)) {
                                c.getSource().sendError(Component.literal("Could not save that waypoint."));
                                return 0;
                            }
                            c.getSource().sendFeedback(Component.literal("Waypoint saved: " + n.trim()));
                            return 1;
                        })))
                .then(literal("remove")
                        .then(argument("name", StringArgumentType.greedyString()).executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            if (!Waypoints.remove(n)) {
                                c.getSource().sendError(Component.literal("No waypoint named " + n));
                                return 0;
                            }
                            c.getSource().sendFeedback(Component.literal("Removed " + n.trim()));
                            return 1;
                        })))
                .then(literal("list").executes(c -> {
                    var mc = c.getSource().getClient();
                    for (Waypoints.Wp w : Waypoints.all()) {
                        String dist = "";
                        if (mc.player != null && w.dim().equals(Waypoints.dim(mc))) {
                            dist = String.format(" - %.0f blocks", Math.hypot(mc.player.getX() - w.x(), mc.player.getZ() - w.z()));
                        }
                        c.getSource().sendFeedback(Component.literal(w.name() + ": " + w.x() + " " + w.y() + " "
                                + w.z() + " (" + w.dim() + ")" + dist));
                    }
                    return 1;
                })));

        d.register(literal("freecam")
                .executes(c -> {
                    Freecam.toggle(c.getSource().getClient());
                    return 1;
                })
                .then(literal("speed")
                        .then(argument("v", DoubleArgumentType.doubleArg(0.05, 5.0)).executes(c -> {
                            Config.freecamSpeed = DoubleArgumentType.getDouble(c, "v");
                            Config.changed();
                            c.getSource().sendFeedback(Component.literal("Freecam speed: " + Config.freecamSpeed));
                            return 1;
                        }))));
    }

    private static int add(FabricClientCommandSource src, String raw) {
        Identifier id = Identifier.tryParse(raw.trim());
        if (id == null || BuiltInRegistries.BLOCK.getOptional(id).isEmpty()) {
            src.sendError(Component.literal("Unknown block: " + raw));
            return 0;
        }
        Config.blocks.add(id.toString());
        Config.changed();
        src.sendFeedback(Component.literal("Added " + id));
        return 1;
    }

    private static int remove(FabricClientCommandSource src, String raw) {
        Identifier id = Identifier.tryParse(raw.trim());
        if (id == null || !Config.blocks.remove(id.toString())) {
            src.sendError(Component.literal("Not in the list: " + raw));
            return 0;
        }
        Config.changed();
        src.sendFeedback(Component.literal("Removed " + id));
        return 1;
    }
}
