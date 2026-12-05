package com.mite.food;

/**
 * MITE 核心生存数值引擎。
 *
 * <p><b>逐行移植</b>自原版 MITE R196 的反编译类 {@code ux}（MITE 的 FoodStats 重写版）。
 * 所有常量与公式均来自该源码，出处见 {@code reference/MITE-FoodStats规格.md}。
 *
 * <p>本类刻意不依赖任何 Minecraft 类型，方便单元测试，也为「服务端权威」打基础：
 * 所有会改变世界/玩家的动作都通过 {@link Context} 回调，由服务端实现。
 */
public final class MiteFoodStats {
	// ===== 常量（ux.java:25-30） =====
	public static final float HUNGER_PER_TICK = 0.002F;
	public static final float HUNGER_PER_FOOD_UNIT = 4.0F;
	public static final float MAX_HUNGER = 40.0F;
	public static final float HUNGER_FOR_NUTRITION_FRACTION = 0.25F;

	// 营养（蛋白质/必需脂肪/植物营养素）与胰岛素抗性上限（jv.java:361-374）
	public static final int NUTRIENT_LIMIT = 160000;
	public static final int INSULIN_LIMIT = 192000;

	// 营养上限公式参数（ux.java:188）
	private static final int NUTRITION_BASE = 6;
	private static final int NUTRITION_MAX = 20;

	// 回血/饥饿进度（ux.java:62,73,82）
	private static final float HEAL_BASE = 4.0E-4F;
	private static final float HEAL_PER_NUTRITION = 2.0E-5F;
	private static final float MALNOURISHED_HEAL_MULTIPLIER = 0.25F;
	private static final float BED_HEAL_MULTIPLIER = 4.0F;
	private static final float STARVE_PROGRESS_PER_TICK = 0.002F;
	private static final float BED_EXTRA_HUNGER = HUNGER_PER_TICK * 20.0F;

	// ===== 状态（ux.java:2-9） =====
	private int satiation;
	private int nutrition;
	private float hunger;
	private float hungerForNutritionOnly;
	private float healProgress;
	private float starveProgress;
	private float globalHungerRate = 1.0F;

	/**
	 * 玩家上下文：把 MITE 引擎需要的「玩家状态」抽象出来，由服务端实现。
	 * 方法名后面的注释指向 MITE 反编译出处。
	 */
	public interface Context {
		/** 经验等级，用于营养上限公式 ux.java:188。 */
		int experienceLevel();

		/** 是否处于创造/旁观等不参与生存结算的状态（ux.java:34,40）。 */
		boolean inactive();

		/** 生命值是否<=0（ux.java:35 的 {@code aN()<=0}）。 */
		boolean dead();

		/** 是否在创造模式（ux.java:40,336）。 */
		boolean creative();

		/** 是否躺在床上（ux.java:56,75）。 */
		boolean inBed();

		/** 是否在服务器 hit list 上（ux.java:56）。 */
		boolean onHitList();

		/** 营养不良（ux.java:74）。 */
		boolean malnourished();

		/** 自然回血游戏规则是否开启（ux.java:78）。 */
		boolean naturalRegenerationGamerule();

		/** 是否满足回血条件（ux.java:78 的 {@code bJ()}）。 */
		boolean canRegenerate();

		/** 再生附魔倍率 1+等级*0.5（aaw.java:389）。 */
		float regenerationModifier();

		/** 雨天/泡水/营养不良的饥饿倍率（jv.java:1725）。 */
		float hungerMultiplier();

		/** 当前生命值（ux.java:64 starving 判定用）。 */
		float health();

		/** 难度序号（ux.java:64 的 {@code q.r>=3/2}）。 */
		int difficultyOrdinal();

		/** 回血 1 点（ux.java:81 {@code f(1.0F)}）。 */
		void heal(float amount);

		/** 饥饿伤害（ux.java:65 attackEntityFrom(Damage(starve,1))）。 */
		void starveDamage(float amount);
	}

	public MiteFoodStats() {
		this.satiation = NUTRITION_BASE;
		this.nutrition = NUTRITION_BASE;
	}

	// ===== 上限 / 存取（ux.java:110-189） =====
	private int syncedNutritionLimit = NUTRITION_BASE;

	public void setSyncedNutritionLimit(int limit) { this.syncedNutritionLimit = limit; }
	public int syncedNutritionLimit() { return this.syncedNutritionLimit; }

	/** Client prediction consumes the server value; the server uses the one visible level field. */
	public static int nutritionLimitForPlayer(net.minecraft.world.entity.player.Player player) {
		if (player.level().isClientSide() && player.getFoodData() instanceof MiteFoodData data) {
			return data.mite$stats().syncedNutritionLimit();
		}
		return nutritionLimitFor(player.experienceLevel);
	}

