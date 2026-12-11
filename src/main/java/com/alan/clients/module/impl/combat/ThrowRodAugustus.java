package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.l;

/**
 * ThrowRod，移植自 Augustus（核心）：
 * KillAura 有目标且距离在范围内时，静默切到鱼竿槽、朝目标发一次 look+use，再把槽切回去，
 * 用于把对手钓过来/打断冲刺。参考的大量“humanize/随机延迟”选项未复刻，保留 Range/Predict/Cooldown 三个核心参数。
 * 全部用 sendNoEvent 组包，不改客户端实际视角与手持槽。
 */
@ModuleInfo(aliases = {"ThrowRod - Augustus"}, description = "静默甩竿打断（移植自 Augustus 核心）", category = Category.COMBAT)
public final class ThrowRodAugustus extends Module {

    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 6.0, 0.5);
    private final NumberValue predict = new NumberValue("Predict", this, 0.5, 0.0, 2.0, 0.1);
    private final NumberValue cooldown = new NumberValue("Cooldown (ms)", this, 500.0, 100.0, 2000.0, 50.0);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);

    private long lastThrow;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController == null
                || aEg.currentScreen != null || aEg.thePlayer.isUsingItem() || aEg.thePlayer.fishEntity != null) {
            return;
        }
        KillAura aura = this.e(KillAura.class);
        EntityLivingBase target = aura == null ? null : aura.jE;
        if (target == null || target.isDead) {
            return;
        }
        // 与其它瞄准模块一致：跳过队友与机器人，避免把队友钓过来
        if (this.teams.wo() && target instanceof net.minecraft.entity.player.EntityPlayer
                && TeamsExhibition.isSameTeam((net.minecraft.entity.player.EntityPlayer) target)) {
            return;
        }
        if (Client.a != null && Client.a.getBotManager().a(target)) {
            return;
        }
        double max = this.range.wo().doubleValue();
        if (aEg.thePlayer.getDistanceToEntity(target) > max) {
            return;
        }
        if (System.currentTimeMillis() - this.lastThrow < this.cooldown.wo().longValue()) {
            return;
        }
        int slot = this.findRodSlot();
        if (slot == -1) {
            return;
        }
        ItemStack rod = aEg.thePlayer.inventory.mainInventory[slot];
        int previous = aEg.thePlayer.inventory.currentItem;
        float[] aim = this.aimAt(target);
        if (previous != slot) {
            PacketUtil.sendNoEvent(new l(slot));
        }
        PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(aim[0], aim[1], aEg.thePlayer.onGround));
        PacketUtil.sendNoEvent(new C08PacketPlayerBlockPlacement(rod));
        if (previous != slot) {
            PacketUtil.sendNoEvent(new l(previous));
        }
        this.lastThrow = System.currentTimeMillis();
    };

    private float[] aimAt(EntityLivingBase target) {
        double ticks = this.predict.wo().doubleValue();
        double dx = target.posX + (target.posX - target.lastTickPosX) * ticks - aEg.thePlayer.posX;
        double dy = target.posY + target.height / 2.0 - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = target.posZ + (target.posZ - target.lastTickPosZ) * ticks - aEg.thePlayer.posZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    private int findRodSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() == Items.fishing_rod) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void onEnable() {
        this.lastThrow = 0L;
    }
}
