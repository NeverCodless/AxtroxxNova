package com.alan.clients;

import com.alan.clients.command.CommandManager;
import com.alan.clients.component.ComponentManager;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.manager.ModuleManager;
import com.alan.clients.newevent.Event;
import com.alan.clients.newevent.bus.impl.EventBus;
import com.alan.clients.script.ScriptManager;
import com.alan.clients.security.NativeDecryptor;
import com.alan.clients.security.SecurityFeatureManager;
import com.alan.clients.ui.click.standard.AxtroxxClickGUI;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.florianmichael.viamcp.ViaMCP;
import com.alan.clients.protection.ProtectionManager;
import com.alan.clients.ui.click.dropdown.DropdownClickGUI;
import com.alan.clients.util.value.ConstantManager;
import com.alan.clients.ui.theme.ThemeManager;
import com.alan.clients.util.file.FileManager;
import com.alan.clients.util.file.alt.AltManager;
import com.alan.clients.util.file.config.ConfigManager;
import com.alan.clients.util.file.data.DataManager;
import com.alan.clients.util.file.insult.InsultFile;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.file.insult.InsultManager;
import com.alan.clients.util.localization.Locale;
import com.alan.clients.anticheat.CheatDetector;
import com.alan.clients.creative.AxtroxxTab;
import com.alan.clients.util.shader.ShaderRenderManager;
import com.alan.clients.keybind.KeybindManager;
import com.alan.clients.bots.BotManager;
import java.util.Arrays;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.Display;

public enum Client
{
    a;
    public static String f;
    public static String b;
    /**
     * 版本号规则：
     * 小版本递增到 9 后进位大版本（B5.9 -> B6.0）；
     * 大更新跨整数位，小更新/修 bug 只动小数位。
     */
    public static final String VERSION = resolveVersion();
    public Gson K;
    public static boolean i;
    public static String e;
    public EventBus<Event> eventBus;
    public DropdownClickGUI I;
    public ComponentManager componentManager;
    public static String g;
    public ProtectionManager n;
    public KeybindManager F;
    public ScriptManager scriptManager;
    public static String d;
    public AltManager altManager;
    public static String c;
    public static boolean j;
    public ModuleManager moduleManager;
    public SecurityFeatureManager securityManager;
    public InsultManager insultManager;
    public AxtroxxClickGUI standardClickGUI;
    public ThemeManager themeManager;
    public CommandManager commandManager;
    public FileManager fileManager;
    public BotManager botManager;
    public DataManager dataManager;
    public AxtroxxTab creativeTab;
    public ShaderRenderManager G;
    public ConfigManager configManager;
    public static Client[] $VALUES;


    public CheatDetector w;
    public static boolean h;
    public Locale locale;
    public com.alan.clients.security.CrashCheckManager r;

    @Generated
    public void setScriptManager(final ScriptManager scriptManager) {
        this.scriptManager = scriptManager;
    }

    @Generated
    public void a(final AxtroxxClickGUI standardClickGUI) {
        this.standardClickGUI = standardClickGUI;
    }

    @Generated
    public com.alan.clients.security.CrashCheckManager j() {
        return this.r;
    }

    @Generated
    public BotManager getBotManager() {
        return this.botManager;
    }

    @Generated
    public ModuleManager g() {
        return this.moduleManager;
    }


    @Generated
    public ConfigManager getConfigManager() {
        return this.configManager;
    }

    public void b() {
        if (this.getConfigManager() != null && this.getConfigManager().getConfigfile() != null) {
            com.alan.clients.util.file.config.ConfigFile.awaitWrites();
            this.getConfigManager().getConfigfile().write();
        }
    }

    @Generated
    public CheatDetector n() {
        return this.w;
    }

