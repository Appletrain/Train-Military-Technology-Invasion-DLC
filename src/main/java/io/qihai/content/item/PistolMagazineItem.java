package io.qihai.content.item;

import io.qihai.register.QihaiItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * 手枪弹夹 — 以耐久记录剩余弹药；背包悬停可查看剩余发数。
 * 手持右键花费固定 15 秒装至满弹（7 发），不论当前剩余多少。
 * 模型套用原版花盆。
 */
public class PistolMagazineItem extends Item {

    /** 满弹弹药量。 */
    public static final int MAX_AMMO = 7;

    public PistolMagazineItem(Properties properties) {
        super(properties.stacksTo(1).durability(MAX_AMMO));
    }

    public static boolean isPistolMagazine(ItemStack stack) {
        return stack.is(QihaiItems.PISTOL_MAGAZINE);
    }

    public static int getAmmoRemaining(ItemStack stack) {
        if (!isPistolMagazine(stack)) {
            return 0;
        }
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
    }

    public static ItemStack createFull() {
        return new ItemStack(QihaiItems.PISTOL_MAGAZINE);
    }

    public static ItemStack createWithAmmo(int ammo) {
        ItemStack stack = createFull();
        int capped = Math.max(0, Math.min(MAX_AMMO, ammo));
        stack.setDamageValue(MAX_AMMO - capped);
        return stack;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            PistolMagazineRefillHandler.tryStart(serverPlayer);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag tooltipFlag) {
        int remaining = getAmmoRemaining(stack);
        tooltipComponents.add(Component.translatable("item.qihai.pistol_magazine.ammo_left", remaining, MAX_AMMO)
                .withStyle(remaining > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
        tooltipComponents.add(Component.translatable("item.qihai.pistol_magazine.refill_hint")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getAmmoRemaining(stack) < MAX_AMMO;
    }
}
