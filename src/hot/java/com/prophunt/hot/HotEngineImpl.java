package com.prophunt.hot;

import com.mojang.brigadier.context.CommandContext;
import com.prophunt.shell.HotEngine;
import com.prophunt.shell.PropHuntBridge;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1922;
import net.minecraft.class_1937;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2487;
import net.minecraft.class_2499;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2586;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_3675;
import net.minecraft.class_3829;
import net.minecraft.class_3965;
import net.minecraft.class_4184;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_742;
import net.minecraft.class_743;
import net.minecraft.class_7923;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hot-reloadable core engine for Interactive Prop Hunt.
 * Preserves active disguises, selections, and presets across JVM hot-reloads.
 */
public class HotEngineImpl implements HotEngine {
    private static final String HOT_STATE_PROP = "prophunt.hotStateNbt";

    private PropHuntConfig config;
    private final MatchManager matchManager = new MatchManager();

    // Server-side state
    private final Map<UUID, DisguiseInstance> serverDisguises = new ConcurrentHashMap<>();
    private final Map<UUID, class_2338> serverPos1 = new ConcurrentHashMap<>();
    private final Map<UUID, class_2338> serverPos2 = new ConcurrentHashMap<>();
    private final Map<UUID, List<DisguiseBlueprint>> serverPresets = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> serverPresetCursor = new ConcurrentHashMap<>();

    // Client-side state
    private final Map<UUID, DisguiseInstance> clientDisguises = new ConcurrentHashMap<>();
    private class_2338 clientPos1 = null;
    private class_2338 clientPos2 = null;
    private final GhostFreecamController ghostCam = new GhostFreecamController();
    private final ThirdPersonZoomController thirdPersonZoom = new ThirdPersonZoomController();
    private String clientMatchBanner = "";
    private DisguiseInstance targetedDisguise = null;
    private DisguiseInstance.RaycastHit targetedHit = null;
    private boolean clientSyncRequested = false;
    private boolean mKeyWasDown = false;
    private net.minecraft.class_5498 preMorphPerspective = null;

    public ThirdPersonZoomController getThirdPersonZoom() {
        return thirdPersonZoom;
    }

    public PropHuntConfig getConfig() {
        return config;
    }

    public void triggerActionFromUi(String action) {
        class_310 client = class_310.method_1551();
        if ("toggle_morph".equals(action)) {
            if (client != null && client.field_1724 != null && clientDisguises.containsKey(client.field_1724.method_5667())) {
                ghostCam.exit(client);
                action = "unmorph";
            } else {
                action = "confirm_morph";
            }
        }
        if ("toggle_ghost".equals(action)) {
            toggleGhostFromClient(client);
            return;
        }
        if ("unmorph".equals(action) && client != null) {
            ghostCam.exit(client);
        }
        class_2487 tag = new class_2487();
        tag.method_10582("op", action);
        sendC2S(tag);
    }

    public void syncRuleFromUi(String key, String value) {
        if (config != null) config.save();
        class_2487 tag = new class_2487();
        tag.method_10582("op", "set_rule");
        tag.method_10582("key", key);
        tag.method_10582("val", value);
        sendC2S(tag);
    }

    private void notifyPlayer(class_3222 player, String msg, boolean overlay) {
        if (player == null) return;
        if (config != null && config.hideAllPrompts) return;
        player.method_7353(class_2561.method_43470(msg), overlay);
    }

    @Override
    public void init(String reason) {
        this.config = PropHuntConfig.load();
        loadSavedPresetsFromDisk();
        restoreHotState();
        System.out.println("[PropHunt] HotEngineImpl initialized (" + reason + "), active server disguises=" + serverDisguises.size());

        // Broadcast current disguises to all online players if server is already running (hot-reload)
        MinecraftServer srv = PropHuntBridge.LAST_SERVER;
        if (srv != null) {
            srv.execute(() -> {
                for (class_3222 p : srv.method_3760().method_14571()) {
                    sendFullSyncTo(p);
                    notifyPlayer(p, "§a[PropHunt] 模组核心逻辑已热重载 (" + reason + ")", true);
                }
            });
        }
    }

    @Override
    public void shutdown() {
        saveHotState();
        thirdPersonZoom.uninstallScrollHook();
        if (ghostCam.active) {
            class_310 client = class_310.method_1551();
            if (client != null) {
                ghostCam.exit(client);
            }
        }
        System.out.println("[PropHunt] HotEngineImpl shutdown cleanly.");
    }

    // ==================== Server Tick & Events ====================

    @Override
    public void onServerTick(MinecraftServer server) {
        String banner = matchManager.tick(server);
        // Periodically or on change sync banner? Let's broadcast once every 10 ticks when match active
        if (!banner.isEmpty() && server.method_3788() % 10 == 0) {
            for (class_3222 p : server.method_3760().method_14571()) {
                class_2487 tag = new class_2487();
                tag.method_10582("op", "banner");
                tag.method_10582("text", banner);
                sendS2C(p, tag);
            }
        }

        for (DisguiseInstance d : new ArrayList<>(serverDisguises.values())) {
            class_3222 owner = server.method_3760().method_14602(d.playerId);
            if (owner == null) continue;
            if (!owner.method_5767()) {
                owner.method_5648(true); // keep invisible so vanilla shadow/armor stay hidden
            }
            if (config != null && config.hideWandWhileDisguised) {
                stashWandIfPresent(owner, d);
            }
            class_3218 world = owner.method_51469();
            d.carryPassengers(world, owner, null);
            boolean changed = VanillaBlockInteractor.tickButtonsAndWater(world, d, owner);
            if (changed) {
                broadcastDisguiseState(server, d);
            }
        }
    }

    @Override
    public void onPlayerDisconnect(class_3222 player) {
        UUID id = player.method_5667();
        DisguiseInstance removed = serverDisguises.remove(id);
        if (removed != null) {
            player.method_5648(false);
            removeInGameTools(player);
            restoreWandIfStashed(player, removed);
            restoreOriginalsIfNeeded(player.method_5682(), removed, player);
            broadcastRemoveDisguise(PropHuntBridge.LAST_SERVER, id);
        }
    }

    @Override
    public void onPlayerDeath(class_3222 player) {
        UUID id = player.method_5667();
        DisguiseInstance removed = serverDisguises.remove(id);
        if (removed != null) {
            player.method_5648(false);
            removeInGameTools(player);
            restoreWandIfStashed(player, removed);
            restoreOriginalsIfNeeded(player.method_5682(), removed, player);
            broadcastRemoveDisguise(player.method_5682(), id);
        }
    }

    // ==================== Client Tick & Keybinds ====================

    @Override
    public void onClientTick() {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null || client.field_1687 == null) {
            clientSyncRequested = false;
            clientDisguises.clear();
            return;
        }

        if (!clientSyncRequested && ClientPlayNetworking.canSend(PropHuntBridge.C2S_CHANNEL)) {
            clientSyncRequested = true;
            class_2487 req = new class_2487();
            req.method_10582("op", "request_sync");
            sendC2S(req);
        }

        updateCrosshairTarget(client);

        // Client-side mirror of relative carry physics + keep disguised players invisible (no player circle shadow)
        UUID selfId = client.field_1724.method_5667();
        DisguiseInstance localDisguise = clientDisguises.get(selfId);

        // Enforce 3rd-person view permanently while disguised (cannot switch back to 1st-person)
        if (localDisguise != null && client.field_1690 != null) {
            if (preMorphPerspective == null) {
                preMorphPerspective = client.field_1690.method_31044();
            }
            if (client.field_1690.method_31044() == net.minecraft.class_5498.field_26664) {
                client.field_1690.method_31043(net.minecraft.class_5498.field_26665);
            }
        } else if (localDisguise == null && preMorphPerspective != null && client.field_1690 != null) {
            client.field_1690.method_31043(preMorphPerspective);
            preMorphPerspective = null;
        }

