package com.mite.mixin;

import com.mite.content.MiteAgricultureClimate;
import com.mite.food.MiteFoodStats;
import com.mite.player.MitePlayerData;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 给玩家实体加 MITE 的营养/胰岛素数据。
 * 出处：反编译 {@code jv.java}（MITE 的 EntityPlayerMP）。
 */
@Mixin(Player.class)
public abstract class PlayerMixin implements MitePlayerData {
	@Unique
	private int mite$protein = MiteFoodStats.NUTRIENT_LIMIT;
	@Unique
	private int mite$essentialFats = MiteFoodStats.NUTRIENT_LIMIT;
	@Unique
	private int mite$phytonutrients = MiteFoodStats.NUTRIENT_LIMIT;
	@Unique
	private int mite$insulinResistance = 0;
	/**
	 * R196 {@code jv.insulin_resistance_level}（**状态机**，非即时定级）：-1 = null，0/1/2 = mild/moderate/severe
	 * （阈值 48000/96000/144000，`EnumInsulinResistanceLevel:2-4`）。由 {@link #mite$setInsulinResistance(int)}
	 * 按 canonical {@code jv:372-392} 转移（升 ⇒ 直跳；降 ⇒ **只降一级** ⇒ 降级滞后）。
	 */
	@Unique
	private int mite$insulinResistanceLevel = -1;
	/** Client's independent bdi malnourished flags; -1 until its first signal. Not persisted. */
	@Unique
	private int mite$malnourishedSyncBits = -1;
	// ---- 玩家诅咒（R196 uf.is_cursed / curse_id / curse_effect_known + 待实现条目）----
	@Unique
	private boolean mite$isCursed;
	@Unique
	private int mite$curseId;
	@Unique
	private boolean mite$curseEffectKnown;
	@Unique
	private int mite$pendingCurseId;
	@Unique
	private long mite$curseRealizeAt;
	@Unique
	private java.util.UUID mite$cursingWitch;
	// ---- 技能位掩码（R196 uf.data_object_id_skills / jv NBT "skills"）----
	@Unique
	private int mite$skills;
	// ---- 视野变暗（R196 uf.vision_dimming；服务端权威，客户端渲染）----
	@Unique
	private float mite$visionDimming;
	/**
	 * R196 {@code jv.java:40 respawn_experience}（死亡经验结算值）。
	 *
	 * <p>存档键 {@code respawn_experience}（{@code jv.java:121} 读 / {@code jv.java:224} 写，int，无条件）；
	 * 结算在 {@code jv.java:910-914}，重生消费在 {@code hn.java:300 var7.bJ = old.respawn_experience;}。
	 * 与原版一致**不随 {@code restoreFrom} 复制**（{@code hn:298} 新玩家取默认 0）。
	 */
	@Unique
	private int mite$respawnExperience;

	/** R196 bex:125,139: sprint start and stop use the same food-energy gate. */
	@Inject(method = "hasEnoughFoodToDoExhaustiveManoeuvres", at = @At("HEAD"), cancellable = true)
	private void mite$r196SprintEnergy(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		cir.setReturnValue(((com.mite.food.MiteFoodData) self.getFoodData()).mite$stats().hasFoodEnergy()
				|| self.getAbilities().mayfly);
	}

