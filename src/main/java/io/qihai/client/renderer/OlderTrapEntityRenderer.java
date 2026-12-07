package io.qihai.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.qihai.content.entity.OlderTrapEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * 「更老的设陷者」陷阱渲染：贴地黑色圆形，中间一个叉。
 * <p>
 * 仅对杀手阵营玩家绘制。
 */
public class OlderTrapEntityRenderer extends EntityRenderer<OlderTrapEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private static final int SEGMENTS = 32;
    private static final float RADIUS = 0.55f;
    private static final float CROSS_HALF = 0.38f;
    private static final float CROSS_HALF_W = 0.07f;

    public OlderTrapEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(OlderTrapEntity entity, float yaw, float tickDelta, PoseStack matrices,
                       MultiBufferSource buffers, int light) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !entity.isVisibleTo(client.player)) {
            return;
        }

        matrices.pushPose();
        matrices.translate(0.0, 0.02, 0.0);
        matrices.mulPose(Axis.XP.rotationDegrees(90.0f));

        VertexConsumer consumer = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        PoseStack.Pose entry = matrices.last();
        Matrix4f pose = entry.pose();

        drawDisk(consumer, pose, entry, RADIUS, 8, 8, 8, 230, light);
        // 浅色叉，确保在黑底上可辨
        drawCrossBar(consumer, pose, entry, 45.0f, CROSS_HALF, CROSS_HALF_W, 230, 230, 230, 255, light);
        drawCrossBar(consumer, pose, entry, -45.0f, CROSS_HALF, CROSS_HALF_W, 230, 230, 230, 255, light);

        matrices.popPose();
        super.render(entity, yaw, tickDelta, matrices, buffers, light);
    }

    /** 用扇形四边形近似实心圆（每片：中心、中心、p0、p1）。 */
    private static void drawDisk(VertexConsumer consumer, Matrix4f pose, PoseStack.Pose entry,
                                 float radius, int r, int g, int b, int a, int light) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = (Math.PI * 2.0 * i) / SEGMENTS;
            double a1 = (Math.PI * 2.0 * (i + 1)) / SEGMENTS;
            float x0 = (float) (Math.cos(a0) * radius);
            float y0 = (float) (Math.sin(a0) * radius);
            float x1 = (float) (Math.cos(a1) * radius);
            float y1 = (float) (Math.sin(a1) * radius);
            // 正面
            vertex(consumer, pose, entry, 0, 0, 0.5f, 0.5f, r, g, b, a, light, 1);
            vertex(consumer, pose, entry, 0, 0, 0.5f, 0.5f, r, g, b, a, light, 1);
            vertex(consumer, pose, entry, x0, y0, 0f, 0f, r, g, b, a, light, 1);
            vertex(consumer, pose, entry, x1, y1, 1f, 0f, r, g, b, a, light, 1);
            // 背面
            vertex(consumer, pose, entry, 0, 0, 0.5f, 0.5f, r, g, b, a, light, -1);
            vertex(consumer, pose, entry, 0, 0, 0.5f, 0.5f, r, g, b, a, light, -1);
            vertex(consumer, pose, entry, x1, y1, 1f, 0f, r, g, b, a, light, -1);
            vertex(consumer, pose, entry, x0, y0, 0f, 0f, r, g, b, a, light, -1);
        }
    }

    private static void drawCrossBar(VertexConsumer consumer, Matrix4f pose, PoseStack.Pose entry,
                                     float degrees, float halfLen, float halfW,
                                     int r, int g, int b, int a, int light) {
        double rad = Math.toRadians(degrees);
        float c = (float) Math.cos(rad);
        float s = (float) Math.sin(rad);
        float[][] corners = {
                {-halfLen, -halfW},
                {-halfLen, halfW},
                {halfLen, halfW},
                {halfLen, -halfW}
        };
        float[] rx = new float[4];
        float[] ry = new float[4];
        for (int i = 0; i < 4; i++) {
            float lx = corners[i][0];
            float ly = corners[i][1];
            rx[i] = lx * c - ly * s;
            ry[i] = lx * s + ly * c;
        }
        vertex(consumer, pose, entry, rx[0], ry[0], 0, 0, r, g, b, a, light, 1);
        vertex(consumer, pose, entry, rx[1], ry[1], 0, 1, r, g, b, a, light, 1);
        vertex(consumer, pose, entry, rx[2], ry[2], 1, 1, r, g, b, a, light, 1);
        vertex(consumer, pose, entry, rx[3], ry[3], 1, 0, r, g, b, a, light, 1);

        vertex(consumer, pose, entry, rx[3], ry[3], 1, 0, r, g, b, a, light, -1);
        vertex(consumer, pose, entry, rx[2], ry[2], 1, 1, r, g, b, a, light, -1);
        vertex(consumer, pose, entry, rx[1], ry[1], 0, 1, r, g, b, a, light, -1);
        vertex(consumer, pose, entry, rx[0], ry[0], 0, 0, r, g, b, a, light, -1);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, PoseStack.Pose entry,
                               float x, float y, float u, float v,
                               int r, int g, int b, int a, int light, int nz) {
        consumer.addVertex(pose, x, y, 0)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(entry, 0, 0, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(OlderTrapEntity entity) {
        return TEXTURE;
    }
}
