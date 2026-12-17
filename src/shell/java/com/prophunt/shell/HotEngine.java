package com.prophunt.shell;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1922;
import net.minecraft.class_1937;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_2540;
import net.minecraft.class_265;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_3965;
import net.minecraft.class_4184;
import net.minecraft.class_437;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_742;
import net.minecraft.class_743;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/**
 * Interface shared between the static Fabric shell (loaded once at boot)
 * and the hot-reloaded gameplay engine (loaded via ChildFirstHotLoader).
 */
public interface HotEngine {
    void init(String reason);

    void shutdown();

    default void onServerTick(MinecraftServer server) {}

    default void onClientTick() {}

    default void onClientWorldRenderAfterEntities(WorldRenderContext ctx) {}

    default void onClientHudRender(class_332 drawContext, float tickDelta) {}

    default void onServerReceiveC2S(MinecraftServer server, class_3222 player, class_2540 buf) {}

    default void onClientReceiveS2C(class_2540 buf) {}

    default int onCommand(CommandContext<class_2168> ctx, String rawArgs) {
        return 0;
    }

    default class_1269 onAttackBlock(class_1657 player, class_1937 world, class_1268 hand, class_2338 pos, class_2350 dir) {
        return class_1269.field_5811; // PASS
    }

    default class_1269 onUseBlock(class_1657 player, class_1937 world, class_1268 hand, class_3965 hit) {
        return class_1269.field_5811; // PASS
    }

    default void onPlayerDisconnect(class_3222 player) {}

    default void onPlayerDeath(class_3222 player) {}

    default boolean onRenderPlayer(class_742 player, float yaw, float tickDelta, class_4587 matrices, class_4597 consumers, int light) {
        return false;
    }

    default void onCameraUpdate(class_4184 camera, class_1922 area, class_1297 focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta) {}

    default void onKeyboardInputTick(class_743 input, boolean slowDown, float slowDownFactor) {}

    default boolean onClientDoAttack() {
        return false;
    }

    default boolean onClientDoItemUse() {
        return false;
    }

    default List<class_265> appendDisguiseCollisions(class_1937 world, class_1297 entity, class_238 box, List<class_265> base) {
        return base;
    }

    default boolean shouldSuppressSprintingParticles(class_1297 entity) {
        return false;
    }

    default class_437 createConfigScreen(class_437 parent) {
        return null;
    }

    default void forceCleanupOnDisable(MinecraftServer server) {}
}
