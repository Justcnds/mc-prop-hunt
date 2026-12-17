package com.prophunt.hot;

import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_2561;
import net.minecraft.class_3222;
import net.minecraft.server.MinecraftServer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Optional mini-game round manager (/ph team, /ph start, /ph stop).
 */
public final class MatchManager {
    public enum Phase { IDLE, PREP, HUNT }

    public final Set<UUID> hiders = new HashSet<>();
    public final Set<UUID> seekers = new HashSet<>();
    public Phase phase = Phase.IDLE;
    public int ticksRemaining = 0;

    public void setTeam(class_3222 player, String team) {
        UUID id = player.method_5667();
        hiders.remove(id);
        seekers.remove(id);
        if ("hider".equalsIgnoreCase(team)) {
            hiders.add(id);
            player.method_7353(class_2561.method_43470("§a[PropHunt] 已加入 §e躲藏方 (Hider)"), false);
        } else if ("seeker".equalsIgnoreCase(team)) {
            seekers.add(id);
            player.method_7353(class_2561.method_43470("§c[PropHunt] 已加入 §6寻找方 (Seeker)"), false);
        } else {
            player.method_7353(class_2561.method_43470("§7[PropHunt] 已退出阵营"), false);
        }
    }

    public void start(MinecraftServer server, int prepSec, int huntSec, int defaultHuntSec) {
        this.phase = Phase.PREP;
        this.ticksRemaining = Math.max(1, prepSec) * 20;
        this.pendingHuntTicks = Math.max(5, huntSec > 0 ? huntSec : defaultHuntSec) * 20;

        for (class_3222 p : server.method_3760().method_14571()) {
            if (seekers.contains(p.method_5667())) {
                // Give blindness & slowness during prep phase
                p.method_6092(new class_1293(class_1294.field_5919, this.ticksRemaining, 0, false, false)); // BLINDNESS
                p.method_6092(new class_1293(class_1294.field_5909, this.ticksRemaining, 10, false, false)); // SLOWNESS
            }
            p.method_7353(class_2561.method_43470("§e[PropHunt] 对局开始！躲藏准备阶段: " + prepSec + " 秒"), false);
        }
    }

    private int pendingHuntTicks = 300 * 20;

    public void stop(MinecraftServer server, String reason) {
        this.phase = Phase.IDLE;
        this.ticksRemaining = 0;
        if (server != null) {
            for (class_3222 p : server.method_3760().method_14571()) {
                p.method_6016(class_1294.field_5919);
                p.method_6016(class_1294.field_5909);
                p.method_7353(class_2561.method_43470("§b[PropHunt] " + reason), false);
            }
        }
    }

    public String tick(MinecraftServer server) {
        if (phase == Phase.IDLE) return "";

        ticksRemaining--;
        if (phase == Phase.PREP) {
            if (ticksRemaining <= 0) {
                phase = Phase.HUNT;
                ticksRemaining = pendingHuntTicks;
                for (class_3222 p : server.method_3760().method_14571()) {
                    p.method_6016(class_1294.field_5919);
                    p.method_6016(class_1294.field_5909);
                    p.method_7353(class_2561.method_43470("§c[PropHunt] 寻找方出动！猎杀开始！"), false);
                }
            }
            return "§e准备阶段 §f" + ((ticksRemaining + 19) / 20) + "s";
        }

        if (phase == Phase.HUNT) {
            // Check if any hiders remain alive
            int aliveHiders = 0;
            for (UUID hid : hiders) {
                class_3222 hp = server.method_3760().method_14602(hid);
                if (hp != null && hp.method_5805() && !hp.method_7325()) {
                    aliveHiders++;
                }
            }
            if (!hiders.isEmpty() && aliveHiders == 0) {
                stop(server, "寻找方胜利！所有躲藏者已被抓获！");
                return "";
            }
            if (ticksRemaining <= 0) {
                stop(server, "时间到！躲藏方胜利！");
                return "";
            }
            return "§c猎杀阶段 §f" + ((ticksRemaining + 19) / 20) + "s";
        }
        return "";
    }
}
