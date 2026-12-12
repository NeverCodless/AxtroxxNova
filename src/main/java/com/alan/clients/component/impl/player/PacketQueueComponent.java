package com.alan.clients.component.impl.player;

import com.alan.clients.Client;
import com.alan.clients.component.Component;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.ServerJoinEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.network.Packet;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.network.login.client.C00PacketLoginStart;
import net.minecraft.network.login.client.C01PacketEncryptionResponse;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.status.client.C00PacketServerQuery;
import net.minecraft.network.status.client.C01PacketPing;
import rip.vantage.commons.util.time.StopWatch;

public final class PacketQueueComponent extends Component {
    private static volatile boolean cP = true;
    public static final ConcurrentLinkedQueue<Packet<?>> cQ = new ConcurrentLinkedQueue<>();
    public static volatile boolean cR;
    public static volatile boolean cS;
    public static ArrayList<Class<?>> cT = new ArrayList<>();
    public static StopWatch cU = new StopWatch();
    @EventLink(value = 0)
    public final Listener<PacketSendEvent> onPacketSend = var0 -> {
        if (aEg.thePlayer == null) {
            cQ.clear();
            cT.clear();
        } else {
            if (aEg.thePlayer.ticksExisted < 10 && cP) {
                saveLatestConfig();
                cP = false;
            }

            if (!aEg.thePlayer.isDead && !aEg.isSingleplayer() && aEg.getNetHandler().doneLoadingTerrain) {
                Packet packet = var0.dq();
                if (!(packet instanceof C00Handshake)
                    && !(packet instanceof C00PacketLoginStart)
                    && !(packet instanceof C00PacketServerQuery)
                    && !(packet instanceof C01PacketPing)
                    && !(packet instanceof C01PacketEncryptionResponse)) {
                    if (cR && !cS) {
                        if (cU.T(100L)) {
                            cU.aX();
                            cT.clear();
                        }

                        // 每包一次 stream+lambda 是热路径浪费，改成普通循环；cT 可能被 a() 整体替换，先取快照
                        java.util.ArrayList<Class<?>> knownTypes = cT;
                        boolean alreadyQueued = false;
                        for (int i = 0; i < knownTypes.size(); i++) {
                            if (knownTypes.get(i) == packet.getClass()) {
                                alreadyQueued = true;
                                break;
                            }
                        }

                        if (!var0.isCancelled() && !alreadyQueued) {
                            cQ.add(packet);
                            var0.setCancelled();
                        }
                    } else if (packet instanceof C03PacketPlayer) {
                        cQ.forEach(PacketUtil::sendNoEvent);
                        cQ.clear();
                        cS = false;
                    }
                }
            } else {
                cQ.forEach(PacketUtil::sendNoEvent);
                cQ.clear();
                cR = false;
                cT.clear();
                if (aEg.thePlayer.ticksExisted < 10 && cP) {
                    saveLatestConfig();
                    cP = false;
                }
            }
        }
    };
    @EventLink(value = 0)
    public final Listener<WorldChangeEvent> onWorldChange = var0 -> {
        cQ.clear();
        cR = false;
    };
    @EventLink(value = 0)
    public final Listener<ServerJoinEvent> onServerJoin = var0 -> {
        cQ.clear();
        cR = false;
    };

    public PacketQueueComponent() {
    }

    public static void a(Class<?>... type) {
        cT = new ArrayList<>(Arrays.asList(type));
        cU.aX();
    }

    /** 配置写盘会遍历所有模块的值，必须在主线程执行；包事件本身跑在 Netty 线程。 */
    private static void saveLatestConfig() {
        if (aEg == null) {
            return;
        }
        aEg.addScheduledTask(() -> Client.a.getConfigManager().tn());
    }

    public static void dispatch() {
        cS = true;
    }
}