    public void a(Locale locale) {
        if (locale == null) {
            return;
        }
        if (this.locale == locale) {
            return;
        }
        this.locale = locale;
        if (this.moduleManager != null) {
            for (Module module : this.moduleManager.getAll()) {
                if (module == null || module.getModuleInfo() == null) continue;
                try {
                    module.setAliases((String[])Arrays.stream(module.getModuleInfo().aliases()).map(com.alan.clients.util.localization.Localization::ce).toArray(String[]::new));
                } catch (Throwable throwable) {
                }
            }
        }
        try {
            com.alan.clients.module.impl.render.Interface interface_;
            if (this.moduleManager != null && (interface_ = this.moduleManager.c(com.alan.clients.module.impl.render.Interface.class)) != null) {
                interface_.rebuildEntries();
                interface_.createArrayList();
            }
        } catch (Throwable throwable) {
        }
        try {
            if (this.standardClickGUI != null) {
                // 只保留同步重建：原实现还会再丢给工作线程跑一遍 oS()，
                // 与渲染线程遍历 moduleList 并发 clear/add → CME 崩溃风险，且完全重复
                try {
                    this.standardClickGUI.oS();
                } catch (Throwable throwable2) {
                }
            }
        } catch (Throwable throwable) {
        }
        try {
            if (this.I != null) {
                // 同理：om() 在界面打开时会 initGui()，绝不能在工作线程执行
                try {
                    this.I.om();
                } catch (Throwable throwable2) {
                }
            }
        } catch (Throwable throwable) {
        }
    }

    @Generated
    public KeybindManager t() {
        return this.F;
    }

    @Generated
    public Locale getLocale() {
        return this.locale;
    }

    @Generated
    public void a(final com.alan.clients.security.CrashCheckManager r) {
        this.r = r;
    }

    @Generated
    public SecurityFeatureManager getSecurityManager() {
        return this.securityManager;
    }

    @Generated
    public void a(final ComponentManager componentManager) {
        this.componentManager = componentManager;
    }

    @Generated
    public void setLocale(final Locale locale) {
        this.locale = locale;
    }

    @Generated
    public ProtectionManager f() {
        return this.n;
    }

    @Generated
    public ScriptManager getScriptManager() {
        return this.scriptManager;
    }

    public static Client[] E() {
        return new Client[] { Client.a };
    }

    @Generated
    public Gson A() {
        return this.K;
    }

    static {
        new StringBuilder().append("\u00a9 Axtroxx Client 2026. All Righ").append("ts Reserved").toString();
        Client.$VALUES = E();
        Client.b = "Axtroxx";
    }

    @Generated
    public EventBus<Event> e() {
        return this.eventBus;
    }

    @Generated
    public void a(final ModuleManager moduleManager) {
        this.moduleManager = moduleManager;
    }

    @Generated
    public AxtroxxClickGUI getStandardClickGUI() {
        return this.standardClickGUI;
    }

    @Generated
    public ComponentManager h() {
        return this.componentManager;
    }

    @Generated
    public AxtroxxTab getCreativeTab() {
        return this.creativeTab;
    }

    @Generated
    public DropdownClickGUI z() {
        return this.I;
    }

    @Generated
    public ThemeManager getThemeManager() {
        return this.themeManager;
    }

    @Generated
    public AltManager getAltManager() {
        return this.altManager;
    }

    @Generated
    public ShaderRenderManager u() {
        return this.G;
    }

    Client() {
        this.locale = Locale.EN_US;
        this.K = new GsonBuilder().setPrettyPrinting().create();
    }

    @Generated
    public CommandManager getCommandManager() {
        return this.commandManager;
    }

    @Generated
    public InsultManager getInsultManager() {
        return this.insultManager;
    }

    @Generated
    public FileManager getFileManager() {
        return this.fileManager;
    }

