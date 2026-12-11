package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.exploit.StaffDetector;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.Locale;
import net.minecraft.entity.player.EntityPlayer;

/**
 * AutoLeave，移植自 Augustus（核心危险条件）：
 * 低血 / 落入岩浆 / 落入水中 / 死亡 / AFK 超时时自动断开服务器，避免被反作弊连坐或掉分。
 * 与 AutoLog（低血/附近有玩家）独立：本模块补充岩浆/水/死亡触发与 AFK 计时。
 * AFK 判定：超过设定秒数无输入/位移/转向即断开（可关）。Staff 判定：借 StaffDetector 名单，在场有 staff 即断开（可关）。按键离开依赖输入钩子，未复刻（已记录）。
 * 触发后置位 triggered 防止重复发包，重新启用时复位。
 */
@ModuleInfo(aliases = {"AutoLeave - Augustus"}, description = "危险条件自动断开（移植自 Augustus 核心）", category = Category.PLAYER)
public final class AutoLeaveAugustus extends Module {

    private final BooleanValue leaveOnLowHealth = new BooleanValue("Leave On Low Health", this, false);
    private final NumberValue hearts = new NumberValue("Hearts", this, 4.0, 0.0, 20.0, 0.5);
    private final BooleanValue leaveInLava = new BooleanValue("Leave In Lava", this, false);
    private final BooleanValue leaveInWater = new BooleanValue("Leave In Water", this, false);
    private final BooleanValue leaveOnDeath = new BooleanValue("Leave On Death", this, true);
    private final BooleanValue leaveIfAfk = new BooleanValue("Leave If AFK", this, false);
    private final NumberValue afkSeconds = new NumberValue("AFK Seconds", this, 300.0, 10.0, 3600.0, 10.0);
    private final BooleanValue leaveIfStaff = new BooleanValue("Leave If Staff Arrives", this, false);

    private boolean triggered;
    private boolean afkInit;
    private long lastActivity;
    private double lastX;
    private double lastY;
    private double lastZ;
    private float lastYaw;
    private float lastPitch;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.triggered) {
            return;
        }
        long now = System.currentTimeMillis();
        this.updateAfkTimer(now);
        float health = aEg.thePlayer.getHealth();
        boolean lowHealth = this.leaveOnLowHealth.wo() && health > 0.0F && health <= this.hearts.wo().floatValue();
        boolean lava = this.leaveInLava.wo() && aEg.thePlayer.isInLava();
        boolean water = this.leaveInWater.wo() && aEg.thePlayer.isInWater();
        boolean death = this.leaveOnDeath.wo() && health <= 0.0F;
        boolean afk = this.leaveIfAfk.wo() && now - this.lastActivity > this.afkSeconds.wo().longValue() * 1000L;
        boolean staff = this.leaveIfStaff.wo() && this.staffNearby();
        if (lowHealth || lava || water || death || afk || staff) {
            this.triggered = true;
            aEg.theWorld.sendQuittingDisconnectingPacket();
        }
    };

    /** 有输入/位移/转向即视为“在线”，刷新活动时间；首帧只初始化基准。 */
    private void updateAfkTimer(long now) {
        double x = aEg.thePlayer.posX;
        double y = aEg.thePlayer.posY;
        double z = aEg.thePlayer.posZ;
        float yaw = aEg.thePlayer.pl;
        float pitch = aEg.thePlayer.rotationPitch;
        if (!this.afkInit) {
            this.afkInit = true;
            this.lastActivity = now;
        } else {
            double dx = x - this.lastX;
            double dy = y - this.lastY;
            double dz = z - this.lastZ;
            boolean moved = dx * dx + dy * dy + dz * dz > 1.0E-4;
            boolean rotated = Math.abs(yaw - this.lastYaw) > 0.1F || Math.abs(pitch - this.lastPitch) > 0.1F;
            if (moved || rotated || this.hasInput()) {
                this.lastActivity = now;
            }
        }
        this.lastX = x;
        this.lastY = y;
        this.lastZ = z;
        this.lastYaw = yaw;
        this.lastPitch = pitch;
    }

    private boolean hasInput() {
        return aEg.gameSettings.keyBindForward.isKeyDown() || aEg.gameSettings.keyBindBack.isKeyDown()
                || aEg.gameSettings.keyBindLeft.isKeyDown() || aEg.gameSettings.keyBindRight.isKeyDown()
                || aEg.gameSettings.keyBindJump.isKeyDown() || aEg.gameSettings.keyBindSneak.isKeyDown()
                || aEg.gameSettings.cgK.isKeyDown() || aEg.gameSettings.cgI.isKeyDown();
    }

    /** 借助 StaffDetector 名单：在场有他人被判定为 staff 即返回 true。 */
    private boolean staffNearby() {
        StaffDetector detector = this.e(StaffDetector.class);
        if (detector == null || !detector.isEnabled()) {
            return false;
        }
        for (EntityPlayer pw : aEg.theWorld.playerEntities) {
            if (pw != aEg.thePlayer && detector.w(pw.getName().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onEnable() {
        this.triggered = false;
        this.afkInit = false;
    }
}
