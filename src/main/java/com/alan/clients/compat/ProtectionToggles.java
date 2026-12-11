package com.alan.clients.compat;

//add code
public final class ProtectionToggles {

    private static final boolean ANTI_CRACK =
            Boolean.getBoolean("axtroxx.protection.anticrack");

    private static final boolean CHECKS =
            Boolean.getBoolean("axtroxx.protection.checks");

    private static final boolean PROXY_LOOKUP =
            Boolean.getBoolean("axtroxx.protection.proxylookup");

    private static final boolean HWID_CHECK =
            Boolean.getBoolean("axtroxx.protection.hwidcheck");

    private static final boolean NAME_PROBES =
            Boolean.getBoolean("axtroxx.protection.nameprobes");

    private ProtectionToggles() {
    }

    public static boolean antiCrackScan() {
        return ANTI_CRACK;
    }

    public static boolean checks() {
        return CHECKS;
    }

    public static boolean proxyLookup() {
        return PROXY_LOOKUP;
    }

    public static boolean hwidCheck() {
        return HWID_CHECK;
    }

    public static boolean nameProbes() {
        return NAME_PROBES;
    }
}
