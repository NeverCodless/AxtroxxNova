package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostStrafeEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

/**
 * BridgeAssist，移植自 Slinky（src/logic/block/bridge_assist.cpp）。
 * 边后退边搭桥时，预测下一 tick 的落点，脚下（按 edge_margin 收缩后）没有方块就按住潜行，
 * 落回安全区后再延迟 release_delay tick 松手；可只在你本来按着潜行时生效。
 */
@ModuleInfo(aliases = {"BridgeAssist - Slinky"}, description = "搭桥时自动贴边潜行（移植自 Slinky）", category = Category.MOVEMENT)
public final class BridgeAssistSlinky extends Module {

    private final NumberValue edgeMargin = new NumberValue("edge_margin", this, 0.15, 0.0, 0.4, 0.01);
    private final NumberValue releaseDelay = new NumberValue("release_delay", this, 1.0, 0.0, 10.0, 1.0);
    private final BooleanValue onlyWhileSneakHeld = new BooleanValue("only_while_sneak_held", this, false);
    private final BooleanValue onlyWhenLookingDown = new BooleanValue("only_when_looking_down", this, true);
    private final BooleanValue onlyWhileNotRising = new BooleanValue("only_while_not_rising", this, true);
    private final BooleanValue alsoAirWhileFalling = new BooleanValue("also_air_while_falling", this, false);
    private final BooleanValue requireBlocks = new BooleanValue("require_blocks", this, true);

    private boolean sneakHeldByUs;
    private float releaseTimer;

    // 挂在 PostStrafe：movementInput 已按最新按键刷新、motion 已结算，
    // 此时改潜行才对下一 tick 生效；PreUpdate 早于 updatePlayerMoveState，改了会晚一整 tick
    @EventLink
    public final Listener<PostStrafeEvent> onPostStrafe = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.releaseSneak();
            return;
        }
        KeyBinding sneakKey = aEg.gameSettings.keyBindSneak;
        // 条件不满足就立刻把按键还回去
        // 判断物理按键：玩家若已按住潜行，即使本模块松手也应继续算「按着」
        if (this.onlyWhileSneakHeld.wo() && !isPhysicallyDown(sneakKey)) {
            this.releaseSneak();
            return;
        }
        if (this.onlyWhenLookingDown.wo() && aEg.thePlayer.rotationPitch < 65.0F) {
            this.releaseSneak();
            return;
        }
        // moveForward 此时还是上一 tick 的值，直接看物理按键
        if (this.onlyWhileNotRising.wo() && isPhysicallyDown(aEg.gameSettings.keyBindForward)) {
            this.releaseSneak();
            return;
        }
        if (this.requireBlocks.wo() && (aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBlock))) {
            this.releaseSneak();
            return;
        }

        // 空中仅在允许时参与判定；不允许时不接管，但已经按下的潜行要还回去
        if (!aEg.thePlayer.onGround) {
            if (!this.alsoAirWhileFalling.wo() || aEg.thePlayer.motionY > 0.0) {
                this.releaseSneak();
                return;
            }
        }

        boolean atEdge = this.wouldWalkOffEdge();
        if (atEdge) {
            net.minecraft.client.settings.KeyBinding.setKeyBindState(sneakKey.getKeyCode(), true);
            this.sneakHeldByUs = true;
            this.releaseTimer = this.releaseDelay.wo().floatValue();
            return;
        }
        if (!this.sneakHeldByUs) {
            return;
        }
        // 已经安全：延迟几 tick 再松手，避免贴边来回抖
        if (this.releaseTimer > 0.0F) {
            this.releaseTimer -= 1.0F;
            return;
        }
        this.releaseSneak();
    };

    // 切服/换世界：归还可能仍按着的潜行键
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.releaseSneak();

    @Override
    public void onDisable() {
        this.releaseSneak();
    }

    // 只归还我们自己按下的潜行；玩家自己的按键状态原样保留
    private void releaseSneak() {
        if (this.sneakHeldByUs && aEg.gameSettings != null) {
            KeyBinding sneakKey = aEg.gameSettings.keyBindSneak;
            // 潜行键也可能被玩家改绑到鼠标键，负数键码要走 Mouse
            KeyBinding.setKeyBindState(sneakKey.getKeyCode(), isPhysicallyDown(sneakKey));
        }
        this.sneakHeldByUs = false;
        this.releaseTimer = 0.0F;
    }

    private static boolean isPhysicallyDown(KeyBinding key) {
        int code = key.getKeyCode();
        if (code < 0) {
            return org.lwjgl.input.Mouse.isButtonDown(code + 100);
        }
        return org.lwjgl.input.Keyboard.isKeyDown(code);
    }

    // 下一 tick 的落点（脚底 + motion + 输入推力）四角是否都还踩在方块上
    private boolean wouldWalkOffEdge() {
        net.minecraft.client.entity.EntityPlayerSP player = aEg.thePlayer;
        double feetX = (player.getEntityBoundingBox().minX + player.getEntityBoundingBox().maxX) * 0.5;
        double feetY = player.getEntityBoundingBox().minY - 0.01;
        double feetZ = (player.getEntityBoundingBox().minZ + player.getEntityBoundingBox().maxZ) * 0.5;

        double margin = this.edgeMargin.wo().doubleValue();
        double nextX = feetX + player.motionX;
        double nextZ = feetZ + player.motionZ;
        float yaw = player.pl;
        float forward = isPhysicallyDown(aEg.gameSettings.keyBindForward) ? 1.0F : 0.0F;
        if (isPhysicallyDown(aEg.gameSettings.keyBindBack)) {
            forward -= 1.0F;
        }
        float strafe = isPhysicallyDown(aEg.gameSettings.keyBindLeft) ? 1.0F : 0.0F;
        if (isPhysicallyDown(aEg.gameSettings.keyBindRight)) {
            strafe -= 1.0F;
        }
        if (forward != 0.0F || strafe != 0.0F) {
            float inputLength = MathHelper.sqrt_float(strafe * strafe + forward * forward);
            if (inputLength > 1.0F) {
                strafe /= inputLength;
                forward /= inputLength;
            }
            double sin = MathHelper.sin(yaw * 0.017453292F);
            double cos = MathHelper.cos(yaw * 0.017453292F);
            double speed = player.getAIMoveSpeed();
            nextX += (strafe * cos - forward * sin) * speed;
            nextZ += (forward * cos + strafe * sin) * speed;
        }

        int y = MathHelper.floor_double(feetY);
        int x0 = MathHelper.floor_double(nextX - margin);
        int x1 = MathHelper.floor_double(nextX + margin);
        int z0 = MathHelper.floor_double(nextZ - margin);
        int z1 = MathHelper.floor_double(nextZ + margin);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!aEg.theWorld.isAirBlock(new BlockPos(x, y, z))) {
                    return false;
                }
            }
        }
        return true;
    }
}