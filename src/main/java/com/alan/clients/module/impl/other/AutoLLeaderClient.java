package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * AutoL，移植自 LeaderClient：
 * 记录你打过的玩家，对方死亡时自动在公屏念一句（可带名字）。
 * LeaderClient 内置了一大堆梗文本，这里保留 Poem/Clear/Custom 三档，避免把垃圾话全搬进来。
 */
@ModuleInfo(aliases = {"AutoL - LeaderClient"}, description = "击杀后自动发言（移植自 LeaderClient）", category = Category.PLAYER)
public final class AutoLLeaderClient extends Module {

    private static final String MODE_POEM = "Poem";
    private static final String MODE_CLEAR = "Clear";
    private static final String MODE_CUSTOM = "Custom";

    private static final String[] POEMS = {
            "立志用功如种树然，方其根芽，犹未有干；及其有干，尚未有枝。",
            "骐骥一跃，不能十步；驽马十驾，功在不舍。",
            "只有功夫深，铁杵磨成针。",
            "一言既出，驷马难追。",
            "白沙在涅，与之俱黑。",
            "如果永远是晴天，土地也会布满裂痕。"
    };

    private final ModeValue pattern = new ModeValue("Pattern", this)
            .add(new SubMode(MODE_POEM))
            .add(new SubMode(MODE_CLEAR))
            .add(new SubMode(MODE_CUSTOM))
            .setDefault(MODE_POEM);
    private final BooleanValue nameInFront = new BooleanValue("Name In Front", this, true);
    private final StringValue content = new StringValue("Content", this, "L");

    private final Set<EntityPlayer> attacked = new HashSet<>();

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        EntityLivingBase living = event.getLiving();
        if (living instanceof EntityPlayer && living != aEg.thePlayer) {
            this.attacked.add((EntityPlayer) living);
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.attacked.isEmpty()) {
            return;
        }
        Iterator<EntityPlayer> iterator = this.attacked.iterator();
        while (iterator.hasNext()) {
            EntityPlayer player = iterator.next();
            // 换世界或实体失效时直接丢弃
            if (player.worldObj != aEg.theWorld) {
                iterator.remove();
                continue;
            }
            if (!player.isDead && player.getHealth() > 0.0F) {
                continue;
            }
            String phrase = this.phrase();
            aEg.thePlayer.sendChatMessage(this.nameInFront.wo() ? player.getName() + " " + phrase : phrase);
            iterator.remove();
        }
    };

    private String phrase() {
        String mode = this.pattern.wo().getName();
        if (MODE_CLEAR.equals(mode)) {
            return "L";
        }
        if (MODE_CUSTOM.equals(mode)) {
            return this.content.wo().isEmpty() ? "L" : this.content.wo();
        }
        return POEMS[(int) (Math.random() * POEMS.length)];
    }

    @Override
    public void onEnable() {
        this.attacked.clear();
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.attacked.clear();

    @Override
    public void onDisable() {
        this.attacked.clear();
    }
}
