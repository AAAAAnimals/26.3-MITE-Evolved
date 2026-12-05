package com.mite.mixin;

import com.mite.content.MiteProfessionHolder;
import com.mite.content.R196ZombieSpawnGroupState;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 野生僵尸「村民位」的**实体表示替换**（闭合 F-0032 / F-0054，W03 的 P-01）。
 *
 * <p><b>为什么需要这次替换</b>：R196 的僵尸与僵尸村民是**同一个实体**（{@code tw}），村民态只是
 * DataWatcher 位 13（{@code tw:47-48} 的 {@code addObject(13,(byte)0)}）加 {@code profession} 字段
 * （{@code tw:74-86 setVillager(boolean,int)}）；26.3 里它们是**两个不同的实体类型**
 * （{@code ZombieVillager extends Zombie}）。{@code ZombieAdultStateMixin} 已按 canonical 顺序
 * （{@code tw:279-288}：**先** {@code if (var3.b) setVillager(true, 0)}、**后** {@code if (var3.a) a(true)}）
 * 在 {@code finalizeSpawn} 内抽取两次 {@code nextFloat()} 并把结果落在 {@link R196ZombieSpawnGroupState}
 * 接缝上；本 Mixin 只负责在实体真正加入世界**之前**把表示换成 {@code minecraft:zombie_villager}。
 *
 * <p><b>RNG 不变式（最关键）</b>：canonical 的两次 {@code nextFloat()} 发生在 {@code tw:276}
 * （{@code new ty(this, nextFloat()<0.05F (a=幼年), nextFloat()<0.05F (b=村民), null)}）**之后**
 * 的 {@code a(oi)} 内部；因此替换必须发生在原僵尸 {@code finalizeSpawn} 已返回之后、且新实体
 * **绝不能**再跑一次 {@code finalizeSpawn}（{@code ZombieVillager.finalizeSpawn} 在
 * {@code ZombieVillager.java:133}，会额外抽随机并覆盖人设）。本 Mixin 只做状态搬运，不抽任何随机数。
 *
 * <p><b>注入点选择</b>：{@code ServerLevelAccessor.addFreshEntityWithPassengers(Entity)} 是宿主
 * **唯一的**「加入世界」入口（{@code ServerLevelAccessor.java:13} 的 default 方法，{@code ServerLevel}
 * 未覆写；已 grep 全树确认）。{@code NaturalSpawner} 的两条自然生成路径
 * （{@code NaturalSpawner.java:206} 的 {@code spawnCategoryForPosition} 与 {@code :407} 的
 * {@code spawnMobsForChunkGeneration}）都经由它，且在此之前已跑完 {@code snapTo} 与 {@code finalizeSpawn}。
 * 该入口的其它调用方（刷怪笼、命令、结构生成）不会命中本条件：条件要求
 * {@code type == EntityTypes.ZOMBIE} **且** 该实体的村民位为真，而村民位只在本 Mixin 链条的
 * {@code finalizeSpawn} 里被置起。
 *
 * <p><b>搬运清单</b>（canonical 顺序「先置村民位，再装备/南瓜/属性」⇒ 同一实体不重复抽取，故搬运代替重算）：
 * <ol>
 *   <li>位置/朝向：{@code snapTo}（原僵尸已 {@code snapTo} 且未移动）；</li>
 *   <li>属性：{@code AttributeMap.assignAllValues}（含 {@code MAX_HEALTH} / {@code FOLLOW_RANGE} /
 *       {@code KNOCKBACK_RESISTANCE} / {@code SPAWN_REINFORCEMENTS_CHANCE} 的 permanent modifier，
 *       见 {@code AttributeMap.java:92-99}）；</li>
 *   <li>当前血量：{@code setHealth(min(原血量, 新上限))}；</li>
 *   <li>装备槽与掉落率：逐槽 {@code setItemSlot(copy)} + {@code setDropChance}（
 *       {@code Mob.setDropChance:1098}）；</li>
 *   <li>拾取能力：{@code setCanPickUpLoot}（canonical {@code this.d(true)} 在 {@code tw:271-288} 内）；</li>
 *   <li>人设：{@code setVillagerData(new VillagerData(byBiome, FARMER, 1))} —— 职业取
 *       {@code mite$spawnProfession()}（野生生成恒 0，{@code tw:282 setVillager(true, 0)}），
 *       0 在端口既有的编号映射里就是 {@code VillagerProfession.FARMER}
 *       （见 {@code VillagerProfessionIdMixin.java:47-54} 的 case 0）；村民类型 R196 不存在，
 *       按宿主 {@code VillagerType.byBiome(Holder<Biome>):79-81} 取所在生物群系对应的类型（纯表示层）。</li>
 * </ol>
 *
 * <p>{@code runtime = NOT_TESTED}：本条只做静态等价的接线，实际生成概率与人设表现需上机验证。
 */
