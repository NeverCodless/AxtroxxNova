package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.ThreadUtil;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.play.server.c;

/**
 * Duels Stats，移植自 RavenB4：
 * 决斗（Duels）开局收到 "  Opponent: xxx" 聊天行时，从 plancke.io 抓对手该模式的胜负场并显示，
 * 可选把战绩发到队伍聊天、附带威胁等级评估。结果按玩家名缓存。
 *
 * 相对原实现的修正：
 * - 原参考实现 get() 是空桩，这里补了带 connect/read 超时的 HTTP 实现；
 * - 网络请求放守护线程，结果回聊天栏经 ChatUtil（自动转主线程），/pc 发包在主线程 PreMotion 发；
 * - 缓存用 ConcurrentHashMap，避免后台线程与主线程并发读写。
 */
@ModuleInfo(aliases = {"Duels Stats - RavenB4"}, description = "决斗开局查对手战绩（移植自 RavenB4）", category = Category.PLAYER)
public final class DuelsStatsRavenB4 extends Module {

    private static final int[] NICKED = new int[0];

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Overall"))
            .add(new SubMode("Bridge"))
            .add(new SubMode("Classic"))
            .add(new SubMode("OP"))
            .add(new SubMode("SkyWars"))
            .add(new SubMode("Sumo"))
            .add(new SubMode("UHC"))
            .setDefault("Overall");
    private final BooleanValue sendPartyChat = new BooleanValue("Send party chat", this, false);
    private final BooleanValue threatLevel = new BooleanValue("Threat level", this, false);

    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private volatile String pendingPartyMessage;

    private static final class Cached {
        final int wins;
        final int losses;
        final long time;

        Cached(int wins, int losses, long time) {
            this.wins = wins;
            this.losses = losses;
            this.time = time;
        }
    }

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        String msg = this.pendingPartyMessage;
        if (msg != null) {
            this.pendingPartyMessage = null;
            if (aEg.thePlayer != null) {
                ChatUtil.send("/pc " + msg);
            }
        }
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || !(event.getPacket() instanceof c)) {
            return;
        }
        c packet = (c) event.getPacket();
        if (packet.getChatComponent() == null) {
            return;
        }
        String text = packet.getChatComponent().getUnformattedText();
        if (text == null || text.isEmpty() || text.charAt(0) != ' ' || !text.contains("Opponent")) {
            return;
        }
        String[] parts = text.trim().split("\\s+");
        if (parts.length == 0) {
            return;
        }
        String name = parts[parts.length - 1];
        if (name.isEmpty()) {
            return;
        }
        final String modeName = this.mode.wo().getName();
        ThreadUtil.daemonThread("Axtroxx-DuelsStats", () -> this.lookup(name, modeName)).start();
    };

    @Override
    public void onDisable() {
        this.cache.clear();
        this.pendingPartyMessage = null;
    }

    private void lookup(String name, String modeName) {
        Cached cached = this.cache.get(name.toLowerCase(Locale.ROOT));
        String ago = "";
        int wins;
        int losses;
        if (cached != null) {
            wins = cached.wins;
            losses = cached.losses;
            long mins = Math.max(1L, (System.currentTimeMillis() - cached.time) / 60000L);
            ago = " (" + mins + "m ago)";
        } else {
            int[] stats = this.fetch(name, modeName);
            if (stats == null) {
                ChatUtil.b("Error retrieving " + name + "'s stats!");
                return;
            }
            if (stats == NICKED) {
                ChatUtil.b(name + " is nicked!" + ago);
                if (this.sendPartyChat.wo()) {
                    this.pendingPartyMessage = name + " is nicked";
                }
                return;
            }
            wins = stats[0];
            losses = stats[1];
            this.cache.put(name.toLowerCase(Locale.ROOT), new Cached(wins, losses, System.currentTimeMillis()));
        }

        double wlr = losses == 0 ? (double) wins : (double) wins / (double) losses;
        ChatUtil.b(name + "'s " + modeName.toLowerCase(Locale.ROOT) + " stats" + ago);
        ChatUtil.b("Wins: " + format(wins) + ", Losses: " + format(losses) + ", WLR: " + round1(wlr));
        if (this.threatLevel.wo()) {
            ChatUtil.b("Threat: " + threat(modeName, wins, losses, wlr));
        }
        if (this.sendPartyChat.wo()) {
            this.pendingPartyMessage = name + " - " + format(wins) + " W " + format(losses) + " L " + round1(wlr) + " WLR";
        }
    }

    private int[] fetch(String name, String modeName) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL("https://plancke.io/hypixel/player/stats/" + name).openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.5294.0 Safari/537.36");
            if (connection.getResponseCode() != 200) {
                return null;
            }
            StringBuilder builder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line);
                }
            }
            String page = builder.toString();
            if (page.length() < 50) {
                return null;
            }
            if (!page.contains(" Duels ") || !page.contains(name)) {
                return NICKED;
            }
            String duels = page.split(" Duels ")[1];
            int wins;
            int losses;
            if ("Overall".equals(modeName)) {
                String[] a = duels.split("Wins:</b> ");
                if (a.length < 2) {
                    return new int[]{0, 0};
                }
                wins = Integer.parseInt(a[1].split("</li><li>")[0].replace(",", ""));
                String[] b = duels.split("Losses:</b> ");
                if (b.length < 2) {
                    return new int[]{0, 0};
                }
                losses = Integer.parseInt(b[1].split("</li><li>")[0].replace(",", ""));
            } else {
                String[] a = duels.split(modeName + " 1v1" + "</td><td>");
                if (a.length != 2) {
                    return new int[]{0, 0};
                }
                String[] cells = a[1].split("</td></tr>")[0].split("</td><td>");
                if (cells.length < 5) {
                    return new int[]{0, 0};
                }
                wins = Integer.parseInt(cells[3].replace(",", ""));
                losses = Integer.parseInt(cells[4].replace(",", ""));
            }
            return new int[]{wins, losses};
        } catch (Throwable throwable) {
            // 网络失败/页面改版导致解析失败：返回错误，不抛到线程外
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String format(int value) {
        String s = Integer.toString(value);
        if (s.length() <= 3) {
            return s;
        }
        return String.format("%,d", value);
    }

    private static String round1(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String threat(String modeName, int wins, int losses, double wlr) {
        int n = 0;
        if (wins + losses <= 13) {
            n += 2;
        }
        if (wlr >= 20.0) {
            n += 8;
        } else if (wlr >= 13.0) {
            n += 6;
        } else if (wlr >= 8.0) {
            n += 5;
        } else if (wlr >= 4.0) {
            n += 4;
        } else if (wlr >= 2.5) {
            n += 2;
        } else if (wlr >= 0.8) {
            n += 1;
        }
        if ("Overall".equals(modeName)) {
            if (wins >= 20000) {
                n += 4;
            } else if (wins >= 10000) {
                n += 3;
            } else if (wins >= 5000) {
                n += 2;
            } else if (wins >= 1000) {
                n += 1;
            }
        } else if (wins >= 10000) {
            n += 4;
        } else if (wins >= 5000) {
            n += 3;
        } else if (wins >= 2500) {
            n += 2;
        } else if (wins >= 500) {
            n += 1;
        }
        if (losses == 0) {
            n += wins == 0 ? 3 : 4;
        } else if (losses <= 10 && wlr >= 4.0) {
            n += 2;
        }
        return n == 0 ? "§2VERY LOW" : (n <= 3 ? "§aLOW" : (n <= 6 ? "§6MODERATE" : (n <= 10 ? "§cHIGH" : "§4VERY HIGH")));
    }
}
