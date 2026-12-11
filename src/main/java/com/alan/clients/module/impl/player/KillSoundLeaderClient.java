package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.sound.SoundUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;

/**
 * KillSound，移植自 LeaderClient：
 * 记住最后攻击的目标，检测到对方死亡时播放提示音。
 * 原版用的是自带音频文件，这里改用原版音效，避免额外资源依赖。
 */
@ModuleInfo(aliases = {"KillSound - LeaderClient"}, description = "击杀提示音（移植自 LeaderClient）", category = Category.PLAYER)
public final class KillSoundLeaderClient extends Module {

    private static final String MODE_ORB = "Orb";
    private static final String MODE_PLING = "Pling";
    private static final String MODE_ANVIL = "Anvil";

    private final ModeValue sound = new ModeValue("Sound", this)
            .add(new SubMode(MODE_ORB))
            .add(new SubMode(MODE_PLING))
            .add(new SubMode(MODE_ANVIL))
            .setDefault(MODE_ORB);

    private EntityLivingBase target;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> this.target = event.getLiving();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.target == null) {
            return;
        }
        // 目标切维度或列表清理后，引用会失效，直接丢弃
        if (this.target.worldObj != aEg.theWorld) {
            this.target = null;
            return;
        }
        if (!this.target.isDead && this.target.getHealth() > 0.0F) {
            return;
        }
        String mode = this.sound.wo().getName();
        if (MODE_PLING.equals(mode)) {
            SoundUtil.playSound("note.pling", 1.0F, 1.0F);
        } else if (MODE_ANVIL.equals(mode)) {
            SoundUtil.playSound("random.anvil_land", 1.0F, 1.0F);
        } else {
            SoundUtil.playSound("random.orb", 1.0F, 1.0F);
        }
        this.target = null;
    };

    @Override
    public void onDisable() {
        this.target = null;
    }
}