@Mixin(ServerLevelAccessor.class)
public interface R196ZombieVillagerSpawnSwapMixin {

	/**
	 * canonical {@code tw:279-288} 的「村民位 ⇒ 实体表示」落地。只搬运状态，不抽随机数、不改任何数值。
	 */
	@Inject(method = "addFreshEntityWithPassengers", at = @At("HEAD"), cancellable = true)
	private void mite$swapVillagerZombie(final Entity entity, final CallbackInfo ci) {
		if (!(entity instanceof Zombie zombie)) return;
		// 只处理普通僵尸：R196 里 Husk/Drowned/ZombifiedPiglin/MiteRevenant 都另有来源（且 26.3 是独立类）。
		if (zombie.getType() != EntityTypes.ZOMBIE) return;
		if (!(zombie instanceof R196ZombieSpawnGroupState state)) return;
		if (!state.mite$isSpawnedAsVillagerZombie()) return;

		final ServerLevel level = ((ServerLevelAccessor) this).getLevel();
		final ZombieVillager villager = EntityTypes.ZOMBIE_VILLAGER.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (villager == null) return; // 注册表缺失时保持原僵尸，绝不丢实体。

		villager.snapTo(zombie.getX(), zombie.getY(), zombie.getZ(), zombie.getYRot(), zombie.getXRot());
		// 属性（含 finalizeSpawn 里加的 permanent modifier）整表搬运。
		villager.getAttributes().assignAllValues(zombie.getAttributes());
		villager.setHealth(Math.min(zombie.getHealth(), (float) villager.getMaxHealth()));
		for (final EquipmentSlot slot : EquipmentSlot.values()) {
			villager.setItemSlot(slot, zombie.getItemBySlot(slot).copy());
			villager.setDropChance(slot, zombie.getDropChances().byEquipment(slot));
		}
		villager.setCanPickUpLoot(zombie.canPickUpLoot());
		if (zombie.isPersistenceRequired()) {
			villager.setPersistenceRequired();
		}
		// canonical tw:282 setVillager(true, 0)：职业 0（映射 FARMER，见 VillagerProfessionIdMixin:47-54）。
		final var registries = level.registryAccess();
		final var profession = registries.lookupOrThrow(Registries.VILLAGER_PROFESSION)
				.get(VillagerProfession.FARMER).orElse(null);
		final var type = registries.lookupOrThrow(Registries.VILLAGER_TYPE)
				.get(VillagerType.byBiome(level.getBiome(zombie.blockPosition()))).orElse(null);
		if (profession != null && type != null) {
			villager.setVillagerData(new VillagerData(type, profession, 1));
		}
		// W11-02（2026-10-29 实机发现）：canonical `setVillager(true, 0)` 的第二个参数是**存进实体的职业值**，
		// 治愈时 `tw.bW():342 var1.p(this.profession)` 会把它写回新村民。端口只设了现代 VillagerData（FARMER），
		// 没设 R196 的 raw 编号 ⇒ NBT 里 `MiteProfession` 缺失，治愈后走「随机 nextInt(5)」而偏离 0 传播。
		// 实机证据：世界内自然僵尸村民 6 只全部 `MiteProfession:-1`（见 game-tests/2026-10-29/VILLAGER-INFECTION-CURE-REPORT.md）。
		((MiteProfessionHolder) villager).mite$setProfessionId(0);

		// 递归调用安全：villager 不是 Zombie，HEAD 注入在这里会直接 return，随后执行原 default 方法体。
		((ServerLevelAccessor) this).addFreshEntityWithPassengers(villager);
		ci.cancel(); // 原僵尸永不入世界（避免出现「僵尸 + 僵尸村民」双份）。
	}
}
