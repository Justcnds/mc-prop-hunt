package com.prophunt.hot;

import net.minecraft.class_1262;
import net.minecraft.class_1263;
import net.minecraft.class_1268;
import net.minecraft.class_1277;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1661;
import net.minecraft.class_1703;
import net.minecraft.class_1707;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_2248;
import net.minecraft.class_2269;
import net.minecraft.class_2281;
import net.minecraft.class_2323;
import net.minecraft.class_2338;
import net.minecraft.class_2349;
import net.minecraft.class_2350;
import net.minecraft.class_2371;
import net.minecraft.class_238;
import net.minecraft.class_2401;
import net.minecraft.class_2428;
import net.minecraft.class_243;
import net.minecraft.class_2487;
import net.minecraft.class_2531;
import net.minecraft.class_2533;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_2741;
import net.minecraft.class_2756;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3414;
import net.minecraft.class_3417;
import net.minecraft.class_3419;
import net.minecraft.class_3708;
import net.minecraft.class_3709;
import net.minecraft.class_3908;
import net.minecraft.class_4719;
import net.minecraft.class_747;
import net.minecraft.class_7923;
import net.minecraft.class_8177;

import java.util.Iterator;
import java.util.Map;

/**
 * Strict vanilla interaction simulation inside a DisguiseInstance's internal block map.
 * Supports wooden/iron doors, trapdoors, fence gates, levers, buttons (with redstone power propagation),
 * chests/barrels (real screen + saved NBT inventory), note blocks, bells, and water tank physics.
 */
public final class VanillaBlockInteractor {
    private VanillaBlockInteractor() {}

    public static boolean interact(
            class_3222 actor,
            class_3218 world,
            DisguiseInstance disguise,
            int dx,
            int dy,
            int dz,
            class_243 worldHitPos
    ) {
        long key = DisguiseBlueprint.packRel(dx, dy, dz);
        class_2680 state = disguise.liveStates.get(key);
        if (state == null || state.method_26215()) {
            return false;
        }

        class_2248 block = state.method_26204();
        class_2338 soundPos = class_2338.method_49637(worldHitPos.field_1352, worldHitPos.field_1351, worldHitPos.field_1350);

        // 1. Doors (strict vanilla: wooden doors open by hand, iron doors require redstone power)
        if (block instanceof class_2323 door) {
            if (!door.method_51169().comp_1471()) {
                return false; // Iron door cannot be opened by hand
            }
            boolean nextOpen = !state.method_11654(class_2323.field_10945);
            setDoorOpen(disguise, dx, dy, dz, nextOpen);
            class_3414 snd = nextOpen ? door.method_51169().comp_1292() : door.method_51169().comp_1291();
            playBlockSound(world, soundPos, snd, 1.0f, 0.9f + world.method_8409().method_43057() * 0.1f);
            return true;
        }

        // 2. Trapdoors (strict vanilla: iron trapdoor cannot open by hand)
        if (block instanceof class_2533) {
            String blockId = class_7923.field_41175.method_10221(block).toString();
            if ("minecraft:iron_trapdoor".equals(blockId)) {
                return false;
            }
            boolean nextOpen = !state.method_11654(class_2533.field_11631);
            disguise.liveStates.put(key, state.method_11657(class_2533.field_11631, nextOpen));
            class_8177 oakSet = class_8177.field_42820;
            class_3414 snd = nextOpen ? oakSet.comp_1294() : oakSet.comp_1293();
            playBlockSound(world, soundPos, snd, 1.0f, 0.9f + world.method_8409().method_43057() * 0.1f);
            return true;
        }

        // 3. Fence Gates
        if (block instanceof class_2349) {
            boolean nextOpen = !state.method_11654(class_2349.field_11026);
            class_2680 updated = state.method_11657(class_2349.field_11026, nextOpen);
            if (nextOpen) {
                class_2350 actorFacing = actor.method_5735();
                if (updated.method_11654(class_2349.field_11177) == actorFacing.method_10153()) {
                    updated = updated.method_11657(class_2349.field_11177, actorFacing);
                }
            }
            disguise.liveStates.put(key, updated);
            class_4719 oakWood = class_4719.field_21676;
            class_3414 snd = nextOpen ? oakWood.comp_1304() : oakWood.comp_1303();
            playBlockSound(world, soundPos, snd, 1.0f, 0.9f + world.method_8409().method_43057() * 0.1f);
            return true;
        }

        // 4. Levers (toggles powered + propagates redstone to adjacent iron doors/trapdoors/gates/lamps)
        if (block instanceof class_2401) {
            boolean nextPowered = !state.method_11654(class_2401.field_11265);
            disguise.liveStates.put(key, state.method_11657(class_2401.field_11265, nextPowered));
            playBlockSound(world, soundPos, class_3417.field_14962, 0.3f, nextPowered ? 0.6f : 0.5f);
            propagateRedstone(disguise, world, soundPos);
            return true;
        }

        // 5. Buttons (presses for 20/30 ticks + propagates redstone to adjacent iron doors/trapdoors/gates/lamps)
        if (block instanceof class_2269) {
            if (state.method_11654(class_2269.field_10729)) {
                return true;
            }
            String blockId = class_7923.field_41175.method_10221(block).toString();
            boolean wooden = !blockId.contains("stone") && !blockId.contains("blackstone");
            disguise.liveStates.put(key, state.method_11657(class_2269.field_10729, true));
            disguise.buttonTimers.put(key, wooden ? 30 : 20);
            class_8177 set = wooden ? class_8177.field_42820 : class_8177.field_42819;
            playBlockSound(world, soundPos, set.comp_1298(), 0.3f, 0.6f);
            propagateRedstone(disguise, world, soundPos);
            return true;
        }

        // 6. Chests & Barrels (opens real container UI backed by disguise's copied NBT)
        if (block instanceof class_2281 || block instanceof class_2531 || block instanceof class_3708) {
            boolean isBarrel = block instanceof class_3708;
            openVirtualContainer(actor, world, disguise, key, soundPos, isBarrel, block.method_9518());
            return true;
        }

        // 7. NoteBlock / Bell
        if (block instanceof class_2428) {
            playBlockSound(world, soundPos, class_3417.field_15114.comp_349(), 3.0f, 1.0f);
            return true;
        }
        if (block instanceof class_3709) {
            playBlockSound(world, soundPos, class_3417.field_17265, 2.0f, 1.0f);
            return true;
        }

        return false;
    }

