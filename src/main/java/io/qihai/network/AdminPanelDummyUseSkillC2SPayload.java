package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.TrainingDummySkillSupport;
import io.qihai.content.admin.TrainingDummyTracker;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** 管理面板：技能种1=技能键，技能种2=蹲下+技能键；假人不耗金币且冷却 5 秒。 */
public record AdminPanelDummyUseSkillC2SPayload(UUID dummyId, boolean shifted) implements CustomPacketPayload {

    private static final double LOOK_RANGE = 16.0;

    public static final Type<AdminPanelDummyUseSkillC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_use_skill"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyUseSkillC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeBoolean(payload.shifted());
                    },
                    buf -> new AdminPanelDummyUseSkillC2SPayload(buf.readUUID(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyUseSkillC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyUseSkillC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_skill", 80L)
                || payload.dummyId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (dummy == null) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        boolean used = TrainingDummySkillSupport.beginUse(dummy, lookTarget(dummy), payload.shifted());
        actor.sendSystemMessage(Component.translatable(skillResultKey(used, payload.shifted()),
                dummy.getGameProfile().getName()));
        if (used) {
            AdminPanelAuditLog.log(actor.server, actor,
                    payload.shifted()
                            ? "screen.qihai.admin_panel.audit.dummy_use_skill_shift"
                            : "screen.qihai.admin_panel.audit.dummy_use_skill",
                    dummy.getGameProfile().getName());
        }
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
    }

    private static String skillResultKey(boolean used, boolean shifted) {
        if (used) {
            return shifted
                    ? "screen.qihai.admin_panel.training_dummy.use_skill.ok_shift"
                    : "screen.qihai.admin_panel.training_dummy.use_skill.ok";
        }
        return shifted
                ? "screen.qihai.admin_panel.training_dummy.use_skill.fail_shift"
                : "screen.qihai.admin_panel.training_dummy.use_skill.fail";
    }

    @Nullable
    private static UUID lookTarget(ServerPlayer dummy) {
        Vec3 eye = dummy.getEyePosition();
        Vec3 look = dummy.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(LOOK_RANGE));
        AABB box = dummy.getBoundingBox().expandTowards(look.scale(LOOK_RANGE)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                dummy, eye, end, box,
                entity -> entity instanceof ServerPlayer other && other != dummy && other.isAlive() && !other.isSpectator(),
                LOOK_RANGE * LOOK_RANGE);
        if (hit != null && hit.getEntity() instanceof ServerPlayer target) {
            return target.getUUID();
        }
        return null;
    }
}
