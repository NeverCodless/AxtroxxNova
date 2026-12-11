package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Mouse;

/**
 * SafeWalk，移植自 RavenB4 EDGE 模式：
 * 在地面且满足俯角/右键/方块/前进条件时，按 motion 预判下一步是否踩空，踩空前自动潜行。
 * 与项目已有 SafeWalk 独立；不含 SCAFFOLD/SNEAK_STATE 模式。
 */
@ModuleInfo(aliases = {"SafeWalk - RavenB4"}, description = "边缘自动潜行（RavenB4 变体）", category = Category.COMBAT)
public final class SafeWalkRavenB4 extends Module {

    private final NumberValue tolerance = new NumberValue("Edge tolerance", this, 0.15, 0.05, 0.3, 0.05);
    private final NumberValue minimumPitch = new NumberValue("Minimum pitch", this, 0.0, -90.0, 90.0, 1.0);
    private final BooleanValue blocksOnly = new BooleanValue("Blocks only", this, true);
    private final BooleanValue disableOnForward = new BooleanValue("Disable on forward", this, false);
    private final BooleanValue onlyRightClicking = new BooleanValue("Only while right clicking", this, false);
    private final BooleanValue onlyWhileSneaking = new BooleanValue("Only while sneaking", this, false);

    private boolean forced;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || !aEg.thePlayer.onGround || !this.conditions() || !this.atEdge()) {
            this.release();
            return;
        }
        KeyBinding.setKeyBindState(aEg.gameSettings.keyBindSneak.getKeyCode(), true);
        this.forced = true;
    };

    private boolean conditions() {
        if (aEg.thePlayer.rotationPitch < this.minimumPitch.wo().doubleValue()
                || this.onlyRightClicking.wo() && !Mouse.isButtonDown(1)
                || this.onlyWhileSneaking.wo() && !GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak)
                || this.disableOnForward.wo() && GameSettings.isKeyDown(aEg.gameSettings.keyBindForward)) {
            return false;
        }
        if (!this.blocksOnly.wo()) {
            return true;
        }
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemBlock;
    }

    private boolean atEdge() {
        double x = aEg.thePlayer.posX + aEg.thePlayer.motionX;
        double z = aEg.thePlayer.posZ + aEg.thePlayer.motionZ;
        double y = aEg.thePlayer.getEntityBoundingBox().minY - 0.01;
        double t = this.tolerance.wo().doubleValue();
        int by = MathHelper.floor_double(y);
        int x1 = MathHelper.floor_double(x - t);
        int z1 = MathHelper.floor_double(z - t);
        int x2 = MathHelper.floor_double(x + t);
        int z2 = MathHelper.floor_double(z + t);
        return this.isAir(x1, by, z1) || this.isAir(x2, by, z1) || this.isAir(x1, by, z2) || this.isAir(x2, by, z2);
    }

    private boolean isAir(int x, int y, int z) {
        Block block = aEg.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock();
        return block == null || !block.getMaterial().isSolid();
    }

    private void release() {
        if (this.forced && aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.keyBindSneak.getKeyCode(),
                    GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak));
        }
        this.forced = false;
    }

    @Override
    public void onDisable() {
        this.release();
    }
}