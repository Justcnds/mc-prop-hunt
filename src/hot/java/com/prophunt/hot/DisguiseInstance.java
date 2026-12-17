package com.prophunt.hot;

import net.minecraft.class_1297;
import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2470;
import net.minecraft.class_2487;
import net.minecraft.class_2499;
import net.minecraft.class_2512;
import net.minecraft.class_259;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_3965;
import net.minecraft.class_7923;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runtime state of an active player disguise (shared concepts for both server & client).
 */
public final class DisguiseInstance {
    public final UUID playerId;
    public final DisguiseBlueprint blueprint;
    public final Map<Long, class_2680> liveStates;
    public final Map<Long, class_2487> liveBlockEntities;
    public final Map<Long, Integer> buttonTimers = new HashMap<>();

    public boolean locked = false;
    public boolean lockedGridSnap = false;
    public class_2338 lockedOrigin = class_2338.field_10980;
    public int lockedRotSteps = 0; // 0..3 clockwise 90-degree steps
    public class_243 lockedExactPos = class_243.field_1353;
    public float lockedExactYaw = 0f;
    public float savedGhostYaw = 0f;
    public float savedGhostPitch = 0f;
    public boolean followYaw = true;
    public boolean ghostFreecam = false;
    public float smoothYaw; // current render yaw in degrees (aligned with MC player yaw)
    public boolean consumedOriginals = false;
    public String sourceWorldKey = "minecraft:overworld";
    public int stashedWandSlot = -1;
    public int stashedWandCount = 0;
    public boolean stashedMorphTool = false;

    // Relative carry physics state (server & client side independent tracking)
    public class_243 prevCarryAnchor = null;
    public float prevCarryYaw = 0f;

    public DisguiseInstance(UUID playerId, DisguiseBlueprint blueprint) {
        this.playerId = playerId;
        this.blueprint = blueprint;
        this.liveStates = blueprint.buildInitialStateMap();
        this.liveBlockEntities = blueprint.buildInitialBeMap();
        this.smoothYaw = blueprint.captureYaw;
    }

    public float getEffectiveDeltaYaw(float playerYaw) {
        if (locked) {
            return lockedGridSnap ? (lockedRotSteps * 90.0f) : (lockedExactYaw - blueprint.captureYaw);
        }
        return followYaw ? (playerYaw - blueprint.captureYaw) : 0.0f;
    }

    public class_243 getEffectiveAnchorPos(class_243 playerPos) {
        if (locked) {
            if (lockedGridSnap) {
                return new class_243(
                        lockedOrigin.method_10263() + 0.5,
                        lockedOrigin.method_10264(),
                        lockedOrigin.method_10260() + 0.5
                );
            }
            return lockedExactPos;
        }
        return playerPos;
    }

    public static class_2470 rotationForSteps(int steps) {
        return switch (Math.floorMod(steps, 4)) {
            case 1 -> class_2470.field_11463; // CLOCKWISE_90
            case 2 -> class_2470.field_11464; // CLOCKWISE_180
            case 3 -> class_2470.field_11465; // COUNTERCLOCKWISE_90
            default -> class_2470.field_11467; // NONE
        };
    }

    public static int[] rotateRel(int dx, int dz, int steps) {
        return switch (Math.floorMod(steps, 4)) {
            case 1 -> new int[]{-dz, dx};
            case 2 -> new int[]{-dx, -dz};
            case 3 -> new int[]{dz, -dx};
            default -> new int[]{dx, dz};
        };
    }

    public static class_2350 rotateDirection(class_2350 dir, int steps) {
        class_2350 cur = dir;
        int s = Math.floorMod(steps, 4);
        for (int i = 0; i < s; i++) {
            if (cur.method_10166().method_10179()) {
                cur = cur.method_10170(); // rotateYClockwise
            }
        }
        return cur;
    }

