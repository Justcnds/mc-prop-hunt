package com.prophunt.hot;

import net.minecraft.class_2338;
import net.minecraft.class_2487;
import net.minecraft.class_2499;
import net.minecraft.class_2512;
import net.minecraft.class_2586;
import net.minecraft.class_2680;
import net.minecraft.class_7923;
import net.minecraft.class_1937;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable blueprint of a selected single block or multi-block building.
 * Coordinates (dx, dy, dz) are relative to the bottom-center anchor at (0, 0, 0),
 * aligned so morphing in-place keeps every block at its exact original world coordinate.
 */
public final class DisguiseBlueprint {
    public final String id;
    public final String displayName;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final int anchorWorldX;
    public final int anchorWorldY;
    public final int anchorWorldZ;
    public final float captureYaw;
    public final List<BlockEntry> blocks;

    public DisguiseBlueprint(
            String id,
            String displayName,
            int sizeX,
            int sizeY,
            int sizeZ,
            int anchorWorldX,
            int anchorWorldY,
            int anchorWorldZ,
            float captureYaw,
            List<BlockEntry> blocks
    ) {
        this.id = id;
        this.displayName = displayName;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.anchorWorldX = anchorWorldX;
        this.anchorWorldY = anchorWorldY;
        this.anchorWorldZ = anchorWorldZ;
        this.captureYaw = captureYaw;
        this.blocks = blocks;
    }

    public static long packRel(int dx, int dy, int dz) {
        return (((long) (dx + 2048) & 0xFFFL) << 24)
                | (((long) (dy + 2048) & 0xFFFL) << 12)
                | ((long) (dz + 2048) & 0xFFFL);
    }

    public static int unpackX(long key) {
        return (int) ((key >> 24) & 0xFFFL) - 2048;
    }

    public static int unpackY(long key) {
        return (int) ((key >> 12) & 0xFFFL) - 2048;
    }

    public static int unpackZ(long key) {
        return (int) (key & 0xFFFL) - 2048;
    }

    public static DisguiseBlueprint captureFromWorld(
            class_1937 world,
            class_2338 pos1,
            class_2338 pos2,
            float captureYaw,
            int maxBlocks,
            String id
    ) {
        int minX = Math.min(pos1.method_10263(), pos2.method_10263());
        int minY = Math.min(pos1.method_10264(), pos2.method_10264());
        int minZ = Math.min(pos1.method_10260(), pos2.method_10260());
        int maxX = Math.max(pos1.method_10263(), pos2.method_10263());
        int maxY = Math.max(pos1.method_10264(), pos2.method_10264());
        int maxZ = Math.max(pos1.method_10260(), pos2.method_10260());

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;

        long volume = (long) sizeX * sizeY * sizeZ;
        if (volume > (long) maxBlocks * 4L) {
            return null;
        }

        int anchorX = (minX + maxX) >> 1;
        int anchorY = minY;
        int anchorZ = (minZ + maxZ) >> 1;

        List<BlockEntry> entries = new ArrayList<>();
        class_2338.class_2339 cursor = new class_2338.class_2339();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.method_10103(x, y, z);
                    class_2680 state = world.method_8320(cursor);
                    if (state.method_26215() && state.method_26227().method_15769()) {
                        continue; // skip pure air
                    }
                    class_2487 beNbt = null;
                    class_2586 be = world.method_8321(cursor);
                    if (be != null) {
                        beNbt = be.method_38243();
                    }
                    entries.add(new BlockEntry(x - anchorX, y - anchorY, z - anchorZ, state, beNbt));
                    if (entries.size() > maxBlocks) {
                        return null;
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            return null;
        }

        String name;
        if (entries.size() == 1) {
            name = entries.get(0).state.method_26204().method_9518().getString();
        } else {
            name = sizeX + "x" + sizeY + "x" + sizeZ + " (" + entries.size() + "格)";
        }

        return new DisguiseBlueprint(id, name, sizeX, sizeY, sizeZ, anchorX, anchorY, anchorZ, captureYaw, entries);
    }

    public class_2487 toNbt() {
        class_2487 tag = new class_2487();
        tag.method_10582("id", id);
        tag.method_10582("name", displayName);
        tag.method_10569("sx", sizeX);
        tag.method_10569("sy", sizeY);
        tag.method_10569("sz", sizeZ);
        tag.method_10569("ax", anchorWorldX);
        tag.method_10569("ay", anchorWorldY);
        tag.method_10569("az", anchorWorldZ);
        tag.method_10548("yaw", captureYaw);

        class_2499 list = new class_2499();
        for (BlockEntry e : blocks) {
            class_2487 bt = new class_2487();
            bt.method_10569("dx", e.dx);
            bt.method_10569("dy", e.dy);
            bt.method_10569("dz", e.dz);
            bt.method_10566("state", class_2512.method_10686(e.state));
            if (e.blockEntityNbt != null) {
                bt.method_10566("be", e.blockEntityNbt.method_10553());
            }
            list.add(bt);
        }
        tag.method_10566("blocks", list);
        return tag;
    }

    public static DisguiseBlueprint fromNbt(class_2487 tag) {
        String id = tag.method_10558("id");
        String name = tag.method_10558("name");
        int sx = tag.method_10550("sx");
        int sy = tag.method_10550("sy");
        int sz = tag.method_10550("sz");
        int ax = tag.method_10550("ax");
        int ay = tag.method_10550("ay");
        int az = tag.method_10550("az");
        float yaw = tag.method_10583("yaw");

        class_2499 list = tag.method_10554("blocks", 10);
        List<BlockEntry> entries = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            class_2487 bt = list.method_10602(i);
            int dx = bt.method_10550("dx");
            int dy = bt.method_10550("dy");
            int dz = bt.method_10550("dz");
            class_2680 state = class_2512.method_10681(class_7923.field_41175.method_46771(), bt.method_10562("state"));
            class_2487 be = bt.method_10545("be") ? bt.method_10562("be") : null;
            entries.add(new BlockEntry(dx, dy, dz, state, be));
        }
        return new DisguiseBlueprint(id, name, sx, sy, sz, ax, ay, az, yaw, entries);
    }

    public Map<Long, class_2680> buildInitialStateMap() {
        Map<Long, class_2680> map = new LinkedHashMap<>(blocks.size() * 2);
        for (BlockEntry e : blocks) {
            map.put(packRel(e.dx, e.dy, e.dz), e.state);
        }
        return map;
    }

    public Map<Long, class_2487> buildInitialBeMap() {
        Map<Long, class_2487> map = new LinkedHashMap<>();
        for (BlockEntry e : blocks) {
            if (e.blockEntityNbt != null) {
                map.put(packRel(e.dx, e.dy, e.dz), e.blockEntityNbt.method_10553());
            }
        }
        return map;
    }
}
