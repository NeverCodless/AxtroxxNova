package com.alan.clients.component.impl.render;

import com.alan.clients.Client;
import com.alan.clients.component.Component;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.component.impl.render.Projection;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Vector4d;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.Display;
import org.lwjgl.util.glu.GLU;

public class ProjectionComponent
extends Component {
    private static final java.util.concurrent.ConcurrentHashMap<Entity, Projection> hK = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile HashMap<Entity, Projection> hL = new HashMap();
    private static HashMap<Entity, Projection> hM = new HashMap<>();
    private final Vector3d projectionScratch = new Vector3d(0.0, 0.0, 0.0);
    @EventLink(value = Byte.MAX_VALUE)
    public final Listener<Render2DEvent> onRender2D = render2DEvent -> {
        // 同步在主线程算投影：原实现把这段丢到共享后台线程，会和渲染线程并发读写
        // ActiveRenderInfo 的静态矩阵与 OBJECTCOORDS（GLU 输出缓冲是同一个静态对象），
        // 且每帧都往单线程池塞任务，池里一旦排了配置写盘/网络任务就会持续堆积。
        // GLU 投影是纯 Java 矩阵运算，ESP 场景下实体只有个位数到几十个，主线程耗时可忽略。
        HashMap<Entity, Projection> snapshot = hM;
        snapshot.clear();
        for (Map.Entry<Entity, Projection> entry : hK.entrySet()) {
            Entity entity = entry.getKey();
            Projection projection = hL.get(entity);
            if (projection == null) {
                projection = new Projection();
            }
            projection.hN = this.f(entity);
            snapshot.put(entity, projection);
        }
        hK.clear();
        HashMap<Entity, Projection> previous = hL;
        hL = snapshot;
        hM = previous;
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> {
        // 旧世界实体引用不能带进新世界，否则下一次 Render2D 会对失效实体做投影
        hK.clear();
        hL = new HashMap<>();
        hM.clear();
    };

    /** 把世界坐标投影成屏幕坐标（供没有实体引用的标记，如下线点/要塞预测）。 */
    public static Vector4d point(double x, double y, double z) {
        double dx = x - RenderManager.bUO;
        double dy = y - RenderManager.bUP;
        double dz = z - RenderManager.bUQ;
        if (!GLU.gluProject((float) dx, (float) dy, (float) dz, ActiveRenderInfo.MODELVIEW,
                ActiveRenderInfo.PROJECTION, ActiveRenderInfo.VIEWPORT, ActiveRenderInfo.OBJECTCOORDS)) {
            return null;
        }
        float depth = ActiveRenderInfo.OBJECTCOORDS.get(2);
        if (depth < 0.0F || depth >= 1.0F) {
            return null;
        }
        int scale = aEg.jY.getScaleFactor();
        return new Vector4d(ActiveRenderInfo.OBJECTCOORDS.get(0) / scale,
                (Display.getHeight() - ActiveRenderInfo.OBJECTCOORDS.get(1)) / scale, depth, 0.0);
    }

    public static Vector4d e(Entity entity) {
        Projection ck2;
        if (entity == null) {
            return null;
        }
        ck2 = hL.get(entity);
        if (ck2 == null) {
            // 新实体或上一帧未被任何模块请求的实体直接补算，避免首帧丢失和固定一帧延迟。
            ck2 = new Projection();
            ck2.hN = Client.a.h().b(ProjectionComponent.class).f(entity);
            hL.put(entity, ck2);
        }
        hK.put(entity, ck2);
        return ck2.cm();
    }

    private boolean a(int n2, double d2, double d3, double d4) {
        if (!GLU.gluProject((float)d2, (float)d3, (float)d4, ActiveRenderInfo.MODELVIEW,
                ActiveRenderInfo.PROJECTION, ActiveRenderInfo.VIEWPORT, ActiveRenderInfo.OBJECTCOORDS)) {
            return false;
        }
        this.projectionScratch.setX(ActiveRenderInfo.OBJECTCOORDS.get(0) / (float)n2);
        this.projectionScratch.setY(((float)Display.getHeight() - ActiveRenderInfo.OBJECTCOORDS.get(1)) / (float)n2);
        this.projectionScratch.setZ(ActiveRenderInfo.OBJECTCOORDS.get(2));
        return true;
    }

    public Vector4d f(Entity entity) {
        double d2 = RenderManager.bUO;
        double d3 = RenderManager.bUP;
        double d4 = RenderManager.bUQ;
        double d5 = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * (double)ProjectionComponent.aEg.timer.bWm - d2;
        double d6 = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * (double)ProjectionComponent.aEg.timer.bWm - d3;
        double d7 = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * (double)ProjectionComponent.aEg.timer.bWm - d4;
        double halfWidth = ((double)entity.width + 0.14) / 2.0;
        double height = (double)entity.height + (entity.isSneaking() ? -0.1 : 0.2) + 0.01;
        double minX = d5 - halfWidth;
        double minY = d6;
        double minZ = d7 - halfWidth;
        double maxX = d5 + halfWidth;
        double maxY = d6 + height;
        double maxZ = d7 + halfWidth;
        int scale = aEg.jY.getScaleFactor();
        Vector4d vector4d = null;
        // 8 个角点直接按标量计算并复用临时向量，避免每实体创建 AABB、List 和 8 个 Vector3d。
        for (int corner = 0; corner < 8; ++corner) {
            double x = (corner & 1) == 0 ? minX : maxX;
            double y = (corner & 2) == 0 ? minY : maxY;
            double z = (corner & 4) == 0 ? minZ : maxZ;
            if (!this.a(scale, x, y, z)) {
                continue;
            }
            double px = this.projectionScratch.getX();
            double py = this.projectionScratch.getY();
            double depth = this.projectionScratch.getZ();
            if (depth < 0.0 || depth >= 1.0) {
                continue;
            }
            if (vector4d == null) {
                vector4d = new Vector4d(px, py, depth, 0.0);
            } else {
                vector4d.set(Math.min(px, vector4d.x), Math.min(py, vector4d.y),
                        Math.max(px, vector4d.z), Math.max(py, vector4d.w));
            }
        }
        return vector4d;
    }
}