    /** 版本号来自打包时 expand 的 version.json，避免和 gradle.properties 脱节。 */
    private static String resolveVersion() {
        try {
            java.io.InputStream in = Client.class.getResourceAsStream("/version.json");
            if (in != null) {
                StringBuilder sb = new StringBuilder();
                byte[] buf = new byte[512];
                int n;
                while ((n = in.read(buf)) != -1) {
                    sb.append(new String(buf, 0, n, "UTF-8"));
                }
                in.close();
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("\"version\"\\s*:\\s*\"([^\"]+)\"").matcher(sb.toString());
                if (m.find() && !m.group(1).contains("${")) {
                    return m.group(1);
                }
            }
        } catch (Throwable ignored) {
        }
        return "B22.1";
    }

    public void init() {
        final Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.gameSettings == null) {
            return;
        }
        // guiScale 只在桌面端强制；Pojav/移动端有自定义缩放，强行覆盖会导致 UI 错位
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (!os.contains("android") && !System.getProperty("java.vm.name", "").toLowerCase().contains("dalvik")) {
                minecraft.gameSettings.guiScale = 2;
            }
        } catch (Throwable ignored) {
        }
        try {
            minecraft.gameSettings.cij = false;
            minecraft.gameSettings.ciq = false;
            minecraft.gameSettings.chy = true;
            minecraft.gameSettings.chu = false;
        } catch (Throwable ignored) {
        }
        try {
            NativeDecryptor.ok();
        } catch (Throwable throwable) {
            System.out.println("[Axtroxx] NativeDecryptor skipped: " + throwable);
        }
        this.n = new ProtectionManager();
        this.moduleManager = new ModuleManager();
        this.componentManager = new ComponentManager();
        this.commandManager = new CommandManager();
        this.fileManager = new FileManager();
        this.configManager = new ConfigManager();
        this.altManager = new AltManager();
        this.insultManager = new InsultManager();
        this.dataManager = new DataManager();
        this.r = new com.alan.clients.security.CrashCheckManager();
        this.botManager = new BotManager();
        this.themeManager = new ThemeManager();
        this.scriptManager = new ScriptManager();
        this.w = new CheatDetector();
        this.eventBus = new EventBus<Event>();
        this.securityManager = new SecurityFeatureManager();
        this.F = new KeybindManager();
        this.G = new ShaderRenderManager();
        new ConstantManager();
        this.fileManager.init();
        this.dataManager.init();
        // 目录就绪后再读好友/目标名单，保证与 /friend、/target、MCF 共用同一份数据
        FriendManager.load();
        this.n.init();
        this.moduleManager.init();
        this.r.init();
        this.botManager.init();
        this.componentManager.init();
        this.commandManager.init();
        this.altManager.init();
        this.insultManager.init();
        this.scriptManager.init();
        this.securityManager.init();
        (this.standardClickGUI = new AxtroxxClickGUI()).initGui();
        (this.I = new DropdownClickGUI()).initGui();
        this.insultManager.update();
        this.insultManager.forEach(InsultFile::te);
        this.creativeTab = new AxtroxxTab();
        // ViaMCP 初始化放后台线程；必须守护，否则初始化卡住时关游戏进程不退
        Thread viaThread = new Thread(() -> {
            try {
                ViaMCP.create();
                ViaMCP.INSTANCE.initAsyncSlider();
                ViaMCP.INSTANCE.getAsyncVersionSlider().setVersion(47);
            } catch (Throwable throwable) {
                System.out.println("[Axtroxx] ViaMCP init failed: " + throwable);
            }
        }, "Axtroxx-ViaMCP");
        viaThread.setDaemon(true);
        viaThread.start();
        this.configManager.init();
        this.F.init();
        try {
            Display.setTitle((Object)Client.b + " " + VERSION);
        } catch (Throwable ignored) {
            // 部分平台 Display 尚未创建，改标题失败不影响运行
        }
    }

    @Generated
    public DataManager getDataManager() {
        return this.dataManager;
    }

    @Generated
    public void setCommandManager(final CommandManager commandManager) {
        this.commandManager = commandManager;
    }
}
