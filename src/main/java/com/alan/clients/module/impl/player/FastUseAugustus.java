package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemBucketMilk;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * FastUse，移植自 Augustus：
 * 使用物品时向服务器补发空 C03 tick 包，让服务端更快走完使用进度。
 * Packet：每 tick 按 Packets/PacketLoops 补包，累计到 32 时主动 onStoppedUsingItem 提前结束；
 * NewPacket：直接把 itemInUseCount 减去 Packets 再补同样数量的包。
 * 参考的 TimeManipulation（Timer 额外 tick）与 Grim-1.17（rotationController 微调）依赖本项目不存在的原语，未复刻；
 * 物品筛选用 Food/Other/Bow 三个布尔近似参考的 MultiOptionSetting。
 */
@ModuleInfo(aliases = {"FastUse - Augustus"}, description = "快速使用物品（移植自 Augustus）", category = Category.PLAYER)
public final class FastUseAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Packet")).add(new SubMode("NewPacket"))
            .setDefault("Packet");
    private final ModeValue packetMode = new ModeValue("Packet Mode", this)
            .add(new SubMode("Default")).add(new SubMode("Legit"))
            .setDefault("Default");
    private final NumberValue packetLoops = new NumberValue("Packet Loops", this, 1.0, 1.0, 10.0, 1.0,
            () -> "Packet".equals(this.mode.wo().getName()));
    private final NumberValue packets = new NumberValue("Packets", this, 20.0, 2.0, 31.0, 1.0);
    private final BooleanValue onlyWhileMoving = new BooleanValue("Only While Moving", this, false);
    private final BooleanValue onlyAtFullLife = new BooleanValue("Only At Full Life", this, false);
    private final BooleanValue onlyOnGround = new BooleanValue("Only On Ground", this, false);
    private final BooleanValue food = new BooleanValue("Food", this, true);
    private final BooleanValue otherItems = new BooleanValue("Other", this, true);
    private final BooleanValue bow = new BooleanValue("Bow", this, true);

    // 参考在 NewPacket/累计 32 时重置；这里同样每 tick 结算
    private int sentPacketCount;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.canFastUse()) {
            this.sentPacketCount = 0;
            return;
        }
        if ("NewPacket".equals(this.mode.wo().getName())) {
            int value = this.packets.wo().intValue();
            int count = aEg.thePlayer.itemInUseCount;
            if (count < value) {
                value = count;
            }
            if (value <= 0) {
                return;
            }
            aEg.thePlayer.itemInUseCount = count - value;
            for (int i = 0; i < value; i++) {
                this.sendUseTickPacket();
            }
            return;
        }
        int n = Math.max(2, Math.min(31, this.packets.wo().intValue()));
        boolean finished = false;
        if (aEg.thePlayer.getItemInUseDuration() > 32 - n * this.packetLoops.wo().intValue()) {
            for (int i = 0; i < n; i++) {
                this.sendUseTickPacket();
                this.sentPacketCount++;
                if (aEg.thePlayer.getItemInUseDuration() + this.sentPacketCount >= 32) {
                    finished = true;
                    break;
                }
            }
            if (finished) {
                aEg.playerController.onStoppedUsingItem(aEg.thePlayer);
                this.sentPacketCount = 0;
            }
        }
    };

    private void sendUseTickPacket() {
        if ("Legit".equals(this.packetMode.wo().getName())) {
            aEg.thePlayer.onUpdateWalkingPlayer();
        } else {
            // 参考用 addToSendQueueUnchecked，避免再走一遍发包事件
            PacketUtil.sendNoEvent(new C03PacketPlayer(true));
        }
    }

    private boolean canFastUse() {
        if (aEg.theWorld == null || aEg.thePlayer == null || aEg.playerController == null) {
            return false;
        }
        if (this.onlyOnGround.wo() && !aEg.thePlayer.onGround) {
            return false;
        }
        if (!aEg.thePlayer.isUsingItem()) {
            return false;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null) {
            return false;
        }
        Item item = held.getItem();
        boolean allowed = item instanceof ItemFood && this.food.wo()
                || (item instanceof ItemPotion || item instanceof ItemBucketMilk) && this.otherItems.wo()
                || item instanceof ItemBow && this.bow.wo();
        if (!allowed) {
            return false;
        }
        if (this.onlyWhileMoving.wo() && !MoveUtil.isMoving()) {
            return false;
        }
        // shouldHeal()=当前生命未满；只有开启 OnlyAtFullLife 时才在未满血时跳过
        return !aEg.thePlayer.shouldHeal() || !this.onlyAtFullLife.wo();
    }

    @Override
    public void onEnable() {
        this.sentPacketCount = 0;
    }

    @Override
    public void onDisable() {
        this.sentPacketCount = 0;
    }
}
