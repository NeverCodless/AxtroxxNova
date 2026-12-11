package com.alan.clients.util.social;

import com.alan.clients.util.file.FileManager;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class FriendManager {
    // 脚本回调可能在后台线程改名单，渲染线程同时读；CopyOnWrite 避免 contains/迭代 CME
    private static final List<String> gn = new CopyOnWriteArrayList<>();
    private static final List<String> go = new CopyOnWriteArrayList<>();
    // 好友 / 目标名单落盘，客户端重启后仍然有效
    private static final String FILE_NAME = "social.txt";
    private static final String FRIEND_PREFIX = "F:";
    private static final String TARGET_PREFIX = "T:";

    public FriendManager() {
    }

    public static synchronized void j(String var0) {
        if (var0 != null && !gn.contains(var0)) {
            gn.add(var0);
            save();
        }
    }

    public static synchronized void k(String var0) {
        if (gn.remove(var0)) {
            save();
        }
    }

    public static synchronized void l(String var0) {
        if (var0 != null && !go.contains(var0)) {
            go.add(var0);
            save();
        }
    }

    public static synchronized void m(String var0) {
        if (go.remove(var0)) {
            save();
        }
    }

    public static boolean isFriend(String var0) {
        return gn.contains(var0);
    }

    /** ClickGUI Friends 页面只读快照，避免直接暴露内部列表。 */
    public static java.util.List<String> getFriends() {
        return new ArrayList<>(gn);
    }

    public static boolean n(String var0) {
        return go.contains(var0);
    }

    /** 在 Client#init 里调用：目录已创建，此时读盘不会踩到未初始化路径。 */
    public static synchronized void load() {
        File file = file();
        if (file == null || !file.isFile()) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            gn.clear();
            go.clear();
            for (String line : lines) {
                if (line.startsWith(FRIEND_PREFIX)) {
                    String name = line.substring(FRIEND_PREFIX.length()).trim();
                    if (!name.isEmpty()) {
                        gn.add(name);
                    }
                } else if (line.startsWith(TARGET_PREFIX)) {
                    String name = line.substring(TARGET_PREFIX.length()).trim();
                    if (!name.isEmpty()) {
                        go.add(name);
                    }
                }
            }
        } catch (Exception ignored) {
            // 读失败就保持空名单，不影响客户端启动
        }
        System.out.println("[Social] Loaded " + gn.size() + " friends, " + go.size() + " targets");
    }

    private static synchronized void save() {
        File file = file();
        if (file == null) {
            return;
        }
        try {
            List<String> lines = new ArrayList<>(gn.size() + go.size());
            for (String name : gn) {
                lines.add(FRIEND_PREFIX + name);
            }
            for (String name : go) {
                lines.add(TARGET_PREFIX + name);
            }
            // 名称理论上不含换行，这里仍做一次清洗，避免写坏文件
            lines.replaceAll(line -> line.replace('\n', '_').replace('\r', '_'));
            Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // 存档失败不影响内存里的名单
        }
    }

    private static File file() {
        try {
            File dir = FileManager.DIRECTORY;
            if (dir == null) {
                return null;
            }
            if (!dir.exists() && !dir.mkdirs()) {
                return null;
            }
            return new File(dir, FILE_NAME);
        } catch (Throwable throwable) {
            // FileManager 静态目录依赖 Minecraft 实例，初始化早期可能不可用
            return null;
        }
    }
}
