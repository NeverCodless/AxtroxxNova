package com.alan.clients.util.vantage;

public class OSUtil {
    private static final String osName = System.getProperty("os.name").toLowerCase();

    public OSUtil() {
    }

    public static OperatingSystem wb() {
        if (osName.contains("win")) {
            return OperatingSystem.WINDOWS;
        } else if (osName.contains("mac") || osName.contains("darwin")) {
            return OperatingSystem.MACOSX;
        }
        // Unknown/other OS: fall back to LINUX instead of hard-exiting the client.
        return OperatingSystem.LINUX;
    }
}
