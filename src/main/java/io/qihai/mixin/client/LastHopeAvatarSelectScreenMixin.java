package io.qihai.mixin.client;

import io.qihai.client.LastHopeSkillImmunityClient;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 头像选择屏过滤 / 点选拦截「最后的希望」。
 */
public final class LastHopeAvatarSelectScreenMixin {

    private LastHopeAvatarSelectScreenMixin() {
    }

    @Mixin(targets = "org.agmas.noellesroles.client.screen.GuessRoleScreen", remap = false)
    public abstract static class GuessRole {
        @Shadow(remap = false)
        private List<PlayerInfo> players;

        @Inject(method = "refreshPlayerSelection", at = @At("TAIL"), remap = false)
        private void qihai$filter(String searchText, CallbackInfo ci) {
            if (players != null) {
                players.removeIf(info ->
                        LastHopeSkillImmunityClient.isAliveLastHopeUuid(info.getProfile().getId()));
            }
        }

        @Inject(method = "onPlayerSelected", at = @At("HEAD"), cancellable = true, remap = false)
        private void qihai$blockSelect(UUID playerUuid, String playerName, CallbackInfo ci) {
            if (LastHopeSkillImmunityClient.isAliveLastHopeUuid(playerUuid)) {
                ci.cancel();
            }
        }
    }

    @Mixin(targets = "org.agmas.noellesroles.client.screen.MercenaryContractScreen", remap = false)
    public abstract static class Mercenary {
        @ModifyVariable(method = "refreshPlayers", at = @At(value = "STORE", ordinal = 0), remap = false)
        private List<PlayerInfo> qihai$filterCandidates(List<PlayerInfo> candidates) {
            if (candidates == null || candidates.isEmpty()) {
                return candidates;
            }
            List<PlayerInfo> copy = new ArrayList<>(candidates);
            copy.removeIf(info ->
                    LastHopeSkillImmunityClient.isAliveLastHopeUuid(info.getProfile().getId()));
            return copy;
        }

        @Inject(method = "onPlayerSelected", at = @At("HEAD"), cancellable = true, remap = false)
        private void qihai$blockSelect(UUID targetUuid, String targetName, CallbackInfo ci) {
            if (LastHopeSkillImmunityClient.isAliveLastHopeUuid(targetUuid)) {
                ci.cancel();
            }
        }
    }

    @Mixin(targets = "org.agmas.noellesroles.client.screen.CourierPlayerSelectScreen", remap = false)
    public abstract static class Courier {
        @Inject(method = "sendTo", at = @At("HEAD"), cancellable = true, remap = false)
        private void qihai$blockSend(UUID target, CallbackInfo ci) {
            if (LastHopeSkillImmunityClient.isAliveLastHopeUuid(target)) {
                ci.cancel();
            }
        }
    }

    @Mixin(targets = "org.agmas.noellesroles.client.screen.RecorderScreen", remap = false)
    public abstract static class Recorder {
        @Inject(method = "onPlayerSelected", at = @At("HEAD"), cancellable = true, remap = false)
        private void qihai$blockSelect(UUID playerUuid, String playerName, CallbackInfo ci) {
            if (LastHopeSkillImmunityClient.isAliveLastHopeUuid(playerUuid)) {
                ci.cancel();
            }
        }
    }

    @Mixin(targets = "org.agmas.noellesroles.client.screen.ConspiratorScreen", remap = false)
    public abstract static class ConspiratorSelect {
        @Inject(method = "onPlayerSelected", at = @At("HEAD"), cancellable = true, remap = false)
        private void qihai$blockSelect(UUID playerUuid, String playerName, CallbackInfo ci) {
            if (LastHopeSkillImmunityClient.isAliveLastHopeUuid(playerUuid)) {
                ci.cancel();
            }
        }
    }
}
