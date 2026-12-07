package io.qihai.content.gui;

import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.content.gui.PlayerBodyEntityContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 员工尸体背包：只能从尸体取出，不能把物品放进去。
 */
public class EmployeeCorpseLootMenu extends AbstractContainerMenu {

    private static final int CORPSE_ROWS = 3;
    private static final int CORPSE_SLOTS = CORPSE_ROWS * 9;

    private final PlayerBodyEntityContainer container;
    private final PlayerBodyEntity body;

    public EmployeeCorpseLootMenu(int containerId, Inventory playerInventory,
                                  PlayerBodyEntity body, PlayerBodyEntityContainer container) {
        super(MenuType.GENERIC_9x3, containerId);
        this.body = body;
        this.container = container;
        container.startOpen(playerInventory.player);

        for (int row = 0; row < CORPSE_ROWS; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(container, col + row * 9, 8 + col * 18, 18 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return true;
                    }
                });
            }
        }

        int yOffset = (CORPSE_ROWS - 4) * 18;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(playerSlot(playerInventory, col + row * 9 + 9, 8 + col * 18, 103 + row * 18 + yOffset));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(playerSlot(playerInventory, col, 8 + col * 18, 161 + yOffset));
        }
    }

    private static Slot playerSlot(Inventory inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y);
    }

    @Override
    public boolean stillValid(Player player) {
        return body.isAlive() && !player.isSpectator() && player.distanceToSqr(body) <= 64.0;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < CORPSE_SLOTS) {
            if (clickType == ClickType.SWAP || clickType == ClickType.QUICK_CRAFT) {
                return;
            }
            if (!this.getCarried().isEmpty()) {
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index >= CORPSE_SLOTS) {
            return ItemStack.EMPTY;
        }
        ItemStack slotStack = slot.getItem();
        ItemStack copy = slotStack.copy();
        if (!this.moveItemStackTo(slotStack, CORPSE_SLOTS, this.slots.size(), true)) {
            return ItemStack.EMPTY;
        }
        if (slotStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
        PlayerBodyEntityComponent component = PlayerBodyEntityComponent.KEY.get(body);
        if (component != null) {
            component.sync();
        }
    }
}
