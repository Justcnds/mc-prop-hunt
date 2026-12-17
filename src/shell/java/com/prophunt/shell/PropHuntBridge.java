package com.prophunt.shell;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_1922;
import net.minecraft.class_1937;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_2540;
import net.minecraft.class_265;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_3965;
import net.minecraft.class_4184;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_742;
import net.minecraft.class_743;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Central static bridge residing in KnotClassLoader.
 * Holds the currently mounted HotEngine instance and static registry handles.
 */
public final class PropHuntBridge {
    public static final String MOD_ID = "prophunt";
    public static final class_2960 C2S_CHANNEL = new class_2960(MOD_ID, "c2s");
    public static final class_2960 S2C_CHANNEL = new class_2960(MOD_ID, "s2c");

    public static class_1792 SELECTION_WAND;

    public static class_304 KEY_CONFIRM_MORPH;
    public static class_304 KEY_TOGGLE_LOCK;
    public static class_304 KEY_TOGGLE_GHOST;
    public static class_304 KEY_UNMORPH;
    public static class_304 KEY_CYCLE_PRESET;

    public static volatile MinecraftServer LAST_SERVER;
    private static volatile HotEngine ENGINE;
    private static volatile ChildFirstHotLoader ACTIVE_LOADER;
    private static volatile String LAST_HOT_JAR_PATH;

    private PropHuntBridge() {}

    public static HotEngine getEngine() {
        return ENGINE;
    }

    public static String getLastHotJarPath() {
        return LAST_HOT_JAR_PATH;
    }

    public static synchronized boolean loadHotJar(String jarPath, String reason) {
        if (jarPath == null || jarPath.isBlank()) {
            return false;
        }
        File srcFile = new File(jarPath);
        if (!srcFile.isFile()) {
            System.err.println("[PropHunt] Hot JAR not found: " + jarPath);
            return false;
        }
        try {
            // Copy to a unique temp JAR so Windows never locks the source hot.jar
            Path tempDir = Path.of(System.getProperty("java.io.tmpdir"), "prophunt-hot-cache");
            Files.createDirectories(tempDir);
            Path tempJar = tempDir.resolve("hot-" + System.currentTimeMillis() + ".jar");
            Files.copy(srcFile.toPath(), tempJar, StandardCopyOption.REPLACE_EXISTING);

            HotEngine prev = ENGINE;
            ChildFirstHotLoader prevLoader = ACTIVE_LOADER;

            ClassLoader knotLoader = PropHuntBridge.class.getClassLoader();
            ChildFirstHotLoader nextLoader = new ChildFirstHotLoader(new URL[]{tempJar.toUri().toURL()}, knotLoader);
            Class<?> implClass = Class.forName("com.prophunt.hot.HotEngineImpl", true, nextLoader);
            HotEngine nextEngine = (HotEngine) implClass.getDeclaredConstructor().newInstance();

            if (prev != null) {
                try {
                    prev.shutdown();
                } catch (Throwable t) {
                    t.printStackTrace(System.err);
                }
            }
            if (prevLoader != null) {
                try {
                    prevLoader.close();
                } catch (IOException ignored) {}
            }

            ENGINE = nextEngine;
            ACTIVE_LOADER = nextLoader;
            LAST_HOT_JAR_PATH = srcFile.getAbsolutePath();
            nextEngine.init(reason);
            System.out.println("[PropHunt] Mounted HotEngine (" + reason + ") from " + srcFile.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            System.err.println("[PropHunt] Failed to load hot JAR " + jarPath + ": " + t);
            t.printStackTrace(System.err);
            return false;
        }
    }

    public static void onServerTick(MinecraftServer server) {
        LAST_SERVER = server;
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onServerTick(server);
    }

    public static void onClientTick() {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onClientTick();
    }

    public static void onWorldRenderAfterEntities(WorldRenderContext ctx) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onClientWorldRenderAfterEntities(ctx);
    }

