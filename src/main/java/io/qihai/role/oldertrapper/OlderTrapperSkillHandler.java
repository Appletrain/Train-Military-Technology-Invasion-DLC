package io.qihai.role.oldertrapper;

import io.qihai.QihaiMod;
import io.qihai.content.entity.OlderTrapEntity;
import io.qihai.register.QihaiEntities;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.event.OnRoleSkillUse;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 「更老的设陷者」技能：对准 3 格内方块，在其上方放置陷阱。
 * <p>
 * 储存（充能）上限 3、开局 3，每次放置后 30 秒回复 1；场上存在数量无上限；
 * 陷阱可重叠（同格可叠放）；安全时间内不可放置。
 * <p>
 * {@code cooldownSeconds(30)} 仅用于 UnifiedSkillHud 进度条分母；有剩余充能时会在
 * {@link OnRoleSkillUse#AFTER} 清冷却以允许连放，耗尽后保留倒计时供 HUD 显示。
 */
public final class OlderTrapperSkillHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "older_trapper_place");

    /** 视线放置最大距离（格）。 */
    public static final double PLACE_RANGE = 3.0;

    private OlderTrapperSkillHandler() {
    }

    public static void register() {
        RoleSkill.register(QihaiRoles.OLDER_TRAPPER_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.older_trapper_place", OlderTrapperSkillHandler::activate)
                        .cooldownSeconds(OlderTrapperRoleData.RECHARGE_TICKS / 20)
                        .charges(OlderTrapperRoleData.MAX_CHARGES)
                        .showOnHud(true)
                        .announceToSelf(false)
                        .build());
        // markSkillUsed 后校正：有充能则清 CD（可连放）；耗尽则对齐回复倒计时给 HUD
        OnRoleSkillUse.AFTER.register((player, role) -> {
            if (role == null || !QihaiRoles.OLDER_TRAPPER_ID.equals(role.identifier())) {
                return true;
            }
            OlderTrapperRoleData data = RoleData.getNullable(OlderTrapperRoleData.class, player);
            if (data != null) {
                data.afterSkillUsed();
            }
            return true;
        });
    }

    private static boolean activate(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (player.hasEffect(ModEffects.SAFE_TIME)) {
            player.displayClientMessage(Component.translatable("message.qihai.older_trapper.safe_time")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }

        OlderTrapperRoleData data = RoleData.getNullable(OlderTrapperRoleData.class, player);
        if (data == null) {
            return false;
        }
        if (data.getCharges() <= 0) {
            player.displayClientMessage(Component.translatable("message.qihai.older_trapper.no_charges")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }

        BlockHitResult hit = findLookedBlock(player, serverLevel);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("message.qihai.older_trapper.no_block")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }

        BlockPos blockPos = hit.getBlockPos();
        double x = blockPos.getX() + 0.5;
        double y = blockPos.getY() + 1.02;
        double z = blockPos.getZ() + 0.5;
        // 故意不检测已有陷阱：同格/范围重叠均可叠放，踩中后连锁累加次数

        OlderTrapEntity trap = new OlderTrapEntity(QihaiEntities.OLDER_TRAP, serverLevel);
        trap.setPos(x, y, z);
        trap.bindOwner(player);
        serverLevel.addFreshEntity(trap);
        data.onTrapPlaced(trap.getUUID());

        player.playNotifySound(SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.6f, 0.7f);
        player.displayClientMessage(Component.translatable(
                        "message.qihai.older_trapper.placed",
                        data.getCharges() - 1,
                        OlderTrapperRoleData.MAX_CHARGES)
                .withStyle(ChatFormatting.GRAY), true);
        // 返回 true：RoleSkill 扣 1 充能（故提示用 charges-1 预估值；扣减在返回后）
        return true;
    }

    private static BlockHitResult findLookedBlock(ServerPlayer player, ServerLevel level) {
        Vec3 eye = player.getEyePosition(1.0f);
        Vec3 end = eye.add(player.getViewVector(1.0f).scale(PLACE_RANGE));
        return level.clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }
}
