package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.entity.player.EnumPlayerModelParts;

/** 定期隐藏/恢复本地皮肤层；只改 GameSettings，不联网上传皮肤。 */
@ModuleInfo(aliases = {"SkinDerp"}, description = "皮肤层闪烁（Augustus 参考，不含皮肤上传）", category = Category.RENDER)
public final class SkinDerp extends Module {
    private final NumberValue delay = new NumberValue("Delay (ms)", this, 150.0, 50.0, 5000.0, 10.0);
    private final BooleanValue cape = new BooleanValue("Cape", this, true);
    private final BooleanValue jacket = new BooleanValue("Jacket", this, true);
    private final BooleanValue sleeves = new BooleanValue("Sleeves", this, true);
    private final BooleanValue pants = new BooleanValue("Pants", this, true);
    private final BooleanValue hat = new BooleanValue("Hat", this, true);
    private final Map<EnumPlayerModelParts, Boolean> original = new EnumMap<>(EnumPlayerModelParts.class);
    private long nextToggle;
    private boolean hidden;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextToggle) {
            return;
        }
        this.nextToggle = now + this.delay.wo().longValue();
        this.hidden = !this.hidden;
        this.apply(this.hidden);
    };

    @Override
    public void onEnable() {
        this.original.clear();
        if (aEg.gameSettings != null) {
            for (EnumPlayerModelParts part : EnumPlayerModelParts.values()) {
                this.original.put(part, aEg.gameSettings.getModelParts().contains(part));
            }
        }
        this.nextToggle = 0L;
        this.hidden = false;
    }

    @Override
    public void onDisable() {
        this.hidden = false;
        for (Map.Entry<EnumPlayerModelParts, Boolean> entry : this.original.entrySet()) {
            aEg.gameSettings.setModelPartEnabled(entry.getKey(), entry.getValue());
        }
        this.original.clear();
    }

    private void apply(boolean hide) {
        this.set(EnumPlayerModelParts.CAPE, this.cape.wo(), hide);
        this.set(EnumPlayerModelParts.JACKET, this.jacket.wo(), hide);
        this.set(EnumPlayerModelParts.LEFT_SLEEVE, this.sleeves.wo(), hide);
        this.set(EnumPlayerModelParts.RIGHT_SLEEVE, this.sleeves.wo(), hide);
        this.set(EnumPlayerModelParts.LEFT_PANTS_LEG, this.pants.wo(), hide);
        this.set(EnumPlayerModelParts.RIGHT_PANTS_LEG, this.pants.wo(), hide);
        this.set(EnumPlayerModelParts.HAT, this.hat.wo(), hide);
    }

    private void set(EnumPlayerModelParts part, boolean blink, boolean hide) {
        boolean value = blink ? !hide : this.original.getOrDefault(part, true);
        aEg.gameSettings.setModelPartEnabled(part, value);
    }
}