    public static boolean tickButtonsAndWater(class_3218 world, DisguiseInstance disguise, class_1297 ownerEntity) {
        boolean changed = false;

        if (!disguise.buttonTimers.isEmpty()) {
            Iterator<Map.Entry<Long, Integer>> it = disguise.buttonTimers.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Long, Integer> e = it.next();
                int left = e.getValue() - 1;
                if (left <= 0) {
                    it.remove();
                    long k = e.getKey();
                    class_2680 st = disguise.liveStates.get(k);
                    if (st != null && st.method_26204() instanceof class_2269 && st.method_11654(class_2269.field_10729)) {
                        disguise.liveStates.put(k, st.method_11657(class_2269.field_10729, false));
                        class_243 anchor = disguise.getEffectiveAnchorPos(ownerEntity.method_19538());
                        class_2338 sp = class_2338.method_49637(anchor.field_1352, anchor.field_1351, anchor.field_1350);
                        String blockId = class_7923.field_41175.method_10221(st.method_26204()).toString();
                        boolean wooden = !blockId.contains("stone") && !blockId.contains("blackstone");
                        class_8177 set = wooden ? class_8177.field_42820 : class_8177.field_42819;
                        playBlockSound(world, sp, set.comp_1297(), 0.3f, 0.5f);
                        propagateRedstone(disguise, world, sp);
                        changed = true;
                    }
                } else {
                    e.setValue(left);
                }
            }
        }

        // Water tank physics when locked: extinguish burning players touching water / water cauldron blocks
        if (disguise.locked) {
            for (class_3222 player : world.method_18456()) {
                if (player.method_5667().equals(disguise.playerId)) continue;
                if (!player.method_5809()) continue; // not on fire
                class_238 pBox = player.method_5829();
                for (Map.Entry<Long, class_2680> entry : disguise.liveStates.entrySet()) {
                    class_2680 st = entry.getValue();
                    boolean isWater = !st.method_26227().method_15769()
                            || "minecraft:water_cauldron".equals(class_7923.field_41175.method_10221(st.method_26204()).toString());
                    if (!isWater) continue;
                    int dx = DisguiseBlueprint.unpackX(entry.getKey());
                    int dy = DisguiseBlueprint.unpackY(entry.getKey());
                    int dz = DisguiseBlueprint.unpackZ(entry.getKey());
                    class_2338 wp = disguise.relToLockedWorldPos(dx, dy, dz);
                    class_238 bBox = new class_238(wp);
                    if (pBox.method_994(bBox)) {
                        player.method_20803(0);
                        playBlockSound(world, wp, class_3417.field_14737, 0.7f, 1.0f);
                        break;
                    }
                }
            }
        }

