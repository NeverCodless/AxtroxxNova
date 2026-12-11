package com.alan.clients.ui.palette;

final class SuggestionContext {
    private final String aBF;
    private final String[] aBG;
    private final String aBH;

    SuggestionContext(String aBF, String[] aBG, String aBH) {
        this.aBF = aBF;
        this.aBG = aBG;
        this.aBH = aBH;
    }

    public String aBF() {
        return this.aBF;
    }

    public String[] aBG() {
        return this.aBG;
    }

    public String aBH() {
        return this.aBH;
    }

    public String rj() {
        return this.aBF;
    }

    public String[] rk() {
        return this.aBG;
    }

    public String rl() {
        return this.aBH;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof SuggestionContext)) return false;
        SuggestionContext that = (SuggestionContext) other;
        return java.util.Objects.equals(this.aBF, that.aBF) && java.util.Objects.equals(this.aBG, that.aBG) && java.util.Objects.equals(this.aBH, that.aBH);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(aBF, aBG, aBH);
    }

    @Override
    public String toString() {
        return "SuggestionContext[" + "aBF=" + this.aBF + ", " + "aBG=" + this.aBG + ", " + "aBH=" + this.aBH + "]";
    }
}
