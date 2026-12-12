package com.alan.clients.core;

import com.alan.clients.Client;
import com.alan.clients.module.impl.render.Ambience;
import com.alan.clients.newevent.impl.input.KeyboardInputEvent;
import com.alan.clients.newevent.impl.input.RightClickEvent;
import com.alan.clients.newevent.impl.other.GameEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.ui.menu.impl.intro.IntroSequence;
import com.alan.clients.util.font.impl.minecraft.FontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.BiomeGenBase;
import org.lwjgl.input.Keyboard;

public final class ForgeHooks {
    private static long lastGameEvent;

    private ForgeHooks() {
    }

    public static void onStartGame(Minecraft mc) {
        net.minecraft.src.a.a(mc.gameSettings);
        if (mc.fontRendererObj == null) {
            mc.fontRendererObj = new FontRenderer(mc.gameSettings,
                    new ResourceLocation("textures/font/ascii.png"), mc.renderEngine, false);
            if (mc.gameSettings.language != null) {
                mc.fontRendererObj.C(mc.isUnicode());
                mc.fontRendererObj.D(mc.getLanguageManager().isCurrentLanguageBidirectional());
            }
            mc.bgd = new FontRenderer(mc.gameSettings,
                    new ResourceLocation("textures/font/ascii_sga.png"), mc.renderEngine, false);
            ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(mc.fontRendererObj);
            ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(mc.bgd);
        }
        if (Client.a != null) {
            // 客户端初始化失败绝不能把整个游戏带崩：记日志并继续进原版主菜单
            try {
                Client.a.init();
            } catch (Throwable throwable) {
                System.out.println("[Axtroxx] Client init failed, continuing vanilla: " + throwable);
                throwable.printStackTrace();
                return;
            }
        }
        ServerData server = mc.getCurrentServerData();
        if (server != null) {
            mc.displayGuiScreen(new GuiConnecting(new IntroSequence(), mc, server.serverIP, getServerPort(mc)));
        } else {
            mc.displayGuiScreen(new IntroSequence());
        }
    }

    private static int getServerPort(Minecraft mc) {
        for (String name : new String[]{"serverPort", "field_71477_af"}) {
            try {
                java.lang.reflect.Field field = Minecraft.class.getDeclaredField(name);
                field.setAccessible(true);
                return field.getInt(mc);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return 25565;
    }

    public static boolean onTick(Minecraft mc) {
        if (Client.a == null) {
            return false;
        }
        TickEvent event = new TickEvent();
        Client.a.e().d(event);
        long now = System.nanoTime();
        if (now - lastGameEvent >= 5_000_000_000L) {
            lastGameEvent = now;
            Client.a.e().d(new GameEvent());
        }
        return event.isCancelled();
    }

    public static boolean onRightClick(Minecraft mc) {
        if (Client.a == null) {
            return false;
        }
        RightClickEvent event = new RightClickEvent();
        Client.a.e().d(event);
        return event.isCancelled();
    }

    public static boolean onKeyboard(Minecraft mc) {
        if (Client.a == null) {
            return false;
        }
        KeyboardInputEvent event = new KeyboardInputEvent(
                Keyboard.getEventKey(), Keyboard.getEventCharacter(), mc.currentScreen);
        Client.a.e().d(event);
        return event.isCancelled();
    }

    public static float getFloatTemperature(BiomeGenBase biome, BlockPos pos) {
        if (Client.a != null) {
            Ambience ambience = Client.a.g().c(Ambience.class);
            if (ambience != null && ambience.isEnabled()) {
                return ambience.getFloatTemperature(pos, biome);
            }
        }
        return biome.getFloatTemperature(pos);
    }

    public static int getFontHeight() {
        return FontRenderer.aHU;
    }
}
