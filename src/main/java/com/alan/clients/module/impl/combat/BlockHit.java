package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * BlockHit：命中瞬间自动右键格挡，N tick 后松手。
 * 合并各客户端做法，只有按住剑才触发；自动格挡模块开启时会互相抢包，二选一使用。
 */
@ModuleInfo(aliases = {"BlockHit"}, description = "命中自动格挡（各客户端预设合并）", category = Category.COMBAT)
public final class BlockHit extends Module {

    private final ModeValue preset = new ModeValue("Preset", this)
            .add(new SubMode("Vape")).add(new SubMode("Zen")).add(new SubMode("Expo"))
            .add(new SubMode("Raven")).add(new SubMode("Myau")).add(new SubMode("Onyx"))
            .add(new SubMode("LiquidBounce")).add(new SubMode("Loftily"))
            .setDefault("Vape");
    private int blockTicks;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemSword)) {
            return;
        }
        if (this.blockTicks > 0) {
            // 已经在格挡就别重复发包，只把持续时间续上
            this.blockTicks = this.duration();
            return;
        }
        PacketUtil.send(new C08PacketPlayerBlockPlacement(aEg.thePlayer.getHeldItem()));
        this.blockTicks = this.duration();
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || this.blockTicks <= 0) {
            return;
        }
        if (--this.blockTicks == 0) {
            PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                    new BlockPos(0, 0, 0), EnumFacing.DOWN));
            aEg.thePlayer.stopUsingItem();
        }
    };

    private int duration() {
                int axtroxx$switch0;
        switch ((this.preset.wo().getName())) {
            case "Zen":
                axtroxx$switch0 = 3;
                break;
            case "Expo":
                axtroxx$switch0 = 1;
                break;
            case "Myau":
                axtroxx$switch0 = 4;
                break;
            case "Onyx":
                axtroxx$switch0 = 1;
                break;
            case "Loftily":
                axtroxx$switch0 = 3;
                break;
            default:
                axtroxx$switch0 = 2;
                break;
        }
return axtroxx$switch0;
    }

    @Override
    public void onDisable() {
        if (this.blockTicks > 0 && aEg.thePlayer != null) {
            PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                    new BlockPos(0, 0, 0), EnumFacing.DOWN));
            aEg.thePlayer.stopUsingItem();
            this.blockTicks = 0;
        }
    }
}
