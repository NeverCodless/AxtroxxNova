package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.sound.SoundUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;

/**
 * HitSound：攻击命中时播放原版音效，不引入额外音频资源。
 */
@ModuleInfo(aliases = {"HitSound"}, description = "命中提示音", category = Category.PLAYER)
public final class HitSound extends Module {
    private final ModeValue sound = new ModeValue("Sound", this)
            .add(new SubMode("Orb"))
            .add(new SubMode("Pling"))
            .add(new SubMode("Anvil"))
            .add(new SubMode("Click"))
            .setDefault("Orb");
    private final NumberValue volume = new NumberValue("Volume", this, 1.0, 0.0, 2.0, 0.1);
    private final NumberValue pitch = new NumberValue("Pitch", this, 1.0, 0.1, 2.0, 0.1);

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || event.getLiving() == null) {
            return;
        }
        String name = this.sound.wo().getName();
                String axtroxx$switch0;
        switch ((name)) {
            case "Pling":
                axtroxx$switch0 = "note.pling";
                break;
            case "Anvil":
                axtroxx$switch0 = "random.anvil_land";
                break;
            case "Click":
                axtroxx$switch0 = "random.click";
                break;
            default:
                axtroxx$switch0 = "random.orb";
                break;
        }
String resource = axtroxx$switch0;
        SoundUtil.playSound(resource, this.volume.wo().floatValue(), this.pitch.wo().floatValue());
    };
}