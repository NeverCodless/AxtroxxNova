package com.alan.clients.ui.palette;

import com.alan.clients.util.interfaces.Bindable;

final class PaletteCommandRow {
    private final Bindable aBe;
    private final String aBf;
    private final String aBg;
    private final String aBh;

    PaletteCommandRow(Bindable aBe, String aBf, String aBg, String aBh) {
        this.aBe = aBe;
        this.aBf = aBf;
        this.aBg = aBg;
        this.aBh = aBh;
    }

    public Bindable aBe() {
        return this.aBe;
    }

    public String aBf() {
        return this.aBf;
    }

    public String aBg() {
        return this.aBg;
    }

    public String aBh() {
        return this.aBh;
    }

    public Bindable rf() {
        return this.aBe;
    }

    public String rg() {
        return this.aBf;
    }

    public String rh() {
        return this.aBg;
    }

    public String ri() {
        return this.aBh;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof PaletteCommandRow)) return false;
        PaletteCommandRow that = (PaletteCommandRow) other;
        return java.util.Objects.equals(this.aBe, that.aBe) && java.util.Objects.equals(this.aBf, that.aBf) && java.util.Objects.equals(this.aBg, that.aBg) && java.util.Objects.equals(this.aBh, that.aBh);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(aBe, aBf, aBg, aBh);
    }

    @Override
    public String toString() {
        return "PaletteCommandRow[" + "aBe=" + this.aBe + ", " + "aBf=" + this.aBf + ", " + "aBg=" + this.aBg + ", " + "aBh=" + this.aBh + "]";
    }
}
