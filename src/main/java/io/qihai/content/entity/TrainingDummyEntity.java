package io.qihai.content.entity;

import io.qihai.content.admin.TrainingDummyTracker;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * 管理面板训练人偶：站立不动，体型/外观/受击音效与玩家一致。
 */
public class TrainingDummyEntity extends PathfinderMob {

    /** 原版史蒂夫账号 UUID，客户端用其默认宽型皮肤。 */
    public static final UUID STEVE_UUID = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    public static final int MAX_NAME_LENGTH = 32;
    /** 只展示并切换玩家快捷栏 9 格。 */
    public static final int HOTBAR_SIZE = 9;
    public static final int SLOTS_PER_PAGE = HOTBAR_SIZE;
    public static final int INV_SIZE = HOTBAR_SIZE;

    private final SimpleContainer inventory = new SimpleContainer(INV_SIZE);
    private boolean tracked;

    public TrainingDummyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.1)
                .add(Attributes.ATTACK_DAMAGE, 0.0)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0);
    }

    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw.replace('\n', ' ').replace('\r', ' ').trim();
        if (name.length() > MAX_NAME_LENGTH) {
            name = name.substring(0, MAX_NAME_LENGTH);
        }
        return name;
    }

    public static boolean spawnAt(ServerPlayer player, String rawName) {
        return TrainingDummyFakePlayer.spawnAt(player, rawName);
    }

    public String getDummyName() {
        Component name = getCustomName();
        return name == null ? "" : name.getString();
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Inventory", inventory.createTag(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Inventory", Tag.TAG_LIST)) {
            inventory.fromTag(tag.getList("Inventory", Tag.TAG_COMPOUND), registryAccess());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !tracked) {
            tracked = true;
            TrainingDummyTracker.put(getUUID(), getDummyName());
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        UUID id = getUUID();
        boolean serverSide = !level().isClientSide;
        var server = level().getServer();
        super.remove(reason);
        if (serverSide) {
            TrainingDummyTracker.remove(id);
            TrainingDummyTracker.syncAuthorized(server);
        }
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.PLAYER_SWIM;
    }

    @Override
    protected SoundEvent getSwimSplashSound() {
        return SoundEvents.PLAYER_SPLASH;
    }
}
