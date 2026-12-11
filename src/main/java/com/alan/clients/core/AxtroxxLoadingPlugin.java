package com.alan.clients.core;

import java.util.Map;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.MCVersion("1.8.9")
@IFMLLoadingPlugin.TransformerExclusions({"com.alan.clients.core."})
@IFMLLoadingPlugin.SortingIndex(1000)
public final class AxtroxxLoadingPlugin implements IFMLLoadingPlugin {

    @Override
    public String[] getASMTransformerClass() {
        return new String[]{"com.alan.clients.core.AxtroxxClassTransformer"};
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        Launch.classLoader.addClassLoaderExclusion("jdk.nashorn.");
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
