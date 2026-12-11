package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.util.MathHelper;

/**
 * 多客户端 KillAura 移植的公共底座。
 * 只放"机制"（选目标/排序/转向/发包/APS 节流），
 * 各客户端版本自己的设置项与默认值必须在子类里各自声明，保持原客户端的手感。
 */
public abstract class KillAuraBase extends Module {

    protected final List<EntityLivingBase> candidates = new ArrayList<>();
    protected EntityLivingBase target;
    protected long nextAttackAt;
    protected long lastAttackAt;
    protected long lastSwitchAt;
    protected long nextSwingAt;
    protected int attackCount;

    protected boolean worldReady() {
        return aEg.thePlayer != null && aEg.theWorld != null && aEg.playerController != null;
    }

    /** 拉取候选目标：过滤交给 TargetComponent（自己/好友/Bot/盔甲架/队伍/类型开关） */
    protected void refreshTargets(double range, boolean players, boolean invisibles, boolean animals,
                                  boolean mobs, boolean teammates, double fov, boolean throughWalls) {
        candidates.clear();
        candidates.addAll(TargetComponent.b(players, invisibles, animals, mobs, teammates)
                .stream()
                .filter(Objects::nonNull)
                .filter(e -> !(e instanceof EntityArmorStand))
                .filter(e -> !e.isDead && e.getHealth() > 0.0F)
                .filter(TargetArea::shouldTarget)
                .filter(e -> e != aEg.thePlayer)
                .filter(e -> e != aEg.getRenderViewEntity())
                .filter(e -> PlayerUtil.v(e) <= range)
                .filter(e -> throughWalls || aEg.thePlayer.canEntityBeSeen(e))
                .filter(e -> inFov(e, fov))
                .collect(Collectors.toList()));
    }

    protected boolean inFov(EntityLivingBase entity, double fov) {
        if (fov >= 360.0) {
            return true;
        }
        float diff = Math.abs(MathHelper.wrapAngleTo180_float(RotationUtil.y(entity).getX() - aEg.thePlayer.pl));
        return diff <= fov / 2.0;
    }

    /** 排序名保持各客户端的原叫法，这里做统一映射 */
    protected void sortTargets(List<EntityLivingBase> list, String mode) {
        Comparator<EntityLivingBase> comparator;
        switch (mode == null ? "" : mode) {
            case "Health":
                comparator = Comparator.comparingDouble(EntityLivingBase::getHealth);
                break;
            case "Hurt Time":
            case "HURT_TIME":
                comparator = Comparator.comparingInt(e -> e.hurtResistantTime);
                break;
            case "FoV":
            case "FOV":
            case "VIEW":
                comparator = Comparator.comparingDouble(
                        e -> Math.abs(MathHelper.wrapAngleTo180_float(RotationUtil.y(e).getX() - aEg.thePlayer.pl)));
                break;
            case "Armor":
            case "ARMOR":
                comparator = Comparator.comparingInt(KillAuraBase::armorOf).reversed();
                break;
            case "None":
                return;
            default:
                comparator = Comparator.comparingDouble(PlayerUtil::v);
                break;
        }
        list.sort(comparator);
    }

    protected void rotateTo(EntityLivingBase entity, double speed, MovementFix fix) {
        Vector2f rotation = RotationUtil.y(entity);
        RotationComponent.setRotations(rotation, speed, fix);
    }

    /** 攻击统一走发包，避免 playerController 的老版本校验把命中吞掉 */
    protected void doAttack(EntityLivingBase entity, boolean swing, boolean keepSprint) {
        if (swing) {
            aEg.thePlayer.swingItem();
        }
        // 先同步当前手持槽，否则服务端可能按旧槽位判定攻击距离/附魔
        aEg.playerController.syncCurrentPlayItem();
        PacketUtil.send(new C02PacketUseEntity(entity, C02PacketUseEntity.Action.ATTACK));
        if (keepSprint) {
            aEg.thePlayer.setSprinting(true);
        }
        this.lastAttackAt = System.currentTimeMillis();
        attackCount++;
    }

    /**
     * 攻击前用旋转做一次射线校验，避免"隔墙/穿方块"的攻击包被反作弊直接判定。
     * ignoreBlocks 为 true 表示允许穿墙（对应各客户端 Through Walls 开关）。
     */
    protected boolean reachable(Vector2f rotation, EntityLivingBase entity, double range, boolean ignoreBlocks) {
        return RotationUtil.a(rotation, entity, range, ignoreBlocks);
    }

    protected boolean reachableNow(EntityLivingBase entity, double range, boolean ignoreBlocks) {
        return reachable(RotationUtil.y(entity), entity, range, ignoreBlocks);
    }

    protected boolean canAttackNow(double minAps, double maxAps) {
        long now = System.currentTimeMillis();
        if (now < nextAttackAt) {
            return false;
        }
        double aps = maxAps > minAps
                ? minAps + ThreadLocalRandom.current().nextDouble() * (maxAps - minAps)
                : minAps;
        nextAttackAt = now + (long) (1000.0 / Math.max(0.5, aps));
        return true;
    }

    protected boolean canHit(EntityLivingBase entity, double range, int hurtTime) {
        return entity.hurtResistantTime <= hurtTime && PlayerUtil.v(entity) <= range;
    }

    protected boolean isFriend(EntityLivingBase entity) {
        return FriendManager.isFriend(entity.getName());
    }

    protected boolean holdingSword() {
        net.minecraft.item.ItemStack stack = aEg.thePlayer.getHeldItem();
        return stack != null && stack.getItem() instanceof net.minecraft.item.ItemSword;
    }

    /** 假格挡：发 use item 包让服务端以为在举盾，不改本地手持状态 */
    protected void startBlock() {
        net.minecraft.item.ItemStack stack = aEg.thePlayer.getHeldItem();
        if (stack == null) {
            return;
        }
        PacketUtil.send(new net.minecraft.network.play.client.C08PacketPlayerBlockPlacement(stack));
        aEg.thePlayer.setItemInUse(stack, stack.getMaxItemUseDuration());
    }

    protected void stopBlock() {
        // 没在举盾时发 RELEASE_USE_ITEM 属于无效包，容易被反作弊记录
        if (!aEg.thePlayer.isUsingItem()) {
            return;
        }
        PacketUtil.send(new net.minecraft.network.play.client.C07PacketPlayerDigging(
                net.minecraft.network.play.client.C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                net.minecraft.util.BlockPos.ORIGIN, net.minecraft.util.EnumFacing.DOWN));
        aEg.thePlayer.stopUsingItem();
    }

    /** 挥空也做节流，避免 20 次/秒的挥手包 */
    protected void swingThrottled() {
        long now = System.currentTimeMillis();
        if (now < this.nextSwingAt) {
            return;
        }
        this.nextSwingAt = now + 100L;
        aEg.thePlayer.swingItem();
    }

    /** 护甲耐久总和，Armor 排序用；非玩家返回 0 */
    protected static int armorOf(EntityLivingBase entity) {
        if (!(entity instanceof net.minecraft.entity.player.EntityPlayer)) {
            return 0;
        }
        int total = 0;
        for (net.minecraft.item.ItemStack stack : ((net.minecraft.entity.player.EntityPlayer) entity).inventory.armorInventory) {
            if (stack != null) {
                total += stack.getMaxDamage() - stack.getItemDamage();
            }
        }
        return total;
    }

    @Override
    public void onDisable() {
        this.candidates.clear();
        this.target = null;
        this.nextAttackAt = 0L;
        this.attackCount = 0;
    }
}
