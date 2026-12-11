package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Mouse;

/**
 * FastPlace，移植自 RavenB4：
 * 按住右键放方块时把 rightClickDelayTimer 压到 Delay tick，支持最小按住时间、俯角检查、
 * 仅方块/梯子开关。与项目已有 FastPlace 独立。
 */
@ModuleInfo(aliases = {"FastPlace - RavenB4"}, description = "快速放置方块（移植自 RavenB4）", category = Category.COMBAT)
public final class FastPlaceRavenB4 extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 1.0, 1.0, 4.0, 1.0);
    private final NumberValue minimumHoldTime = new NumberValue("Minimum Hold Time", this, 0.0, 0.0, 500.0, 10.0);
    private final BooleanValue allowLadders = new BooleanValue("Allow ladders", this, true);
    private final BooleanValue blocksOnly = new BooleanValue("Blocks only", this, false);
    private final BooleanValue pitchCheck = new BooleanValue("Pitch check", this, false);
    private final BooleanValue disableLeft = new BooleanValue("Disable while left click", this, false);

    private long holdStart;
    private boolean applied;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.thePlayer.capabilities.isFlying
                || this.pitchCheck.wo() && aEg.thePlayer.rotationPitch < 65.0F
                || this.disableLeft.wo() && Mouse.isButtonDown(0)
                || !this.validHeld()) {
            this.reset();
            return;
        }
        if (this.minimumHoldTime.wo().doubleValue() > 0.0) {
            if (!Mouse.isButtonDown(1)) {
                this.holdStart = 0L;
                this.reset();
                return;
            }
            if (this.holdStart == 0L) {
                this.holdStart = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - this.holdStart < this.minimumHoldTime.wo().doubleValue() - 10.0) {
                return;
            }
        }
        aEg.rightClickDelayTimer = (int)this.delay.wo().doubleValue();
        this.applied = true;
    };

    private boolean validHeld() {
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return false;
        }
        if (!this.blocksOnly.wo()) {
            return true;
        }
        return this.allowLadders.wo() && ((ItemBlock) (held.getItem())).getBlock() == Blocks.ladder;
    }

    private void reset() {
        this.holdStart = 0L;
        if (this.applied && aEg.thePlayer != null) {
            aEg.rightClickDelayTimer = 4;
            this.applied = false;
        }
    }

    @Override
    public void onDisable() {
        this.applied = true;
        this.reset();
    }
}