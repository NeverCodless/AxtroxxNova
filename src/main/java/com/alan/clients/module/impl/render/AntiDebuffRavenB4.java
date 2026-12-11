package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * AntiDebuff，移植自 RavenB4：
 * 客户端移除失明(Blindness)与反胃(Nausea)效果，消除黑屏/屏幕扭曲；可选聊天提示。
 * 仅本地移除，不向服务器发送任何内容。
 */
@ModuleInfo(aliases = {"AntiDebuff - RavenB4"}, description = "移除失明/反胃（移植自 RavenB4）", category = Category.RENDER)
public final class AntiDebuffRavenB4 extends Module {

    private final BooleanValue removeBlindness = new BooleanValue("Remove Blindness", this, true);
    private final BooleanValue removeNausea = new BooleanValue("Remove Nausea", this, true);
    private final BooleanValue alertInChat = new BooleanValue("Alert In Chat", this, false);

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.removeBlindness.wo()) {
            this.strip(Potion.blindness);
        }
        if (this.removeNausea.wo()) {
            this.strip(Potion.confusion);
        }
    };

    private void strip(Potion potion) {
        PotionEffect effect = aEg.thePlayer.getActivePotionEffect(potion);
        if (effect == null) {
            return;
        }
        aEg.thePlayer.removePotionEffectClient(potion.id);
        if (this.alertInChat.wo()) {
            ChatUtil.b("Removed " + potion.getName() + " " + (effect.getAmplifier() + 1) + " ("
                    + (effect.getDuration() / 20) + "s)");
        }
    }
}