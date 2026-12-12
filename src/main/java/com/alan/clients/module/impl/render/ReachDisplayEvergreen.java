package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.DragValue;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.math.RoundingMode;
import java.text.DecimalFormat;

/**
 * ReachDisplay，移植自 Evergreen：
 * 攻击包发出时按「视线到目标碰撞箱的命中点」算距离（与 Evergreen 的算法一致），
 * 3 秒无命中归零。数值四舍五入方式与原版相同（向上取到两位小数）。
 */
@ModuleInfo(aliases = {"ReachDisplay - Evergreen"}, description = "上次命中距离显示（移植自 Evergreen）", category = Category.RENDER)
public final class ReachDisplayEvergreen extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(6.0, 190.0));
    private final DecimalFormat format = new DecimalFormat("#.##");

    private volatile String label = "[Reach: 0]";
    private volatile long lastHit;

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.dq() instanceof C02PacketUseEntity)
                || ((C02PacketUseEntity) (event.dq())).getAction() != C02PacketUseEntity.Action.ATTACK) {
            return;
        }
        Entity entity = ((C02PacketUseEntity) (event.dq())).getEntityFromWorld(aEg.theWorld);
        if (entity == null) {
            return;
        }
        double reach = this.computeReach(entity);
        this.format.setRoundingMode(RoundingMode.CEILING);
        this.label = "[Reach: " + this.format.format(Math.max(0.0, reach)) + "]";
        this.lastHit = System.currentTimeMillis();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 换服/换维度后旧命中距离没有意义
        this.lastHit = 0L;
        this.label = "[Reach: 0]";
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        if (this.lastHit != 0L && System.currentTimeMillis() - this.lastHit > 3000L) {
            this.lastHit = 0L;
            this.label = "[Reach: 0]";
        }
        aEg.fontRendererObj.b(this.label, (float) this.position.apP.x, (float) this.position.apP.y, 0xFFFFFFFF);
    };

    /** 视线与目标碰撞箱（含碰撞边距）的交点距离，超过 6 格视为未命中。 */
    private double computeReach(Entity entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        float border = entity.getCollisionBorderSize();
        box = box.expand(border, border, border);
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        Vec3 look = aEg.thePlayer.getLook(1.0F);
        Vec3 end = eyes.addVector(look.xCoord * 6.0, look.yCoord * 6.0, look.zCoord * 6.0);
        MovingObjectPosition hit = box.calculateIntercept(eyes, end);
        return hit == null ? -1.0 : eyes.distanceTo(hit.hitVec);
    }
}