package io.qihai.content.entity;

import io.qihai.content.item.MechanicalRifleItem;
import io.qihai.content.item.SemiAutoPistolItem;
import io.qihai.content.item.SemiAutoRifleItem;
import io.qihai.network.MechanicalRifleShootPayload;
import io.qihai.network.SemiAutoPistolShootPayload;
import io.qihai.network.SemiAutoRifleShootPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 训练人偶模拟左键（攻击/左键枪）与右键（使用物品/右键枪）。
 */
public final class TrainingDummyClickActions {

    private TrainingDummyClickActions() {
    }

    public static void leftClick(ServerPlayer dummy) {
        if (dummy == null || dummy.isRemoved()) {
            return;
        }
        ItemStack stack = dummy.getMainHandItem();
        if (SemiAutoRifleItem.isSemiAutoRifle(stack)) {
            SemiAutoRifleShootPayload.fireLooking(dummy);
            dummy.swing(InteractionHand.MAIN_HAND, true);
            return;
        }
        dummy.resetAttackStrengthTicker();
        Entity target = findAttackTarget(dummy);
        dummy.swing(InteractionHand.MAIN_HAND, true);
        if (target != null) {
            dummy.attack(target);
        }
    }

    public static void rightClick(ServerPlayer dummy) {
        if (dummy == null || dummy.isRemoved()) {
            return;
        }
        ItemStack stack = dummy.getMainHandItem();
        if (MechanicalRifleItem.isMechanicalRifle(stack)) {
            MechanicalRifleShootPayload.fireLooking(dummy);
            dummy.swing(InteractionHand.MAIN_HAND, true);
            return;
        }
        if (SemiAutoPistolItem.isSemiAutoPistol(stack)) {
            SemiAutoPistolShootPayload.fireLooking(dummy);
            dummy.swing(InteractionHand.MAIN_HAND, true);
            return;
        }

        double blockReach = dummy.blockInteractionRange();
        HitResult hit = dummy.level().clip(new ClipContext(
                dummy.getEyePosition(),
                dummy.getEyePosition().add(dummy.getViewVector(1.0F).scale(blockReach)),
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                dummy));
        EntityHitResult entityHit = findInteractEntity(dummy, Math.max(blockReach, dummy.entityInteractionRange()));

        InteractionHand hand = InteractionHand.MAIN_HAND;
        if (entityHit != null
                && (hit.getType() == HitResult.Type.MISS
                || entityHit.distanceTo(dummy) < hit.distanceTo(dummy))) {
            InteractionResult interact = dummy.interactOn(entityHit.getEntity(), hand);
            if (interact.consumesAction()) {
                if (interact.shouldSwing()) {
                    dummy.swing(hand, true);
                }
                return;
            }
        }

        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            InteractionResult blockResult = dummy.gameMode.useItemOn(
                    dummy, dummy.level(), stack, hand, blockHit);
            if (blockResult.consumesAction()) {
                if (blockResult.shouldSwing()) {
                    dummy.swing(hand, true);
                }
                return;
            }
        }

        InteractionResult use = dummy.gameMode.useItem(dummy, dummy.level(), stack, hand);
        if (use.shouldSwing()) {
            dummy.swing(hand, true);
        }
    }

    private static Entity findAttackTarget(ServerPlayer dummy) {
        double reach = dummy.entityInteractionRange();
        Vec3 eye = dummy.getEyePosition();
        Vec3 look = dummy.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(reach));
        AABB box = dummy.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                dummy, eye, end, box,
                entity -> entity != dummy && entity.isPickable() && !entity.isSpectator(),
                reach * reach);
        return hit == null ? null : hit.getEntity();
    }

    private static EntityHitResult findInteractEntity(ServerPlayer dummy, double reach) {
        Vec3 eye = dummy.getEyePosition();
        Vec3 look = dummy.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(reach));
        AABB box = dummy.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        return ProjectileUtil.getEntityHitResult(
                dummy, eye, end, box,
                entity -> entity != dummy && entity.isAlive() && entity.isPickable() && !entity.isSpectator(),
                reach * reach);
    }
}