    public static void onHudRender(class_332 drawContext, float tickDelta) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onClientHudRender(drawContext, tickDelta);
    }

    public static void onServerReceiveC2S(MinecraftServer server, class_3222 player, class_2540 buf) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onServerReceiveC2S(server, player, buf);
    }

    public static void onClientReceiveS2C(class_2540 buf) {
        HotEngine e = ENGINE;
        if (e != null) e.onClientReceiveS2C(buf);
    }

    public static int onCommand(CommandContext<class_2168> ctx, String rawArgs) {
        HotEngine e = ENGINE;
        return e != null ? e.onCommand(ctx, rawArgs) : 0;
    }

    public static class_1269 onAttackBlock(class_1657 player, class_1937 world, class_1268 hand, class_2338 pos, class_2350 dir) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return class_1269.field_5811;
        HotEngine e = ENGINE;
        return e != null ? e.onAttackBlock(player, world, hand, pos, dir) : class_1269.field_5811;
    }

    public static class_1269 onUseBlock(class_1657 player, class_1937 world, class_1268 hand, class_3965 hit) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return class_1269.field_5811;
        HotEngine e = ENGINE;
        return e != null ? e.onUseBlock(player, world, hand, hit) : class_1269.field_5811;
    }

    public static void onPlayerDisconnect(class_3222 player) {
        HotEngine e = ENGINE;
        if (e != null) e.onPlayerDisconnect(player);
    }

    public static void onPlayerDeath(class_3222 player) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onPlayerDeath(player);
    }

    public static boolean onRenderPlayer(class_742 player, float yaw, float tickDelta, class_4587 matrices, class_4597 consumers, int light) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return false;
        HotEngine e = ENGINE;
        return e != null && e.onRenderPlayer(player, yaw, tickDelta, matrices, consumers, light);
    }

    public static void onCameraUpdate(class_4184 camera, class_1922 area, class_1297 focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onCameraUpdate(camera, area, focusedEntity, thirdPerson, inverseView, tickDelta);
    }

    public static void onKeyboardInputTick(class_743 input, boolean slowDown, float slowDownFactor) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return;
        HotEngine e = ENGINE;
        if (e != null) e.onKeyboardInputTick(input, slowDown, slowDownFactor);
    }

    public static boolean onClientDoAttack() {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return false;
        HotEngine e = ENGINE;
        return e != null && e.onClientDoAttack();
    }

    public static boolean onClientDoItemUse() {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return false;
        HotEngine e = ENGINE;
        return e != null && e.onClientDoItemUse();
    }

    public static List<class_265> appendDisguiseCollisions(class_1937 world, class_1297 entity, class_238 box, List<class_265> base) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return base;
        HotEngine e = ENGINE;
        return e != null ? e.appendDisguiseCollisions(world, entity, box, base) : base;
    }

    public static boolean shouldSuppressSprintingParticles(class_1297 entity) {
        if (!PropHuntHubCompat.isEnabled(MOD_ID)) return false;
        HotEngine e = ENGINE;
        return e != null && e.shouldSuppressSprintingParticles(entity);
    }

    public static final class ChildFirstHotLoader extends URLClassLoader {
        private final ClassLoader platformLoader = ClassLoader.getPlatformClassLoader();
        private final ClassLoader systemLoader = ClassLoader.getSystemClassLoader();

        ChildFirstHotLoader(URL[] urls, ClassLoader parent) {
            super("PropHuntHotLoader", urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c != null) {
                    if (resolve) resolveClass(c);
                    return c;
                }

                if (name.startsWith("com.prophunt.hot.")) {
                    try {
                        c = findClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }

                ClassLoader parent = getParent();
                if (parent != null) {
                    try {
                        c = parent.loadClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }

                try {
                    c = findClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}

                try {
                    c = platformLoader.loadClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}

                c = systemLoader.loadClass(name);
                if (resolve) resolveClass(c);
                return c;
            }
        }
    }
}