	private static int mite$clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	/** 出处：jv.java:150-169（读取 protein / essential_fats / phytonutrients / insulin_resistance）。 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readNutrients(ValueInput input, CallbackInfo ci) {
		// jv:150-165直接读取三营养素，不调用setter钳制；只有insulin使用setter。
		this.mite$protein = input.getIntOr("protein", MiteFoodStats.NUTRIENT_LIMIT);
		this.mite$essentialFats = input.getIntOr("essential_fats", MiteFoodStats.NUTRIENT_LIMIT);
		this.mite$phytonutrients = input.getIntOr("phytonutrients", MiteFoodStats.NUTRIENT_LIMIT);
		this.mite$insulinResistance = mite$clamp(input.getIntOr("insulin_resistance", 0),
				0, MiteFoodStats.INSULIN_LIMIT);
		// jv:168-169：先 `setInsulinResistance(value)`，**再**以存档中的等级覆盖（`getByTransmittedOrdinal`，
		// 0 = null ⇒ -1；mild/moderate/severe 传 1/2/3，`EnumInsulinResistanceLevel:22-27`）。
		this.mite$setInsulinResistance(this.mite$insulinResistance);
		int transmitted = input.getIntOr("insulin_resistance_level", 0);
		this.mite$insulinResistanceLevel = transmitted < 1 ? -1 : transmitted - 1;
		// Curse state is reconstructed from WorldInfoShared's table, never from player NBT.
		// R196 jv:191 skills（NBT 键 "skills"）。
		this.mite$skills = input.getIntOr("skills", 0);
		this.mite$visionDimming = Math.max(0.0F, input.getFloatOr("vision_dimming", 0.0F));
		// R196 jv:121 respawn_experience
		this.mite$respawnExperience = input.getIntOr("respawn_experience", 0);
	}

	/** jv:191 skills only; curse entries persist once in shared WorldInfoShared storage. */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveCurses(ValueOutput output, CallbackInfo ci) {
		output.putInt("skills", this.mite$skills);
	}

	/** Vision-dimming decay only; js.checkCurses runs at the level phase before sleep. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$tickCurses(CallbackInfo ci) {
		// R196 视野变暗衰减（客户端每帧 -0.01 并每 10 tick 回传服务端；端口以服务端 0.01/tick 近似，登记）。
		if (this.mite$visionDimming > 0.0F) {
			this.mite$setVisionDimming(this.mite$visionDimming - 0.01F);
		}
	}

	@Override
	public boolean mite$isCursed() {
		return this.mite$isCursed;
	}

	@Override
	public void mite$setCursed(boolean value) {
		this.mite$isCursed = value;
	}

	@Override
	public int mite$getCurseId() {
		return this.mite$curseId;
	}

	@Override
	public void mite$setCurseId(int value) {
		this.mite$curseId = value;
	}

	@Override
	public boolean mite$isCurseEffectKnown() {
		return this.mite$curseEffectKnown;
	}

	@Override
	public void mite$setCurseEffectKnown(boolean value) {
		this.mite$curseEffectKnown = value;
	}

	@Override
	public boolean mite$hasCurse(com.mite.content.MiteCurse curse, boolean learnEffectIfSo) {
		boolean has = this.mite$isCursed && curse != null && this.mite$curseId == curse.id;
		if (has && learnEffectIfSo && !this.mite$curseEffectKnown) {
			if ((Object) this instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
				com.mite.content.MiteCurses.learnCurseEffect(serverPlayer);
			} else {
				this.mite$curseEffectKnown = true;
				com.mite.content.MiteCurses.learnClientEffect((Player) (Object) this);
			}
		}
		return has;
	}

	@Override
	public int mite$getPendingCurseId() {
		return this.mite$pendingCurseId;
	}

	@Override
	public void mite$setPendingCurseId(int value) {
		this.mite$pendingCurseId = value;
	}

	@Override
	public long mite$getCurseRealizeAt() {
		return this.mite$curseRealizeAt;
	}

	@Override
	public void mite$setCurseRealizeAt(long value) {
		this.mite$curseRealizeAt = value;
	}

	@Override
	public java.util.UUID mite$getCursingWitch() {
		return this.mite$cursingWitch;
	}

	@Override
	public void mite$setCursingWitch(java.util.UUID value) {
		this.mite$cursingWitch = value;
	}

	@Override
	public int mite$getSkills() {
		return this.mite$skills;
	}

	@Override
	public void mite$setSkills(int value) {
		this.mite$skills = value;
	}

	@Override
	public void mite$addSkill(com.mite.content.MiteSkill skill) {
		this.mite$setSkills(this.mite$skills | skill.mask());
	}

	@Override
	public boolean mite$hasSkill(com.mite.content.MiteSkill skill) {
		com.mite.content.MiteSkillDiagnostics.checkEnabled(((Player) (Object) this).level(), "hasSkill");
		return com.mite.content.MiteSkill.skillExistsIn(skill, this.mite$skills);
	}

	@Override
	public boolean mite$hasAnyOfTheseSkills(int mask) {
		com.mite.content.MiteSkillDiagnostics.checkEnabled(((Player) (Object) this).level(), "hasAnyOfTheseSkills");
		return (this.mite$skills & mask) != 0;
	}

	@Override
	public boolean mite$hasAllOfTheseSkills(int mask) {
		com.mite.content.MiteSkillDiagnostics.checkEnabled(((Player) (Object) this).level(), "hasAllOfTheseSkills");
		return (this.mite$skills & mask) == mask;
	}

	@Override
	public float mite$getVisionDimming() {
		return this.mite$visionDimming;
	}

	@Override
	public void mite$setVisionDimming(float value) {
		this.mite$visionDimming = Math.max(value, 0.0F);
	}

	@Override
	public void mite$addVisionDimming(float amount) {
		this.mite$setVisionDimming(this.mite$visionDimming + amount);
	}

	@Override
	public int mite$getRespawnExperience() {
		return this.mite$respawnExperience;
	}

	@Override
	public void mite$setRespawnExperience(int value) {
		// R196 jv:911-914 的算式已把下限夹到 getExperienceRequired(-40) = -800；此处不再二次钳制（无上界）。
		this.mite$respawnExperience = value;
	}

	/** 出处：jv.java:228-231（写出 protein / essential_fats / phytonutrients / insulin_resistance）。 */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveNutrients(ValueOutput output, CallbackInfo ci) {
		output.putInt("protein", this.mite$protein);
		output.putInt("essential_fats", this.mite$essentialFats);
		output.putInt("phytonutrients", this.mite$phytonutrients);
		output.putInt("insulin_resistance", this.mite$insulinResistance);
		output.putFloat("vision_dimming", this.mite$visionDimming);
		// R196 jv:224 respawn_experience
		output.putInt("respawn_experience", this.mite$respawnExperience);
		// jv:231-233：仅 `isInsulinResistant()` 时写等级（`getOrdinalForTransmission` = ordinal+1；null 不写）。
		if (this.mite$isInsulinResistant()) {
			output.putInt("insulin_resistance_level", this.mite$insulinResistanceLevel + 1);
		}
	}

