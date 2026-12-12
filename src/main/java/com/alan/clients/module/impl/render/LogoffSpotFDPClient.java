package com.alan.clients.module.impl.render;

import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

import javax.vecmath.Vector4d;
import java.awt.Color;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * LogoffSpot，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 记录范围内玩家最后出现的位置，消失后在该处画框 + 名牌（名字与距离），
 * 重新出现或走近后移除。用于追踪下线/逃跑的对手。
 */
@ModuleInfo(aliases = {"LogoffSpot - FDPClient"}, description = "玩家下线位置标记（移植自 FDPClient）", category = Category.RENDER)
public final class LogoffSpotFDPClient extends Module {

    private final NumberValue maxTrackDistance = new NumberValue("Max Track Distance", this, 64.0, 8.0, 256.0, 1.0);
    private final NumberValue clearDistance = new NumberValue("Clear Distance", this, 4.0, 1.0, 16.0, 0.5);
    private final BooleanValue sendInChat = new BooleanValue("Send In Chat", this, false);
    private final ColorValue color = new ColorValue("Color", this, new Color(255, 170, 0));
    private final NumberValue spotLifetime = new NumberValue("Spot Lifetime", this, 300.0, 30.0, 3600.0, 10.0);

    private final Map<String, Vec3> lastSeen = new HashMap<>();
    private final Map<String, Spot> spots = new HashMap<>();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        double max = this.maxTrackDistance.wo().doubleValue();
        long now = System.currentTimeMillis();
        Map<String, Vec3> current = new HashMap<>();
        Set<String> allNames = new HashSet<>();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead) {
                continue;
            }
            allNames.add(player.getName());
            if (aEg.thePlayer.getDistanceToEntity(player) > max) {
                continue;
            }
            current.put(player.getName(), player.getPositionVector());
        }
        for (Map.Entry<String, Vec3> entry : this.lastSeen.entrySet()) {
            String name = entry.getKey();
            // 只有真正从世界消失（而非走出追踪距离）才记下线点，避免误标走远的玩家
            if (!current.containsKey(name) && !allNames.contains(name) && !this.spots.containsKey(name)) {
                Vec3 pos = entry.getValue();
                this.spots.put(name, new Spot(pos.xCoord, pos.yCoord, pos.zCoord, now));
                if (this.sendInChat.wo()) {
                    ChatUtil.b("%s disappeared at X:%d Y:%d Z:%d", name,
                            (int) pos.xCoord, (int) pos.yCoord, (int) pos.zCoord);
                }
            }
        }
        double clearSq = this.clearDistance.wo().doubleValue() * this.clearDistance.wo().doubleValue();
        long lifeMs = this.spotLifetime.wo().longValue() * 1000L;
        this.spots.entrySet().removeIf(entry -> {
            Spot spot = entry.getValue();
            if (current.containsKey(entry.getKey())) {
                if (this.sendInChat.wo()) {
                    ChatUtil.b("%s reappeared", entry.getKey());
                }
                return true;
            }
            if (now - spot.createdAt > lifeMs) {
                return true;
            }
            return aEg.thePlayer.getDistanceSq(spot.x, spot.y, spot.z) <= clearSq;
        });
        // 数量上限，淘汰最旧的下线点，防止长局无界增长
        while (this.spots.size() > 128) {
            String oldest = null;
            long oldestTime = Long.MAX_VALUE;
            for (Map.Entry<String, Spot> entry : this.spots.entrySet()) {
                if (entry.getValue().createdAt < oldestTime) {
                    oldestTime = entry.getValue().createdAt;
                    oldest = entry.getKey();
                }
            }
            if (oldest == null) {
                break;
            }
            this.spots.remove(oldest);
        }
        this.lastSeen.clear();
        this.lastSeen.putAll(current);
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        RenderUtil.color(this.color.wo());
        for (Spot spot : this.spots.values()) {
            RenderUtil.drawBoundingBox(new AxisAlignedBB(
                    spot.x - 0.4, spot.y, spot.z - 0.4,
                    spot.x + 0.4, spot.y + 1.8, spot.z + 0.4));
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        for (Map.Entry<String, Spot> entry : this.spots.entrySet()) {
            Spot spot = entry.getValue();
            Vector4d screen = ProjectionComponent.point(spot.x, spot.y + 2.2, spot.z);
            if (screen == null) {
                continue;
            }
            int distance = (int) Math.sqrt(aEg.thePlayer.getDistanceSq(spot.x, spot.y, spot.z));
            String text = entry.getKey() + " [" + distance + "m]";
            float x = (float) screen.x - aEg.fontRendererObj.getStringWidth(text) / 2.0F;
            aEg.fontRendererObj.b(text, x, (float) screen.y, this.color.wo().getRGB());
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    private void reset() {
        this.lastSeen.clear();
        this.spots.clear();
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
    }

    private static final class Spot {
        private final double x;
        private final double y;
        private final double z;
        private final long createdAt;

        private Spot(double x, double y, double z, long createdAt) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.createdAt = createdAt;
        }
    }
}