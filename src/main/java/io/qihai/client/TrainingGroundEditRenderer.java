package io.qihai.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.qihai.content.item.TrainingGroundEditItem;
import io.qihai.content.item.TrainingGroundEditSelection;
import io.qihai.content.item.TrainingGroundZone;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 手持训练场编辑时绘制框选线框。 */
public final class TrainingGroundEditRenderer {

    private TrainingGroundEditRenderer() {
    }

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(TrainingGroundEditRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (context.consumers() == null || context.matrixStack() == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        if (!isHoldingEditor(player)) {
            return;
        }
        // 优先画同步的框选；若无框选但激活区存在，仍画激活区（其他玩家手持时可见）
        TrainingGroundEditSelection.State state = TrainingGroundEditSelection.getClient();
        TrainingGroundZone.Active active = TrainingGroundZone.get(mc.level);
        AABB box = null;
        boolean complete = false;
        boolean zoneOn = false;
        if (state != null && !state.isEmpty()
                && (state.dimension() == null || state.dimension().equals(mc.level.dimension()))) {
            box = state.toAabb();
            complete = state.pos1() != null && state.pos2() != null;
            zoneOn = complete && active != null;
        }
        if (box == null && active != null && active.box() != null
                && active.dimension() != null && active.dimension().equals(mc.level.dimension())) {
            box = active.box();
            complete = true;
            zoneOn = true;
        }
        if (box == null) {
            return;
        }
        PoseStack poseStack = context.matrixStack();
        Vec3 camera = context.camera().getPosition();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer lines = context.consumers().getBuffer(RenderType.lines());
        if (zoneOn) {
            LevelRenderer.renderLineBox(poseStack, lines, box, 0.2F, 1.0F, 0.35F, 1.0F);
        } else if (complete) {
            LevelRenderer.renderLineBox(poseStack, lines, box, 0.2F, 0.85F, 1.0F, 1.0F);
        } else {
            LevelRenderer.renderLineBox(poseStack, lines, box, 1.0F, 0.85F, 0.2F, 1.0F);
        }
        poseStack.popPose();
    }

    private static boolean isHoldingEditor(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.getItem() instanceof TrainingGroundEditItem
                || off.getItem() instanceof TrainingGroundEditItem;
    }
}
