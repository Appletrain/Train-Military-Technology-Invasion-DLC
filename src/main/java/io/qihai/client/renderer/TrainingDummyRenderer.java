package io.qihai.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.qihai.content.entity.TrainingDummyEntity;
import io.qihai.content.entity.TrainingDummySkin;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * 训练人偶：用玩家模型和内置训练假人皮肤渲染，体型与影子与玩家一致。
 */
@Environment(EnvType.CLIENT)
public class TrainingDummyRenderer extends LivingEntityRenderer<TrainingDummyEntity, PlayerModel<TrainingDummyEntity>> {

    private static final float PLAYER_SCALE = 0.9375F;

    public TrainingDummyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                ctx.getModelManager()));
        this.addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
        this.addLayer(new ElytraLayer<>(this, ctx.getModelSet()));
        this.addLayer(new CustomHeadLayer<>(this, ctx.getModelSet(), ctx.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(TrainingDummyEntity entity) {
        return TrainingDummySkin.TEXTURE;
    }

    @Override
    protected void scale(TrainingDummyEntity entity, PoseStack matrices, float partialTick) {
        matrices.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    protected boolean shouldShowName(TrainingDummyEntity entity) {
        return entity.isCustomNameVisible() && entity.hasCustomName();
    }
}
