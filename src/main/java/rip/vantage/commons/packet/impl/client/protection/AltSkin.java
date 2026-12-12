package rip.vantage.commons.packet.impl.client.protection;

/**
 * 账号皮肤包装。原实现用 Batik(Swing SVG) 解析皮肤尺寸并拼进账号串，
 * 但 Batik 未打进发布 jar，且 Swing/AWT 在 Android(Pojav) 上不存在，
 * toString() 一调用就 NoClassDefFoundError/HeadlessException。
 * 这里只保留原始皮肤串，尺寸用固定占位，保证跨平台可用。
 */
public class AltSkin {
    private final String skin;

    public AltSkin(String var1) {
        this.skin = var1;
    }

    @Override
    public String toString() {
        // 不再解析 SVG；后端只需要一个可读的占位，避免引入 Batik/AWT 依赖
        return skin == null ? "[]" : "[" + skin + "]";
    }
}