	@Override
	public int mite$getProtein() {
		return this.mite$protein;
	}

	@Override
	public void mite$setProtein(int value) {
		this.mite$protein = mite$clamp(value, 0, MiteFoodStats.NUTRIENT_LIMIT);
	}

	@Override
	public void mite$addProtein(int value) {
		this.mite$setProtein(this.mite$protein + value);
	}

	@Override
	public int mite$getEssentialFats() {
		return this.mite$essentialFats;
	}

	@Override
	public void mite$setEssentialFats(int value) {
		this.mite$essentialFats = mite$clamp(value, 0, MiteFoodStats.NUTRIENT_LIMIT);
	}

	@Override
	public void mite$addEssentialFats(int value) {
		this.mite$setEssentialFats(this.mite$essentialFats + value);
	}

	@Override
	public int mite$getPhytonutrients() {
		return this.mite$phytonutrients;
	}

	@Override
	public void mite$setPhytonutrients(int value) {
		this.mite$phytonutrients = mite$clamp(value, 0, MiteFoodStats.NUTRIENT_LIMIT);
	}

	@Override
	public void mite$addPhytonutrients(int value) {
		this.mite$setPhytonutrients(this.mite$phytonutrients + value);
	}

	@Override
	public int mite$getInsulinResistance() {
		return this.mite$insulinResistance;
	}

