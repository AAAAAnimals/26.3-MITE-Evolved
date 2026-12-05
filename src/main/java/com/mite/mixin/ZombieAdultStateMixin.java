package com.mite.mixin;

import net.minecraft.world.entity.monster.zombie.Zombie;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 僵尸强制成年态（S1-010，明确代码授权）。
 *
 * <p>canonical {@code tw.java:57-68}：
 * <ul>
 *   <li>{@code tw.g_()} 恒返回 false（僵尸永不为幼年）；</li>
 *   <li>{@code tw.a(boolean)} 首行 {@code par1 = false}，随后把 DataWatcher 索引 12 写为 0。</li>
 * </ul>
 * 普通僵尸与该内部「僵尸村民」状态均受此约束。
 *
 * <p>现代 {@code Zombie.java:186-208} 改为读写 {@code DATA_BABY_ID}，且 {@code setBaby(true)}
 * 会附加幼年速度修饰 {@code SPEED_MODIFIER_BABY}（{@code Zombie.java:74-76,205-207}）——与本规则冲突。
 * 因此本 Mixin：
 * <ol>
 *   <li>在 {@code setBaby(boolean)} 的参数入口强制 false（对应 {@code par1 = false}），
 *       <b>保留原方法体</b>（仍会 {@code entityData.set(DATA_BABY_ID,false)} 并 {@code removeModifier(SPEED_MODIFIER_BABY_ID)}，
 *       只是不再进入 {@code if (baby)} 分支添加幼年速度）；</li>
 *   <li>{@code isBaby()} 查询恒 false（对应 {@code g_()}）。</li>
 * </ol>
 * 效果：{@code DATA_BABY_ID} 不再被置 true、不添加幼年速度、NBT {@code IsBaby=true}
 * 经 {@code readAdditionalSaveData -> setBaby} 也被强制为成年。
 * {@code ZombieVillager}/{@code Husk}/{@code Drowned}/{@code ZombifiedPiglin} 均继承
 * {@code Zombie.setBaby/isBaby}，同样受此约束。R196 对应关系：{@code tw} 含内部「僵尸村民」状态；
 * 僵尸猪人对应 {@code tn}(PigZombie, {@code nt.java:183})，MITE 另有 {@code EntityRevenant}，
 * 二者均 {@code extends tw}，同受 {@code g_()}/{@code a(boolean)} 约束；{@code Husk}/{@code Drowned}
 * 为后版本新增、R196 无对应。僵尸本体恒成年。
 * 不影响其它生物的幼年态、随机顺序或概率。
 */
