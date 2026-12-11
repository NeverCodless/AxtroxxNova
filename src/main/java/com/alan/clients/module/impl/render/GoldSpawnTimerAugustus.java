package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.c;

/**
 * GoldSpawnTimer，移植自 Augustus：
 * 识别 BedWars 开局的德语聊天「Die Runde beginnt!」，在 HUD 显示离下一波金锭刷新的倒计时。
 * 参考在启用时会自动发 /language german；本工程不自动改客户端语言，只解析该德语消息（英文服不触发）。
 * 计时公式与参考一致：每分钟前 30 秒从 60 倒计时，后 30 秒从 30 倒计时。
 */
@ModuleInfo(aliases = {"GoldSpawnTimer - Augustus"}, description = "BedWars 金锭刷新倒计时（移植自 Augustus）", category = Category.RENDER)
public final class GoldSpawnTimerAugustus extends Module {

    private static final String START_MARKER = "Die Runde beginnt!";

    private final NumberValue xCoord = new NumberValue("X-Coord", this, 0.0, 0.0, 100.0, 1.0);
    private final NumberValue yCoord = new NumberValue("Y-Coord", this, 0.0, 0.0, 100.0, 1.0);
    private final NumberValue scale = new NumberValue("Scale", this, 2.0, 0.5, 4.0, 0.1);
    private final BooleanValue backGround = new BooleanValue("BackGround", this, true);
    private final ColorValue backgroundColor = new ColorValue("Background Color", this, new Color(0, 0, 0, 150),
            () -> this.backGround.wo());

    private boolean tracking;
    private long roundStart;
    private Font cachedFont;
    private float cachedFontSize = -1.0F;
    private final ItemStack goldIcon = new ItemStack(Items.gold_ingot);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacket = event -> {
        if (!(event.getPacket() instanceof c)) {
            return;
        }
        net.minecraft.util.IChatComponent component = ((c) event.getPacket()).getChatComponent();
        if (component == null) {
            return;
        }
        String text = component.getFormattedText();
        if (text == null || !text.contains(START_MARKER)) {
            return;
        }
        // 清掉颜色码再判断，防止 §r 等插在关键词中间
        String plain = text.replaceAll("§.", "");
        if (!plain.contains(START_MARKER)) {
            return;
        }
        // 收包在 Netty 线程，计时状态回主线程改
        MainThreadUtil.run(() -> {
            this.roundStart = System.currentTimeMillis() + 500L;
            this.tracking = true;
        });
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (!this.tracking || aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        int seconds = (int) ((System.currentTimeMillis() - this.roundStart) / 1000L);
        if (seconds < 0) {
            seconds = 0;
        }
        // 参考靠记分板判断对局是否还在；这里用 15 分钟上限兜底，避免对局结束后 HUD 一直挂着
        if (seconds > 900) {
            this.tracking = false;
            return;
        }
        String text = (1 + (seconds >= 60 ? 29 - seconds % 30 : 59 - seconds % 60)) + " sec";
        float size = this.scale.wo().floatValue();
        if (this.cachedFont == null || this.cachedFontSize != size) {
            this.cachedFont = FontManager.MAIN.a(Math.max(8, (int) (14.0F * size)), FontWeight.REGULAR);
            this.cachedFontSize = size;
        }
        Font font = this.cachedFont;
        double width = 22.0 + font.getStringWidth(text);
        double height = Math.max(16.0, font.height()) + 4.0;
        int srW = event.getScaledResolution().getScaledWidth();
        int srH = event.getScaledResolution().getScaledHeight();
        double x = (srW - width) * (this.xCoord.wo().doubleValue() / 100.0);
        double y = (srH - height) * (this.yCoord.wo().doubleValue() / 100.0);
        if (this.backGround.wo()) {
            RenderUtil.e(x, y, width, height, this.backgroundColor.wo());
        }
        RenderUtil.a(x + 2.0, y + (height - 16.0) / 2.0, -1, this.goldIcon);
        font.a(text, x + 20.0, y + (height - font.height()) / 2.0, 0xFFFFFFFF);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    private void reset() {
        this.tracking = false;
        this.roundStart = 0L;
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}
