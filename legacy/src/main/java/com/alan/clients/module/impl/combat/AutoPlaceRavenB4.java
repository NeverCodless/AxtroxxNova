package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * AutoPlace，移植自 RavenB4：
 * 准星指向方块侧面时按 FrameDelay/MinPlaceDelay 自动右键放置，避免同一方块重复、交互方块、
 * 俯角不足。HoldRight/DisableLeft/PitchCheck/SilentSwing 保留。
 */
@ModuleInfo(aliases = {"AutoPlace - RavenB4"}, description = "自动连放方块（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoPlaceRavenB4 extends Module {

    private final NumberValue frameDelay = new NumberValue("Frame Delay", this, 1.0, 0.0, 5.0, 1.0);
    private final NumberValue minPlaceDelay = new NumberValue("Min Place Delay", this, 50.0, 0.0, 500.0, 10.0);
    private final BooleanValue disableLeft = new BooleanValue("Disable left", this, true);
    private final BooleanValue holdRight = new BooleanValue("Hold right", this, false);
    private final BooleanValue pitchCheck = new BooleanValue("Pitch check", this, true);
    private final BooleanValue silentSwing = new BooleanValue("Silent swing", this, false);

    private BlockPos lastPos;
    private int frames;
    private long lastPlace;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.thePlayer.capabilities.isFlying
                || this.pitchCheck.wo() && aEg.thePlayer.rotationPitch < 65.0F
                || this.disableLeft.wo() && Mouse.isButtonDown(0)
                || this.holdRight.wo() && !Mouse.isButtonDown(1)
                || aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBlock)) {
            this.reset();
            return;
        }
        MovingObjectPosition hit = aEg.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || hit.sideHit == EnumFacing.UP || hit.sideHit == EnumFacing.DOWN) {
            this.reset();
            return;
        }
        if (this.frames < this.frameDelay.wo().intValue()) {
            this.frames++;
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastPlace < this.minPlaceDelay.wo().longValue()) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (pos.equals(this.lastPos)) {
            return;
        }
        if (!aEg.thePlayer.isSneaking() && aEg.theWorld.getTileEntity(pos) != null) {
            return;
        }
        if (aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld,
                aEg.thePlayer.getHeldItem(), pos, hit.sideHit, hit.hitVec)) {
            this.lastPlace = now;
            this.lastPos = pos;
            this.frames = 0;
            if (!this.silentSwing.wo()) {
                aEg.thePlayer.swingItem();
            }
        }
    };

    private void reset() {
        this.lastPos = null;
        this.frames = 0;
        this.lastPlace = 0L;
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}