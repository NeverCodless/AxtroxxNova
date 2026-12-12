package com.alan.clients.value.impl;

import com.alan.clients.module.Module;
import com.alan.clients.value.Mode;
import com.alan.clients.value.Value;
import com.alan.clients.ui.click.standard.components.value.ValueComponent;
import com.alan.clients.ui.click.standard.components.value.impl.BoundsNumberValueComponent;
import java.util.List;
import java.util.function.BooleanSupplier;
import lombok.Generated;

public class BoundsNumberValue extends Value<Number> {
    private final Number aQQ;
    private final Number aQR;
    private final Number aQS;
    private Number aQT;
    private Number aQU;

    public BoundsNumberValue(String var1, Module module, Number var3, Number var4, Number var5, Number var6, Number var7) {
        super(var1, module, var3);
        this.aQS = var7;
        this.aQQ = var5;
        this.aQR = var6;
        this.aQT = var4;
        this.aQU = var4;
    }

    public BoundsNumberValue(String var1, Mode<?> mode, Number var3, Number var4, Number var5, Number var6, Number var7) {
        super(var1, mode, var3);
        this.aQS = var7;
        this.aQQ = var5;
        this.aQR = var6;
        this.aQT = var4;
        this.aQU = var4;
    }

    public BoundsNumberValue(String var1, Module module, Number var3, Number var4, Number var5, Number var6, Number var7, BooleanSupplier booleanSupplier) {
        super(var1, module, var3, booleanSupplier);
        this.aQS = var7;
        this.aQQ = var5;
        this.aQR = var6;
        this.aQT = var4;
        this.aQU = var4;
    }

    public BoundsNumberValue(String var1, Mode<?> mode, Number var3, Number var4, Number var5, Number var6, Number var7, BooleanSupplier booleanSupplier) {
        super(var1, mode, var3, booleanSupplier);
        this.aQS = var7;
        this.aQQ = var5;
        this.aQR = var6;
        this.aQT = var4;
        this.aQU = var4;
    }

    @Override
    public List<Value<?>> getSubValues() {
        return null;
    }

    public Number wv() {
        long i = this.wo().longValue();
        long j = this.wA().longValue();
        if (i == j) {
            return i;
        }

        if (i > j) {
            long k = i;
            i = j;
            j = k;
        }

        long l = (long)(i + (j - i) * Math.random() * Math.random());
        return new BoundsNumberValue$1(this, l);
    }

    public BoundsNumberValueComponent ww() {
        return new BoundsNumberValueComponent(this);
    }

    @Generated
    public Number wx() {
        return this.aQQ;
    }

    @Generated
    public Number wy() {
        return this.aQR;
    }

    @Generated
    public Number wz() {
        return this.aQS;
    }

    @Generated
    public Number wA() {
        return this.aQT;
    }

    @Generated
    public Number wB() {
        return this.aQU;
    }

    @Override
    public void n(Number value) {
        super.n(this.clamp(value));
    }

    @Override
    public void setValueAsObject(Object valueAsObject) {
        // 与 NumberValue 同理：配置/脚本路径绕过 n()，越界值必须在这里夹住
        if (valueAsObject instanceof Number) {
            super.setValueAsObject(this.clamp((Number) valueAsObject));
            return;
        }
        super.setValueAsObject(valueAsObject);
    }

    /** 夹到声明范围，供配置加载等外部来源使用（GUI 拖动本来就会夹）。 */
    public Number clamp(Number value) {
        // 构造期 Value 构造器会回调 n(default)，那时 aQQ/aQR 尚未赋值，必须容忍 null 边界
        if (value == null || this.aQQ == null || this.aQR == null) {
            return value;
        }
        double v = value.doubleValue();
        if (Double.isNaN(v)) {
            return value;
        }
        double lo = this.aQQ.doubleValue();
        double hi = this.aQR.doubleValue();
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

    @Generated
    public void a(Number var1) {
        this.aQT = this.clamp(var1);
    }

    @Generated
    public void b(Number var1) {
        this.aQU = this.clamp(var1);
    }

    @Override
    public ValueComponent wl() {
        return this.ww();
    }
}
