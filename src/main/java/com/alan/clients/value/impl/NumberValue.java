package com.alan.clients.value.impl;

import com.alan.clients.module.Module;
import com.alan.clients.value.Mode;
import com.alan.clients.value.Value;
import com.alan.clients.ui.click.standard.components.value.ValueComponent;
import com.alan.clients.ui.click.standard.components.value.impl.NumberValueComponent;
import java.util.List;
import java.util.function.BooleanSupplier;
import lombok.Generated;

public class NumberValue extends Value<Number> {
    private final Number min;
    private final Number max;
    private final Number decimalPlaces;

    public NumberValue(String var1, Module module, Number var3, Number var4, Number var5, Number var6) {
        super(var1, module, var3);
        this.decimalPlaces = var6;
        this.min = var4;
        this.max = var5;
    }

    public NumberValue(String var1, Mode<?> mode, Number var3, Number var4, Number var5, Number var6) {
        super(var1, mode, var3);
        this.decimalPlaces = var6;
        this.min = var4;
        this.max = var5;
    }

    public NumberValue(String var1, Module module, Number var3, Number var4, Number var5, Number var6, BooleanSupplier booleanSupplier) {
        super(var1, module, var3, booleanSupplier);
        this.decimalPlaces = var6;
        this.min = var4;
        this.max = var5;
    }

    public NumberValue(String var1, Mode<?> mode, Number var3, Number var4, Number var5, Number var6, BooleanSupplier booleanSupplier) {
        super(var1, mode, var3, booleanSupplier);
        this.decimalPlaces = var6;
        this.min = var4;
        this.max = var5;
    }

    @Override
    public List<Value<?>> getSubValues() {
        return null;
    }

    @Override
    public void n(Number value) {
        super.n(this.clamp(value));
    }

    @Override
    public void setValueAsObject(Object valueAsObject) {
        // 配置加载/脚本/后端同步都走这里，会绕过 n() 的 clamp；越界值必须同样夹住
        if (valueAsObject instanceof Number) {
            super.setValueAsObject(this.clamp((Number) valueAsObject));
            return;
        }
        super.setValueAsObject(valueAsObject);
    }

    /**
     * 把任意外部来源（配置文件、脚本）的数值夹到 [min, max]。
     * GUI 拖动本来就会夹，但配置加载是直接写值，手改文件或旧版本配置可能越界，
     * 越界值进了运行时会让某些模块算出异常的旋转/速度。
     */
    public Number clamp(Number value) {
        // 构造期 Value 构造器会回调 n(default)，那时子类字段尚未赋值，必须容忍 null 边界
        if (value == null || this.min == null || this.max == null) {
            return value;
        }
        double v = value.doubleValue();
        if (Double.isNaN(v)) {
            return value;
        }
        double lo = this.min.doubleValue();
        double hi = this.max.doubleValue();
        if (lo > hi) {
            double t = lo;
            lo = hi;
            hi = t;
        }
        if (v < lo) {
            v = lo;
        } else if (v > hi) {
            v = hi;
        }
        return v;
    }

    public NumberValueComponent wG() {
        return new NumberValueComponent(this);
    }

    @Generated
    public Number getMin() {
        return this.min;
    }

    @Generated
    public Number getMax() {
        return this.max;
    }

    @Generated
    public Number getDecimalPlaces() {
        return this.decimalPlaces;
    }

    @Override
    public ValueComponent wl() {
        return this.wG();
    }
}