        thirdPersonZoom.tick(client, localDisguise, ghostCam.active, config);
        for (DisguiseInstance d : clientDisguises.values()) {
            class_1657 owner = client.field_1687.method_18470(d.playerId);
            if (owner != null) {
                owner.method_5648(true);
                if (!d.playerId.equals(selfId)) {
                    d.carryPassengers(client.field_1687, owner, client.field_1724);
                }
            }
        }
        pruneSprintParticlesForDisguisedPlayers(client);

        // M key opens Total Control Menu
        long winHandle = client.method_22683().method_4490();
        boolean mDown = class_3675.method_15987(winHandle, GLFW.GLFW_KEY_M);
        if (mDown && !mKeyWasDown && client.field_1755 == null) {
            client.method_1507(new PropHuntMenuScreen(this));
        }
        mKeyWasDown = mDown;

        while (PropHuntBridge.KEY_CONFIRM_MORPH != null && PropHuntBridge.KEY_CONFIRM_MORPH.method_1436()) {
            if (clientDisguises.containsKey(selfId)) {
                ghostCam.exit(client);
                class_2487 tag = new class_2487();
                tag.method_10582("op", "unmorph");
                sendC2S(tag);
            } else {
                class_2487 tag = new class_2487();
                tag.method_10582("op", "confirm_morph");
                sendC2S(tag);
            }
        }

        // Clear unused H key presses safely
        while (PropHuntBridge.KEY_TOGGLE_LOCK != null && PropHuntBridge.KEY_TOGGLE_LOCK.method_1436()) {
            // removed in favor of Ghost Freecam [V]
        }

        while (PropHuntBridge.KEY_TOGGLE_GHOST != null && PropHuntBridge.KEY_TOGGLE_GHOST.method_1436()) {
            toggleGhostFromClient(client);
        }

        while (PropHuntBridge.KEY_UNMORPH != null && PropHuntBridge.KEY_UNMORPH.method_1436()) {
            ghostCam.exit(client);
            class_2487 tag = new class_2487();
            tag.method_10582("op", "unmorph");
            sendC2S(tag);
        }

