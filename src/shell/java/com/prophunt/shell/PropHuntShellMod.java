package com.prophunt.shell;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_2168;
import net.minecraft.class_2170;
import net.minecraft.class_2378;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3675;
import net.minecraft.class_7923;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

public class PropHuntShellMod implements ModInitializer, ClientModInitializer {
    private static volatile boolean mainInitialized = false;
    private static volatile boolean clientInitialized = false;

    @Override
    public void onInitialize() {
        if (mainInitialized) return;
        mainInitialized = true;

        PropHuntBridge.SELECTION_WAND = class_2378.method_10230(
                class_7923.field_41178,
                new class_2960(PropHuntBridge.MOD_ID, "selection_wand"),
                new SelectionWandItem(new class_1792.class_1793().method_7889(1))
        );

        PropHuntHubCompat.registerMain(() -> List.of(new class_1799(PropHuntBridge.SELECTION_WAND)));

        ServerPlayNetworking.registerGlobalReceiver(PropHuntBridge.C2S_CHANNEL, (server, player, handler, buf, responseSender) -> {
            class_2540 copy = PacketByteBufs.copy(buf);
            server.execute(() -> PropHuntBridge.onServerReceiveC2S(server, player, copy));
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            registerRootCommand(dispatcher, "ph");
            registerRootCommand(dispatcher, "prophunt");
        });

        AttackBlockCallback.EVENT.register(PropHuntBridge::onAttackBlock);
        UseBlockCallback.EVENT.register(PropHuntBridge::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(PropHuntBridge::onServerTick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler != null && handler.field_14140 != null) {
                PropHuntBridge.onPlayerDisconnect(handler.field_14140);
            }
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof class_3222 serverPlayer) {
                PropHuntBridge.onPlayerDeath(serverPlayer);
            }
        });

        ensureHotEngineLoaded("shell-main-init");
    }

    @Override
    public void onInitializeClient() {
        if (clientInitialized) return;
        clientInitialized = true;

        PropHuntBridge.KEY_CONFIRM_MORPH = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.prophunt.confirm_morph",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_G,
                "category.prophunt"
        ));
        PropHuntBridge.KEY_TOGGLE_LOCK = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.prophunt.toggle_lock",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_H,
                "category.prophunt"
        ));
        PropHuntBridge.KEY_TOGGLE_GHOST = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.prophunt.toggle_ghost",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_V,
                "category.prophunt"
        ));
        PropHuntBridge.KEY_UNMORPH = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.prophunt.unmorph",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_R,
                "category.prophunt"
        ));
        PropHuntBridge.KEY_CYCLE_PRESET = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.prophunt.cycle_preset",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_P,
                "category.prophunt"
        ));

        PropHuntHubCompat.registerClient();

        ClientPlayNetworking.registerGlobalReceiver(PropHuntBridge.S2C_CHANNEL, (client, handler, buf, responseSender) -> {
            class_2540 copy = PacketByteBufs.copy(buf);
            client.execute(() -> PropHuntBridge.onClientReceiveS2C(copy));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> PropHuntBridge.onClientTick());
        WorldRenderEvents.AFTER_ENTITIES.register(PropHuntBridge::onWorldRenderAfterEntities);
        HudRenderCallback.EVENT.register(PropHuntBridge::onHudRender);

        ensureHotEngineLoaded("shell-client-init");
    }

    private static void registerRootCommand(com.mojang.brigadier.CommandDispatcher<class_2168> dispatcher, String name) {
        LiteralArgumentBuilder<class_2168> root = class_2170.method_9247(name)
                .executes(ctx -> PropHuntBridge.onCommand(ctx, ""))
                .then(class_2170.method_9247("wand")
                        .executes(ctx -> PropHuntBridge.onCommand(ctx, "wand")))
                .then(class_2170.method_9247("reload")
                        .executes(ctx -> reloadHotCommand(ctx)))
                .then(class_2170.method_9244("args", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "args");
                            if ("reload".equalsIgnoreCase(raw.trim())) {
                                return reloadHotCommand(ctx);
                            }
                            return PropHuntBridge.onCommand(ctx, raw);
                        }));
        dispatcher.register(root);
    }

    private static int reloadHotCommand(com.mojang.brigadier.context.CommandContext<class_2168> ctx) {
        String path = resolveHotJarPath();
        if (path == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[PropHunt] 找不到热加载 JAR，请先运行 build-hot.ps1"));
            return 0;
        }
        boolean ok = PropHuntBridge.loadHotJar(path, "command:/ph reload");
        if (ok) {
            ctx.getSource().method_9226(() -> class_2561.method_43470("§a[PropHunt] 热加载成功！(" + new File(path).getName() + ")"), false);
            return 1;
        } else {
            ctx.getSource().method_9213(class_2561.method_43470("§c[PropHunt] 热加载失败，请查看控制台日志"));
            return 0;
        }
    }

    private static synchronized void ensureHotEngineLoaded(String reason) {
        if (PropHuntBridge.getEngine() != null) return;
        String path = resolveHotJarPath();
        if (path != null) {
            PropHuntBridge.loadHotJar(path, reason);
        } else {
            System.err.println("[PropHunt] No hot.jar found during " + reason);
        }
    }

    private static String resolveHotJarPath() {
        String existing = PropHuntBridge.getLastHotJarPath();
        if (existing != null && new File(existing).isFile()) {
            return existing;
        }
        String devPath = "E:\\cursorProject\\mc-prop-hunt\\build\\libs\\mc-prop-hunt-hot.jar";
        if (new File(devPath).isFile()) {
            return devPath;
        }
        Path cfgJar = FabricLoader.getInstance().getConfigDir().resolve("mc-prop-hunt").resolve("hot.jar");
        if (cfgJar.toFile().isFile()) {
            return cfgJar.toAbsolutePath().toString();
        }
        return null;
    }
}