	/**
	 * 营养上限：{@code clamp(6 + 等级/5*2, 6, 20)}（ux.java:188）。
	 * 注意整数除法：等级/5。
	 */
	public static int nutritionLimitFor(int experienceLevel) {
		int v = NUTRITION_BASE + experienceLevel / 5 * 2;
		return Math.max(Math.min(v, NUTRITION_MAX), NUTRITION_BASE);
	}

	private int getNutritionLimit(int level) {
		return nutritionLimitFor(level);
	}

	public int satiationLimit(Context ctx) {
		return nutritionLimitFor(ctx.experienceLevel());
	}

	public int nutritionLimit(Context ctx) {
		return nutritionLimitFor(ctx.experienceLevel());
	}

	public int satiation() {
		return this.satiation;
	}

	public int nutrition() {
		return this.nutrition;
	}

	public float hunger() {
		return this.hunger;
	}

	public float hungerForNutritionOnly() {
		return this.hungerForNutritionOnly;
	}

	public float healProgress() {
		return this.healProgress;
	}

	public float starveProgress() {
		return this.starveProgress;
	}

	public float globalHungerRate() {
		return this.globalHungerRate;
	}

	/**
	 * canonical {@code ux.java:13}（构造器）：新玩家 {@code satiation = nutrition = getNutritionLimit()}，
	 * {@code hunger/heal_progress/starve_progress} 归零、{@code global_hunger_rate = 1.0}。
	 *
	 * <p>死亡重生在 R196 走「**新建** {@code jv}（内含新 {@code ux}）→ 只复制
	 * protein/essential_fats/phytonutrients/insulin_resistance（{@code hn.java:302-306}）」，
	 * satiation/nutrition **不复制**（保持新玩家的满上限）。端口此前 {@code restoreFrom} 直接
	 * {@link #copyFrom} 全部 6 个字段 ⇒ 死亡后保留死前的饱食/营养（含饥饿态），与 canonical 冲突
	 * （审计 01-P1「死亡重生营养复制」）。
	 */
	public void resetForRespawn() {
		int limit = this.syncedNutritionLimit;
		this.satiation = limit;
		this.nutrition = limit;
		this.hunger = 0.0F;
		this.hungerForNutritionOnly = 0.0F;
		this.healProgress = 0.0F;
		this.starveProgress = 0.0F;
		this.globalHungerRate = 1.0F;
	}

	/** uf.a(uf,boolean):2015-2021，非死亡完整复制保留整个ux状态。 */
	public void copyFrom(MiteFoodStats source) {
		this.satiation = source.satiation;
		this.nutrition = source.nutrition;
		this.hunger = source.hunger;
		this.hungerForNutritionOnly = source.hungerForNutritionOnly;
		this.healProgress = source.healProgress;
		this.starveProgress = source.starveProgress;
		this.globalHungerRate = source.globalHungerRate;
	}

	public void setGlobalHungerRate(float rate) {
		this.globalHungerRate = rate;
	}

	public void setSatiation(int value, boolean checkLimit, Context ctx) {
		this.satiation = checkLimit ? Math.min(value, this.satiationLimit(ctx)) : value;
	}

	public int addSatiation(int value, Context ctx) {
		this.setSatiation(this.satiation + value, true, ctx);
		return this.satiation;
	}

	public void setNutrition(int value, boolean checkLimit, Context ctx) {
		this.nutrition = checkLimit ? Math.min(value, this.nutritionLimit(ctx)) : value;
	}

	public int addNutrition(int value, Context ctx) {
		this.setNutrition(this.nutrition + value, true, ctx);
		return this.nutrition;
	}

	/** 用给定上限加饱食（进食时用，避免依赖 Context）。 */
	public int addSatiation(int value, int limit) {
		this.satiation = Math.min(this.satiation + value, limit);
		return this.satiation;
	}

	/** 用给定上限加营养。 */
	public int addNutrition(int value, int limit) {
		this.nutrition = Math.min(this.nutrition + value, limit);
		return this.nutrition;
	}

	/**
	 * 能否进食（uf.java:1916 canIngest）。
	 * 规则：营养不良时优先补对应营养；饱食未满可吃；饱食满时只加饱食的食物不能再吃；
	 * 只加营养的食物需营养未满。
	 */
	public static boolean canIngest(
			MiteFoodStats stats,
			boolean canEatAndDrink,
			int satiation, int nutrition, int sugar, boolean protein, boolean phytonutrients,
			boolean malnourishedProtein, boolean malnourishedPhytonutrients,
			int satiationLimit, int nutritionLimit
	) {
		// uf.java:1903/1917：进食/饮用前先过 canEatAndDrink()（uf.java:1852-1854）：
		//   isInsideOfMaterial(akc.h=water) && !aA() ? false : !hasPotion(ni.k=confusion)
		// uf 继承 of.aA()=false，故对玩家等价于「眼在水中 或 反胃(confusion) 时不可进食/饮用」。
		if (!canEatAndDrink) {
			return false;
		}

		if (satiation == 0 && nutrition == 0 && sugar == 0) {
			return true;
		}

		if (malnourishedProtein && protein) {
			return true;
		}

		if (malnourishedPhytonutrients && phytonutrients) {
			return true;
		}

		if (stats.satiation() < satiationLimit) {
			if (satiation > 0) {
				return true;
			}

			if (stats.nutrition() >= nutritionLimit) {
				return false;
			}
		} else if (satiation > 0 && stats.nutrition() > 0) {
			return false;
		}

		return nutrition > 0 && stats.nutrition() < nutritionLimit;
	}

