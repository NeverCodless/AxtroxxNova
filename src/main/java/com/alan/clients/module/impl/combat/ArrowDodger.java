package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.projectile.EntityArrow;

/**
 * ArrowDodger：检测正在接近的箭，提前侧跳/起跳。
 * PreUpdate 早于本帧输入刷新，只记录意图；MoveInputEvent 在移动施加前修改输入。
 */
@ModuleInfo(aliases = {"ArrowDodger"}, description = "来箭自动侧跳（OpenAugustus 参考）", category = Category.COMBAT)
public final class ArrowDodger extends Module {
    private final NumberValue range = new NumberValue("Range", this, 5.0, 1.0, 12.0, 0.5);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 600.0, 100.0, 3000.0, 50.0);
    private final BooleanValue strafe = new BooleanValue("Strafe", this, true);
    private final BooleanValue jump = new BooleanValue("Jump", this, true);
    private int direction;
    private boolean shouldJump;
    private long nextDodge;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        this.direction = 0;
        this.shouldJump = false;
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextDodge) {
            return;
        }
        double rangeSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        for (net.minecraft.entity.Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityArrow) || ((EntityArrow) (entity)).shootingEntity == aEg.thePlayer) {
                continue;
            }
            double dx = aEg.thePlayer.posX - ((EntityArrow) (entity)).posX;
            double dy = aEg.thePlayer.posY - ((EntityArrow) (entity)).posY;
            double dz = aEg.thePlayer.posZ - ((EntityArrow) (entity)).posZ;
            if (dx * dx + dy * dy + dz * dz > rangeSq) {
                continue;
            }
            // 箭的位移向量与“箭→玩家”同向，说明正在接近
            if (dx * ((EntityArrow) (entity)).motionX + dy * ((EntityArrow) (entity)).motionY + dz * ((EntityArrow) (entity)).motionZ <= 0.0) {
                continue;
            }
            this.direction = (aEg.thePlayer.ticksExisted & 1) == 0 ? 1 : -1;
            this.shouldJump = this.jump.wo() && aEg.thePlayer.onGround;
            this.nextDodge = now + this.cooldown.wo().longValue();
            break;
        }
    };

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (this.strafe.wo() && this.direction != 0) {
            event.setStrafe(this.direction);
        }
        if (this.shouldJump) {
            event.setJump(true);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.nextDodge = 0L;

    @Override
    public void onEnable() {
        this.nextDodge = 0L;
    }

    @Override
    public void onDisable() {
        this.direction = 0;
        this.shouldJump = false;
    }
}