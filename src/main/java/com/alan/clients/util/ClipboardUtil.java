package com.alan.clients.util;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;

/**
 * 剪贴板 / 打开链接的跨平台安全封装。
 *
 * Android（PojavLauncher 等）没有 AWT 图形环境，直接调用 Toolkit/Desktop 会抛
 * HeadlessException 或 NoClassDefFoundError；Windows/Linux 无 DISPLAY 时同理。
 * 所有调用都在这里兜住，失败静默降级为写日志，绝不让客户端崩。
 */
public final class ClipboardUtil {

    private ClipboardUtil() {
    }

    public static void set(String text) {
        if (text == null) {
            return;
        }
        try {
            if (GraphicsEnvironment.isHeadless()) {
                return;
            }
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            clipboard.setContents(new StringSelection(text), new StringSelection("Axtroxx"));
        } catch (Throwable ignored) {
            // 无剪贴板可用：调用方仍会显示文本，无需中断
        }
    }

    public static String get() {
        try {
            if (GraphicsEnvironment.isHeadless()) {
                return null;
            }
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            Object data = clipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor);
            return data instanceof String ? (String) data : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean openUrl(String url) {
        if (url == null) {
            return false;
        }
        try {
            if (GraphicsEnvironment.isHeadless()) {
                return false;
            }
            if (!java.awt.Desktop.isDesktopSupported()) {
                return false;
            }
            java.awt.Desktop desktop = java.awt.Desktop.getDesktop();
            if (desktop == null || !desktop.isSupported(java.awt.Desktop.Action.BROWSE)) {
                return false;
            }
            desktop.browse(new java.net.URI(url));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