	/** 直接把 hunger 设为某值（ux.java:149 setHungerServerSide）。 */
	public void setHunger(float value) {
		this.hunger = value;
	}

	public void setHealProgress(float value) {
		this.healProgress = value;
	}

	public void setStarveProgress(float value) {
		this.starveProgress = value;
	}

	public void setHungerForNutritionOnly(float value) {
		this.hungerForNutritionOnly = value;
	}

	/**
	 * 服务端加饥饿（ux.java:137/118）。受 globalHungerRate 影响，上限 40。
	 * 注意 MITE 在网络同步时会把 hunger 清零并在客户端展示，这里由上层负责同步。
	 */
	public void addHunger(float amount) {
		float v = amount * this.globalHungerRate;
		this.hunger = Math.min(this.hunger + v, MAX_HUNGER);
	}

	/** 饥饿（satiation==0，uf.java:1882）。 */
	public boolean isHungry() {
		return this.satiation == 0;
	}

	/** 体力耗尽（satiation+nutrition==0，uf.java:1890）。 */
	public boolean hasFoodEnergy() {
		return this.satiation + this.nutrition != 0;
	}

	// ===== 每 tick 主逻辑（ux.java:33-88） =====
	public void tick(Context ctx) {
		if (ctx.inactive() || ctx.dead()) {
			return;
		}

		// 营养/胰岛素 每 tick 递减（jv.java:335/351）——由玩家数据层执行，这里只负责饥饿结算。
		float hungerFactor = ctx.hungerMultiplier();
		if (!ctx.creative()) this.addHunger(HUNGER_PER_TICK * hungerFactor);

		if (!ctx.creative()) {
			this.hungerForNutritionOnly += HUNGER_PER_TICK * HUNGER_FOR_NUTRITION_FRACTION;
		}

		// 消耗食物单位（ux.java:44-54）
		if (this.hunger >= HUNGER_PER_FOOD_UNIT) {
			this.hunger -= HUNGER_PER_FOOD_UNIT;
			if (this.satiation > 0 || this.nutrition > 0) {
				if (this.satiation >= 1
						&& (!(this.hungerForNutritionOnly + 0.001F >= HUNGER_PER_FOOD_UNIT) || this.nutrition <= 0)) {
					this.satiation--;
				} else {
					this.nutrition--;
					this.hungerForNutritionOnly = 0.0F;
				}
			}
		}

		// 床上且被通缉：额外饥饿（ux.java:56）
		if (!ctx.creative() && ctx.inBed() && ctx.onHitList()) {
			this.addHunger(BED_EXTRA_HUNGER);
		}

		if (this.nutrition == 0) { // uf.isStarving:1886-1887，不能把负存档值改为饥饿
			// 饥饿伤害（ux.java:60-70）
			this.healProgress = 0.0F;
			this.starveProgress += STARVE_PROGRESS_PER_TICK;
			if (this.starveProgress >= 1.0F) {
				if (ctx.health() > 10.0F
						|| ctx.difficultyOrdinal() >= 3
						|| (ctx.health() > 1.0F && ctx.difficultyOrdinal() >= 2)) {
					ctx.starveDamage(1.0F);
				}
				this.starveProgress--;
				this.hungerForNutritionOnly = 0.0F;
			}
		} else {
			// 回血进度（ux.java:71-84）
			this.healProgress += (HEAL_BASE + this.nutrition * HEAL_PER_NUTRITION)
					* (ctx.malnourished() ? MALNOURISHED_HEAL_MULTIPLIER : 1.0F)
					* (ctx.inBed() ? BED_HEAL_MULTIPLIER : 1.0F)
					* ctx.regenerationModifier();
			this.starveProgress = 0.0F;

			if (!ctx.naturalRegenerationGamerule() || !ctx.canRegenerate()) {
				this.healProgress = 0.0F;
			} else if (this.healProgress >= 1.0F) {
				ctx.heal(1.0F);
				if (!ctx.creative()) this.addHunger(1.0F); // ux.addHunger能力门，不跳过回血结算
				this.healProgress--;
			}
		}
	}

	// ===== NBT 键名（ux.java:101-108） =====
	public static final String NBT_FULLNESS = "fullness";
	public static final String NBT_NUTRITION = "nutrition";
	public static final String NBT_HEAL_PROGRESS = "heal_progress";
	public static final String NBT_STARVE_PROGRESS = "starve_progress";
	public static final String NBT_HUNGER = "hunger";
	public static final String NBT_HUNGER_FOR_NUTRITION_ONLY = "hunger_for_nutrition_only";
}
