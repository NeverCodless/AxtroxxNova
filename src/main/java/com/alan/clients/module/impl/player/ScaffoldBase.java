package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.l;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * Scaffold 公共底座 v2。
 * 只保留"选目标格 + 切槽 + 转向 + 发包"这套所有客户端都绕不开的骨架；
 * 各客户端自己的模式（Telly / KeepY / GodBridge / BlockIn / Eagle / Tower 变体）
 * 在 {@link #placementTarget(String)} 与各子类的 towerMotion 里真实实现，不再只换默认值。
 */
public abstract class ScaffoldBase extends Module {

    protected ModeValue mode;
    protected NumberValue placeRange;
    protected NumberValue rotationSpeed;
    protected NumberValue placeDelay;
    protected BooleanValue rotate;
    protected BooleanValue sneak;
    protected BooleanValue tower;
    protected BooleanValue multiPlace;

    /** 塔的起跳初速度，各客户端不同（Myau Extra / LB StableMotion 等）。 */
    protected double defaultTowerMotion = 0.42;

    private int lastSlot = -1;
    private int delayCounter;
    private int airTicks;
    private int groundTicks;
    private int rotationTickCounter;
    private BlockPos tellyOrigin;
    private double keepY = Double.NaN;
    private boolean sneaking;

    protected ScaffoldBase(String[] modes, String defaultMode, boolean sneakDefault, boolean rotateDefault) {
        SubMode[] subModes = new SubMode[modes.length];
        for (int i = 0; i < modes.length; i++) {
            subModes[i] = new SubMode(modes[i]);
        }
        this.mode = new ModeValue("Mode", this).add(subModes).setDefault(defaultMode);
        this.placeRange = new NumberValue("Place Range", this, 4.0, 1.0, 6.0, 0.1);
        this.rotationSpeed = new NumberValue("Rotation Speed", this, 10.0, 1.0, 180.0, 1.0);
        this.placeDelay = new NumberValue("Place Delay", this, 1.0, 1.0, 4.0, 1.0);
        this.rotate = new BooleanValue("Rotate", this, rotateDefault);
        this.sneak = new BooleanValue("Sneak", this, sneakDefault);
        this.tower = new BooleanValue("Tower", this, false);
        this.multiPlace = new BooleanValue("Multi Place", this, false);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.tickCounters();
        if (aEg.currentScreen != null) {
            this.releaseSneak();
            return;
        }
        if (this.delayCounter > 0) {
            this.delayCounter--;
            return;
        }

        String currentMode = this.mode.wo().getName();
        this.handleTowerAndTelly(currentMode);

        if (!this.allowPlacement(currentMode)) {
            this.releaseSneak();
            return;
        }

        BlockPos target = this.placementTarget(currentMode);
        if (target == null) {
            // 没目标时不要一直潜行，否则玩家会被自己卡住
            if (this.eagleSneak() && this.isEagleEdge()) {
                this.setSneak(true);
            } else {
                this.releaseSneak();
            }
            return;
        }

        if (this.sneak.wo()) {
            this.setSneak(true);
        }

        boolean placed = this.placeBlock(target);
        if (placed) {
            this.delayCounter = Math.max(0, this.placeDelay.wo().intValue() - 1);
            if (this.multiPlace.wo()) {
                this.placeExtra(currentMode);
            }
        } else if (this.sneak.wo()) {
            this.releaseSneak();
        }
    };

    /** 各客户端可覆盖：返回 false 表示这一 tick 完全不考虑放置（例如 Legit 模式没按潜行）。 */
    protected boolean allowPlacement(String currentMode) {
        return true;
    }

    /** Eagle：没方块可放、且即将踩空时自动潜行。 */
    protected boolean eagleSneak() {
        return false;
    }

    /** 转向速度，子类可按客户端设置覆盖（Snap 直接 180）。 */
    protected double rotationSpeed() {
        return this.rotationSpeed.wo().doubleValue();
    }

    /** 每 N tick 更新一次转向，模拟低转速。 */
    protected int rotationTickDelay() {
        return 1;
    }

    /** 塔的初速度，各客户端不同。 */
    protected double towerMotion() {
        return this.defaultTowerMotion;
    }

    /** 客户端自己的塔开关（例如 Myau 的 Tower Mode = NONE 时禁用）。 */
    protected boolean towerAllowed() {
        return true;
    }

    protected boolean shouldSwing() {
        return true;
    }

    protected int airTicks() {
        return this.airTicks;
    }

    /** 各客户端可覆盖：额外的放置位置（Raven MultiPlace、Expo DownPlace 等）。 */
    protected void placeExtra(String currentMode) {
        BlockPos below = this.belowPos(0.0, 0.0);
        if (below != null) {
            this.placeBlock(below);
        }
    }

    /**
     * 塔与 Telly 的起跳逻辑。
     * Tower：按住空格时把初速度固定为客户端自己的值（0.42 / 0.5 / 0.41982 …）。
     * Telly：起跳瞬间记录起跳点，空中把方块垫在起跳点正下方，形成"跳搭"。
     */
    private void handleTowerAndTelly(String currentMode) {
        boolean jumpKey = aEg.gameSettings.keyBindJump.isKeyDown();
        boolean isTelly = currentMode.toLowerCase().contains("telly");

        if ((this.tower.wo() || "Tower".equals(currentMode)) && jumpKey && aEg.thePlayer.onGround
                && this.towerAllowed()) {
            // 必须先 jump() 再覆盖 motionY：jump() 内部会把 motionY 写回 0.42
            aEg.thePlayer.jump();
            aEg.thePlayer.motionY = this.towerMotion();
        }

        if (isTelly && aEg.thePlayer.onGround && (MoveUtil.isMoving() || jumpKey)) {
            this.tellyOrigin = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
            aEg.thePlayer.jump();
        }
        // KeepY 在起跳/启用时锁定 Y，落地后重新采样
        if (aEg.thePlayer.onGround) {
            this.keepY = Math.floor(aEg.thePlayer.posY);
        }
    }

    protected BlockPos placementTarget(String currentMode) {
        switch (currentMode) {
            case "Tower":
                return this.belowPos(0.0, 0.0);
            case "Telly":
            case "Old Telly":
            case "Telly Bridge":
            case "EXTRATELLY":
                // 空中垫在起跳点下方；落地后回到普通放置
                if (!aEg.thePlayer.onGround && this.tellyOrigin != null) {
                    return this.replaceable(this.tellyOrigin.down()) ? this.tellyOrigin.down() : null;
                }
                return this.normalTarget();
            case "Keep Y":
            case "KeepY":
                if (Double.isNaN(this.keepY) || aEg.thePlayer.posY - this.keepY > 1.2) {
                    return null;
                }
                return this.belowPos(0.0, 0.0);
            case "GodBridge":
                if (!MoveUtil.isMoving()) {
                    return null;
                }
                // 走到边缘自动起跳，模拟 godbridge 的"跳着铺"
                if (aEg.thePlayer.onGround && this.isEdge()) {
                    aEg.thePlayer.jump();
                }
                return this.belowPos(aEg.thePlayer.motionX * 0.6, aEg.thePlayer.motionZ * 0.6);
            case "BlockIn":
                return this.frontPos(1.0, 0.0);
            case "Legit":
                return this.normalTarget();
            default:
                return this.normalTarget();
        }
    }

    /** Normal：移动时铺前方一格，静止时补脚下。 */
    private BlockPos normalTarget() {
        if (MoveUtil.isMoving() && aEg.thePlayer.onGround) {
            BlockPos ahead = this.aheadPos(0.8);
            if (ahead != null) {
                return ahead;
            }
        }
        return this.belowPos(0.0, 0.0);
    }

    private void tickCounters() {
        if (aEg.thePlayer.onGround) {
            this.groundTicks++;
            this.airTicks = 0;
        } else {
            this.airTicks++;
            this.groundTicks = 0;
        }
        this.rotationTickCounter++;
    }

    private void setSneak(boolean state) {
        if (this.sneaking != state) {
            aEg.thePlayer.setSneaking(state);
            this.sneaking = state;
        }
    }

    private void releaseSneak() {
        if (this.sneaking) {
            aEg.thePlayer.setSneaking(false);
            this.sneaking = false;
        }
    }

    /** Eagle：脚下前方 0.6 格内即将踩空。 */
    protected boolean isEagleEdge() {
        if (!MoveUtil.isMoving() || !aEg.thePlayer.onGround) {
            return false;
        }
        double speed = Math.hypot(aEg.thePlayer.motionX, aEg.thePlayer.motionZ);
        if (speed < 0.03) {
            return false;
        }
        double nx = aEg.thePlayer.posX + aEg.thePlayer.motionX / speed * 0.6;
        double nz = aEg.thePlayer.posZ + aEg.thePlayer.motionZ / speed * 0.6;
        return this.replaceable(new BlockPos(nx, aEg.thePlayer.posY - 1.0, nz));
    }

    private boolean isEdge() {
        return this.isEagleEdge();
    }

    protected BlockPos belowPos(double offsetX, double offsetZ) {
        BlockPos pos = new BlockPos(aEg.thePlayer.posX + offsetX, aEg.thePlayer.posY - 1.0, aEg.thePlayer.posZ + offsetZ);
        return this.replaceable(pos) && this.hasNeighbour(pos) ? pos : null;
    }

    protected BlockPos aheadPos(double scale) {
        BlockPos pos = new BlockPos(aEg.thePlayer.posX + aEg.thePlayer.motionX * scale,
                aEg.thePlayer.posY - 1.0,
                aEg.thePlayer.posZ + aEg.thePlayer.motionZ * scale);
        return this.replaceable(pos) && this.hasNeighbour(pos) ? pos : null;
    }

    /** BlockIn：在前进方向、脚部高度堵一格。 */
    protected BlockPos frontPos(double scale, double yOffset) {
        double dx = aEg.thePlayer.motionX;
        double dz = aEg.thePlayer.motionZ;
        double len = Math.hypot(dx, dz);
        if (len < 0.03) {
            double yaw = Math.toRadians(aEg.thePlayer.pl);
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
            len = 1.0;
        }
        BlockPos pos = new BlockPos(aEg.thePlayer.posX + dx / len * scale,
                aEg.thePlayer.posY + yOffset,
                aEg.thePlayer.posZ + dz / len * scale);
        return this.replaceable(pos) && this.hasNeighbour(pos) ? pos : null;
    }

    private boolean replaceable(BlockPos pos) {
        Block block = aEg.theWorld.getBlockState(pos).getBlock();
        return block instanceof BlockAir || block.getMaterial().isReplaceable();
    }

    /** 必须有相邻实体面，否则发包会被服务端直接拒绝。 */
    private boolean hasNeighbour(BlockPos pos) {
        for (EnumFacing facing : EnumFacing.values()) {
            if (!(aEg.theWorld.getBlockState(pos.offset(facing)).getBlock() instanceof BlockAir)) {
                return true;
            }
        }
        return false;
    }

    protected boolean placeBlock(BlockPos target) {
        int slot = this.findBlockSlot();
        if (slot == -1) {
            return false;
        }

        BlockPos click = null;
        EnumFacing face = null;
        for (EnumFacing facing : EnumFacing.values()) {
            BlockPos neighbour = target.offset(facing);
            if (!this.replaceable(neighbour)) {
                click = neighbour;
                face = facing.getOpposite();
                break;
            }
        }
        if (click == null) {
            return false;
        }

        // 用眼睛到点击面的真实命中点算距离与角度，避免"隔半格"被服务端判定超距
        double eyeX = aEg.thePlayer.posX;
        double eyeY = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double eyeZ = aEg.thePlayer.posZ;
        double hitX = click.getX() + 0.5 + face.getFrontOffsetX() * 0.5;
        double hitY = click.getY() + 0.5 + face.getFrontOffsetY() * 0.5;
        double hitZ = click.getZ() + 0.5 + face.getFrontOffsetZ() * 0.5;

        double dx = hitX - eyeX;
        double dy = hitY - eyeY;
        double dz = hitZ - eyeZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (Math.sqrt(dx * dx + dy * dy + dz * dz) > this.placeRange.wo().doubleValue()) {
            return false;
        }

        if (this.rotate.wo()) {
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
            // Rotation Tick：每 N tick 才更新一次视角，模拟低转速
            if (this.rotationTickCounter % Math.max(1, this.rotationTickDelay()) == 0) {
                RotationComponent.setRotations(new Vector2f(yaw, pitch), this.rotationSpeed(), MovementFix.NORMAL);
            }
        }

        ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
        if (slot != aEg.thePlayer.inventory.currentItem) {
            aEg.thePlayer.inventory.currentItem = slot;
            PacketUtil.send(new l(slot));
        }
        PacketUtil.send(new C08PacketPlayerBlockPlacement(click, face.getIndex(), stack, 0.5f, 0.5f, 0.5f));
        if (this.shouldSwing()) {
            aEg.thePlayer.swingItem();
        }
        this.lastSlot = slot;
        return true;
    }

    private int findBlockSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() instanceof ItemBlock && stack.stackSize > 0) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void onDisable() {
        this.delayCounter = 0;
        this.tellyOrigin = null;
        this.keepY = Double.NaN;
        this.releaseSneak();
        if (aEg.thePlayer != null && this.lastSlot != -1) {
            aEg.thePlayer.inventory.currentItem = this.lastSlot;
            // 关闭时切回原槽同样要同步，否则服务端一直停留在方块槽
            PacketUtil.send(new l(this.lastSlot));
            this.lastSlot = -1;
        }
    }
}
