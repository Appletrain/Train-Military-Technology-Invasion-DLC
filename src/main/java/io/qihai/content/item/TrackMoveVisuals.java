package io.qihai.content.item;

import io.wifi.starrailexpress.api.role.RoleRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 轨道移动放下的铁块外观（BlockDisplay，不改方块，仅保存维度键避免强引用 ServerLevel）。 */
final class TrackMoveVisuals {

    private static final Map<UUID, ResourceKey<Level>> DISPLAY_DIMENSIONS = new ConcurrentHashMap<>();

    private TrackMoveVisuals() {
    }

    static UUID spawn(ServerLevel level, BlockPos pos) {
        Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        display.setBlockState(Blocks.IRON_BLOCK.defaultBlockState());
        display.setPos(pos.getX(), pos.getY(), pos.getZ());
        display.addTag(TrackMoveBinding.DISPLAY_TAG);
        display.setInvulnerable(true);
        level.addFreshEntity(display);
        DISPLAY_DIMENSIONS.put(display.getUUID(), level.dimension());
        return display.getUUID();
    }

    static void discard(@Nullable UUID displayId) {
        discard(RoleRuntime.server(), displayId);
    }

    static void discard(@Nullable MinecraftServer server, @Nullable UUID displayId) {
        if (displayId == null) {
            return;
        }
        ResourceKey<Level> dimension = DISPLAY_DIMENSIONS.remove(displayId);
        if (server == null || dimension == null) {
            return;
        }
        ServerLevel level = server.getLevel(dimension);
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(displayId);
        if (entity != null) {
            entity.discard();
        }
    }

    static void clearAll(@Nullable MinecraftServer server) {
        if (server != null) {
            for (Map.Entry<UUID, ResourceKey<Level>> entry : new ArrayList<>(DISPLAY_DIMENSIONS.entrySet())) {
                ServerLevel level = server.getLevel(entry.getValue());
                if (level != null) {
                    Entity entity = level.getEntity(entry.getKey());
                    if (entity != null) {
                        entity.discard();
                    }
                }
            }
            for (ServerLevel level : server.getAllLevels()) {
                List<Entity> tagged = new ArrayList<>();
                for (Entity entity : level.getAllEntities()) {
                    if (entity != null && entity.getTags().contains(TrackMoveBinding.DISPLAY_TAG)) {
                        tagged.add(entity);
                    }
                }
                for (Entity entity : tagged) {
                    entity.discard();
                }
            }
        }
        DISPLAY_DIMENSIONS.clear();
    }
}