        while (PropHuntBridge.KEY_CYCLE_PRESET != null && PropHuntBridge.KEY_CYCLE_PRESET.method_1436()) {
            class_2487 tag = new class_2487();
            tag.method_10582("op", "cycle_preset");
            sendC2S(tag);
        }
    }

    private void toggleGhostFromClient(class_310 client) {
        if (client == null || client.field_1724 == null) return;
        DisguiseInstance local = clientDisguises.get(client.field_1724.method_5667());
        if (local == null) {
            if (config == null || !config.hideAllPrompts) {
                client.field_1724.method_7353(class_2561.method_43470("§c[PropHunt] 请先变身后再开启灵魂出窍"), true);
            }
            return;
        }
        if (ghostCam.active) {
            ghostCam.exit(client);
            local.unlock();
        } else {
            boolean follow = config == null || config.followYawWhenUnlocked;
            local.followYaw = follow;
            float structYaw = follow ? client.field_1724.method_36454() : local.blueprint.captureYaw;
            if (config != null && config.snapGridOnGhost) {
                local.lockAt(client.field_1724.method_19538(), structYaw);
            } else {
                local.lockExact(client.field_1724.method_19538(), structYaw);
            }
            ghostCam.enter(client);
        }
        class_2487 tag = new class_2487();
        tag.method_10582("op", "set_ghost");
        tag.method_10556("ghost", ghostCam.active);
        sendC2S(tag);
    }

    private void updateCrosshairTarget(class_310 client) {
        targetedDisguise = null;
        targetedHit = null;
        if (client.field_1724 == null || client.field_1687 == null || clientDisguises.isEmpty()) return;

        double maxReach = 5.0;
        class_243 start = ghostCam.active ? ghostCam.ghostPos : client.field_1724.method_33571();
        class_243 look = client.field_1724.method_5828(1.0f);
        class_243 end = start.method_1019(look.method_1021(maxReach));

        double vanillaDist = maxReach;
        if (client.field_1765 != null && client.field_1765.method_17783() != class_239.class_240.field_1333) {
            vanillaDist = client.field_1765.method_17784().method_1022(start);
        }

        double bestDist = vanillaDist + 0.01;
        UUID selfId = client.field_1724.method_5667();

        for (DisguiseInstance d : clientDisguises.values()) {
            if (d.playerId.equals(selfId)) continue;
            class_1657 owner = client.field_1687.method_18470(d.playerId);
            if (owner == null) continue;
            DisguiseInstance.RaycastHit hit = d.raycast(client.field_1687, owner, start, end);
            if (hit != null && hit.distance < bestDist) {
                bestDist = hit.distance;
                targetedDisguise = d;
                targetedHit = hit;
            }
        }
    }

    // ==================== Client Mixins & Render ====================

    @Override
    public boolean onRenderPlayer(class_742 player, float yaw, float tickDelta, class_4587 matrices, class_4597 consumers, int light) {
        DisguiseInstance disguise = clientDisguises.get(player.method_5667());
        if (disguise == null) return false;
        boolean followYaw = config == null || config.followYawWhenUnlocked;
        return DisguiseRenderer.renderPlayerDisguise(player, disguise, yaw, tickDelta, matrices, consumers, light, followYaw);
    }

    @Override
    public void onClientWorldRenderAfterEntities(WorldRenderContext ctx) {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return;
        boolean hideAll = config != null && config.hideAllPrompts;
        boolean holdingWand = !hideAll && client.field_1724.method_6047().method_7909() == PropHuntBridge.SELECTION_WAND;
        DisguiseRenderer.renderSelectionBox(
                ctx,
                holdingWand ? clientPos1 : null,
                holdingWand ? clientPos2 : null,
                hideAll ? null : targetedDisguise,
                hideAll ? null : targetedHit
        );
    }

    @Override
    public void onClientHudRender(class_332 drawContext, float tickDelta) {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return;
        DisguiseInstance local = clientDisguises.get(client.field_1724.method_5667());
        boolean hideAll = config != null && config.hideAllPrompts;
        DisguiseRenderer.renderHud(drawContext, clientPos1, clientPos2, local, ghostCam.active, clientMatchBanner, hideAll);
    }

    @Override
    public void onCameraUpdate(class_4184 camera, class_1922 area, class_1297 focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta) {
        if (ghostCam.active) {
            ghostCam.onCameraUpdate(camera, focusedEntity, tickDelta);
            return;
        }
        class_310 client = class_310.method_1551();
        if (client != null && client.field_1724 != null) {
            DisguiseInstance local = clientDisguises.get(client.field_1724.method_5667());
            thirdPersonZoom.onCameraUpdate(camera, focusedEntity, thirdPerson, tickDelta, local, config);
        }
    }

    @Override
    public void onKeyboardInputTick(class_743 input, boolean slowDown, float slowDownFactor) {
        class_310 client = class_310.method_1551();
        ghostCam.onKeyboardInputTick(input, client, config != null ? config.ghostMaxDistance : 64.0);
    }

    // ==================== Click Interception (Wand + Disguise Hit/Interact) ====================

    @Override
    public boolean onClientDoAttack() {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return false;

        // 1. Holding Selection Wand -> Left-click sets Point 1 and resets Point 2
        if (client.field_1724.method_6047().method_7909() == PropHuntBridge.SELECTION_WAND) {
            class_2338 target = raycastBlockPos(client.field_1724, 32.0);
            if (target != null) {
                clientPos1 = target;
                clientPos2 = null;
                sendSelPoint("sel1", target);
                client.field_1724.method_6104(class_1268.field_5808);
            }
            return true; // cancel block breaking
        }

        // 2. Aiming at another player's Disguise -> Left-click attacks the disguised player!
        if (targetedDisguise != null && targetedHit != null) {
            client.field_1724.method_6104(class_1268.field_5808);
            class_2487 tag = new class_2487();
            tag.method_10582("op", "attack_disguise");
        tag.method_25927("target", targetedDisguise.playerId);
            sendC2S(tag);
            return true;
        }
        return false;
    }

    @Override
    public boolean onClientDoItemUse() {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return false;

        // 0. Holding a PropHunt right-click action tool?
        String toolId = getPropHuntToolId(client.field_1724.method_6047());
        if (toolId == null) toolId = getPropHuntToolId(client.field_1724.method_6079());
        if (toolId != null) {
            executeToolActionClient(client, toolId);
            client.field_1724.method_6104(class_1268.field_5808);
            return true;
        }

        // 1. Holding Selection Wand -> Right-click sets Point 2, or expands selection box on subsequent right-clicks
        if (client.field_1724.method_6047().method_7909() == PropHuntBridge.SELECTION_WAND) {
            class_2338 target = raycastBlockPos(client.field_1724, 32.0);
            if (target != null) {
                if (clientPos1 == null) {
                    clientPos1 = target;
                    clientPos2 = null;
                    sendSelPoint("sel1", target);
                } else if (clientPos2 == null) {
                    clientPos2 = target;
                    sendSelPoint("sel2", target);
                } else {
                    int minX = Math.min(Math.min(clientPos1.method_10263(), clientPos2.method_10263()), target.method_10263());
                    int minY = Math.min(Math.min(clientPos1.method_10264(), clientPos2.method_10264()), target.method_10264());
                    int minZ = Math.min(Math.min(clientPos1.method_10260(), clientPos2.method_10260()), target.method_10260());
                    int maxX = Math.max(Math.max(clientPos1.method_10263(), clientPos2.method_10263()), target.method_10263());
                    int maxY = Math.max(Math.max(clientPos1.method_10264(), clientPos2.method_10264()), target.method_10264());
                    int maxZ = Math.max(Math.max(clientPos1.method_10260(), clientPos2.method_10260()), target.method_10260());
                    clientPos1 = new class_2338(minX, minY, minZ);
                    clientPos2 = new class_2338(maxX, maxY, maxZ);
                    class_2487 boxTag = new class_2487();
                    boxTag.method_10582("op", "sel_box");
                    boxTag.method_10569("x1", minX);
                    boxTag.method_10569("y1", minY);
                    boxTag.method_10569("z1", minZ);
                    boxTag.method_10569("x2", maxX);
                    boxTag.method_10569("y2", maxY);
                    boxTag.method_10569("z2", maxZ);
                    sendC2S(boxTag);
                }
                client.field_1724.method_6104(class_1268.field_5808);
            }
            return true;
        }

        // 2. Aiming at another player's Disguise -> Right-click runs strict vanilla block interaction!
        if (targetedDisguise != null && targetedHit != null) {
            client.field_1724.method_6104(class_1268.field_5808);
            class_2487 tag = new class_2487();
            tag.method_10582("op", "interact_disguise");
        tag.method_25927("target", targetedDisguise.playerId);
            tag.method_10569("dx", targetedHit.dx);
            tag.method_10569("dy", targetedHit.dy);
            tag.method_10569("dz", targetedHit.dz);
            tag.method_10549("hx", targetedHit.worldHitPos.field_1352);
            tag.method_10549("hy", targetedHit.worldHitPos.field_1351);
            tag.method_10549("hz", targetedHit.worldHitPos.field_1350);
            sendC2S(tag);
            return true;
        }
        return false;
    }

    @Override
    public class_1269 onAttackBlock(class_1657 player, class_1937 world, class_1268 hand, class_2338 pos, class_2350 dir) {
        if (player.method_6047().method_7909() == PropHuntBridge.SELECTION_WAND
                || getPropHuntToolId(player.method_6047()) != null) {
            return class_1269.field_5814; // FAIL -> never break blocks with wand or tools
        }
        return class_1269.field_5811;
    }

    @Override
    public class_1269 onUseBlock(class_1657 player, class_1937 world, class_1268 hand, class_3965 hit) {
        if (player.method_6047().method_7909() == PropHuntBridge.SELECTION_WAND
                || getPropHuntToolId(player.method_6047()) != null
                || getPropHuntToolId(player.method_6079()) != null) {
            return class_1269.field_5814;
        }
        return class_1269.field_5811;
    }

    private static String getPropHuntToolId(class_1799 stack) {
        if (stack == null || stack.method_7960()) return null;
        class_2487 nbt = stack.method_7969();
        if (nbt != null && nbt.method_10545("prophunt_tool")) {
            return nbt.method_10558("prophunt_tool");
        }
        return null;
    }

    private void executeToolActionClient(class_310 client, String toolId) {
        switch (toolId) {
            case "morph" -> {
                class_2487 tag = new class_2487();
                tag.method_10582("op", "confirm_morph");
                sendC2S(tag);
            }
            case "ghost" -> toggleGhostFromClient(client);
            case "preset" -> {
                class_2487 tag = new class_2487();
                tag.method_10582("op", "cycle_preset");
                sendC2S(tag);
            }
            case "unmorph" -> {
                ghostCam.exit(client);
                class_2487 tag = new class_2487();
                tag.method_10582("op", "unmorph");
                sendC2S(tag);
            }
        }
    }

    private static class_2338 raycastBlockPos(class_1657 player, double range) {
        class_239 hit = player.method_5745(range, 0.0f, true);
        if (hit instanceof class_3965 blockHit && hit.method_17783() == class_239.class_240.field_1332) {
            return blockHit.method_17777();
        }
        return null;
    }

    // ==================== Collision Injection ====================

    public boolean shouldSuppressSprintingParticles(class_1297 entity) {
        if (entity == null) return false;
        UUID id = entity.method_5667();
        return serverDisguises.containsKey(id) || clientDisguises.containsKey(id);
    }

    private java.lang.reflect.Field pmParticlesField;
    private java.lang.reflect.Field pmNewParticlesField;
    private java.lang.reflect.Field particleXField;
    private java.lang.reflect.Field particleYField;
    private java.lang.reflect.Field particleZField;
    private boolean particleReflectInit = false;

    @SuppressWarnings("unchecked")
    private void pruneSprintParticlesForDisguisedPlayers(class_310 client) {
        if (clientDisguises.isEmpty() || client.field_1713 == null || client.field_1687 == null) return;
        try {
            if (!particleReflectInit) {
                particleReflectInit = true;
                Class<?> pmCls = client.field_1713.getClass();
                pmParticlesField = pmCls.getDeclaredField("field_3830");
                pmParticlesField.setAccessible(true);
                pmNewParticlesField = pmCls.getDeclaredField("field_3836");
                pmNewParticlesField.setAccessible(true);
                Class<?> pCls = net.minecraft.class_703.class;
                particleXField = pCls.getDeclaredField("field_3874");
                particleXField.setAccessible(true);
                particleYField = pCls.getDeclaredField("field_3854");
                particleYField.setAccessible(true);
                particleZField = pCls.getDeclaredField("field_3871");
                particleZField.setAccessible(true);
            }

            List<class_1657> disguisedOwners = new ArrayList<>();
            for (UUID pid : clientDisguises.keySet()) {
                class_1657 p = client.field_1687.method_18470(pid);
                if (p != null && p.method_5624()) { // isSprinting
                    disguisedOwners.add(p);
                }
            }
            if (disguisedOwners.isEmpty()) return;

            java.util.function.Predicate<Object> shouldRemove = (obj) -> {
                if (!(obj instanceof net.minecraft.class_727)) return false; // BlockDustParticle
                try {
                    double px = particleXField.getDouble(obj);
                    double py = particleYField.getDouble(obj);
                    double pz = particleZField.getDouble(obj);
                    for (class_1657 owner : disguisedOwners) {
                        double dx = px - owner.method_23317();
                        double dy = py - owner.method_23318();
                        double dz = pz - owner.method_23321();
                        if ((dx * dx + dz * dz) <= 0.9 && Math.abs(dy) <= 0.65) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {}
                return false;
            };

            Object newQ = pmNewParticlesField.get(client.field_1713);
            if (newQ instanceof java.util.Collection<?> col) {
                col.removeIf(shouldRemove);
            }
            Object mapObj = pmParticlesField.get(client.field_1713);
            if (mapObj instanceof Map<?, ?> map) {
                for (Object q : map.values()) {
                    if (q instanceof java.util.Collection<?> col) {
                        col.removeIf(shouldRemove);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public List<class_265> appendDisguiseCollisions(class_1937 world, class_1297 entity, class_238 box, List<class_265> base) {
        Map<UUID, DisguiseInstance> map = world.field_9236 ? clientDisguises : serverDisguises;
        if (map.isEmpty()) return base;

        UUID entityId = entity != null ? entity.method_5667() : null;
        List<class_265> extra = null;
        for (DisguiseInstance d : map.values()) {
            if (entityId != null && d.playerId.equals(entityId)) continue; // Hider doesn't suffocate inside own building!
            class_1297 owner = null;
            if (!d.locked) {
                owner = world.method_18470(d.playerId);
                if (owner == null) continue;
            }
            List<class_265> shapes = d.collectCollisionShapes(world, owner, box);
            if (!shapes.isEmpty()) {
                if (extra == null) extra = new ArrayList<>(base);
                extra.addAll(shapes);
            }
        }
        return extra != null ? extra : base;
    }

    // ==================== Server Packet Handling ====================

    @Override
    public void onServerReceiveC2S(MinecraftServer server, class_3222 player, class_2540 buf) {
        class_2487 tag = buf.method_10798();
        if (tag == null) return;
        String op = tag.method_10558("op");
        UUID pid = player.method_5667();

        switch (op) {
            case "request_sync" -> sendFullSyncTo(player);
            case "sel1" -> {
                class_2338 p1 = new class_2338(tag.method_10550("x"), tag.method_10550("y"), tag.method_10550("z"));
                serverPos1.put(pid, p1);
                serverPos2.remove(pid);
                notifyPlayer(player, "§b[PropHunt] 已设起点: " + p1.method_10263() + ", " + p1.method_10264() + ", " + p1.method_10260(), true);
            }
            case "sel2" -> {
                class_2338 p2 = new class_2338(tag.method_10550("x"), tag.method_10550("y"), tag.method_10550("z"));
                serverPos2.put(pid, p2);
                class_2338 p1 = serverPos1.getOrDefault(pid, p2);
                int sx = Math.abs(p1.method_10263() - p2.method_10263()) + 1;
                int sy = Math.abs(p1.method_10264() - p2.method_10264()) + 1;
                int sz = Math.abs(p1.method_10260() - p2.method_10260()) + 1;
                notifyPlayer(player, "§6[PropHunt] 选区: " + sx + "x" + sy + "x" + sz + " (继续右键可继续扩大)", true);
            }
            case "sel_box" -> {
                class_2338 p1 = new class_2338(tag.method_10550("x1"), tag.method_10550("y1"), tag.method_10550("z1"));
                class_2338 p2 = new class_2338(tag.method_10550("x2"), tag.method_10550("y2"), tag.method_10550("z2"));
                serverPos1.put(pid, p1);
                serverPos2.put(pid, p2);
                int sx = Math.abs(p1.method_10263() - p2.method_10263()) + 1;
                int sy = Math.abs(p1.method_10264() - p2.method_10264()) + 1;
                int sz = Math.abs(p1.method_10260() - p2.method_10260()) + 1;
                notifyPlayer(player, "§a[PropHunt] 已扩大选区至: " + sx + "x" + sy + "x" + sz, true);
            }
            case "confirm_morph" -> handleConfirmMorph(server, player);
            case "give_wand" -> {
                class_1799 wand = new class_1799(PropHuntBridge.SELECTION_WAND);
                player.method_31548().method_7394(wand);
                notifyPlayer(player, "§a[PropHunt] 已发放选区魔杖", true);
            }
            case "set_rule" -> {
                String rKey = tag.method_10558("key");
                String rVal = tag.method_10558("val");
                applyRuleSetting(server, rKey, rVal);
                if ("itemToolsEnabled".equalsIgnoreCase(rKey)) {
                    if (Boolean.parseBoolean(rVal)) {
                        if (serverDisguises.containsKey(pid)) {
                            grantDisguisedTools(player);
                        }
                    } else {
                        removeInGameTools(player);
                    }
                }
            }
            case "set_ghost" -> {
                DisguiseInstance d = serverDisguises.get(pid);
                if (d == null) return;
                boolean ghost = tag.method_10577("ghost");
                boolean follow = config == null || config.followYawWhenUnlocked;
                d.followYaw = follow;
                if (ghost) {
                    if (!d.locked) {
                        d.savedGhostYaw = player.method_36454();
                        d.savedGhostPitch = player.method_36455();
                        float structYaw = follow ? player.method_36454() : d.blueprint.captureYaw;
                        if (config != null && config.snapGridOnGhost) {
                            d.lockAt(player.method_19538(), structYaw);
                            player.method_33574(new class_243(
                                    d.lockedOrigin.method_10263() + 0.5,
                                    d.lockedOrigin.method_10264(),
                                    d.lockedOrigin.method_10260() + 0.5
                            ));
                        } else {
                            // Keep exact structure angle (0° if followYaw=false, or tilted player yaw if followYaw=true)
                            d.lockExact(player.method_19538(), structYaw);
                        }
                    }
                } else {
                    // Restore player's exact pre-ghost camera yaw & pitch on server BEFORE unlocking
                    player.method_14251(
                            player.method_51469(),
                            player.method_23317(),
                            player.method_23318(),
                            player.method_23321(),
                            d.savedGhostYaw,
                            d.savedGhostPitch
                    );
                    d.unlock();
                }
                d.ghostFreecam = ghost;
                broadcastDisguiseState(server, d);
                notifyPlayer(player, ghost ? "§d[PropHunt] 进入灵魂出窍模式（保持原位置与朝向）" : "§a[PropHunt] 已回到伪装本体（视角已对齐，方块零抖动）", true);
            }
            case "unmorph" -> {
                DisguiseInstance removed = serverDisguises.remove(pid);
                if (removed != null) {
                    player.method_5648(false);
                    removeInGameTools(player);
                    restoreWandIfStashed(player, removed);
                    restoreOriginalsIfNeeded(server, removed, player);
                    broadcastRemoveDisguise(server, pid);
                    notifyPlayer(player, "§7[PropHunt] 已还原为人形（原建筑已复原）", true);
                }
            }
            case "cycle_preset" -> handleCyclePreset(server, player);
            case "attack_disguise" -> {
                UUID targetId = tag.method_25926("target");
                class_3222 hider = server.method_3760().method_14602(targetId);
                if (hider != null && hider != player && serverDisguises.containsKey(targetId)) {
                    DisguiseInstance d = serverDisguises.get(targetId);
                    class_243 anchor = d.getEffectiveAnchorPos(hider.method_19538());
                    if (player.method_19538().method_1022(anchor) <= 16.0) {
                        player.method_7324(hider); // 100% vanilla Steve damage, knockback, i-frames, hurtTime, particles!
                    }
                }
            }
            case "interact_disguise" -> {
                UUID targetId = tag.method_25926("target");
                DisguiseInstance d = serverDisguises.get(targetId);
                if (d == null) return;
                int dx = tag.method_10550("dx");
                int dy = tag.method_10550("dy");
                int dz = tag.method_10550("dz");
                class_243 hitPos = new class_243(tag.method_10574("hx"), tag.method_10574("hy"), tag.method_10574("hz"));
                boolean mutated = VanillaBlockInteractor.interact(player, player.method_51469(), d, dx, dy, dz, hitPos);
                if (mutated) {
                    broadcastDisguiseState(server, d);
                }
            }
        }
    }

    private void handleConfirmMorph(MinecraftServer server, class_3222 player) {
        UUID pid = player.method_5667();
        class_2338 p1 = serverPos1.get(pid);
        class_2338 p2 = serverPos2.get(pid);
        if (p1 == null && p2 == null) {
            player.method_7353(class_2561.method_43470("§c[PropHunt] 请先用选区魔杖左键/右键框选目标！"), false);
            return;
        }
        if (p1 == null) p1 = p2;
        if (p2 == null) p2 = p1;

        class_3218 world = player.method_51469();
        String id = "preset_" + System.currentTimeMillis();
        DisguiseBlueprint bp = DisguiseBlueprint.captureFromWorld(
                world, p1, p2, player.method_36454(),
                config != null ? config.maxSelectionBlocks : 4096,
                id
        );
        if (bp == null) {
            player.method_7353(class_2561.method_43470("§c[PropHunt] 选区无效或全为空气/超过最大方块上限(" + (config != null ? config.maxSelectionBlocks : 4096) + ")"), false);
            return;
        }

        // If player is already disguised, restore their previous structure & wand first before taking over the new one!
        DisguiseInstance prev = serverDisguises.remove(pid);
        if (prev != null) {
            restoreWandIfStashed(player, prev);
            restoreOriginalsIfNeeded(server, prev, null);
        }

        // In-place takeover: remove original blocks if consumeOriginalBlocks is enabled
        boolean consumed = false;
        if (config == null || config.consumeOriginalBlocks) {
            consumed = true;
            class_2680 air = class_7923.field_41175.method_10223(new class_2960("minecraft", "air")).method_9564();
            class_2338.class_2339 cursor = new class_2338.class_2339();
            for (BlockEntry e : bp.blocks) {
                cursor.method_10103(bp.anchorWorldX + e.dx, bp.anchorWorldY + e.dy, bp.anchorWorldZ + e.dz);
                class_2586 be = world.method_8321(cursor);
                if (be != null) {
                    class_3829.method_16825(be); // clear chest/barrel items before removing so nothing spills!
                }
                world.method_8652(cursor, air, 18);
            }
        }

        // Snap player cleanly to the structure's anchor with ZERO displacement, ZERO velocity, and matching yaw
        player.method_18800(0.0, 0.0, 0.0);
        player.field_6007 = true; // velocityModified
        player.method_14251(
                world,
                bp.anchorWorldX + 0.5,
                bp.anchorWorldY,
                bp.anchorWorldZ + 0.5,
                bp.captureYaw,
                player.method_36455()
        );

        DisguiseInstance instance = new DisguiseInstance(pid, bp);
        instance.followYaw = config == null || config.followYawWhenUnlocked;
        instance.consumedOriginals = consumed;
        instance.sourceWorldKey = world.method_27983().method_29177().toString();
        if (config == null || config.hideWandWhileDisguised) {
            stashWandIfPresent(player, instance);
        }
        serverDisguises.put(pid, instance);
        player.method_5648(true);
        if (config != null && config.itemToolsEnabled) {
            grantDisguisedTools(player);
        }

        // Save into player presets
        List<DisguiseBlueprint> list = serverPresets.computeIfAbsent(pid, k -> new ArrayList<>());
        list.add(bp);
        serverPresetCursor.put(pid, list.size() - 1);
        savePresetToDisk(bp);

        // Clear selection box after morphing
        serverPos1.remove(pid);
        serverPos2.remove(pid);
        class_2487 clearSel = new class_2487();
        clearSel.method_10582("op", "clear_sel");
        sendS2C(player, clearSel);

        broadcastDisguiseFull(server, instance);
        notifyPlayer(player, "§a[PropHunt] 已原地变身为: §e" + bp.displayName, true);
    }

    private void handleCyclePreset(MinecraftServer server, class_3222 player) {
        UUID pid = player.method_5667();
        List<DisguiseBlueprint> list = serverPresets.get(pid);
        if (list == null || list.isEmpty()) {
            // Try fallback to global disk presets
            list = new ArrayList<>(globalDiskPresets.values());
        }
        if (list.isEmpty()) {
            notifyPlayer(player, "§c[PropHunt] 暂无已保存的预设，请先框选变身一次", true);
            return;
        }
        DisguiseInstance prev = serverDisguises.remove(pid);
        int carriedSlot = -1;
        int carriedCnt = 0;
        if (prev != null) {
            carriedSlot = prev.stashedWandSlot;
            carriedCnt = prev.stashedWandCount;
            restoreOriginalsIfNeeded(server, prev, null);
        }

        int idx = (serverPresetCursor.getOrDefault(pid, -1) + 1) % list.size();
        serverPresetCursor.put(pid, idx);
        DisguiseBlueprint chosen = list.get(idx);
        DisguiseBlueprint aligned = new DisguiseBlueprint(
                chosen.id, chosen.displayName,
                chosen.sizeX, chosen.sizeY, chosen.sizeZ,
                chosen.anchorWorldX, chosen.anchorWorldY, chosen.anchorWorldZ,
                player.method_36454(),
                chosen.blocks
        );
        DisguiseInstance instance = new DisguiseInstance(pid, aligned);
        instance.stashedWandSlot = carriedSlot;
        instance.stashedWandCount = carriedCnt;
        if (config == null || config.hideWandWhileDisguised) {
            stashWandIfPresent(player, instance);
        }
        serverDisguises.put(pid, instance);
        player.method_5648(true);
        if (config != null && config.itemToolsEnabled) {
            grantDisguisedTools(player);
        }
        broadcastDisguiseFull(server, instance);
        notifyPlayer(player, "§a[PropHunt] 已切换预设 (" + (idx + 1) + "/" + list.size() + "): §e" + aligned.displayName, true);
    }

    private void stashWandIfPresent(class_3222 player, DisguiseInstance inst) {
        if (player == null || inst == null || PropHuntBridge.SELECTION_WAND == null) return;
        var inv = player.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            class_1799 stack = inv.method_5438(i);
            if (!stack.method_7960() && stack.method_7909() == PropHuntBridge.SELECTION_WAND) {
                if (inst.stashedWandSlot < 0) inst.stashedWandSlot = i;
                inst.stashedWandCount += stack.method_7947();
                inv.method_5447(i, class_1799.field_8037);
            } else if ("morph".equals(getPropHuntToolId(stack))) {
                inst.stashedMorphTool = true;
                inv.method_5447(i, class_1799.field_8037);
            }
        }
    }

    private void restoreWandIfStashed(class_3222 player, DisguiseInstance inst) {
        if (player == null || inst == null || PropHuntBridge.SELECTION_WAND == null) return;
        var inv = player.method_31548();
        if (inst.stashedWandCount > 0) {
            class_1799 wand = new class_1799(PropHuntBridge.SELECTION_WAND, inst.stashedWandCount);
            if (inst.stashedWandSlot >= 0 && inst.stashedWandSlot < inv.method_5439() && inv.method_5438(inst.stashedWandSlot).method_7960()) {
                inv.method_5447(inst.stashedWandSlot, wand);
            } else {
                inv.method_7394(wand);
            }
            inst.stashedWandSlot = -1;
            inst.stashedWandCount = 0;
        }
        if (inst.stashedMorphTool && config != null && config.itemToolsEnabled && !hasTool(inv, "morph")) {
            inv.method_7394(createToolStack("morph", "minecraft:emerald", "§a§l确认原地变身 §7(右键使用)"));
        }
        inst.stashedMorphTool = false;
    }

    private void restoreOriginalsIfNeeded(MinecraftServer server, DisguiseInstance inst, class_3222 nudgedPlayer) {
        if (inst == null || !inst.consumedOriginals) return;
        if (config != null && !config.restoreOriginalBlocksOnUnmorph) return;
        if (server == null) return;

        class_3218 world = null;
        for (class_3218 w : server.method_3738()) {
            if (w.method_27983().method_29177().toString().equals(inst.sourceWorldKey)) {
                world = w;
                break;
            }
        }
        if (world == null) world = server.method_30002();
        if (world == null) return;

        class_2338.class_2339 cursor = new class_2338.class_2339();
        for (BlockEntry e : inst.blueprint.blocks) {
            cursor.method_10103(inst.blueprint.anchorWorldX + e.dx, inst.blueprint.anchorWorldY + e.dy, inst.blueprint.anchorWorldZ + e.dz);
            // Restore latest state if mutated (e.g. door opened/chest items edited), or original state
            long key = DisguiseBlueprint.packRel(e.dx, e.dy, e.dz);
            class_2680 restoreState = inst.liveStates.getOrDefault(key, e.state);
            world.method_8652(cursor, restoreState, 18); // NOTIFY_LISTENERS | FORCE_STATE (prevents half-doors/signs popping off)
            class_2487 beNbt = inst.liveBlockEntities.getOrDefault(key, e.blockEntityNbt);
            if (beNbt != null) {
                class_2586 be = world.method_8321(cursor);
                if (be != null) {
                    be.method_11014(beNbt);
                    be.method_5431();
                    world.method_8413(cursor, restoreState, restoreState, 3);
                }
            }
        }

        // Prevent the player from suffocating inside a restored solid 1x1 block if they didn't move away
        if (nudgedPlayer != null && nudgedPlayer.method_51469() == world) {
            class_2338 eyePos = class_2338.method_49637(nudgedPlayer.method_23317(), nudgedPlayer.method_23320(), nudgedPlayer.method_23321());
            class_2680 eyeState = world.method_8320(eyePos);
            if (eyeState.method_26228(world, eyePos)) { // isSuffocating
                double safeY = inst.blueprint.anchorWorldY + inst.blueprint.sizeY;
                nudgedPlayer.method_14251(world, nudgedPlayer.method_23317(), safeY, nudgedPlayer.method_23321(), nudgedPlayer.method_36454(), nudgedPlayer.method_36455());
            }
        }
    }

    // ==================== Client Packet Handling ====================

    @Override
    public void onClientReceiveS2C(class_2540 buf) {
        class_2487 tag = buf.method_10798();
        if (tag == null) return;
        String op = tag.method_10558("op");

        switch (op) {
            case "clear_sel" -> {
                clientPos1 = null;
                clientPos2 = null;
            }
            case "banner" -> clientMatchBanner = tag.method_10558("text");
            case "remove_disguise" -> {
                UUID pid = tag.method_25926("pid");
                clientDisguises.remove(pid);
                class_310 client = class_310.method_1551();
                if (client != null) {
                    if (client.field_1687 != null) {
                        class_1657 owner = client.field_1687.method_18470(pid);
                        if (owner != null) owner.method_5648(false);
                    }
                    if (client.field_1724 != null && pid.equals(client.field_1724.method_5667())) {
                        ghostCam.exit(client);
                        if (preMorphPerspective != null && client.field_1690 != null) {
                            client.field_1690.method_31043(preMorphPerspective);
                            preMorphPerspective = null;
                        }
                    }
                }
            }
            case "open_menu" -> {
                class_310 client = class_310.method_1551();
                if (client != null) {
                    client.method_1507(new PropHuntMenuScreen(this));
                }
            }
            case "sync_rule" -> {
                String rKey = tag.method_10558("key");
                String rVal = tag.method_10558("val");
                applyRuleLocal(rKey, rVal);
            }
            case "sync_disguise_full" -> {
                UUID pid = tag.method_25926("pid");
                DisguiseBlueprint bp = DisguiseBlueprint.fromNbt(tag.method_10562("bp"));
                DisguiseInstance inst = new DisguiseInstance(pid, bp);
                if (tag.method_10545("mut")) {
                    inst.applyMutableUpdates(tag.method_10562("mut"));
                }
                clientDisguises.put(pid, inst);

                class_310 client = class_310.method_1551();
                if (client != null && client.field_1724 != null && pid.equals(client.field_1724.method_5667())) {
                    // Immediately mirror consumed air blocks + snap anchor & zero velocity on client so pushOutOfBlocks NEVER nudges the player!
                    if (inst.consumedOriginals && client.field_1687 != null) {
                        class_2680 air = class_7923.field_41175.method_10223(new class_2960("minecraft", "air")).method_9564();
                        class_2338.class_2339 cursor = new class_2338.class_2339();
                        for (BlockEntry e : bp.blocks) {
                            cursor.method_10103(bp.anchorWorldX + e.dx, bp.anchorWorldY + e.dy, bp.anchorWorldZ + e.dz);
                            client.field_1687.method_8652(cursor, air, 18);
                        }
                    }
                    var lp = client.field_1724;
                    lp.method_18800(0.0, 0.0, 0.0);
                    lp.method_33574(new class_243(bp.anchorWorldX + 0.5, bp.anchorWorldY, bp.anchorWorldZ + 0.5));
                    lp.field_6014 = lp.method_23317();
                    lp.field_6036 = lp.method_23318();
                    lp.field_5969 = lp.method_23321();
                    lp.method_36456(bp.captureYaw);
                    lp.field_5982 = bp.captureYaw;
                    lp.field_6241 = bp.captureYaw;
                    lp.field_6259 = bp.captureYaw;
                    lp.field_6283 = bp.captureYaw;
                    lp.field_6220 = bp.captureYaw;

                    if (client.field_1690 != null) {
                        if (preMorphPerspective == null) {
                            preMorphPerspective = client.field_1690.method_31044();
                        }
                        if (client.field_1690.method_31044() == net.minecraft.class_5498.field_26664) {
                            client.field_1690.method_31043(net.minecraft.class_5498.field_26665);
                        }
                    }
                }
            }
            case "sync_disguise_state" -> {
                UUID pid = tag.method_25926("pid");
                DisguiseInstance inst = clientDisguises.get(pid);
                if (inst != null && tag.method_10545("mut")) {
                    inst.applyMutableUpdates(tag.method_10562("mut"));
                }
            }
            case "full_sync" -> {
                clientDisguises.clear();
                class_2499 list = tag.method_10554("list", 10);
                for (int i = 0; i < list.size(); i++) {
                    class_2487 item = list.method_10602(i);
                    UUID pid = item.method_25926("pid");
                    DisguiseBlueprint bp = DisguiseBlueprint.fromNbt(item.method_10562("bp"));
                    DisguiseInstance inst = new DisguiseInstance(pid, bp);
                    inst.applyMutableUpdates(item.method_10562("mut"));
                    clientDisguises.put(pid, inst);
                }
            }
        }
    }

    // ==================== Commands (/ph ...) ====================

    @Override
    public int onCommand(CommandContext<class_2168> ctx, String rawArgs) {
        class_2168 src = ctx.getSource();
        String trimmed = rawArgs == null ? "" : rawArgs.trim();
        String[] parts = trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
        String sub = parts.length > 0 ? parts[0].toLowerCase() : "help";

        try {
            class_3222 player = src.method_44023();
            switch (sub) {
                case "menu", "ui" -> {
                    if (player == null) return 0;
                    class_2487 tag = new class_2487();
                    tag.method_10582("op", "open_menu");
                    sendS2C(player, tag);
                    return 1;
                }
                case "hideui" -> {
                    config.hideAllPrompts = !config.hideAllPrompts;
                    applyRuleSetting(src.method_9211(), "hideAllPrompts", String.valueOf(config.hideAllPrompts));
                    if (!config.hideAllPrompts) {
                        src.method_9226(() -> class_2561.method_43470("§a[PropHunt] 已恢复显示模组提示与HUD"), false);
                    }
                    return 1;
                }
                case "tools" -> {
                    if (player == null) return 0;
                    config.itemToolsEnabled = !config.itemToolsEnabled;
                    applyRuleSetting(src.method_9211(), "itemToolsEnabled", String.valueOf(config.itemToolsEnabled));
                    if (config.itemToolsEnabled) {
                        if (serverDisguises.containsKey(player.method_5667())) {
                            grantDisguisedTools(player);
                        }
                    } else {
                        removeInGameTools(player);
                    }
                    if (!config.hideAllPrompts) {
                        src.method_9226(() -> class_2561.method_43470(config.itemToolsEnabled ? "§a[PropHunt] 已开启伪装右键工具（变身成方块后自动出现）" : "§7[PropHunt] 已关闭并清理伪装右键工具"), false);
                    }
                    return 1;
                }
                case "wand" -> {
                    if (player == null) return 0;
                    class_1799 wand = new class_1799(PropHuntBridge.SELECTION_WAND);
                    player.method_31548().method_7394(wand);
                    if (!config.hideAllPrompts) {
                        src.method_9226(() -> class_2561.method_43470("§a[PropHunt] 已发放选区魔杖（左键点1 / 右键点2 / 确认键原地变身）"), false);
                    }
                    return 1;
                }
                case "morph" -> {
                    if (player == null) return 0;
                    handleConfirmMorph(src.method_9211(), player);
                    return 1;
                }
                case "unmorph" -> {
                    if (player == null) return 0;
                    DisguiseInstance removed = serverDisguises.remove(player.method_5667());
                    if (removed != null) {
                        player.method_5648(false);
                        removeInGameTools(player);
                        restoreWandIfStashed(player, removed);
                        restoreOriginalsIfNeeded(src.method_9211(), removed, player);
                        broadcastRemoveDisguise(src.method_9211(), player.method_5667());
                    }
                    if (!config.hideAllPrompts) {
                        src.method_9226(() -> class_2561.method_43470("§7[PropHunt] 已还原人形（原建筑已复原）"), false);
                    }
                    return 1;
                }
                case "rule" -> {
                    if (parts.length < 3) {
                        src.method_9226(() -> class_2561.method_43470(
                                "§e[PropHunt] 当前规则:\n"
                                + "§7hideAllPrompts=" + config.hideAllPrompts
                                + ", hideWandWhileDisguised=" + config.hideWandWhileDisguised
                                + ", consumeOriginalBlocks=" + config.consumeOriginalBlocks
                                + ", restoreOriginalBlocksOnUnmorph=" + config.restoreOriginalBlocksOnUnmorph
                                + ", followYawWhenUnlocked=" + config.followYawWhenUnlocked
                                + ", maxSelectionBlocks=" + config.maxSelectionBlocks
                                + ", ghostMaxDistance=" + config.ghostMaxDistance), false);
                        return 1;
                    }
                    String key = parts[1];
                    String val = parts[2];
                    applyRuleSetting(src.method_9211(), key, val);
                    if (!config.hideAllPrompts) {
                        src.method_9226(() -> class_2561.method_43470("§a[PropHunt] 已更新规则: " + key + " = " + val), false);
                    }
                    return 1;
                }
                case "team" -> {
                    if (player == null || parts.length < 2) return 0;
                    matchManager.setTeam(player, parts[1]);
                    return 1;
                }
                case "start" -> {
                    int prep = parts.length >= 2 ? Integer.parseInt(parts[1]) : 20;
                    int hunt = parts.length >= 3 ? Integer.parseInt(parts[2]) : 180;
                    matchManager.start(src.method_9211(), prep, hunt, 180);
                    return 1;
                }
                case "stop" -> {
                    matchManager.stop(src.method_9211(), "对局已手动结束");
                    for (class_3222 p : src.method_9211().method_3760().method_14571()) {
                        class_2487 tag = new class_2487();
                        tag.method_10582("op", "banner");
                        tag.method_10582("text", "");
                        sendS2C(p, tag);
                    }
                    return 1;
                }
                default -> {
                    src.method_9226(() -> class_2561.method_43470(
                            "§6[PropHunt] 指令列表:\n"
                            + "§e/ph menu §7- 打开总控制菜单 (或按 M 键)\n"
                            + "§e/ph hideui §7- 一键开关隐藏全部提示与HUD\n"
                            + "§e/ph wand §7- 获取选区魔杖\n"
                            + "§e/ph morph §7- 原地变身为当前选区\n"
                            + "§e/ph unmorph §7- 还原人形\n"
                            + "§e/ph rule [键 值] §7- 查看或修改规则\n"
                            + "§e/ph team <hider|seeker|clear> §7- 切换阵营\n"
                            + "§e/ph start [准备秒] [总秒] §7- 开始简易对局\n"
                            + "§e/ph stop §7- 结束对局\n"
                            + "§e/ph reload §7- 热加载最新编译的逻辑"), false);
                    return 1;
                }
            }
        } catch (Throwable t) {
            src.method_9213(class_2561.method_43470("§c[PropHunt] 指令执行错误: " + t.getMessage()));
            return 0;
        }
    }

    private void applyRuleSetting(MinecraftServer server, String key, String val) {
        applyRuleLocal(key, val);
        config.save();
        if (server != null) {
            class_2487 tag = new class_2487();
            tag.method_10582("op", "sync_rule");
            tag.method_10582("key", key);
            tag.method_10582("val", val);
            for (class_3222 p : server.method_3760().method_14571()) {
                sendS2C(p, tag);
            }
            if ("followYawWhenUnlocked".equalsIgnoreCase(key)) {
                boolean follow = config.followYawWhenUnlocked;
                for (DisguiseInstance d : serverDisguises.values()) {
                    d.followYaw = follow;
                    broadcastDisguiseState(server, d);
                }
            }
        }
    }

    private void applyRuleLocal(String key, String val) {
        if (config == null || key == null) return;
        if ("consumeOriginalBlocks".equalsIgnoreCase(key)) config.consumeOriginalBlocks = Boolean.parseBoolean(val);
        else if ("restoreOriginalBlocksOnUnmorph".equalsIgnoreCase(key)) config.restoreOriginalBlocksOnUnmorph = Boolean.parseBoolean(val);
        else if ("hideAllPrompts".equalsIgnoreCase(key)) config.hideAllPrompts = Boolean.parseBoolean(val);
        else if ("hideWandWhileDisguised".equalsIgnoreCase(key)) config.hideWandWhileDisguised = Boolean.parseBoolean(val);
        else if ("followYawWhenUnlocked".equalsIgnoreCase(key)) config.followYawWhenUnlocked = Boolean.parseBoolean(val);
        else if ("snapGridOnGhost".equalsIgnoreCase(key)) config.snapGridOnGhost = Boolean.parseBoolean(val);
        else if ("autoThirdPersonZoom".equalsIgnoreCase(key)) config.autoThirdPersonZoom = Boolean.parseBoolean(val);
        else if ("thirdPersonIgnoreWalls".equalsIgnoreCase(key)) config.thirdPersonIgnoreWalls = Boolean.parseBoolean(val);
        else if ("itemToolsEnabled".equalsIgnoreCase(key)) config.itemToolsEnabled = Boolean.parseBoolean(val);
        else if ("maxSelectionBlocks".equalsIgnoreCase(key)) config.maxSelectionBlocks = Integer.parseInt(val);
        else if ("ghostMaxDistance".equalsIgnoreCase(key)) config.ghostMaxDistance = Double.parseDouble(val);
    }

    private void grantDisguisedTools(class_3222 player) {
        if (player == null) return;
        var inv = player.method_31548();
        // Only grant disguised-only action tools AFTER morphing into a block/building
        if (!hasTool(inv, "ghost")) {
            inv.method_7394(createToolStack("ghost", "minecraft:phantom_membrane", "§d§l灵魂出窍 §7(右键切换)"));
        }
        if (!hasTool(inv, "preset")) {
            inv.method_7394(createToolStack("preset", "minecraft:book", "§e§l切换伪装预设 §7(右键轮换)"));
        }
        if (!hasTool(inv, "unmorph")) {
            inv.method_7394(createToolStack("unmorph", "minecraft:blaze_powder", "§c§l还原人形 §7(右键复原)"));
        }
    }

    private void removeInGameTools(class_3222 player) {
        if (player == null) return;
        var inv = player.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            class_1799 st = inv.method_5438(i);
            if (getPropHuntToolId(st) != null) {
                inv.method_5447(i, class_1799.field_8037);
            }
        }
        DisguiseInstance d = serverDisguises.get(player.method_5667());
        if (d != null) {
            d.stashedMorphTool = false;
        }
    }

    private static boolean hasItem(net.minecraft.class_1661 inv, net.minecraft.class_1792 item) {
        for (int i = 0; i < inv.method_5439(); i++) {
            class_1799 st = inv.method_5438(i);
            if (!st.method_7960() && st.method_7909() == item) return true;
        }
        return false;
    }

    private static boolean hasTool(net.minecraft.class_1661 inv, String toolId) {
        for (int i = 0; i < inv.method_5439(); i++) {
            if (toolId.equals(getPropHuntToolId(inv.method_5438(i)))) return true;
        }
        return false;
    }

    private static class_1799 createToolStack(String toolId, String mcItemId, String displayName) {
        net.minecraft.class_1792 item = class_7923.field_41178.method_10223(new class_2960(mcItemId));
        class_1799 stack = new class_1799(item, 1);
        class_2487 nbt = stack.method_7948();
        nbt.method_10582("prophunt_tool", toolId);
        nbt.method_10566("Enchantments", new class_2499());
        stack.method_7977(class_2561.method_43470(displayName));
        return stack;
    }

    // ==================== Networking & Persistence Helpers ====================

    private void sendSelPoint(String op, class_2338 pos) {
        if (!ClientPlayNetworking.canSend(PropHuntBridge.C2S_CHANNEL)) return;
        class_2487 tag = new class_2487();
        tag.method_10582("op", op);
        tag.method_10569("x", pos.method_10263());
        tag.method_10569("y", pos.method_10264());
        tag.method_10569("z", pos.method_10260());
        sendC2S(tag);
    }

    private void sendC2S(class_2487 tag) {
        if (!ClientPlayNetworking.canSend(PropHuntBridge.C2S_CHANNEL)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10794(tag);
        ClientPlayNetworking.send(PropHuntBridge.C2S_CHANNEL, buf);
    }

    private void sendS2C(class_3222 player, class_2487 tag) {
        if (player == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10794(tag);
        ServerPlayNetworking.send(player, PropHuntBridge.S2C_CHANNEL, buf);
    }

    private void broadcastDisguiseFull(MinecraftServer server, DisguiseInstance inst) {
        if (server == null) return;
        class_2487 tag = new class_2487();
        tag.method_10582("op", "sync_disguise_full");
        tag.method_25927("pid", inst.playerId);
        tag.method_10566("bp", inst.blueprint.toNbt());
        tag.method_10566("mut", inst.serializeMutableUpdates());
        for (class_3222 p : server.method_3760().method_14571()) {
            sendS2C(p, tag);
        }
    }

    private void broadcastDisguiseState(MinecraftServer server, DisguiseInstance inst) {
        if (server == null) return;
        class_2487 tag = new class_2487();
        tag.method_10582("op", "sync_disguise_state");
        tag.method_25927("pid", inst.playerId);
        tag.method_10566("mut", inst.serializeMutableUpdates());
        for (class_3222 p : server.method_3760().method_14571()) {
            sendS2C(p, tag);
        }
    }

    private void broadcastRemoveDisguise(MinecraftServer server, UUID pid) {
        if (server == null) return;
        class_2487 tag = new class_2487();
        tag.method_10582("op", "remove_disguise");
        tag.method_25927("pid", pid);
        for (class_3222 p : server.method_3760().method_14571()) {
            sendS2C(p, tag);
        }
    }

    private void sendFullSyncTo(class_3222 player) {
        class_2487 tag = new class_2487();
        tag.method_10582("op", "full_sync");
        class_2499 list = new class_2499();
        for (DisguiseInstance inst : serverDisguises.values()) {
            class_2487 item = new class_2487();
            item.method_25927("pid", inst.playerId);
            item.method_10566("bp", inst.blueprint.toNbt());
            item.method_10566("mut", inst.serializeMutableUpdates());
            list.add(item);
        }
        tag.method_10566("list", list);
        sendS2C(player, tag);
    }

    private final Map<String, DisguiseBlueprint> globalDiskPresets = new LinkedHashMap<>();

    private void loadSavedPresetsFromDisk() {
        try {
            Path dir = PropHuntConfig.configDir().resolve("presets");
            if (!Files.isDirectory(dir)) return;
            try (var stream = Files.list(dir)) {
                stream.filter(p -> p.toString().endsWith(".nbt")).forEach(p -> {
                    try {
                        class_2487 nbt = net.minecraft.class_2507.method_10633(p);
                        if (nbt != null) {
                            DisguiseBlueprint bp = DisguiseBlueprint.fromNbt(nbt);
                            globalDiskPresets.put(bp.id, bp);
                        }
                    } catch (Throwable ignored) {}
                });
            }
        } catch (Throwable ignored) {}
    }

    private void savePresetToDisk(DisguiseBlueprint bp) {
        try {
            Path dir = PropHuntConfig.configDir().resolve("presets");
            Files.createDirectories(dir);
            Path file = dir.resolve(bp.id + ".nbt");
            net.minecraft.class_2507.method_10630(bp.toNbt(), file);
            globalDiskPresets.put(bp.id, bp);
        } catch (Throwable ignored) {}
    }

    private void saveHotState() {
        try {
            class_2487 root = new class_2487();
            class_2499 list = new class_2499();
            for (DisguiseInstance inst : serverDisguises.values()) {
                class_2487 item = new class_2487();
                item.method_25927("pid", inst.playerId);
                item.method_10566("bp", inst.blueprint.toNbt());
                item.method_10566("mut", inst.serializeMutableUpdates());
                list.add(item);
            }
            root.method_10566("serverDisguises", list);
            System.getProperties().put(HOT_STATE_PROP, root);
        } catch (Throwable ignored) {}
    }

    private void restoreHotState() {
        Object obj = System.getProperties().remove(HOT_STATE_PROP);
        if (!(obj instanceof class_2487 root)) return;
        try {
            if (root.method_10545("serverDisguises")) {
                class_2499 list = root.method_10554("serverDisguises", 10);
                for (int i = 0; i < list.size(); i++) {
                    class_2487 item = list.method_10602(i);
                    UUID pid = item.method_25926("pid");
                    DisguiseBlueprint bp = DisguiseBlueprint.fromNbt(item.method_10562("bp"));
                    DisguiseInstance inst = new DisguiseInstance(pid, bp);
                    inst.applyMutableUpdates(item.method_10562("mut"));
                    serverDisguises.put(pid, inst);
                    clientDisguises.put(pid, inst);
                }
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public net.minecraft.class_437 createConfigScreen(net.minecraft.class_437 parent) {
        return new PropHuntMenuScreen(this);
    }

    @Override
    public void forceCleanupOnDisable(MinecraftServer server) {
        if (server != null) {
            for (UUID id : new ArrayList<>(serverDisguises.keySet())) {
                DisguiseInstance removed = serverDisguises.remove(id);
                if (removed == null) continue;
                class_3222 p = server.method_3760() != null ? server.method_3760().method_14602(id) : null;
                if (p != null) {
                    p.method_5648(false);
                    removeInGameTools(p);
                    restoreWandIfStashed(p, removed);
                    restoreOriginalsIfNeeded(p.method_5682(), removed, p);
                }
                broadcastRemoveDisguise(server, id);
            }
            matchManager.stop(server, "已通过西恩总控台停用躲猫猫，所有伪装与状态已复位");
        }
        clientDisguises.clear();
        try {
            class_310 mc = class_310.method_1551();
            if (mc != null && mc.field_1724 != null) {
                ghostCam.exit(mc);
            }
        } catch (Throwable ignored) {}
    }
}
