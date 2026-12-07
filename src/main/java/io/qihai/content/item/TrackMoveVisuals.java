package io.qihai.content.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 轨道移动放下的铁块外观（BlockDisplay，不改方块）。 */
final class TrackMoveVisuals {

    private static final Map<UUID, ServerLevel> DISPLAY_LEVELS = new ConcurrentHashMap<>();

    private TrackMoveVisuals() {
    }

    static UUID spawn(ServerLevel level, BlockPos pos) {
        Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        display.setBlockState(Blocks.IRON_BLOCK.defaultBlockState());
        display.setPos(pos.getX(), pos.getY(), pos.getZ());
        display.addTag(TrackMoveBinding.DISPLAY_TAG);
        display.setInvulnerable(true);
        level.addFreshEntity(display);
        DISPLAY_LEVELS.put(display.getUUID(), level);
        return display.getUUID();
    }

    static void discard(@Nullable UUID displayId) {
        if (displayId == null) {
            return;
        }
        ServerLevel level = DISPLAY_LEVELS.remove(displayId);
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(displayId);
        if (entity != null) {
            entity.discard();
        }
    }
}
