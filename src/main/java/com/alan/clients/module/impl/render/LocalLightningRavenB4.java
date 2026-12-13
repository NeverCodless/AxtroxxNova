package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.lang.reflect.Field;
import java.util.Set;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.BlockPos;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;

/**
 * LocalLightning，移植自 RavenB4 的 Weather 模块中的闪电部分：
 * 只在本机客户端世界里随机生成闪电特效（纯本地视觉，服务器和其他玩家看不到，也不产生伤害/点燃）。
 * 频率可调。Ambience 已覆盖时间与下雨，本模块只补"本地打雷"这一独有功能。
 *
 * 反射读 World 的 SRG 字段（field_72993_I=activeChunkSet，field_73005_l=updateLCG）：
 * 运行时类被 merged-mc 替换成 SRG 名，MCP 名在混淆环境不存在，必须按 SRG 名找。
 */
@ModuleInfo(aliases = {"Local Lightning - RavenB4"}, description = "本地随机闪电特效（移植自 RavenB4）", category = Category.RENDER)
public final class LocalLightningRavenB4 extends Module {

    private final ModeValue frequency = new ModeValue("Frequency", this)
            .add(new SubMode("Uncommon"))
            .add(new SubMode("Common"))
            .add(new SubMode("Frequent"))
            .add(new SubMode("Intense"))
            .add(new SubMode("Chaotic"))
            .setDefault("Common");

    private Field activeChunkSet;
    private Field updateLCG;
    private long lastThunder;
    /** 反射失败后不再每 tick 重试，避免刷异常；也不擅自关闭用户模块。 */
    private boolean reflectionUnavailable;

    private double chance() {
        switch (this.frequency.wo().getName()) {
            case "Uncommon":
                return 0.0001;
            case "Frequent":
                return 0.01;
            case "Intense":
                return 0.1;
            case "Chaotic":
                return 0.7;
            case "Common":
            default:
                return 0.001;
        }
    }

    @SuppressWarnings("unchecked")
    private void strike() {
        if (aEg.theWorld == null || aEg.thePlayer == null || aEg.isGamePaused()) {
            return;
        }
        if (this.reflectionUnavailable) {
            return;
        }
        try {
            if (this.activeChunkSet == null) {
                this.activeChunkSet = World.class.getDeclaredField("field_72993_I");
                this.activeChunkSet.setAccessible(true);
                this.updateLCG = World.class.getDeclaredField("field_73005_l");
                this.updateLCG.setAccessible(true);
            }
            double chance = this.chance();
            long now = System.currentTimeMillis();
            Set<ChunkCoordIntPair> chunks = (Set<ChunkCoordIntPair>) this.activeChunkSet.get(aEg.theWorld);
            if (chunks == null || chunks.isEmpty()) {
                return;
            }
            for (ChunkCoordIntPair chunk : chunks) {
                if (Math.random() >= chance) {
                    continue;
                }
                int x = chunk.chunkXPos * 16;
                int z = chunk.chunkZPos * 16;
                int lcg = (Integer) this.updateLCG.get(aEg.theWorld);
                lcg = lcg * 3 + 1013904223;
                this.updateLCG.set(aEg.theWorld, lcg);
                int shifted = lcg >> 2;
                BlockPos pos = this.target(new BlockPos(x + (shifted & 0xF), 0, z + (shifted >> 8 & 0xF)));
                if (!aEg.theWorld.canSeeSky(pos)) {
                    continue;
                }
                aEg.theWorld.addWeatherEffect(new EntityLightningBolt(aEg.theWorld, pos.getX(), pos.getY(), pos.getZ()));
                if (Math.abs(now - this.lastThunder) > 250L) {
                    aEg.theWorld.playSound(pos.getX(), pos.getY(), pos.getZ(), "ambient.weather.thunder",
                            10.0F, 0.8F + (float) (Math.random() * 0.2), false);
                    this.lastThunder = now;
                }
            }
        } catch (Throwable throwable) {
            // 字段缺失（不同版本映射）时只报一次并停止尝试，不擅自关闭模块
            this.reflectionUnavailable = true;
            System.out.println("[LocalLightning] field reflection failed: " + throwable);
        }
    }

    private BlockPos target(BlockPos base) {
        BlockPos top = aEg.theWorld.getPrecipitationHeight(base);
        return new BlockPos(top.getX(), aEg.theWorld.getHeight(top).getY(), top.getZ());
    }

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> this.strike();
}