    public class_2338 relToLockedWorldPos(int dx, int dy, int dz) {
        int[] r = rotateRel(dx, dz, lockedRotSteps);
        return new class_2338(
                lockedOrigin.method_10263() + r[0],
                lockedOrigin.method_10264() + dy,
                lockedOrigin.method_10260() + r[1]
        );
    }

    public class_2680 getRotatedStateForWorld(class_2680 rawState) {
        if (!locked || Math.floorMod(lockedRotSteps, 4) == 0) {
            return rawState;
        }
        return rawState.method_26186(rotationForSteps(lockedRotSteps));
    }

    public void lockExact(class_243 playerPos, float playerYaw) {
        this.locked = true;
        this.lockedGridSnap = false;
        this.lockedExactPos = playerPos;
        this.lockedExactYaw = playerYaw;
        this.smoothYaw = playerYaw;
    }

    public void lockAt(class_243 playerPos, float playerYaw) {
        this.locked = true;
        this.lockedGridSnap = true;
        this.lockedOrigin = class_2338.method_49637(playerPos.field_1352, Math.round(playerPos.field_1351), playerPos.field_1350);
        float delta = playerYaw - blueprint.captureYaw;
        this.lockedRotSteps = Math.floorMod(Math.round(delta / 90.0f), 4);
        this.lockedExactPos = new class_243(lockedOrigin.method_10263() + 0.5, lockedOrigin.method_10264(), lockedOrigin.method_10260() + 0.5);
        this.lockedExactYaw = blueprint.captureYaw + lockedRotSteps * 90.0f;
        this.smoothYaw = this.lockedExactYaw;
    }

    public void lockAtExactOrigin(class_2338 origin, int rotSteps) {
        this.locked = true;
        this.lockedGridSnap = true;
        this.lockedOrigin = origin;
        this.lockedRotSteps = Math.floorMod(rotSteps, 4);
        this.lockedExactPos = new class_243(origin.method_10263() + 0.5, origin.method_10264(), origin.method_10260() + 0.5);
        this.lockedExactYaw = blueprint.captureYaw + this.lockedRotSteps * 90.0f;
        this.smoothYaw = this.lockedExactYaw;
    }

    public void unlock() {
        this.locked = false;
        this.ghostFreecam = false;
    }

    public static final class RaycastHit {
        public final int dx;
        public final int dy;
        public final int dz;
        public final class_2350 localFace;
        public final class_2350 worldFace;
        public final class_243 worldHitPos;
        public final double distance;

