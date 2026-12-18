package io.qihai.content.admin;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.component.ModComponents;
import org.agmas.noellesroles.game.roles.killer.executioner.ExecutionerPlayerComponent;
import org.agmas.noellesroles.game.roles.killer.manipulator.ManipulatorPlayerComponent;
import org.agmas.noellesroles.game.roles.killer.morphling.MorphlingPlayerComponent;
import org.agmas.noellesroles.game.roles.killer.silencer.SilencerPlayerComponent;
import org.agmas.noellesroles.game.roles.killer.swapper.SwapperPlayerComponent;
import org.agmas.noellesroles.game.roles.killer.warlock.WarlockPlayerComponent;
import org.agmas.noellesroles.game.roles.killer.wizard.WizardPlayerComponent;
import org.agmas.noellesroles.game.roles.innocence.voodoo.VoodooPlayerComponent;
import org.agmas.noellesroles.game.roles.neutral.amon.AmonPlayerComponent;
import org.agmas.noellesroles.role.BounsRoles;
import org.agmas.noellesroles.role.ModRoles;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 让训练人偶像在商店里点头像一样选定目标。 */
public final class DummyShopAvatarSelect {

    private static final Map<UUID, UUID> SWAPPER_PENDING = new ConcurrentHashMap<>();

    private DummyShopAvatarSelect() {
    }

    public static void clearAll() {
        SWAPPER_PENDING.clear();
    }

    public static boolean select(ServerPlayer dummy, UUID targetId) {
        if (dummy == null || targetId == null || dummy.getUUID().equals(targetId)) {
            return false;
        }
        Player target = dummy.level().getPlayerByUUID(targetId);
        if (target == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dummy.level());
        if (TrainingDummySkillSupport.beginUse(dummy, targetId, false)
                || TrainingDummySkillSupport.beginUse(dummy, targetId, true)) {
            return true;
        }
        boolean skillWasAvailable = game != null && game.isSkillAvailable;
        if (game != null) {
            game.isSkillAvailable = true;
        }
        try {
            boolean special = selectSpecial(dummy, game, targetId, target);
            if (special) {
                TrainingDummySkillSupport.applyShortCooldown(dummy);
            }
            return special;
        } finally {
            if (game != null) {
                game.isSkillAvailable = skillWasAvailable;
            }
        }
    }

    private static boolean selectSpecial(ServerPlayer dummy, @Nullable SREGameWorldComponent game,
                                         UUID targetId, Player target) {
        if (game == null) {
            return false;
        }
        if (game.isRole(dummy, ModRoles.MORPHLING)) {
            MorphlingPlayerComponent morph = MorphlingPlayerComponent.KEY.get(dummy);
            return morph != null && morph.startMorph(targetId);
        }
        if (game.isRole(dummy, ModRoles.VOODOO) || game.isRole(dummy, BounsRoles.LENGXIAO)) {
            VoodooPlayerComponent voodoo = VoodooPlayerComponent.KEY.get(dummy);
            if (voodoo == null) {
                return false;
            }
            voodoo.setTarget(targetId);
            return true;
        }
        if (game.isRole(dummy, ModRoles.MANIPULATOR)) {
            ManipulatorPlayerComponent manipulator = ManipulatorPlayerComponent.KEY.get(dummy);
            if (manipulator == null) {
                return false;
            }
            manipulator.setTarget(targetId);
            return true;
        }
        if (game.isRole(dummy, ModRoles.SILENCER)) {
            SilencerPlayerComponent silencer = SilencerPlayerComponent.KEY.get(dummy);
            return silencer != null && silencer.startSkill(targetId);
        }
        if (game.isRole(dummy, ModRoles.AMON)) {
            AmonPlayerComponent amon = AmonPlayerComponent.KEY.get(dummy);
            return amon != null && amon.setPossessTarget(targetId);
        }
        if (game.isRole(dummy, ModRoles.WARLOCK)) {
            WarlockPlayerComponent warlock = WarlockPlayerComponent.KEY.get(dummy);
            return warlock != null && warlock.tryOpenDomainOn(targetId);
        }
        if (game.isRole(dummy, ModRoles.WIZARD)) {
            WizardPlayerComponent wizard = ModComponents.WIZARD.get(dummy);
            if (wizard == null || wizard.selectedSpell != WizardPlayerComponent.Spell.ARMOR) {
                return false;
            }
            if (target instanceof ServerPlayer serverTarget) {
                return wizard.grantShieldTo(dummy, serverTarget);
            }
            return false;
        }
        if (game.isRole(dummy, ModRoles.EXECUTIONER)) {
            ExecutionerPlayerComponent executioner = ExecutionerPlayerComponent.KEY.get(dummy);
            if (executioner == null || executioner.targetSelected) {
                return false;
            }
            if (!PlayerParticipation.isActive(target) || game.getRole(target) == null
                    || !game.getRole(target).isInnocent()) {
                return false;
            }
            executioner.setTarget(targetId);
            return true;
        }
        if (game.isRole(dummy, ModRoles.SWAPPER)) {
            UUID first = SWAPPER_PENDING.put(dummy.getUUID(), targetId);
            if (first == null || first.equals(targetId)) {
                return true;
            }
            SwapperPlayerComponent swapper = ModComponents.SWAPPER.get(dummy);
            if (swapper == null || swapper.isSwapping) {
                SWAPPER_PENDING.put(dummy.getUUID(), first);
                return false;
            }
            SWAPPER_PENDING.remove(dummy.getUUID());
            swapper.startSwap(first, targetId);
            return true;
        }
        return false;
    }
}
