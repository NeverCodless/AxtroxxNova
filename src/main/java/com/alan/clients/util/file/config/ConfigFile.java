package com.alan.clients.util.file.config;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.render.ClickGUI;
import com.alan.clients.util.file.File;
import com.alan.clients.util.file.FileType;
import com.alan.clients.value.Mode;
import com.alan.clients.value.Value;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ListValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.alan.clients.ui.theme.Themes;
import com.alan.clients.util.localization.Locale;
import com.alan.clients.util.localization.Localization;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.newevent.impl.other.ConfigLoadEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.interfaces.Bindable;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import lombok.Generated;
import rip.vantage.commons.packet.impl.client.protection.C2SPacketConfig;
import rip.vantage.network.core.VantageNetwork;

public class ConfigFile extends File implements Bindable {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    /** 同一路径可能由 update() 创建多个实例，锁必须按规范路径共享，而不是只锁实例。 */
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.locks.ReentrantLock> FILE_LOCKS =
            new java.util.concurrent.ConcurrentHashMap<>();
    /** 所有异步配置写盘共用一个守护单线程，保证旧快照不会后提交并覆盖新快照。 */
    private static final java.util.concurrent.ExecutorService CONFIG_WRITER =
            java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Axtroxx-ConfigWriter");
                thread.setDaemon(true);
                return thread;
            });
    private boolean loadKeyCodes;
    private String name;
    private int keyCode;

    public ConfigFile(java.io.File var1, FileType var2, String var3) {
        super(var1, var2);
        this.name = var3;
    }

    public ConfigFile(java.io.File var1, FileType var2) {
        super(var1, var2);
    }

    @Override
    public boolean te() {
        JsonObject jsonobject = read();
        return jsonobject != null && applyLoaded(jsonobject);
    }

    /** 后台线程只解析文件，不触碰模块状态、事件总线或 GL。 */
    public JsonObject read() {
        java.util.concurrent.locks.ReentrantLock lock = fileLock();
        lock.lock();
        try {
            if (!this.getFile().isFile()) {
                return null;
            }
            try (FileReader filereader = new FileReader(this.getFile());
                 BufferedReader bufferedreader = new BufferedReader(filereader)) {
                return this.A().fromJson(bufferedreader, JsonObject.class);
            }
        } catch (Exception exception) {
            // 配置文件被截断或手改坏时统一视为加载失败，不把异常抛进游戏线程。
            return null;
        } finally {
            lock.unlock();
        }
    }

    /** 调用方必须保证在主线程应用配置，setEnabled 会改事件总线并触发模块生命周期。 */
    public boolean applyLoaded(JsonObject jsonobject) {
        if (jsonobject == null) {
            return false;
        }
        try {
            e(jsonobject);
            apply(jsonobject);
            if (Client.a.getConfigManager().mQ().T(1000L)) {
                VantageNetwork.aKB().aKK().sendMessage(new C2SPacketConfig(jsonobject.toString()).aJk());
                Client.a.getConfigManager().mQ().aX();
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return false;
        }

        Client.a.e().d(new ConfigLoadEvent());
        if (this.name != null) {
            NotificationComponent.e("Config", "Loaded " + this.name + " config");
        }
        return true;
    }

    private static void e(JsonObject json) {
        if (json != null) {
            for (Module module : Client.a.g().getAll()) {
                if (module != null && module.getModuleInfo() != null) {
                    String s = module.getModuleInfo().aliases()[0];
                    if (!json.has(s)) {
                        String s1 = null;

                        for (Locale locale : Locale.values()) {
                            String s2 = Localization.a(s, locale);
                            if (s2 != null && !s2.equals(s) && json.has(s2)) {
                                s1 = s2;
                                break;
                            }
                        }

                        if (s1 != null) {
                            json.add(s, json.get(s1));
                            json.remove(s1);
                        }
                    }
                }
            }
        }
    }

    @Override
    public boolean write() {
        return write(snapshot());
    }

    /** 必须在主线程调用，避免后台写盘任务读取正在被 GUI 修改的模块值。 */
    public JsonObject snapshot() {
        return b(this.loadKeyCodes, true);
    }

    public void writeAsync(JsonObject snapshot) {
        writeAsync(snapshot, null);
    }

    public void writeAsync(JsonObject snapshot, java.util.function.Consumer<Boolean> callback) {
        CONFIG_WRITER.execute(() -> {
            boolean written = write(snapshot);
            if (callback != null) {
                MainThreadUtil.run(() -> callback.accept(written));
            }
        });
    }

    /** 退出同步写盘前先排空旧异步任务，避免旧快照在 shutdown 写完之后落地。 */
    public static void awaitWrites() {
        try {
            CONFIG_WRITER.submit(() -> { }).get(10L, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    /** 快照由主线程生成；后台线程只负责把这个不可变快照写入磁盘。 */
    public boolean write(JsonObject jsonobject) {
        if (jsonobject == null) {
            return false;
        }
        java.util.concurrent.locks.ReentrantLock lock = fileLock();
        lock.lock();
        try {
            // 先写临时文件再原子替换：进程中断时不会留下半截 JSON 把旧配置一起弄坏
            java.io.File parent = this.getFile().getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            java.io.File temp = new java.io.File(parent, this.getFile().getName() + ".tmp");
            try (BufferedWriter bufferedwriter = new BufferedWriter(new FileWriter(temp))) {
                this.A().toJson(jsonobject, bufferedwriter);
                bufferedwriter.flush();
            }
            try {
                java.nio.file.Files.move(temp.toPath(), this.getFile().toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception atomicFailed) {
                // 个别文件系统不支持原子移动，退回直接覆盖
                try (BufferedWriter bufferedwriter = new BufferedWriter(new FileWriter(this.getFile()))) {
                    this.A().toJson(jsonobject, bufferedwriter);
                    bufferedwriter.flush();
                }
            }
            return true;
        } catch (Throwable throwable) {
            throwable.printStackTrace();
            return false;
        } finally {
            lock.unlock();
        }
    }

    private java.util.concurrent.locks.ReentrantLock fileLock() {
        try {
            String key = this.getFile().getCanonicalPath();
            return FILE_LOCKS.computeIfAbsent(key,
                    ignored -> new java.util.concurrent.locks.ReentrantLock());
        } catch (IOException exception) {
            String key = this.getFile().getAbsolutePath();
            return FILE_LOCKS.computeIfAbsent(key,
                    ignored -> new java.util.concurrent.locks.ReentrantLock());
        }
    }

    public static JsonObject b(boolean var0, boolean var1) {
        JsonObject jsonobject = new JsonObject();
        if (var1) {
            JsonObject jsonobject1 = new JsonObject();
            jsonobject1.addProperty("version", "6");
            jsonobject1.addProperty("creationDate", DATE_FORMATTER.format(LocalDate.now()));
            jsonobject.add("Metadata", jsonobject1);
        }

        for (Module module : Client.a.g().getAll()) {
            JsonObject jsonobject2 = new JsonObject();
            if (!(module instanceof ClickGUI)) {
                jsonobject2.addProperty("state", module.isEnabled());
            }

            if (var0) {
                jsonobject2.addProperty("keyCode", module.getKey());
            }

            for (Value value : module.getAllValues()) {
                JsonObject jsonobject3 = new JsonObject();
                if (value instanceof ModeValue) {
                    if (((ModeValue) (value)).wo() == null) {
                        continue;
                    }

                    jsonobject3.addProperty("value", ((ModeValue) (value)).wo().getName());
                } else if (value instanceof BooleanValue) {
                    jsonobject3.addProperty("value", ((BooleanValue) (value)).wo());
                } else if (value instanceof NumberValue) {
                    jsonobject3.addProperty("value", ((NumberValue) (value)).wo().doubleValue());
                } else if (value instanceof StringValue) {
                    // 脚本/后端可以把字符串置空；null 时 replace 会 NPE 并让整份配置保存失败
                    String s1 = ((StringValue) (value)).wo();
                    String s2 = s1 == null ? "" : s1.replace("%", "<percentsign>");
                    jsonobject3.addProperty("value", s2);
                } else if (value instanceof BoundsNumberValue) {
                    jsonobject3.addProperty("first", ((BoundsNumberValue) (value)).wo().doubleValue());
                    jsonobject3.addProperty("second", ((BoundsNumberValue) (value)).wA().doubleValue());
                } else if (value instanceof ColorValue) {
                    jsonobject3.addProperty("red", ((ColorValue) (value)).wo().getRed());
                    jsonobject3.addProperty("green", ((ColorValue) (value)).wo().getGreen());
                    jsonobject3.addProperty("blue", ((ColorValue) (value)).wo().getBlue());
                    jsonobject3.addProperty("alpha", ((ColorValue) (value)).wo().getAlpha());
                } else if (value instanceof DragValue) {
                    if (((DragValue) (value)).apP == null || ((DragValue) (value)).aHe == null) {
                        continue;
                    }
                    jsonobject3.addProperty("positionX", ((DragValue) (value)).apP.x);
                    jsonobject3.addProperty("positionY", ((DragValue) (value)).apP.y);
                    jsonobject3.addProperty("scaleX", ((DragValue) (value)).aHe.x);
                    jsonobject3.addProperty("scaleY", ((DragValue) (value)).aHe.y);
                } else if (value instanceof ListValue) {
                    if (((ListValue) (value)).wo() == null) {
                        continue;
                    }

                    Object selected = ((ListValue) (value)).wo();
                    // 模式名必须落盘为 name；直接 toString 依赖实现类覆写，容易被漏
                    jsonobject3.addProperty("value",
                            selected instanceof Mode ? ((Mode) selected).getName() : selected.toString());
                }

                String s = value.wq() != null
                    ? (value.wq() instanceof Module ? ((Module)value.wq()).getModuleInfo().aliases()[0] + " Module" : ((Mode)value.wq()).getName() + " Mode")
                    : "Unknown";
                jsonobject2.add(value.getName() + " in " + s, jsonobject3);
            }

            jsonobject.add(module.getModuleInfo().aliases()[0], jsonobject2);
        }

        jsonobject.addProperty("theme", Client.a.getThemeManager().getTheme().name());
        return jsonobject;
    }

    //add code
    private static void apply(JsonObject json) {
        Map<String, Module> map = new HashMap<>();

        for (Module module : Client.a.g().getAll()) {
            if (!(module instanceof ClickGUI)) {
                module.setEnabled(false);
            }

            String s = module.getModuleInfo().aliases()[0];
            map.put(s, module);

            for (Locale locale : Locale.values()) {
                String s1 = Localization.a(s, locale);
                if (s1 != null && !s1.isEmpty() && !s1.equals(s)) {
                    map.putIfAbsent(s1, module);
                }
            }

            for (Value<?> value : module.getAllValues()) {
                try {
                    value.setValueAsObject(value.getDefaultValue());
                    if (value instanceof BoundsNumberValue) {
                        ((BoundsNumberValue) (value)).a(((BoundsNumberValue) (value)).getDefaultValue());
                    }
                } catch (Throwable throwable) {
                }
            }
        }

        if (json.has("theme")) {
            try {
                Client.a.getThemeManager().a(Themes.valueOf(json.get("theme").getAsString()));
            } catch (Throwable throwable) {
            }
        }

        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            Module module = map.get(entry.getKey());
            if (module == null || !entry.getValue().isJsonObject()) {
                continue;
            }

            Map<String, JsonObject> map1 = new HashMap<>();

            for (Map.Entry<String, JsonElement> entry1 : entry.getValue().getAsJsonObject().entrySet()) {
                if (entry1.getValue().isJsonObject()) {
                    map1.putIfAbsent(entry1.getKey().toLowerCase(java.util.Locale.ROOT), entry1.getValue().getAsJsonObject());
                }
            }

            for (Value<?> value : module.getAllValues()) {
                try {
                    JsonObject jsonobject = map1.get(f(value).toLowerCase(java.util.Locale.ROOT));
                    if (jsonobject != null) {
                        a(value, jsonobject);
                    }
                } catch (Throwable throwable) {
                }
            }
        }

        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            Module module = map.get(entry.getKey());
            if (module == null || !entry.getValue().isJsonObject()) {
                continue;
            }

            JsonObject jsonobject = entry.getValue().getAsJsonObject();

            try {
                if (jsonobject.has("state") && !(module instanceof ClickGUI)) {
                    module.setEnabled(jsonobject.get("state").getAsBoolean());
                }
            } catch (Throwable throwable) {
            }

            try {
                if (jsonobject.has("keyCode")) {
                    module.setKey(jsonobject.get("keyCode").getAsInt());
                }
            } catch (Throwable throwable) {
            }
        }
    }

    //add code
    private static String f(Value<?> value) {
        String s = value.wq() != null
            ? (value.wq() instanceof Module ? ((Module)value.wq()).getModuleInfo().aliases()[0] + " Module" : ((Mode)value.wq()).getName() + " Mode")
            : "Unknown";
        return value.getName() + " in " + s;
    }

    //add code
    private static void a(Value<?> value, JsonObject json) {
        if (value instanceof ModeValue) {
            if (json.has("value")) {
                ((ModeValue) (value)).co(json.get("value").getAsString());
            }
        } else if (value instanceof BooleanValue) {
            if (json.has("value")) {
                ((BooleanValue) (value)).setValue(json.get("value").getAsBoolean());
            }
        } else if (value instanceof NumberValue) {
            if (json.has("value")) {
                // 配置可能被手改或来自旧版本：写入前夹到声明的 [min, max]
                ((NumberValue) (value)).n(((NumberValue) (value)).clamp(json.get("value").getAsDouble()));
            }
        } else if (value instanceof StringValue) {
            if (json.has("value")) {
                ((StringValue) (value)).n(json.get("value").getAsString().replaceAll("<percentsign>", "%"));
            }
        } else if (value instanceof BoundsNumberValue) {
            if (json.has("first")) {
                ((BoundsNumberValue) (value)).n(json.get("first").getAsDouble());
            }

            if (json.has("second")) {
                ((BoundsNumberValue) (value)).a(json.get("second").getAsDouble());
            }
        } else if (value instanceof ColorValue) {
            // new Color(int...) 只取低 8 位，配置里手写成 999/-5 会静默变成别的颜色，先夹到 0..255
            if (json.has("red")) {
                Color color = ((ColorValue) (value)).wo();
                ((ColorValue) (value)).n(new Color(sanitizeChannel(json.get("red").getAsInt()), color.getGreen(), color.getBlue(), color.getAlpha()));
            }

            if (json.has("green")) {
                Color color1 = ((ColorValue) (value)).wo();
                ((ColorValue) (value)).n(new Color(color1.getRed(), sanitizeChannel(json.get("green").getAsInt()), color1.getBlue(), color1.getAlpha()));
            }

            if (json.has("blue")) {
                Color color2 = ((ColorValue) (value)).wo();
                ((ColorValue) (value)).n(new Color(color2.getRed(), color2.getGreen(), sanitizeChannel(json.get("blue").getAsInt()), color2.getAlpha()));
            }

            if (json.has("alpha")) {
                Color color3 = ((ColorValue) (value)).wo();
                ((ColorValue) (value)).n(new Color(color3.getRed(), color3.getGreen(), color3.getBlue(), sanitizeChannel(json.get("alpha").getAsInt())));
            }
        } else if (value instanceof DragValue) {
            // HUD 坐标来自配置文件：NaN/Infinity/超大值会让元素渲染到不可见处或让 GL 矩阵溢出
            if (json.has("positionX")) {
                double d0 = sanitizeDragCoord(json.get("positionX").getAsDouble(), ((DragValue) (value)).apP.x);
                ((DragValue) (value)).h(new Vector2d(d0, ((DragValue) (value)).apP.y));
                ((DragValue) (value)).i(new Vector2d(d0, ((DragValue) (value)).atg.y));
            }

            if (json.has("positionY")) {
                double d1 = sanitizeDragCoord(json.get("positionY").getAsDouble(), ((DragValue) (value)).apP.y);
                ((DragValue) (value)).h(new Vector2d(((DragValue) (value)).apP.x, d1));
                ((DragValue) (value)).i(new Vector2d(((DragValue) (value)).atg.x, d1));
            }

            if (json.has("scaleX")) {
                ((DragValue) (value)).n(new Vector2d(sanitizeDragCoord(json.get("scaleX").getAsDouble(), ((DragValue) (value)).aHe.x), ((DragValue) (value)).aHe.y));
            }

            if (json.has("scaleY")) {
                ((DragValue) (value)).n(new Vector2d(((DragValue) (value)).aHe.x, sanitizeDragCoord(json.get("scaleY").getAsDouble(), ((DragValue) (value)).aHe.y)));
            }
        } else if (value instanceof ListValue) {
            if (json.has("value")) {
                String s = json.get("value").getAsString();

                for (Object object : ((ListValue) (value)).getModes()) {
                    if (object != null && object.toString().equalsIgnoreCase(s)) {
                        ((ListValue) (value)).setValueAsObject(object);
                    }
                }
            }
        }
    }

    /** 颜色通道夹到 0..255：Color(int,int,int,int) 对越界值按低 8 位截断。 */
    private static int sanitizeChannel(int value) {
        return value < 0 ? 0 : (value > 255 ? 255 : value);
    }

    // 非有限值或绝对值过大时回落到旧值，避免异常坐标污染渲染
    private static double sanitizeDragCoord(double value, double fallback) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < -100000.0 || value > 100000.0) {
            return fallback;
        }
        return value;
    }

    public static JsonObject d(java.io.File var0) {
        if (var0 != null && var0.exists()) {
            try (
                FileReader filereader = new FileReader(var0);
                BufferedReader bufferedreader = new BufferedReader(filereader);
            ) {
                return Client.a.A().fromJson(bufferedreader, JsonObject.class);
            } catch (Throwable throwable) {
                return null;
            }
        } else {
            return null;
        }
    }

    public void tm() {
        this.loadKeyCodes = true;
    }

    @Override
    public int getKey() {
        return this.keyCode;
    }

    @Override
    public void onKey() {
        this.te();
    }

    @Override
    public String[] getAliases() {
        return new String[]{this.getName()};
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Generated
    @Override
    public void setKey(int var1) {
        this.keyCode = var1;
    }
}
