package com.alan.clients.value;

import com.alan.clients.Client;
import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.interfaces.Toggleable;
import com.alan.clients.util.interfaces.ExecutorAccess;
import java.util.ArrayList;
import java.util.List;
import lombok.Generated;

public abstract class Mode<T> implements InstanceAccess, ExecutorAccess, Toggleable {
    private final String name;
    private final T parent;
    private final List<Value<?>> values = new ArrayList<>();

    public void a() {
        Client.a.e().b(this);
        this.onEnable();
    }

    public void unregister() {
        Client.a.e().c(this);
        this.onDisable();
    }

    @Override
    public void toggle() {
    }

    @Override
    public void onEnable() {
    }

    @Override
    public void onDisable() {
    }

    /**
     * 配置保存用 ((ListValue)value).wo().toString() 落盘；没有这个方法会写成
     * "com.alan...SubMode@1a2b3c"，重启后模式名永远匹配不上，整份模式选择失效。
     */
    @Override
    public String toString() {
        return this.name;
    }

    @Generated
    public String getName() {
        return this.name;
    }

    @Generated
    public T getParent() {
        return this.parent;
    }

    @Generated
    public List<Value<?>> getValues() {
        return this.values;
    }

    @Generated
    public Mode(String name, T parent) {
        this.name = name;
        this.parent = parent;
    }
}