        public RaycastHit(int dx, int dy, int dz, class_2350 localFace, class_2350 worldFace, class_243 worldHitPos, double distance) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.localFace = localFace;
            this.worldFace = worldFace;
            this.worldHitPos = worldHitPos;
            this.distance = distance;
        }
    }

    public RaycastHit raycast(class_1937 world, class_1297 ownerEntity, class_243 start, class_243 end) {
        class_243 anchor = getEffectiveAnchorPos(ownerEntity.method_19538());
        float deltaYawDeg = getEffectiveDeltaYaw(ownerEntity.method_36454());
        double rad = Math.toRadians(deltaYawDeg); // inverse rotation uses -(-rad) = +rad? Let's verify:
        // Forward transform: x' = x*cos(-rad) - z*sin(-rad)? Wait:
        // In MC Positive_Y rotation by (-deltaYawDeg):
        // For delta=+90 deg (turn CW right: +Z -> -X, +X -> +Z):
        //   worldOffsetX = localX * cos(-rad) + localZ * sin(-rad) ... wait: JOML Positive_Y(theta):
        //   x' = x*cos(theta) + z*sin(theta), z' = -x*sin(theta) + z*cos(theta).
        //   With theta = -rad = -pi/2: cos=0, sin=-1 => x' = -z, z' = +x! Exact match with rotateRel(dx, dz, 1)!
        // Inverse transform (worldOffset -> local): theta_inv = +rad:
        //   localX = wx*cos(rad) + wz*sin(rad)
        //   localZ = -wx*sin(rad) + wz*cos(rad)
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);

        class_243 localStart = toLocal(start, anchor, cos, sin);
        class_243 localEnd = toLocal(end, anchor, cos, sin);

        RaycastHit best = null;
        double bestDistSq = Double.MAX_VALUE;
        class_2338.class_2339 dummyPos = new class_2338.class_2339();

        for (Map.Entry<Long, class_2680> e : liveStates.entrySet()) {
            class_2680 state = e.getValue();
            if (state.method_26215()) continue;

            int dx = DisguiseBlueprint.unpackX(e.getKey());
            int dy = DisguiseBlueprint.unpackY(e.getKey());
            int dz = DisguiseBlueprint.unpackZ(e.getKey());

            // In local space, block (dx, dy, dz) spans [dx - 0.5, dx + 0.5] x [dy, dy + 1] x [dz - 0.5, dz + 0.5].
            // Shift ray by (+0.5, 0, +0.5) so block is at integer cell (dx, dy, dz)!
            class_243 shiftedStart = localStart.method_1031(0.5, 0.0, 0.5);
            class_243 shiftedEnd = localEnd.method_1031(0.5, 0.0, 0.5);
            dummyPos.method_10103(dx, dy, dz);

            class_265 shape = state.method_26218(world, dummyPos);
            if (shape.method_1110()) {
                shape = state.method_26220(world, dummyPos);
            }
            if (shape.method_1110()) continue;

            class_3965 hit = shape.method_1092(shiftedStart, shiftedEnd, dummyPos);
            if (hit != null && hit.method_17783() == class_3965.class_240.field_1332) {
                class_243 localHit = hit.method_17784().method_1031(-0.5, 0.0, -0.5);
                class_243 worldHit = toWorld(localHit, anchor, cos, sin);
                double dSq = worldHit.method_1025(start);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    class_2350 localFace = hit.method_17780();
                    class_2350 worldFace = locked ? rotateDirection(localFace, lockedRotSteps) : localFace;
                    best = new RaycastHit(dx, dy, dz, localFace, worldFace, worldHit, Math.sqrt(dSq));
                }
            }
        }
        return best;
    }

    private static class_243 toLocal(class_243 worldPos, class_243 anchor, double cos, double sin) {
        double wx = worldPos.field_1352 - anchor.field_1352;
        double wy = worldPos.field_1351 - anchor.field_1351;
        double wz = worldPos.field_1350 - anchor.field_1350;
        double lx = wx * cos + wz * sin;
        double lz = -wx * sin + wz * cos;
        return new class_243(lx, wy, lz);
    }

    private static class_243 toWorld(class_243 localPos, class_243 anchor, double cos, double sin) {
        double wx = localPos.field_1352 * cos - localPos.field_1350 * sin;
        double wz = localPos.field_1352 * sin + localPos.field_1350 * cos;
        return new class_243(anchor.field_1352 + wx, anchor.field_1351 + localPos.field_1351, anchor.field_1350 + wz);
    }

    public List<class_265> collectCollisionShapes(class_1937 world, class_1297 ownerEntity, class_238 queryBox) {
        List<class_265> out = new ArrayList<>();
        if (locked && lockedGridSnap) {
            for (Map.Entry<Long, class_2680> e : liveStates.entrySet()) {
                class_2680 state = e.getValue();
                if (state.method_26215()) continue;
                int dx = DisguiseBlueprint.unpackX(e.getKey());
                int dy = DisguiseBlueprint.unpackY(e.getKey());
                int dz = DisguiseBlueprint.unpackZ(e.getKey());

                class_2338 worldPos = relToLockedWorldPos(dx, dy, dz);
                if (worldPos.method_10263() + 1 < queryBox.field_1323 || worldPos.method_10263() > queryBox.field_1320) continue;
                if (worldPos.method_10264() + 1 < queryBox.field_1322 || worldPos.method_10264() > queryBox.field_1325) continue;
                if (worldPos.method_10260() + 1 < queryBox.field_1321 || worldPos.method_10260() > queryBox.field_1324) continue;

                class_2680 rotated = getRotatedStateForWorld(state);
                class_265 shape = rotated.method_26220(world, worldPos);
                if (!shape.method_1110()) {
                    out.add(shape.method_1096(worldPos.method_10263(), worldPos.method_10264(), worldPos.method_10260()));
                }
            }
            return out;
        }

        if (!locked && ownerEntity == null) return out;
        class_243 anchor = getEffectiveAnchorPos(ownerEntity != null ? ownerEntity.method_19538() : lockedExactPos);
        float deltaYawDeg = getEffectiveDeltaYaw(ownerEntity != null ? ownerEntity.method_36454() : lockedExactYaw);
        double rad = Math.toRadians(deltaYawDeg);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        class_2338.class_2339 dummyPos = new class_2338.class_2339();

        for (Map.Entry<Long, class_2680> e : liveStates.entrySet()) {
            class_2680 state = e.getValue();
            if (state.method_26215()) continue;
            int dx = DisguiseBlueprint.unpackX(e.getKey());
            int dy = DisguiseBlueprint.unpackY(e.getKey());
            int dz = DisguiseBlueprint.unpackZ(e.getKey());

            dummyPos.method_10103(dx, dy, dz);
            class_265 shape = state.method_26220(world, dummyPos);
            if (shape.method_1110()) continue;

            // Rotate block center (dx, dz) around (0, 0)
            double cx = anchor.field_1352 + dx * cos - dz * sin;
            double cy = anchor.field_1351 + dy;
            double cz = anchor.field_1350 + dx * sin + dz * cos;

            class_238 sb = shape.method_1107();
            double halfX = Math.max(0.15, (sb.field_1320 - sb.field_1323) * 0.5);
            double halfZ = Math.max(0.15, (sb.field_1324 - sb.field_1321) * 0.5);
            double minY = cy + sb.field_1322;
            double maxY = cy + sb.field_1325;
            double minX = cx - halfX;
            double maxX = cx + halfX;
            double minZ = cz - halfZ;
            double maxZ = cz + halfZ;

            if (maxX < queryBox.field_1323 || minX > queryBox.field_1320) continue;
            if (maxY < queryBox.field_1322 || minY > queryBox.field_1325) continue;
            if (maxZ < queryBox.field_1321 || minZ > queryBox.field_1324) continue;

            out.add(class_259.method_1081(minX, minY, minZ, maxX, maxY, maxZ));
        }
        return out;
    }

    /**
     * Carries any entities (players/mobs) standing inside or on top of this disguise
     * so they stay stationary relative to a moving, rotating, or flying house.
     */
    public void carryPassengers(class_1937 world, class_1297 ownerEntity, class_1297 specificEntityOnly) {
        if (ownerEntity == null) return;
        class_243 curAnchor = getEffectiveAnchorPos(ownerEntity.method_19538());
        float curYaw = blueprint.captureYaw + getEffectiveDeltaYaw(ownerEntity.method_36454());

        if (prevCarryAnchor == null) {
            prevCarryAnchor = curAnchor;
            prevCarryYaw = curYaw;
            return;
        }

        double moveX = curAnchor.field_1352 - prevCarryAnchor.field_1352;
        double moveY = curAnchor.field_1351 - prevCarryAnchor.field_1351;
        double moveZ = curAnchor.field_1350 - prevCarryAnchor.field_1350;
        float dYaw = wrapDegrees(curYaw - prevCarryYaw);

        boolean moved = (moveX * moveX + moveY * moveY + moveZ * moveZ) > 1e-8 || Math.abs(dYaw) > 1e-3f;
        if (moved) {
            double halfSpan = Math.max(blueprint.sizeX, blueprint.sizeZ) * 0.75 + 1.5;
            class_238 searchBox = new class_238(
                    prevCarryAnchor.field_1352 - halfSpan,
                    prevCarryAnchor.field_1351 - 1.0,
                    prevCarryAnchor.field_1350 - halfSpan,
                    prevCarryAnchor.field_1352 + halfSpan,
                    prevCarryAnchor.field_1351 + blueprint.sizeY + 1.5,
                    prevCarryAnchor.field_1350 + halfSpan
            );

            List<class_1297> candidates;
            if (specificEntityOnly != null) {
                candidates = searchBox.method_994(specificEntityOnly.method_5829())
                        ? List.of(specificEntityOnly)
                        : List.of();
            } else {
                candidates = world.method_8335(ownerEntity, searchBox);
            }

            if (!candidates.isEmpty()) {
                double rad = Math.toRadians(dYaw);
                double cos = Math.cos(rad);
                double sin = Math.sin(rad);

                double prevDeltaRad = Math.toRadians(prevCarryYaw - blueprint.captureYaw);
                double invCos = Math.cos(prevDeltaRad);
                double invSin = Math.sin(prevDeltaRad);

                for (class_1297 e : candidates) {
                    if (e.method_5667().equals(playerId) || e.method_7325()) continue;
                    if (!isInsideOrStandingOn(world, e, prevCarryAnchor, invCos, invSin)) continue;

                    class_243 ep = e.method_19538();
                    double relX = ep.field_1352 - prevCarryAnchor.field_1352;
                    double relZ = ep.field_1350 - prevCarryAnchor.field_1350;
                    double rotX = relX * cos - relZ * sin;
                    double rotZ = relX * sin + relZ * cos;

                    class_243 nextPos = new class_243(
                            curAnchor.field_1352 + rotX,
                            ep.field_1351 + moveY,
                            curAnchor.field_1350 + rotZ
                    );
                    e.method_33574(nextPos);
                    e.field_6017 = 0.0f; // prevent fall damage on moving floor
                    if (moveY >= -0.05) {
                        e.method_24830(true);
                        class_243 vel = e.method_18798();
                        if (vel.field_1351 < 0) {
                            e.method_18800(vel.field_1352, 0.0, vel.field_1350);
                        }
                    }
                    if (Math.abs(dYaw) > 1e-3f) {
                        e.method_36456(e.method_36454() + dYaw);
                    }
                }
            }
        }

        prevCarryAnchor = curAnchor;
        prevCarryYaw = curYaw;
    }

    private boolean isInsideOrStandingOn(class_1937 world, class_1297 e, class_243 prevAnchor, double invCos, double invSin) {
        class_238 eb = e.method_5829();
        double cx = (eb.field_1323 + eb.field_1320) * 0.5 - prevAnchor.field_1352;
        double cz = (eb.field_1321 + eb.field_1324) * 0.5 - prevAnchor.field_1350;
        double lx = cx * invCos + cz * invSin;
        double lz = -cx * invSin + cz * invCos;
        double ly = eb.field_1322 - prevAnchor.field_1351;

        int minDx = (int) Math.floor(lx + 0.5) - 1;
        int maxDx = (int) Math.floor(lx + 0.5) + 1;
        int minDz = (int) Math.floor(lz + 0.5) - 1;
        int maxDz = (int) Math.floor(lz + 0.5) + 1;
        int footDy = (int) Math.floor(ly - 0.35);
        int headDy = (int) Math.floor(eb.field_1325 - prevAnchor.field_1351);

        boolean hasSolidFloorOrInside = false;
        int minRelY = Integer.MAX_VALUE;
        int maxRelY = Integer.MIN_VALUE;
        for (Map.Entry<Long, class_2680> entry : liveStates.entrySet()) {
            if (entry.getValue().method_26215()) continue;
            int bdx = DisguiseBlueprint.unpackX(entry.getKey());
            int bdy = DisguiseBlueprint.unpackY(entry.getKey());
            int bdz = DisguiseBlueprint.unpackZ(entry.getKey());
            if (bdy < minRelY) minRelY = bdy;
            if (bdy > maxRelY) maxRelY = bdy;

            if (bdx >= minDx && bdx <= maxDx && bdz >= minDz && bdz <= maxDz) {
                // Standing on top of a floor/roof block of the house
                if (bdy >= footDy && bdy <= footDy + 1 && Math.abs(lx - bdx) <= 0.85 && Math.abs(lz - bdz) <= 0.85) {
                    hasSolidFloorOrInside = true;
                    break;
                }
            }
        }
        if (hasSolidFloorOrInside) return true;

        // Enclosed inside a multi-block structure (e.g. jumping inside a room)
        double halfX = blueprint.sizeX * 0.5 + 0.25;
        double halfZ = blueprint.sizeZ * 0.5 + 0.25;
        return blueprint.blocks.size() > 1
                && Math.abs(lx) <= halfX
                && Math.abs(lz) <= halfZ
                && ly >= (minRelY - 0.4)
                && headDy <= (maxRelY + 1);
    }

    private static float wrapDegrees(float deg) {
        float d = deg % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }

    public class_2487 serializeMutableUpdates() {
        class_2487 tag = new class_2487();
        tag.method_10556("locked", locked);
        tag.method_10556("lgrid", lockedGridSnap);
        tag.method_10569("lx", lockedOrigin.method_10263());
        tag.method_10569("ly", lockedOrigin.method_10264());
        tag.method_10569("lz", lockedOrigin.method_10260());
        tag.method_10569("lrot", lockedRotSteps);
        tag.method_10549("lex", lockedExactPos.field_1352);
        tag.method_10549("ley", lockedExactPos.field_1351);
        tag.method_10549("lez", lockedExactPos.field_1350);
        tag.method_10548("leyaw", lockedExactYaw);
        tag.method_10556("fyaw", followYaw);
        tag.method_10556("ghost", ghostFreecam);
        tag.method_10548("syaw", smoothYaw);
        tag.method_10556("consumed", consumedOriginals);
        tag.method_10582("sworld", sourceWorldKey != null ? sourceWorldKey : "minecraft:overworld");
        tag.method_10569("wslot", stashedWandSlot);
        tag.method_10569("wcnt", stashedWandCount);

        class_2499 stateList = new class_2499();
        for (Map.Entry<Long, class_2680> e : liveStates.entrySet()) {
            class_2487 st = new class_2487();
            st.method_10544("k", e.getKey());
            st.method_10566("s", class_2512.method_10686(e.getValue()));
            stateList.add(st);
        }
        tag.method_10566("states", stateList);
        return tag;
    }

    public void applyMutableUpdates(class_2487 tag) {
        this.locked = tag.method_10577("locked");
        this.lockedGridSnap = tag.method_10577("lgrid");
        this.lockedOrigin = new class_2338(tag.method_10550("lx"), tag.method_10550("ly"), tag.method_10550("lz"));
        this.lockedRotSteps = tag.method_10550("lrot");
        if (tag.method_10545("lex")) {
            this.lockedExactPos = new class_243(tag.method_10574("lex"), tag.method_10574("ley"), tag.method_10574("lez"));
            this.lockedExactYaw = tag.method_10583("leyaw");
        }
        if (tag.method_10545("fyaw")) {
            this.followYaw = tag.method_10577("fyaw");
        }
        this.ghostFreecam = tag.method_10577("ghost");
        this.smoothYaw = tag.method_10583("syaw");
        this.consumedOriginals = tag.method_10577("consumed");
        if (tag.method_10545("sworld")) {
            this.sourceWorldKey = tag.method_10558("sworld");
        }
        this.stashedWandSlot = tag.method_10545("wslot") ? tag.method_10550("wslot") : -1;
        this.stashedWandCount = tag.method_10545("wcnt") ? tag.method_10550("wcnt") : 0;

        if (tag.method_10545("states")) {
            class_2499 stateList = tag.method_10554("states", 10);
            for (int i = 0; i < stateList.size(); i++) {
                class_2487 st = stateList.method_10602(i);
                long key = st.method_10537("k");
                class_2680 state = class_2512.method_10681(class_7923.field_41175.method_46771(), st.method_10562("s"));
                this.liveStates.put(key, state);
            }
        }
    }
}
