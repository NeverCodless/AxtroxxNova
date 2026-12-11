package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.EnumParticleTypes;

/**
 * Particle，移植自 Augustus（数据驱动，覆盖全部粒子类型）：
 * 走路时在脚下生成指定粒子。`Particles` 填逗号分隔的粒子名（如 FLAME,CRIT_MAGIC,PORTAL），可写全部
 * {@link EnumParticleTypes} 里的 47 种；`Delays` 按同样顺序填每种的间隔毫秒（空则用默认 250ms）。
 * 参考实现为每种粒子生成两个设置项（开关+延迟，共约 90 项），Nova 无动态设置，这里改为两个列表设置，
 * 功能等价且不会拖慢 GUI。`Only While Moving` 可关。
 */
@ModuleInfo(aliases = {"Particle - Augustus"}, description = "走路时脚下生成粒子（移植自 Augustus，数据驱动）", category = Category.RENDER)
public final class ParticleAugustus extends Module {

    private final BooleanValue onlyWhileMoving = new BooleanValue("Only While Moving", this, true);
    private final StringValue particles = new StringValue("Particles", this, "");
    private final StringValue delays = new StringValue("Delays", this, "");
    private final NumberValue defaultDelay = new NumberValue("Default Delay", this, 250.0, 10.0, 1000.0, 10.0);

    private final Map<EnumParticleTypes, Long> lastSpawn = new EnumMap<>(EnumParticleTypes.class);
    private String lastSpec;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.onlyWhileMoving.wo() && !MoveUtil.isMoving()) {
            return;
        }
        String spec = this.particles.wo();
        if (spec == null) {
            return;
        }
        spec = spec.trim();
        if (spec.isEmpty()) {
            return;
        }
        if (!spec.equals(this.lastSpec)) {
            this.lastSpec = spec;
            this.lastSpawn.clear();
        }
        String[] names = spec.split(",");
        long[] delayValues = this.parseDelays(names.length);
        long now = System.currentTimeMillis();
        double x = aEg.thePlayer.posX;
        double y = aEg.thePlayer.posY + 0.05;
        double z = aEg.thePlayer.posZ;
        for (int i = 0; i < names.length; i++) {
            EnumParticleTypes type = this.resolve(names[i].trim());
            if (type == null) {
                continue;
            }
            long last = this.lastSpawn.getOrDefault(type, 0L);
            if (now - last < delayValues[i]) {
                continue;
            }
            this.lastSpawn.put(type, now);
            aEg.theWorld.spawnParticle(type, x, y, z, 0.0, 0.0, 0.0);
        }
    };

    private long[] parseDelays(int count) {
        String spec = this.delays.wo();
        long[] values = new long[count];
        long fallback = this.defaultDelay.wo().longValue();
        for (int i = 0; i < count; i++) {
            values[i] = fallback;
        }
        if (spec == null || spec.trim().isEmpty()) {
            return values;
        }
        String[] parts = spec.split(",");
        for (int i = 0; i < count && i < parts.length; i++) {
            try {
                values[i] = Long.parseLong(parts[i].trim());
            } catch (NumberFormatException ignored) {
                values[i] = fallback;
            }
        }
        return values;
    }

    private EnumParticleTypes resolve(String name) {
        if (name.isEmpty()) {
            return null;
        }
        String key = name.toUpperCase();
        for (EnumParticleTypes type : EnumParticleTypes.values()) {
            if (type.name().equals(key)) {
                return type;
            }
        }
        return null;
    }

    @Override
    public void onEnable() {
        this.lastSpec = null;
        this.lastSpawn.clear();
    }
}
