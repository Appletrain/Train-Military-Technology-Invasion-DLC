package io.qihai.role;

import io.qihai.content.gui.EmployeeCorpseLootMenu;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.register.QihaiItems;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.content.gui.PlayerBodyEntityContainer;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 已激活的潜伏伪装机器人右键安德森员工尸体，打开其背包（只取不放）。
 * <p>
 * 客户端也必须返回 {@link InteractionResult#SUCCESS}，否则手持可右键物品（如手枪）时
 * 会优先开火，交互包根本不会发到服务端。
 */
public final class AndersonEmployeeCorpseLoot {

    /** 普通模式尸体可见槽：快捷栏 0–8 + 盔甲/副手 9–13。 */
    private static final int CORPSE_VISIBLE_SLOTS = 14;

    private AndersonEmployeeCorpseLoot() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register(AndersonEmployeeCorpseLoot::onUseEntity);
        OnDeathWithBody.EVENT.register(AndersonEmployeeCorpseLoot::onEmployeeDeath);
    }

    private static InteractionResult onUseEntity(Player player, Level world, InteractionHand hand,
                                                 Entity entity, net.minecraft.world.phys.EntityHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(entity instanceof PlayerBodyEntity body)) {
            return InteractionResult.PASS;
        }
        if (!isEmployeeBody(body) || !PlayerParticipation.isActive(player)) {
            return InteractionResult.PASS;
        }
        if (world.isClientSide) {
            // 激活后真实职业才是潜伏机器人；阻止手持枪械抢占右键
            return isActivatedRobotClient(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer robot) || !AndersonLurkingDisguiseTracker.isActivated(robot)) {
            return InteractionResult.PASS;
        }
        if (body.isLocked()) {
            robot.displayClientMessage(
                    Component.translatable("message.qihai.anderson.loot_employee.locked"), true);
            return InteractionResult.FAIL;
        }

        PlayerBodyEntityComponent component = PlayerBodyEntityComponent.KEY.get(body);
        PlayerBodyEntityContainer inventory = component.getCorpseInventory();
        robot.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable("container.qihai.employee_corpse");
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player opener) {
                return new EmployeeCorpseLootMenu(containerId, playerInventory, body, inventory);
            }
        });
        return InteractionResult.SUCCESS;
    }

    /**
     * 尸体默认只复制快捷栏；工卡常在主背包，死亡时强制写入尸体可见槽，供机器人取走。
     */
    private static void onEmployeeDeath(Player victim, Player killer,
            net.minecraft.resources.ResourceLocation deathReason, PlayerBodyEntity body) {
        if (!(victim instanceof ServerPlayer serverVictim) || body == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverVictim.level());
        if (game == null || !game.isRole(serverVictim, QihaiRoles.ANDERSON_EMPLOYEE)) {
            return;
        }
        PlayerBodyEntityComponent component = PlayerBodyEntityComponent.KEY.get(body);
        if (component == null) {
            return;
        }
        Container corpse = component.getCorpseInventory();
        boolean changed = false;
        Inventory inv = serverVictim.getInventory();
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack stack = inv.getItem(slot);
            if (!stack.is(QihaiItems.EMPLOYEE_CARD)) {
                continue;
            }
            // 已在快捷栏的会随默认复制进尸体；避免重复
            if (slot < 9 && containsSameCard(corpse, stack)) {
                continue;
            }
            int dest = findEmptyVisibleSlot(corpse);
            if (dest < 0) {
                dest = 0;
            }
            corpse.setItem(dest, stack.copy());
            changed = true;
        }
        if (changed) {
            component.sync();
        }
    }

    private static boolean containsSameCard(Container corpse, ItemStack card) {
        for (int i = 0; i < CORPSE_VISIBLE_SLOTS; i++) {
            ItemStack existing = corpse.getItem(i);
            if (existing.is(QihaiItems.EMPLOYEE_CARD)
                    && EmployeeCardItem.getLevel(existing) == EmployeeCardItem.getLevel(card)) {
                return true;
            }
        }
        return false;
    }

    private static int findEmptyVisibleSlot(Container corpse) {
        for (int i = 0; i < CORPSE_VISIBLE_SLOTS; i++) {
            if (corpse.getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isEmployeeBody(PlayerBodyEntity body) {
        PlayerBodyEntityComponent component = PlayerBodyEntityComponent.KEY.get(body);
        return component != null && QihaiRoles.ANDERSON_EMPLOYEE_ID.equals(component.playerRole);
    }

    private static boolean isActivatedRobotClient(Player player) {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) {
            return false;
        }
        return AndersonEmployeeCorpseLootClient.isActivatedRobot(player);
    }
}
