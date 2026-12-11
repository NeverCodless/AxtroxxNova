package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import org.lwjgl.opengl.GL11;

/**
 * PlayerESP，移植自 RavenB4（非着色器部分）：
 * 玩家盒/2D 框/脚下环 + 可选血条；支持队伍色、彩虹、受击变红、显示隐身、渲染自己。
 * 参考的 Outline/Outline Glow 模式依赖其 GlowShader/Framebuffer 后处理，本工程无对应基建，未复刻。
 */
@ModuleInfo(aliases = {"PlayerESP - RavenB4"}, description = "玩家 ESP（盒/2D/环 + 血条；移植自 RavenB4）", category = Category.RENDER)
public final class PlayerESPRavenB4 extends Module {

    private final ModeValue type = new ModeValue("Type", this)
            .add(new SubMode("Box")).add(new SubMode("2D")).add(new SubMode("Ring"))
            .setDefault("Box");
    private final ColorValue color = new ColorValue("Color", this, new Color(255, 70, 70));
    private final BooleanValue rainbow = new BooleanValue("Rainbow", this, false);
    private final BooleanValue healthBar = new BooleanValue("Health Bar", this, true);
    private final BooleanValue redOnDamage = new BooleanValue("Red On Damage", this, true);
    private final BooleanValue renderSelf = new BooleanValue("Render Self", this, false);
    private final BooleanValue teamColor = new BooleanValue("Team Color", this, false);
    private final BooleanValue showInvis = new BooleanValue("Show Invis", this, false);
    private final NumberValue lineWidth = new NumberValue("Line Width", this, 1.5, 0.5, 5.0, 0.5);

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        float pt = event.getPartialTicks();
        String style = this.type.wo().getName();
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        try {
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            // 彩虹色每帧只需要一个，别在玩家循环里重复 getHSBColor
            Color rainbowColor = this.rainbow.wo()
                    ? Color.getHSBColor((System.currentTimeMillis() % 3000L) / 3000.0F, 1.0F, 1.0F)
                    : null;
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(this.lineWidth.wo().floatValue());

            for (EntityPlayer player : aEg.theWorld.playerEntities) {
                if (player == aEg.thePlayer && !this.renderSelf.wo()) {
                    continue;
                }
                if (player.isDead || (!this.showInvis.wo() && player.isInvisible())) {
                    continue;
                }
                double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * pt - RenderManager.bUO;
                double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * pt - RenderManager.bUP;
                double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt - RenderManager.bUQ;
                float width = player.width / 2.0F + 0.05F;
                double height = player.height + 0.1;

                Color c = this.tint(player, pt, rainbowColor);
                switch (style) {
                    case "2D":
                        this.drawQuad(x, y, z, width, height, c);
                        break;
                    case "Ring":
                        this.drawRing(x, y, z, c);
                        break;
                    default:
                        this.drawBox(x, y, z, width, height, c);
                        break;
                }
                if (this.healthBar.wo()) {
                    this.drawHealthBar(player, x, y, z, width, height);
                }
            }
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        }
    };

    private Color tint(EntityPlayer player, float pt, Color rainbowColor) {
        Color base;
        if (this.teamColor.wo()) {
            base = this.teamTint(player);
            if (base == null) {
                base = this.color.wo();
            }
        } else if (rainbowColor != null) {
            base = rainbowColor;
        } else {
            base = this.color.wo();
        }
        if (this.redOnDamage.wo() && player.hurtTime > 1) {
            float f = (player.hurtTime - pt) / 10.0F;
            f = Math.max(0.0F, Math.min(1.0F, f));
            base = new Color(
                    Math.round(base.getRed() + (255 - base.getRed()) * f),
                    Math.round(base.getGreen() * (1.0F - f)),
                    Math.round(base.getBlue() * (1.0F - f)),
                    base.getAlpha());
        }
        return base;
    }

    private Color teamTint(EntityPlayer player) {
        Team team = player.getTeam();
        if (!(team instanceof ScorePlayerTeam)) {
            return null;
        }
        String prefix = ((ScorePlayerTeam) team).getColorPrefix();
        if (prefix == null || prefix.length() < 2) {
            return null;
        }
        char code = Character.toLowerCase(prefix.charAt(1));
        switch (code) {
            case '0': return new Color(0, 0, 0);
            case '1': return new Color(0, 0, 170);
            case '2': return new Color(0, 170, 0);
            case '3': return new Color(0, 170, 170);
            case '4': return new Color(170, 0, 0);
            case '5': return new Color(170, 0, 170);
            case '6': return new Color(255, 170, 0);
            case '7': return new Color(170, 170, 170);
            case '8': return new Color(85, 85, 85);
            case '9': return new Color(85, 85, 255);
            case 'a': return new Color(85, 255, 85);
            case 'b': return new Color(85, 255, 255);
            case 'c': return new Color(255, 85, 85);
            case 'd': return new Color(255, 85, 255);
            case 'e': return new Color(255, 255, 85);
            case 'f': return new Color(255, 255, 255);
            default: return null;
        }
    }

    private void drawBox(double x, double y, double z, float w, double h, Color c) {
        GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, 0.9F);
        GL11.glBegin(GL11.GL_LINES);
        // 上下两个四边形 + 四条竖线
        this.line(x - w, y, z - w, x + w, y, z - w);
        this.line(x + w, y, z - w, x + w, y, z + w);
        this.line(x + w, y, z + w, x - w, y, z + w);
        this.line(x - w, y, z + w, x - w, y, z - w);
        this.line(x - w, y + h, z - w, x + w, y + h, z - w);
        this.line(x + w, y + h, z - w, x + w, y + h, z + w);
        this.line(x + w, y + h, z + w, x - w, y + h, z + w);
        this.line(x - w, y + h, z + w, x - w, y + h, z - w);
        this.line(x - w, y, z - w, x - w, y + h, z - w);
        this.line(x + w, y, z - w, x + w, y + h, z - w);
        this.line(x + w, y, z + w, x + w, y + h, z + w);
        this.line(x - w, y, z + w, x - w, y + h, z + w);
        GL11.glEnd();
    }

    private void drawQuad(double x, double y, double z, float w, double h, Color c) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(-aEg.getRenderManager().playerViewY, 0.0F, 1.0F, 0.0F);
            GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, 0.9F);
            GL11.glBegin(GL11.GL_LINE_LOOP);
            GL11.glVertex3d(-w, 0.0, 0.0);
            GL11.glVertex3d(w, 0.0, 0.0);
            GL11.glVertex3d(w, h, 0.0);
            GL11.glVertex3d(-w, h, 0.0);
            GL11.glEnd();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void drawRing(double x, double y, double z, Color c) {
        GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, 0.9F);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        double radius = 0.7;
        int segments = 45;
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2.0 * i / segments;
            GL11.glVertex3d(x + Math.cos(a) * radius, y + 0.05, z + Math.sin(a) * radius);
        }
        GL11.glEnd();
    }

    private void drawHealthBar(EntityPlayer player, double x, double y, double z, float w, double h) {
        float max = Math.max(1.0F, player.getMaxHealth());
        float health = Math.max(0.0F, Math.min(max, player.getHealth()));
        double fraction = health / max;
        double bx = w + 0.08;
        double half = 0.03;
        // 跟随相机朝向，避免血条只在正对 +Z 时可见
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(-aEg.getRenderManager().playerViewY, 0.0F, 1.0F, 0.0F);
            GL11.glColor4f(0.0F, 0.0F, 0.0F, 0.6F);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex3d(bx - half, 0.0, 0.0);
            GL11.glVertex3d(bx + half, 0.0, 0.0);
            GL11.glVertex3d(bx + half, h, 0.0);
            GL11.glVertex3d(bx - half, h, 0.0);
            GL11.glEnd();
            // 血量部分按比例从底部填充，绿->黄->红
            float hue = (float) (fraction / 3.0);
            Color hc = Color.getHSBColor(hue, 1.0F, 1.0F);
            GL11.glColor4f(hc.getRed() / 255.0F, hc.getGreen() / 255.0F, hc.getBlue() / 255.0F, 0.95F);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex3d(bx - half, 0.0, 0.0);
            GL11.glVertex3d(bx + half, 0.0, 0.0);
            GL11.glVertex3d(bx + half, h * fraction, 0.0);
            GL11.glVertex3d(bx - half, h * fraction, 0.0);
            GL11.glEnd();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void line(double x1, double y1, double z1, double x2, double y2, double z2) {
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x2, y2, z2);
    }
}