        return changed;
    }

    private static void setDoorOpen(DisguiseInstance disguise, int dx, int dy, int dz, boolean open) {
        long k = DisguiseBlueprint.packRel(dx, dy, dz);
        class_2680 st = disguise.liveStates.get(k);
        if (st != null && st.method_26204() instanceof class_2323) {
            disguise.liveStates.put(k, st.method_11657(class_2323.field_10945, open));
            class_2756 half = st.method_11654(class_2323.field_10946);
            int otherY = (half == class_2756.field_12607) ? dy + 1 : dy - 1;
            long ok = DisguiseBlueprint.packRel(dx, otherY, dz);
            class_2680 ost = disguise.liveStates.get(ok);
            if (ost != null && ost.method_26204() instanceof class_2323) {
                disguise.liveStates.put(ok, ost.method_11657(class_2323.field_10945, open));
            }
        }
    }

    private static void propagateRedstone(DisguiseInstance disguise, class_3218 world, class_2338 soundPos) {
        // Compute which positions inside the disguise receive power from any powered Lever or Button
        for (Map.Entry<Long, class_2680> e : disguise.liveStates.entrySet()) {
            long k = e.getKey();
            class_2680 st = e.getValue();
            int x = DisguiseBlueprint.unpackX(k);
            int y = DisguiseBlueprint.unpackY(k);
            int z = DisguiseBlueprint.unpackZ(k);

            boolean powered = isReceivingPower(disguise, x, y, z);
            class_2248 block = st.method_26204();

            if (block instanceof class_2323 door) {
                // Also check partner half power for tall doors
                class_2756 half = st.method_11654(class_2323.field_10946);
                int otherY = (half == class_2756.field_12607) ? y + 1 : y - 1;
                boolean totalPower = powered || isReceivingPower(disguise, x, otherY, z);
                boolean wasPowered = st.method_11654(class_2323.field_10940);
                if (totalPower != wasPowered) {
                    class_2680 updated = st.method_11657(class_2323.field_10940, totalPower)
                            .method_11657(class_2323.field_10945, totalPower);
                    disguise.liveStates.put(k, updated);
                    class_3414 snd = totalPower ? door.method_51169().comp_1292() : door.method_51169().comp_1291();
                    if (half == class_2756.field_12607) {
                        playBlockSound(world, soundPos, snd, 1.0f, 1.0f);
                    }
                }
            } else if (block instanceof class_2533) {
                boolean wasPowered = st.method_11654(class_2533.field_11629);
                if (powered != wasPowered) {
                    disguise.liveStates.put(k, st.method_11657(class_2533.field_11629, powered)
                            .method_11657(class_2533.field_11631, powered));
                }
            } else if (block instanceof class_2349) {
                boolean wasPowered = st.method_11654(class_2349.field_11021);
                if (powered != wasPowered) {
                    disguise.liveStates.put(k, st.method_11657(class_2349.field_11021, powered)
                            .method_11657(class_2349.field_11026, powered));
                }
            } else if (st.method_28498(class_2741.field_12548)) { // LIT (Redstone Lamp etc.)
                boolean wasLit = st.method_11654(class_2741.field_12548);
                if (powered != wasLit) {
                    disguise.liveStates.put(k, st.method_11657(class_2741.field_12548, powered));
                }
            }
        }
    }

    private static boolean isReceivingPower(DisguiseInstance disguise, int x, int y, int z) {
        int[][] dirs = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for (int[] d : dirs) {
            class_2680 neighbor = disguise.liveStates.get(DisguiseBlueprint.packRel(x + d[0], y + d[1], z + d[2]));
            if (neighbor == null) continue;
            if (neighbor.method_26204() instanceof class_2401 && neighbor.method_11654(class_2401.field_11265)) {
                return true;
            }
            if (neighbor.method_26204() instanceof class_2269 && neighbor.method_11654(class_2269.field_10729)) {
                return true;
            }
        }
        return false;
    }

    private static void openVirtualContainer(
            class_3222 actor,
            class_3218 world,
            DisguiseInstance disguise,
            long key,
            class_2338 soundPos,
            boolean isBarrel,
            class_2561 title
    ) {
        class_2487 nbt = disguise.liveBlockEntities.computeIfAbsent(key, k -> new class_2487());
        class_1277 inv = new class_1277(27) {
            @Override
            public void method_5435(class_1657 player) {
                super.method_5435(player);
                class_2487 updated = new class_2487();
                class_2371<class_1799> list = class_2371.method_10213(27, class_1799.field_8037);
                for (int i = 0; i < 27; i++) {
                    list.set(i, this.method_5438(i));
                }
                class_1262.method_5426(updated, list);
                nbt.method_10566("Items", updated.method_10554("Items", 10));
                playBlockSound(world, soundPos, isBarrel ? class_3417.field_17603 : class_3417.field_14823, 0.5f, 0.9f + world.method_8409().method_43057() * 0.1f);
            }
        };

        if (nbt.method_10545("Items")) {
            class_2371<class_1799> list = class_2371.method_10213(27, class_1799.field_8037);
            class_1262.method_5429(nbt, list);
            for (int i = 0; i < 27; i++) {
                inv.method_5447(i, list.get(i));
            }
        }

        playBlockSound(world, soundPos, isBarrel ? class_3417.field_17604 : class_3417.field_14982, 0.5f, 0.9f + world.method_8409().method_43057() * 0.1f);
        actor.method_17355(new class_747((syncId, playerInv, player) ->
                class_1707.method_19245(syncId, playerInv, inv), title));
    }

    private static void playBlockSound(class_3218 world, class_2338 pos, class_3414 sound, float vol, float pitch) {
        if (sound != null) {
            world.method_8396(null, pos, sound, class_3419.field_15245, vol, pitch);
        }
    }
}
