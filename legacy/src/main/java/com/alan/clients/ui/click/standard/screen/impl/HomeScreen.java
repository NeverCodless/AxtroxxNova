package com.alan.clients.ui.click.standard.screen.impl;

import com.alan.clients.ui.click.standard.AxtroxxClickGUI;
import com.alan.clients.ui.click.standard.screen.Screen;
import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.vector.Vector2f;

public final class HomeScreen implements Screen, InstanceAccess {
    public HomeScreen() {
    }

    @Override
    public void onRender(int var1, int var2, float var3) {
        AxtroxxClickGUI axtroxxclickgui = this.getStandardClickGUI();
        new Vector2f(axtroxxclickgui.axI.x + 20.0F, axtroxxclickgui.axI.y + 20.0F);
        new Vector2f(axtroxxclickgui.axI.x + axtroxxclickgui.position.x / 2.0F, axtroxxclickgui.axI.y + axtroxxclickgui.position.y - 14.0F);
    }
}
