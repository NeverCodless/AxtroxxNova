package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * AutoDisable，移植自 Augustus（核心：传送 / 进图触发）。
 * 服务端下发 S08 位置纠正包、且“传送前坐标 → 目标坐标”的距离超过阈值时，
 * 或（可选）加载新世界时，把勾选分类里所有已开启的模块一次性关掉（进图/被 /warp 拉走/被反作弊回拉时立刻熄火）。
 * 参考还有“逐模块延迟静默 N 毫秒再回滚”的 Expert 模式，依赖其动态设置生成，Nova 值系统无法等价复刻，未列；
 * 这里保留 Simple 核心语义：按分类批量关闭、条件可配、默认关闭。
 * 距离在 Netty 线程用传送前坐标算（S08 到达时玩家仍在旧位置），改模块状态切主线程执行。
 */
@ModuleInfo(aliases = {"AutoDisable - Augustus"}, description = "大距离传送时按分类自动关闭模块（移植自 Augustus）", category = Category.PLAYER)
public final class AutoDisableAugustus extends Module {

    private final BooleanValue disableOnTeleport = new BooleanValue("Disable on Teleport", this, false);
    private final NumberValue minTeleportDistance = new NumberValue("Min Teleport Distance", this, 50.0, 0.0, 1000.0, 1.0);
    private final BooleanValue disableOnWorldLoad = new BooleanValue("Disable on World Load", this, false);
    // 延迟恢复：关闭后 N 毫秒自动重新启用原为开启的模块（对齐参考 RetoggleModulesAfterXMs；
    // 参考的“强制静默锁定”依赖其 toggleLocked 机制，Nova 无对应原语，未复刻）
    private final NumberValue retoggleAfter = new NumberValue("Retoggle After (ms)", this, 0.0, 0.0, 5000.0, 100.0);
    private final BooleanValue combat = new BooleanValue("Combat", this, true);
    private final BooleanValue movement = new BooleanValue("Movement", this, true);
    private final BooleanValue player = new BooleanValue("Player", this, false);
    private final BooleanValue render = new BooleanValue("Render", this, false);
    private final BooleanValue exploit = new BooleanValue("Exploit", this, true);
    private final BooleanValue ghost = new BooleanValue("Ghost", this, true);

    private final List<Module> toRetoggle = new ArrayList<>();
    private long retoggleAt;

    @EventLink
    public final Listener<PacketReceiveEvent> onReceive = event -> {
        if (!(event.getPacket() instanceof S08PacketPlayerPosLook) || aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!this.disableOnTeleport.wo()) {
            return;
        }
        S08PacketPlayerPosLook packet = (S08PacketPlayerPosLook) event.getPacket();
        double dx = packet.x - aEg.thePlayer.posX;
        double dy = packet.y - aEg.thePlayer.posY;
        double dz = packet.z - aEg.thePlayer.posZ;
        if (Math.sqrt(dx * dx + dy * dy + dz * dz) < this.minTeleportDistance.wo().doubleValue()) {
            return;
        }
        // 传送包在 Netty 线程处理；改模块状态必须回主线程，避免跨线程改事件总线/渲染状态
        MainThreadUtil.run(this::disableSelectedCategories);
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (this.toRetoggle.isEmpty() || System.currentTimeMillis() < this.retoggleAt) {
            return;
        }
        this.retoggleNow();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 参考在 loadWorld 时关闭配置模块；WorldChange 在客户端主线程派发，直接执行
        if (this.disableOnWorldLoad.wo()) {
            this.disableSelectedCategories();
        }
    };

    private void disableSelectedCategories() {
        if (Client.a == null || Client.a.g() == null) {
            return;
        }
        long delay = this.retoggleAfter.wo().longValue();
        for (Module module : Client.a.g().getAll()) {
            if (module == this || !module.isEnabled()) {
                continue;
            }
            if (this.isSelected(module.getModuleInfo().category())) {
                module.setEnabled(false);
                if (delay > 0L) {
                    this.toRetoggle.add(module);
                }
            }
        }
        if (delay > 0L) {
            this.retoggleAt = System.currentTimeMillis() + delay;
        }
    }

    /** 到期恢复：把此前被关闭的模块重新启用。 */
    private void retoggleNow() {
        for (Module module : this.toRetoggle) {
            if (module != this && !module.isEnabled()) {
                module.setEnabled(true);
            }
        }
        this.toRetoggle.clear();
    }

    private boolean isSelected(Category category) {
        switch (category) {
            case COMBAT:
                return this.combat.wo();
            case MOVEMENT:
                return this.movement.wo();
            case PLAYER:
                return this.player.wo();
            case RENDER:
                return this.render.wo();
            case EXPLOIT:
                return this.exploit.wo();
            case GHOST:
                return this.ghost.wo();
            default:
                return false;
        }
    }

    @Override
    public void onDisable() {
        // 关闭本模块时不再自动恢复（避免用户手动关掉后模块又被打开）
        this.toRetoggle.clear();
        this.retoggleAt = 0L;
    }
}
