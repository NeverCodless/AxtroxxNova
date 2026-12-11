package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockHopper;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

/**
 * Regen，移植自 Spicy：
 * 血量低于阈值且贴地/卡进方块时，在 POST 运动阶段狂发 C03(onGround=true) 触发服务端回血判定。
 * Potion 模式只在有再生效果时发少量包，并同步递减效果时长（源调私有 deincrementDuration，
 * 本 jar 无该方法，直接写公开 duration 字段，语义相同）。
 * 默认 3000 包/tick 与源一致，极易被反作弊踢出，仅适合无检查的服务器。
 */
@ModuleInfo(aliases = {"Regen - Spicy"}, description = "发包回血（移植自 Spicy）", category = Category.COMBAT)
public final class RegenSpicy extends Module {

    private final NumberValue packets = new NumberValue("Packets", this, 3000.0, 0.0, 6000.0, 1.0);
    private final NumberValue potionPackets = new NumberValue("Potion Packets", this, 60.0, 0.0, 200.0, 1.0);
    private final NumberValue health = new NumberValue("Health", this, 8.0, 0.0, 10.0, 0.1);
    private final BooleanValue potion = new BooleanValue("Potion", this, true);

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.thePlayer.getHealth() > this.health.wo().doubleValue() * 2.0
                || !aEg.thePlayer.isCollidedVertically && !this.isInsideBlock()) {
            return;
        }
        if (this.potion.wo()) {
            PotionEffect effect = aEg.thePlayer.getActivePotionEffect(Potion.regeneration);
            if (effect == null || effect.getDuration() <= 0) {
                return;
            }
            for (int i = 0; i < this.potionPackets.wo().intValue(); i++) {
                effect.duration--;
                PacketUtil.send(new C03PacketPlayer(true));
            }
        } else {
            for (int i = 0; i < this.packets.wo().intValue(); i++) {
                PacketUtil.send(new C03PacketPlayer(true));
            }
        }
    };

    private boolean isInsideBlock() {
        AxisAlignedBB box = aEg.thePlayer.boundingBox;
        for (int x = MathHelper.floor_double(box.minX); x < MathHelper.floor_double(box.maxX) + 1; x++) {
            for (int y = MathHelper.floor_double(box.minY); y < MathHelper.floor_double(box.maxY) + 1; y++) {
                for (int z = MathHelper.floor_double(box.minZ); z < MathHelper.floor_double(box.maxZ) + 1; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    Block block = aEg.theWorld.getBlockState(pos).getBlock();
                    if (block == null || block instanceof BlockAir) {
                        continue;
                    }
                    AxisAlignedBB collision = block.getCollisionBoundingBox(aEg.theWorld, pos, aEg.theWorld.getBlockState(pos));
                    // 漏斗碰撞盒不完整，源按整格处理
                    if (block instanceof BlockHopper) {
                        collision = new AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1);
                    }
                    if (collision != null && box.intersectsWith(collision)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}