package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.util.StringUtils;
import net.minecraft.world.World;

/**
 * BetterTitle：自定义 Title/Subtitle 的淡入、停留、淡出与去色。
 * 参考 FDPClient BetterTitle；HUD 调用必须回主线程。
 */
@ModuleInfo(aliases = {"BetterTitle"}, description = "自定义标题时序（FDPClient 参考）", category = Category.RENDER)
public final class BetterTitle extends Module {
    private final BooleanValue overrideTime = new BooleanValue("Override Time", this, true);
    private final NumberValue stayTicks = new NumberValue("Stay Ticks", this, 80.0, 20.0, 400.0, 1.0,
            () -> this.overrideTime.wo());
    private final NumberValue fadeIn = new NumberValue("Fade In", this, 5.0, 0.0, 40.0, 1.0,
            () -> this.overrideTime.wo());
    private final NumberValue fadeOut = new NumberValue("Fade Out", this, 10.0, 0.0, 40.0, 1.0,
            () -> this.overrideTime.wo());
    private final BooleanValue stripColors = new BooleanValue("Strip Colors", this, false);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || !(event.getPacket() instanceof S45PacketTitle)) {
            return;
        }
        S45PacketTitle.Type type = ((S45PacketTitle) (event.getPacket())).getType();
        if ((type != S45PacketTitle.Type.TITLE && type != S45PacketTitle.Type.SUBTITLE)
                || ((S45PacketTitle) (event.getPacket())).getMessage() == null) {
            return;
        }
        String text = ((S45PacketTitle) (event.getPacket())).getMessage().getFormattedText();
        final World world = aEg.theWorld;
        final String displayText = this.stripColors.wo() ? StringUtils.stripControlCodes(text) : text;
        int fadeInTicks = this.overrideTime.wo() ? this.fadeIn.wo().intValue() : ((S45PacketTitle) (event.getPacket())).getFadeInTime();
        int stay = this.overrideTime.wo() ? this.stayTicks.wo().intValue() : ((S45PacketTitle) (event.getPacket())).getDisplayTime();
        int fadeOutTicks = this.overrideTime.wo() ? this.fadeOut.wo().intValue() : ((S45PacketTitle) (event.getPacket())).getFadeOutTime();
        boolean title = type == S45PacketTitle.Type.TITLE;
        event.setCancelled();
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || aEg.ingameGUI == null
                    || aEg.thePlayer == null || aEg.theWorld != world) {
                return;
            }
            // 全 -1 表示沿用默认时序，不能先调用空标题重置；自定义或显式时序才更新时间。
            if (fadeInTicks >= 0 || stay >= 0 || fadeOutTicks >= 0) {
                aEg.ingameGUI.displayTitle(null, null, fadeInTicks, stay, fadeOutTicks);
            }
            if (title) {
                aEg.ingameGUI.displayTitle(displayText, null, fadeInTicks, stay, fadeOutTicks);
            } else {
                aEg.ingameGUI.displayTitle(null, displayText, fadeInTicks, stay, fadeOutTicks);
            }
        });
    };
}