	@Override
	public int mite$getInsulinResistanceLevelForTransmission() {
		return this.mite$insulinResistanceLevel + 1;
	}

	@Override
	public int mite$getInsulinResistanceLevel() {
		return this.mite$insulinResistanceLevel;
	}

	@Override
	public void mite$setInsulinResistanceLevel(int level) {
		// 只搬运状态机等级，不动 ir 值（canonical jv:168-169：先 setInsulinResistance，再以存档等级覆盖）。
		this.mite$insulinResistanceLevel = level < 0 ? -1 : Math.min(level, 2);
	}

	@Override
	public void mite$applyMalnourishedSync(int bits) {
		if (!((Player) (Object) this).level().isClientSide()) return;
		this.mite$malnourishedSyncBits = bits;
		this.mite$setInsulinResistance(bits >> 8);
		this.mite$insulinResistanceLevel = (bits >> 3 & 3) - 1;
	}

	@Override
	public void mite$setInsulinResistance(int value) {
		this.mite$insulinResistance = mite$clamp(value, 0, MiteFoodStats.INSULIN_LIMIT);

		// R196 jv:372-392（状态机）：
		//   ir == 0            ⇒ level = null
		//   getLevel(ir) == null（低于 48000）⇒ 若原 level != null ⇒ **保持 mild**（:381-383，不回落 null）
		//   原 level == null    ⇒ level = getLevel(ir)          （:384-385）
		//   原 level 更轻        ⇒ level = getLevel(ir)          （:386-387，升 ⇒ 直跳）
		//   原 level 更重        ⇒ level = getLevel(ir).getNext()（:388-389，降 ⇒ **只降一级** = 降级滞后）
		int newLevel = mite$insulinLevelForValue(this.mite$insulinResistance);

		if (this.mite$insulinResistance == 0) {
			this.mite$insulinResistanceLevel = -1;
		} else if (newLevel < 0) {
			if (this.mite$insulinResistanceLevel >= 0) {
				this.mite$insulinResistanceLevel = 0;   // mild
			}
		} else if (this.mite$insulinResistanceLevel < 0) {
			this.mite$insulinResistanceLevel = newLevel;
		} else if (this.mite$insulinResistanceLevel < newLevel) {
			this.mite$insulinResistanceLevel = newLevel;
		} else if (this.mite$insulinResistanceLevel > newLevel) {
			this.mite$insulinResistanceLevel = newLevel + 1;   // = getNext()（此分支下 newLevel ≤ moderate）
		}
	}

	/** R196 {@code EnumInsulinResistanceLevel.getInsulinResistanceLevel:82-90}（取最高满足阈值的等级；无 ⇒ -1）。 */
	@Unique
	private static int mite$insulinLevelForValue(int insulinResistance) {
		if (insulinResistance >= 144000) {
			return 2;   // severe
		}

		if (insulinResistance >= 96000) {
			return 1;   // moderate
		}

		return insulinResistance >= 48000 ? 0 : -1;   // mild / null
	}

	/** R196 {@code uf.isInsulinResistant():2837} = 等级 != null。 */
	@Unique
	private boolean mite$isInsulinResistant() {
		return this.mite$insulinResistanceLevel >= 0;
	}

	@Override
	public void mite$addInsulinResistance(int value) {
		this.mite$setInsulinResistance(this.mite$insulinResistance + value);

		// jv:428-436：`insulin_resistance > 0 && isInsulinResistant()` ⇒
		// ① NAUSEA `ni.k` 400 tick，**amplifier = 当前等级（滞后值）的 ordinal**；
		// ② 仅当当前等级 == severe 时发 POISON `ni.u`（时长 = 增量/48，下限 100）。
		if (value > 0 && this.mite$isInsulinResistant()) {
			Player self = (Player) (Object) this;
			self.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.NAUSEA, 400, this.mite$insulinResistanceLevel));