@Mixin(Zombie.class)
public abstract class ZombieAdultStateMixin extends net.minecraft.world.entity.monster.Monster
		implements com.mite.content.R196ZombieSpawnGroupState {
	protected ZombieAdultStateMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.monster.Monster> type,
			net.minecraft.world.level.Level level) { super(type, level); }

	/**
	 * canonical {@code tw:47-48} 数据位 13（{@code bT()}）。野生生成时的村民僵尸位；实体**表示**仍需主窗把
	 * {@code Zombie} 换成 {@code ZombieVillager}（见 {@link com.mite.content.R196ZombieSpawnGroupState} 接口说明）。
	 */
	@org.spongepowered.asm.mixin.Unique private boolean mite$spawnedAsVillagerZombie;

	/** canonical {@code tw:74-86 setVillager(true, profession)} 的 profession；野生生成恒 0（{@code tw:282}）。 */
	@org.spongepowered.asm.mixin.Unique private int mite$spawnProfession;

	@Override public boolean mite$isSpawnedAsVillagerZombie() { return this.mite$spawnedAsVillagerZombie; }

	@Override public int mite$spawnProfession() { return this.mite$spawnProfession; }

	@org.spongepowered.asm.mixin.Shadow protected abstract void populateDefaultEquipmentSlots(net.minecraft.util.RandomSource random,
			net.minecraft.world.DifficultyInstance difficulty);

	// 出生数据类必须是普通类：mixin 内声明的内部类在合并后会以 Zombie$CanonicalZombieGroup$<hash>
	// 形式被引用，而该合成类不会被注入目标类 ⇒ 运行期 NoClassDefFoundError。
	// 见 com.mite.content.MiteZombieSpawnGroup 的类注释（2026-10-30 崩溃复盘）。

	/** tw.a(oi):271-305. No host jockey, break-door lottery, follow-range roll, or second enchantment pass. */
	@Inject(method = "finalizeSpawn", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalZombieSpawn(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.EntitySpawnReason reason,
			net.minecraft.world.entity.SpawnGroupData incoming,
			CallbackInfoReturnable<net.minecraft.world.entity.SpawnGroupData> cir) {
		if (this.getType() != net.minecraft.world.entity.EntityTypes.ZOMBIE
				&& !((Object) this instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager)
				&& !((Object) this instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin)
				&& !((Object) this instanceof com.mite.content.MiteRevenant)) return;
		// canonical tw:272 的 `super.a(par1EntityLivingData)`（= og:1116-1119）在本出生链上**只**做一件事：
		// `this.ab.nextGaussian() * 0.05` 加到 FOLLOW_RANGE（ot 操作码 1 = ADD_MULTIPLIED_BASE）。
		// ⇒ **不调用**宿主 Mob.finalizeSpawn（Mob.java:1078-1091 的 world random、triangle、setLeftHanded
		// 三处都不忠实），也不做任何 handleAttributes。
		// 出生加成的唯一入口是 com.mite.content.MiteSpawnBonus（canonical og:1116-1119 的逐行移植）：
		// 本处 cancel 之后 R196SpawnBonusMixin 的 finalizeSpawn HEAD 不会执行，故必须在此**显式调用一次**，
		// 否则僵尸（含僵尸村民/僵尸猪灵/复生尸）的 FOLLOW_RANGE 加成丢失且少抽一次实体随机。
		com.mite.content.MiteSpawnBonus.applyR196((net.minecraft.world.entity.Mob) (Object) this);
		var data = reason == net.minecraft.world.entity.EntitySpawnReason.CONVERSION ? null : incoming;
		float tension = com.mite.content.MiteMobArmor.tension((Zombie) (Object) this);
		this.setCanPickUpLoot(true);
		if (data == null) data = new com.mite.content.MiteZombieSpawnGroup(level.getRandom().nextFloat() < 0.05F, level.getRandom().nextFloat() < 0.05F);
		if (data instanceof com.mite.content.MiteZombieSpawnGroup group && !((Object) this instanceof com.mite.content.MiteRevenant)) {
			// canonical tw:279-288 的应用顺序：**先**村民位（`if (var3.b) setVillager(true, 0)`），**后**幼年位
			// （`if (var3.a) a(true)`，tw:62-68 内部把 par1 强制 false ⇒ 恒成年）。
			if (group.villager) {
				this.mite$spawnedAsVillagerZombie = true;   // tw:70-72 `bT()` / tw:85 数据位 13 = 1
				this.mite$spawnProfession = 0;              // tw:282 setVillager(true, 0) ⇒ profession 0
			}
			if (group.baby) ((Zombie) (Object) this).setBaby(true);
		}
		this.populateDefaultEquipmentSlots(this.random, difficulty);
		if (this.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()
				&& net.minecraft.util.SpecialDates.isHalloween() && this.random.nextFloat() < 0.25F) {
			this.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(
					this.random.nextFloat() < 0.1F ? net.minecraft.world.level.block.Blocks.JACK_O_LANTERN : net.minecraft.world.level.block.Blocks.CARVED_PUMPKIN));
			this.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0.0F);
		}
		var bonus = net.minecraft.resources.Identifier.withDefaultNamespace("random_spawn_bonus");
		this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).addOrReplacePermanentModifier(
				new net.minecraft.world.entity.ai.attributes.AttributeModifier(bonus, this.random.nextDouble() * 0.05F,
						net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
		if (this.random.nextFloat() < tension * 0.05F) {
			var leader = net.minecraft.resources.Identifier.withDefaultNamespace("leader_zombie_bonus");
			this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SPAWN_REINFORCEMENTS_CHANCE).addOrReplacePermanentModifier(
					new net.minecraft.world.entity.ai.attributes.AttributeModifier(leader, this.random.nextDouble() * 0.25 + 0.5,
							net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
			this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).addOrReplacePermanentModifier(
					new net.minecraft.world.entity.ai.attributes.AttributeModifier(leader, this.random.nextDouble() * 3.0 + 1.0,
							net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		cir.setReturnValue(data);
	}
	/** tw.attackEntityFrom:92-104 never calls reinforcements; leave the successful superclass hit intact. */
	@Inject(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/monster/zombie/Zombie;getTarget()Lnet/minecraft/world/entity/LivingEntity;"), cancellable = true)
	private void mite$noModernZombieReinforcements(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}

	/** Mob's MITE post-hit path already implements tm:145-147 with the world difficulty, once per hit. */
	@Inject(method = "doHurtTarget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;getCurrentDifficultyAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/DifficultyInstance;"), cancellable = true)
	private void mite$noDuplicateZombieIgnition(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.Entity target, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true); // This invocation exists only in the successful-super branch.
	}

	@ModifyVariable(method = "setBaby(Z)V", at = @At("HEAD"), argsOnly = true)
	private boolean mite$forceAdultOnSetBaby(boolean baby) {
		// canonical tw.a(boolean) 首行：par1 = false
		return false;
	}

	@Inject(method = "isBaby()Z", at = @At("HEAD"), cancellable = true)
	private void mite$forceAdultOnIsBaby(CallbackInfoReturnable<Boolean> cir) {
		// canonical tw.g_() 恒 false
		cir.setReturnValue(false);
	}
}
