package cn.leolezury.eternalstarlight.common.entity.living.boss;

import cn.leolezury.eternalstarlight.common.EternalStarlight;
import cn.leolezury.eternalstarlight.common.block.LootChestBlock;
import cn.leolezury.eternalstarlight.common.block.entity.LootChestBlockEntity;
import cn.leolezury.eternalstarlight.common.block.entity.spawner.BossSpawnerBlockEntity;
import cn.leolezury.eternalstarlight.common.config.ESConfig;
import cn.leolezury.eternalstarlight.common.entity.living.phase.MultiBehaviorUser;
import cn.leolezury.eternalstarlight.common.platform.ESPlatform;
import cn.leolezury.eternalstarlight.common.registry.*;
import cn.leolezury.eternalstarlight.common.util.GlobalVec3;
import net.minecraft.Util;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public abstract class ESBoss extends Monster implements MultiBehaviorUser {
	private static final String TAG_INITIAL_POS = "initial_pos";
	private static final String TAG_SPAWNED = "spawned";
	private static final String TAG_PHASE = "phase";
	private static final String TAG_ACTIVATED = "activated";
	private static final String TAG_DEFEATED = "defeated";
	private static final int LOOT_CHEST_RADIUS = 5;
	private static final int LOOT_CHEST_DEPTH = 16;
	private static final List<BlockPos> LOOT_CHEST_OFFSETS = Util.make(new ArrayList<>(), offsets -> {
		for (int dx = -LOOT_CHEST_RADIUS; dx <= LOOT_CHEST_RADIUS; dx++) {
			for (int dz = -LOOT_CHEST_RADIUS; dz <= LOOT_CHEST_RADIUS; dz++) {
				if (dx * dx + dz * dz <= LOOT_CHEST_RADIUS * LOOT_CHEST_RADIUS) {
					offsets.add(new BlockPos(dx, 0, dz));
				}
			}
		}
		offsets.sort(Comparator.comparingInt(pos -> pos.getX() * pos.getX() + pos.getZ() * pos.getZ()));
	});
	protected final List<UUID> fightParticipants = new ArrayList<>();

	protected ESBoss(EntityType<? extends ESBoss> type, Level level) {
		super(type, level);
	}

	protected static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(ESBoss.class, EntityDataSerializers.INT);

	public int getPhase() {
		return this.getEntityData().get(PHASE);
	}

	public void setPhase(int phase) {
		this.getEntityData().set(PHASE, phase);
	}

	protected static final EntityDataAccessor<Integer> BEHAVIOR_STATE = SynchedEntityData.defineId(ESBoss.class, EntityDataSerializers.INT);

	public int getBehaviorState() {
		return this.getEntityData().get(BEHAVIOR_STATE);
	}

	public void setBehaviorState(int behaviourState) {
		this.getEntityData().set(BEHAVIOR_STATE, behaviourState);
	}

	protected static final EntityDataAccessor<Integer> BEHAVIOR_TICKS = SynchedEntityData.defineId(ESBoss.class, EntityDataSerializers.INT);

	public int getBehaviorTicks() {
		return this.getEntityData().get(BEHAVIOR_TICKS);
	}

	public void setBehaviorTicks(int behaviourTicks) {
		this.getEntityData().set(BEHAVIOR_TICKS, behaviourTicks);
	}

	protected static final EntityDataAccessor<Boolean> ACTIVATED = SynchedEntityData.defineId(ESBoss.class, EntityDataSerializers.BOOLEAN);

	public boolean isActivated() {
		return this.getEntityData().get(ACTIVATED);
	}

	public void setActivated(boolean activated) {
		this.getEntityData().set(ACTIVATED, activated);
		if (activated) {
			setBehaviorState(0);
			setBehaviorTicks(0);
		}
	}

	private GlobalVec3 initialPos = GlobalVec3.of(Level.OVERWORLD, Vec3.ZERO);
	private boolean spawned = false;
	private boolean defeated = false;

	public GlobalVec3 getInitialPos() {
		return initialPos;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BEHAVIOR_STATE, 0)
			.define(BEHAVIOR_TICKS, 0)
			.define(PHASE, 0)
			.define(ACTIVATED, true);
	}

	@Nullable
	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor serverLevelAccessor, DifficultyInstance difficultyInstance, MobSpawnType mobSpawnType, @Nullable SpawnGroupData spawnGroupData) {
		spawnGroupData = super.finalizeSpawn(serverLevelAccessor, difficultyInstance, mobSpawnType, spawnGroupData);
		initializeBossOnFirstSpawn();
		return spawnGroupData;
	}

	@Override
	public void readAdditionalSaveData(CompoundTag compoundTag) {
		super.readAdditionalSaveData(compoundTag);
		if (compoundTag.contains(TAG_INITIAL_POS)) {
			GlobalVec3.CODEC.parse(NbtOps.INSTANCE, compoundTag.get(TAG_INITIAL_POS)).resultOrPartial(s -> EternalStarlight.LOGGER.warn("Failed to parse boss initial pos: {}", s)).ifPresent(pos -> this.initialPos = pos);
		}
		spawned = compoundTag.getBoolean(TAG_SPAWNED);
		setPhase(compoundTag.getInt(TAG_PHASE));
		if (compoundTag.contains(TAG_ACTIVATED, CompoundTag.TAG_INT)) {
			setActivated(compoundTag.getBoolean(TAG_ACTIVATED));
		}
		defeated = compoundTag.getBoolean(TAG_DEFEATED);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag compoundTag) {
		super.addAdditionalSaveData(compoundTag);
		compoundTag.put(TAG_INITIAL_POS, GlobalVec3.CODEC.encodeStart(NbtOps.INSTANCE, initialPos).getOrThrow());
		compoundTag.putBoolean(TAG_SPAWNED, spawned);
		compoundTag.putInt(TAG_PHASE, getPhase());
		compoundTag.putBoolean(TAG_ACTIVATED, isActivated());
		compoundTag.putBoolean(TAG_DEFEATED, defeated);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypes.IN_WALL) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		boolean success = super.hurt(source, amount);
		if (success && source.getEntity() instanceof ServerPlayer player && !fightParticipants.contains(player.getUUID())) {
			fightParticipants.add(player.getUUID());
		}
		return success;
	}

	@Override
	public void die(DamageSource source) {
		if (source.getEntity() instanceof ServerPlayer player && !fightParticipants.contains(player.getUUID())) {
			fightParticipants.add(player.getUUID());
		}
		if (!level().isClientSide) {
			for (UUID uuid : fightParticipants) {
				Player player = level().getPlayerByUUID(uuid);
				if (player instanceof ServerPlayer serverPlayer && player.isAlive() && player.level().dimension() == level().dimension()) {
					CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(serverPlayer, this, source);
				}
			}
		}
		super.die(source);
	}

	@Override
	public boolean removeWhenFarAway(double dist) {
		return false;
	}

	@Override
	public boolean canChangeDimensions(Level level, Level level1) {
		return false;
	}

	@Override
	public boolean startRiding(Entity entity, boolean bl) {
		return false;
	}

	public boolean canBossMove() {
		return true;
	}

	public void initializeBoss() {
		initialPos = GlobalVec3.of(level().dimension(), position());
	}

	public void initializeBossOnFirstSpawn() {
		if (!spawned) {
			initializeBoss();
			spawned = true;
		}
	}

	public boolean shouldPlayBossMusic() {
		return isAlive() && getBossMusic() != null;
	}

	public SoundEvent getBossMusic() {
		return ESSoundEvents.MUSIC_BOSS_GATEKEEPER.get();
	}

	public ResourceKey<LootTable> getBossLootTable() {
		return ResourceKey.create(Registries.LOOT_TABLE, BuiltInRegistries.ENTITY_TYPE.getKey(getType()).withPrefix("bosses/"));
	}

	public ItemStack getBossLootBag(Map<ResourceLocation, Integer> challengeCounts) {
		ItemStack lootBag = new ItemStack(ESItems.LOOT_BAG.get());
		lootBag.applyComponentsAndValidate(DataComponentPatch.builder()
			.set(DataComponents.LORE, new ItemLore(List.of(getTypeName())))
			.set(ESDataComponents.LOOT_TABLE.get(), getBossLootTable())
			.set(ESDataComponents.BOSS_CHALLENGE_COUNTS.get(), challengeCounts)
			.build());
		return lootBag;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason == RemovalReason.KILLED) {
			bossDefeat();
		}
		super.remove(reason);
	}

	protected void bossDefeat() {
		if (defeated) {
			return;
		}
		defeated = true;
		for (UUID uuid : fightParticipants) {
			Player player = level().getPlayerByUUID(uuid);
			if (player != null && player.isAlive() && player.level().dimension() == level().dimension()) {
				increaseBossChallengeCount(player);
			}
		}
		trySpawnBossSpawner();
		trySpawnLoot();
		fightParticipants.clear();
	}

	protected void increaseBossChallengeCount(Player player) {
		Map<ResourceLocation, Integer> challengeCounts = ESDataAttachments.BOSS_CHALLENGE_COUNTS.getData(player);
		Map<ResourceLocation, Integer> newChallengeCounts = new HashMap<>(challengeCounts);
		newChallengeCounts.compute(EntityType.getKey(getType()), (k, v) -> v == null ? 1 : v + 1);
		ESDataAttachments.BOSS_CHALLENGE_COUNTS.setData(player, newChallengeCounts);
	}

	protected void trySpawnBossSpawner() {
		BlockPos spawnerPos = getBossSpawnerPos();
		if (!canPlaceBossSpawner(spawnerPos)) {
			return;
		}
		level().setBlockAndUpdate(spawnerPos, getBossSpawnerForRespawn());
		if (level().getBlockEntity(spawnerPos) instanceof BossSpawnerBlockEntity<?> blockEntity) {
			blockEntity.setSpawnCooldown(ESConfig.INSTANCE.bossRespawnCooldown);
		}
	}

	private BlockPos getBossSpawnerPos() {
		return BlockPos.containing(initialPos.pos());
	}

	private boolean hasBossSpawnerSpot() {
		return ESConfig.INSTANCE.enableBossRespawn
			&& !getBossSpawnerForRespawn().isAir()
			&& initialPos.dimension() == level().dimension();
	}

	private boolean canPlaceBossSpawner(BlockPos pos) {
		return hasBossSpawnerSpot() && canBossSpawnerReplace(pos, level().getBlockState(pos));
	}

	protected BlockState getBossSpawnerForRespawn() {
		return Blocks.AIR.defaultBlockState();
	}

	protected boolean canBossSpawnerReplace(BlockPos pos, BlockState state) {
		return state.isAir() || (state.canBeReplaced() && ESPlatform.INSTANCE.postEntityDestroyBlockEvent(level(), pos, this));
	}

	protected void trySpawnLoot() {
		if (level() instanceof ServerLevel serverLevel && shouldSpawnLoot()) {
			if (!spawnBossLootChest(serverLevel)) {
				if (fightParticipants.stream().noneMatch(uuid -> level().getPlayerByUUID(uuid) != null)) {
					ItemStack lootBag = getBossLootBag(Collections.emptyMap());
					ItemEntity item = spawnAtLocation(lootBag);
					if (item != null) {
						ESDataAttachments.IMPORTANT_ITEM.setData(item, true);
						item.setGlowingTag(true);
						item.setExtendedLifetime();
					}
				}
				for (UUID uuid : fightParticipants) {
					Player player = level().getPlayerByUUID(uuid);
					if (player != null && player.isAlive() && player.level().dimension() == level().dimension()) {
						ItemStack lootBag = getBossLootBag(ESDataAttachments.BOSS_CHALLENGE_COUNTS.getData(player));
						ItemEntity item = player.spawnAtLocation(lootBag);
						if (item != null) {
							ESDataAttachments.IMPORTANT_ITEM.setData(item, true);
							item.setTarget(player.getUUID());
							item.setGlowingTag(true);
							item.setExtendedLifetime();
						}
					}
				}
			}
		}
		for (UUID uuid : fightParticipants) {
			Player player = level().getPlayerByUUID(uuid);
			if (player instanceof ServerPlayer serverPlayer && player.isAlive() && player.level().dimension() == level().dimension()) {
				grantSpecialLoot(serverPlayer);
			}
		}
	}

	protected boolean shouldSpawnLoot() {
		return level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT);
	}

	protected boolean shouldSpawnLootChest() {
		return ESConfig.INSTANCE.enableLootChest && !fightParticipants.isEmpty();
	}

	protected boolean spawnBossLootChest(ServerLevel serverLevel) {
		Optional<BlockPos> possibleChestPos = getLootChestPos();
		if (possibleChestPos.isPresent()) {
			BlockPos chestPos = possibleChestPos.get();
			serverLevel.setBlockAndUpdate(chestPos, ESBlocks.LOOT_CHEST.get().defaultBlockState().setValue(LootChestBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(serverLevel.getRandom())));
			if (serverLevel.getBlockEntity(chestPos) instanceof LootChestBlockEntity blockEntity) {
				blockEntity.setLootTable(getBossLootTable());
				for (UUID uuid : fightParticipants) {
					Player player = level().getPlayerByUUID(uuid);
					if (player != null && player.isAlive() && player.level().dimension() == level().dimension()) {
						blockEntity.addRewardTarget(uuid, ESDataAttachments.BOSS_CHALLENGE_COUNTS.getData(player));
					}
				}
				modifyBossLootChest(blockEntity);
				return true;
			}
		}
		return false;
	}

	protected Optional<BlockPos> getLootChestPos() {
		if (!shouldSpawnLootChest()) {
			return Optional.empty();
		}
		BlockPos center = blockPosition();
		BlockPos spawnerPos = hasBossSpawnerSpot() ? getBossSpawnerPos() : null;
		for (BlockPos offset : LOOT_CHEST_OFFSETS) {
			Optional<BlockPos> chestPos = findLootChestPos(center, center.getX() + offset.getX(), center.getZ() + offset.getZ(), spawnerPos);
			if (chestPos.isPresent()) {
				return chestPos;
			}
		}
		return Optional.empty();
	}

	private Optional<BlockPos> findLootChestPos(BlockPos center, int x, int z, @Nullable BlockPos spawnerPos) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minY = Math.max(level().getMinBuildHeight(), center.getY() - LOOT_CHEST_DEPTH);
		for (int y = center.getY() + 1; y >= minY; y--) {
			pos.set(x, y, z);
			if (pos.equals(spawnerPos) || pos.below().equals(spawnerPos) || !level().getBlockState(pos).canBeReplaced()) {
				continue;
			}
			if (level().getBlockState(pos.below()).canBeReplaced()) {
				continue;
			}
			if (!hasLineOfSight(center, pos)) {
				continue;
			}
			BlockPos chestPos = pos.immutable();
			if (canBossLootChestReplace(chestPos, level().getBlockState(chestPos))) {
				return Optional.of(chestPos);
			}
		}
		return Optional.empty();
	}

	private boolean hasLineOfSight(BlockPos from, BlockPos to) {
		BlockHitResult hitResult = level().clip(new ClipContext(Vec3.atCenterOf(from), Vec3.atCenterOf(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return hitResult.getType() == HitResult.Type.MISS || hitResult.getBlockPos().equals(to);
	}

	protected boolean canBossLootChestReplace(BlockPos pos, BlockState state) {
		return state.isAir() || (state.canBeReplaced() && ESPlatform.INSTANCE.postEntityDestroyBlockEvent(level(), pos, this));
	}

	protected void modifyBossLootChest(LootChestBlockEntity blockEntity) {
	}

	protected void grantSpecialLoot(ServerPlayer player) {
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide) {
			initializeBossOnFirstSpawn();
			if (getHealth() > 0) {
				defeated = false;
			}
			if (!canBossMove() && level().dimension() == initialPos.dimension()) {
				setPos(initialPos.pos().x, position().y, initialPos.pos().z);
			}
			fightParticipants.removeIf(uuid -> {
				Player player = level().getPlayerByUUID(uuid);
				return player == null || !player.isAlive();
			});
		}
	}
}
