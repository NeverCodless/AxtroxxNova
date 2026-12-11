package com.alan.clients.forge;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

// Forge 1.8.9 入口；客户端逻辑由 ASM coremod 注入。
@Mod(
        modid = "axtroxx",
        name = "Axtroxx Forge",
        version = "B20.0-forge.1",
        acceptedMinecraftVersions = "[1.8.9]"
)
public final class AxtroxxForge {

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        System.out.println("[Axtroxx] Forge coremod loaded");
    }
}