			if (this.mite$insulinResistanceLevel == 2) {
				self.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.POISON,
						Math.max((int) (value / 48.0F), 100), 0));
			}
		}
	}

	@Override
	public boolean mite$isMalnourished() {
		if (((Player) (Object) this).level().isClientSide() && this.mite$malnourishedSyncBits != -1) {
			return (this.mite$malnourishedSyncBits & 5) != 0;
		}
		return this.mite$protein == 0 || this.mite$phytonutrients == 0;
	}

	@Override
	public boolean mite$canMetabolizeFoodSugars() {
		// R196 uf:2842：`level == null || level.canMetabolizeFoodSugars()`（仅 mild = true，`EnumInsulinResistanceLevel:2`）
		// ⇒ **按滞后等级**判定：值已降到 mild 区间但等级仍为 moderate/severe 时**不可**代谢糖。
		return this.mite$insulinResistanceLevel <= 0;
	}

	@Override
	public void mite$decrementNutrients() {
		Player self = (Player) (Object) this;

		if (!self.isCreative()) {
			if (this.mite$protein > 0) {
				this.mite$protein--;
			}

			if (this.mite$essentialFats > 0) {
				this.mite$essentialFats--;
			}

			if (this.mite$phytonutrients > 0) {
				this.mite$phytonutrients--;
			}
		}
	}

	@Override
	public void mite$decrementInsulinResistance() {
		Player self = (Player) (Object) this;

		if (!self.isCreative()) { // canonical jv:352 `if (!this.inCreativeMode())`
			int insulinResistance = this.mite$insulinResistance; // jv:353 getInsulinResistance()

			if (insulinResistance > 0) { // jv:354
				this.mite$setInsulinResistance(--insulinResistance); // jv:355 `setInsulinResistance(--insulin_resistance)`
			}
		}
	}

	@Override
	public float mite$hungerMultiplier() {
		// 移植自 jv.java:1725 getWetnessAndMalnourishmentHungerMultiplier()
		Player self = (Player) (Object) this;
		Level level = self.level();
		BlockPos pos = self.blockPosition();

		// R196 jv:1729 `isInRain()` = of:2642-2643 `world.isInRain(x, floor(getFootPosY() + P), z)`，
		// P = 实体高度（nn:41/102）⇒ 取样点是「脚底 y + 高度」的**顶部格**（非脚格、非眼格）。
		boolean raining = level.isRainingAt(BlockPos.containing(
				pos.getX(),
				self.getY() + self.getBbHeight(),
				pos.getZ()));
		boolean thundering = level.isThundering();
		float rainFactor = raining ? (thundering ? 0.5F : 0.25F) : 0.0F;

		boolean eyeWater = level.getBlockState(pos.above()).getFluidState().is(FluidTags.WATER);
		boolean feetWater = level.getBlockState(pos).getFluidState().is(FluidTags.WATER);
		float immersionFactor = eyeWater ? 0.5F : (feetWater ? 0.25F : 0.0F);

		float wetnessFactor = Math.max(rainFactor, immersionFactor);

		if (raining && !thundering && immersionFactor == 0.25F) {
			wetnessFactor += 0.125F;
		}

		// jv:1736-1739：冻结 = acq.isFreezing（acq:247 生群系温度 F<=0.15F）→ 湿润×2；
		// 热区 = acq.F >= acq.desertRiver.F（1.4F）→ 湿润清零。温度源取 R196 acq.F（逐列群系），
		// 不用现代 getBaseTemperature（同 F-06 系统性偏差；Taiga 等 R196 0.05 / 现代 0.25 会误判非冻结）。
		float temperature = MiteAgricultureClimate.temperature(level, pos);

		if (temperature <= 0.15F) {
			wetnessFactor *= 2.0F;
		} else if (temperature >= 1.4F) {
			wetnessFactor = 0.0F;
		}

		float malnourishmentFactor = this.mite$isMalnourished() ? 0.5F : 0.0F;

		return 1.0F + wetnessFactor + malnourishmentFactor;
	}
}
