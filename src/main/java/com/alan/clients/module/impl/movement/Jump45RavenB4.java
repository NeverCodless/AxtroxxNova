package com.alan.clients.module.impl.movement;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * 45 Jump，移植自 RavenB4：
 * 空中冲刺且无横向输入时，请求约 45° 的静默 yaw，利用服务端移动方向获得斜向加速。
 */
@ModuleInfo(aliases = {"45 Jump - RavenB4"}, description = "空中冲刺 45 度加速（移植自 RavenB4）", category = Category.MOVEMENT)
public final class Jump45RavenB4 extends Module {

    private final BooleanValue flying = new BooleanValue("Flying", this, true);
    private final BooleanValue holdingBlocks = new BooleanValue("Holding blocks", this, true);
    private final BooleanValue holdingBow = new BooleanValue("Holding bow", this, true);
    private final BooleanValue holdingThrowable = new BooleanValue("Holding throwable", this, true);
    private final BooleanValue holdingRod = new BooleanValue("Holding rod", this, true);
    private final BooleanValue inLiquid = new BooleanValue("In liquid", this, true);

    private boolean rotating;
    private float offset;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null || !this.shouldRotate()) {
            this.rotating = false;
            return;
        }
        if (!this.rotating) {
            this.rotating = true;
            this.offset = 45.0F + (float) ((Math.random() - 0.5) * 0.6);
        }
        RotationComponent.a(new Vector2f(aEg.thePlayer.pl + this.offset, aEg.thePlayer.rotationPitch),
                180.0, MovementFix.NORMAL, null, true, false);
    };

    private boolean shouldRotate() {
        if (aEg.thePlayer.onGround || !aEg.thePlayer.isSprinting()) {
            return false;
        }
        if (aEg.gameSettings.keyBindLeft.isKeyDown() || aEg.gameSettings.keyBindRight.isKeyDown()) {
            return false;
        }
        if (this.flying.wo() && aEg.thePlayer.capabilities.isFlying) {
            return false;
        }
        if (this.inLiquid.wo() && (aEg.thePlayer.isInWater() || aEg.thePlayer.isInLava())) {
            return false;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        Item item = held == null ? null : held.getItem();
        if (item == null) {
            return true;
        }
        if (this.holdingBlocks.wo() && item instanceof ItemBlock) {
            return false;
        }
        if (this.holdingBow.wo() && item == Items.bow) {
            return false;
        }
        if (this.holdingThrowable.wo() && (item == Items.egg || item == Items.snowball
                || item == Items.ender_pearl || item == Items.experience_bottle)) {
            return false;
        }
        return !this.holdingRod.wo() || item != Items.fishing_rod;
    }

    @Override
    public void onDisable() {
        this.rotating = false;
    }
}
