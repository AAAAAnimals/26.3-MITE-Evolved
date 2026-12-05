package com.mite.content;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * MITE 土元素（R130）。出处：{@code EntityEarthElemental}（{@code extends EntityAnimalWatcher}）。
 *
 * <ul>
 *   <li>{@code az():38-44}：followRange 20、movementSpeed 0.2、attackDamage 12、maxHealth 30；</li>
 *   <li>{@code getCanSpawnHere:99-101} + {@code isValidBlock:94-96}：脚下须石/黑曜石/地狱岩/末地石；</li>
 *   <li>{@code type}/{@code heat}（持久化 {@code :65-77}）与岩浆转换：{@code setTypeForBlock:118-123}、
 *       {@code isMagma:125-127}（{@code heat >= 100}）、{@code convertToMagma:170-181}（{@code heat = 1000}）、
 *       {@code convertToNormal:183-192}（{@code heat = 0}）、雷电（{@code a(sp):194-202}）、
 *       {@code c():204-260}（水 → 转回；熔岩/火 → +1/刻至 100 转岩浆；否则按 1 + 降水 + 冰冻降温；
 *       岩浆遇水 {@code random.fizz}，间隔 {@code rand.nextInt(7)+2}）；</li>
 *   <li>{@code s():293-297} + {@code dropFewItems:299-302}：掉 1 个自身方块（石 → 圆石 {@code aqz.B}）；</li>
 *   <li>{@code bv():310-312} = 1；{@code healsWithTime():315-317} + {@code of.c():2034-2037}：每 1000 tick 回复 10% 生命。</li>
 * </ul>
 *
 * <p><b>已接</b>：{@code type}/{@code heat} 状态机（**spawn 期加热判据 `a(oi):103-107`**：脚部为岩浆，
 * 或**黏土傀儡**脚部为火；入水转回、熔岩/着火加热、降温计数、岩浆遇水
 * {@code random.fizz}）、雷电转岩浆、岩浆近战点火（{@code :274-287}）、目标档位（{@code :29-30}：玩家 + 村民，
 * 档位 2 / chance 0）、掉落/XP/组大小/时间治疗、**岩浆/熄火 FX**（{@code :174}/{@code :178} smoke +
 * {@code :189} quench ⇒ {@link MiteEntityFX#smoke}/{@link MiteEntityFX#steamWithHiss}）、不溺水
 * （{@code breathesAir():339-342} = false）、**不被流体推动**（{@code ax():334-337} = false ⇒
 * {@code isPushedByFluid() = false}，定名见该覆写处 javadoc）。
 *
 * <p>R196 type stores its block id and MAGMA_BIT and drives both persistence and synchronized rendering.
 * The spawn adapter runs species light/ground gates before the common og space gate. Modern goal and
 * damage-result adapters still need full semantic comparison; source changes have not been compiled or game-tested.
 */
public class MiteEarthElemental extends IronGolem implements MiteHealsWithTime, MiteDigger {
	/** AI-M05：EntityEarthElemental extends EntityAnimalWatcher（懒建：registerGoals 在 super ctor 中先于字段初始化）。 */
	private MiteAnimalWatcher mite$watcherState;

	@Override
	public MiteAnimalWatcher mite$watcher() {
		if (this.mite$watcherState == null) {
			this.mite$watcherState = new MiteAnimalWatcher(this);
		}

		return this.mite$watcherState;
	}

	/** EntityAnimalWatcher.isDiggingEnabled:20-22（土元素未覆写 ⇒ 基类实现：!isHoldingItemThatPreventsDigging）。 */
	@Override
	public boolean mite$isDiggingEnabled() {
		return !this.mite$watcher().isHoldingItemThatPreventsDigging();
	}

	/** R196 EntityEarthElemental.getBlockHarvestLevel:55-57 = getBlock().getMinHarvestLevel(0)。 */
	public int getBlockHarvestLevel() {
		return MiteBlockLevels.minLevel(this.getBlock().defaultBlockState());
	}

	/** EntityAnimalWatcher.l_():285-299 先于 super.l_()。 */
	@Override
	public void tick() {
		if (!this.level().isClientSide()) {
			this.mite$watcher().entityTick();
		}

		super.tick();
	}

	/** R196 {@code EntityEarthElemental:2} MAGMA_BIT。 */
	private static final int MAGMA_BIT = 256;

	/**
	 * R196 {@code EntityEarthElemental:14,62,109-116}：{@code data_object_id_type} 是**同步**的 short，
	 * 客户端 {@code getType()} 读它、{@code RenderEarthElemental.getTextures:45-72} 依它选贴图。
	 *
	 * <p>沿用字段名但同步完整 canonical signed short type（宿主 INT 承载 short 转换值），不是贴图槽。
	 * 客户端贴图由完整值映射十槽，未知值固定槽7；岩浆状态独立读取 bit256，
	 * 不从奇偶槽反推。服务端 heat 判定保持 canonical 语义。
	 */
	private static final EntityDataAccessor<Integer> DATA_RENDER_TYPE =
			SynchedEntityData.defineId(MiteEarthElemental.class, EntityDataSerializers.INT);

	/** R196 {@code getBlock() = aqz.getBlock(type & 0xFF)}：石/黑曜石/地狱岩/末地石（`aqz.y/au/bg/bO`）。 */
	private static final Block[] TYPE_BLOCKS = { Blocks.STONE, Blocks.OBSIDIAN, Blocks.NETHERRACK, Blocks.END_STONE };

	/** R196 完整 type：原始方块 id 加 MAGMA_BIT，可持久化任意 short。 */
	private int canonicalType; // R196 block id plus MAGMA_BIT; independent from heat.
	/** R196 {@code heat}（0..1000）。 */
	private int heat;
	private int ticksUntilNextFizz;

	public MiteEarthElemental(EntityType<? extends IronGolem> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196 getExperienceValue():5 × 3
		// AI-M04：canonical EntityEarthElemental.java:19 `this.k().b(true)`（rf.java:30-32 → k：可穿关闭木门）。
		MiteNavigatorFlags.of(this).install().setCanPathThroughClosedWoodenDoors(true);
	}

	@Override
	public EntityType<? extends IronGolem> getType() {
		return MiteEntities.EARTH_ELEMENTAL;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_RENDER_TYPE, 0);
	}

	/**
	 * R196 {@code RenderEarthElemental.getTextures:45-72} 的槽位（0..9），客户端渲染器消费。
	 *
	 * <p>映射逐条对齐：STONE 0/1、OBSIDIAN 2/3、NETHERRACK 4/5、END_STONE 6/7（`_NORMAL` 偶数、
	 * `_MAGMA` 奇数），黏土 {@code CLAY_NORMAL}=8 / {@code CLAY_HARDENED}=9。
	 */
	public int getRenderTypeIndex() {
		return this.mite$computeRenderTypeIndex();
	}

	/** 服务端：同步 canonical 完整 signed short type（同值不置脏），不传槽或 heat。 */
	private void mite$syncRenderType() {
		if (!this.level().isClientSide()) {
			this.entityData.set(DATA_RENDER_TYPE, (int) (short) this.canonicalType);
		}
	}

	private int mite$computeRenderTypeIndex() {
		// RenderEarthElemental:45-71 compares the complete saved type, not block bits or heat.
		return switch (this.level().isClientSide() ? this.entityData.get(DATA_RENDER_TYPE) : this.canonicalType) {
			case 1 -> 0;
			case 257 -> 1;
			case 49 -> 2;
			case 305 -> 3;
			case 87 -> 4;
			case 343 -> 5;
			case 121 -> 6;
			case 377 -> 7;
			case 82 -> 8;
			case 172 -> 9;
			default -> 7;
		};
	}

	/** R196 {@code bv():310-312} = 1。 */
	@Override
	public int getMaxSpawnClusterSize() {
		return 1;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putShort("type", (short) this.canonicalType);
		output.putShort("heat", (short) this.heat);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		int type = input.getShortOr("type", (short) 0);
		this.canonicalType = type;
		this.heat = input.getShortOr("heat", (short) 0);
		this.mite$syncRenderType();
	}

	/** R196 {@code getBlock() = aqz.getBlock(type & 0xFF)}。 */
	public Block getBlock() {
		return switch (this.canonicalType & 255) {
			case 1 -> Blocks.STONE;
			case 49 -> Blocks.OBSIDIAN;
			case 87 -> Blocks.NETHERRACK;
			case 121 -> Blocks.END_STONE;
			case 82 -> Blocks.CLAY;
			case 172 -> Blocks.TERRACOTTA;
			default -> Blocks.AIR;
		};
	}

	/** R196 {@code isMagma():125-127}（服务端 {@code heat >= 100}；客户端读取同步原始 type 的 bit256）。 */
	public boolean isMagma() {
		return this.level().isClientSide() ? (this.entityData.get(DATA_RENDER_TYPE) & MAGMA_BIT) != 0 : this.heat >= 100;
	}

	/** R196 {@code EntityEarthElemental.isClay():129-131} = {@code getClass() == EntityClayGolem.class}。 */
	public boolean isClay() {
		return this.getClass() == MiteClayGolem.class;
	}

	/** R196 {@code EntityEarthElemental.isHardenedClay():137-143}（服务端 {@code heat >= 100}）。 */
	public boolean isHardenedClay() {
		return this.isClay() && ((!this.level().isClientSide() && this.heat >= 100)
				|| (this.level().isClientSide() ? this.entityData.get(DATA_RENDER_TYPE) == 172 : this.canonicalType == 172));
	}

	/** R196 {@code EntityEarthElemental.isNormalClay():133-135}。 */
	public boolean isNormalClay() {
		return this.isClay() && !this.isHardenedClay();
	}

	/**
	 * R196 {@code EntityEarthElemental.breathesAir():339-342} = <b>false</b>（不需要空气 ⇒ 水中不溺水；
	 * {@code of:148-150} 基类语义 + {@code of:171-174} 溺水门）。
	 * <p>端口承载 = 现代 {@code canBreatheUnderwater}（{@code LivingEntity} 取其反作溺水门），
	 * 与 {@code MiteGelatinousCube}（canonical {@code EntityCubic.breathesAir():451-454} = false）同口径。
	 */
	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	/**
	 * R196 {@code EntityEarthElemental.ax():334-337} = <b>false</b>（不被流体推动 —— 土元素在水流/岩浆流中
	 * 不被推挤）。
	 * <p><b>定名证据</b>：`abw:2923-2944`（`handleMaterialAcceleration`）以 `par3Entity.ax()` 作
	 * `is_pushed_by_material` 门；`uf:2091 ax() = !this.bG.b`（= 玩家「非飞行」）与 vanilla
	 * `EntityPlayer.isPushedByWater()` 同式 ⇒ {@code ax()} ≡ 现代 {@code Entity.isPushedByFluid()}
	 * （`mc-26.3-src Entity.java:3396` 默认 {@code true}；`Player.java:1677` / `AgeableWaterCreature.java:57` 均为覆写点）。
	 */
	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	/**
	 * R196 {@code ae}（{@code nn.I():1388-1407}）：盒**下扩 0.4**（高度&lt;0.4 时各缩 height/2）、各轴再收
	 * {@code 0.001} 后逐格查**水方块材质**（{@code akc.h}）。现代 {@code Entity.isInWater()} 只把盒收
	 * {@code 0.001} 并用「液面 &gt; minY」判定，浅水/贴边水的结论与 R196 不同，故按 canonical 盒重算。
	 * <p>canonical 那次查询带 {@code par3Entity.ax()} 推流门，而本类 {@code ax() = false}（{@link #isPushedByFluid()}）
	 * ⇒ 传 {@code push = false}，既复现 canonical 的 in-water 位、又不额外推流。
	 */
	@Override
	public boolean isInWater() {
		return MiteFluidQuery.scanWater(MiteFluidQuery.skewedWaterBox(this), this, this.level(), false);
	}

	/** R196 {@code setTypeForBlock:118-123}。 */
	public void setTypeForBlock(Block block) {
		this.setTypeForBlock(block, false);
	}

	protected void setTypeForBlock(Block block, boolean heated) {
		this.canonicalType = block == Blocks.END_STONE ? 121 : block == Blocks.NETHERRACK ? 87 : block == Blocks.OBSIDIAN ? 49 : 1;
		if (heated) this.convertToMagma();
		this.mite$syncRenderType();
	}

	protected void setCanonicalType(int type) {
		this.canonicalType = type;
		this.mite$syncRenderType();
	}

	/**
	 * R196 {@code convertToMagma():170-181}：{@code heat = 1000}，且**类型位真正变化**时
	 * {@code entityFX(EnumEntityFX.smoke)}（`:174` 黏土分支 / `:178` 非黏土分支）。
	 * <p>端口 magma 位由 {@code heat >= 100} 派生 ⇒ 「变化」= 转换前非岩浆态（黏土 = 非硬化黏土）。
	 */
	public void convertToMagma() {
		int newType = this.isClay() ? 172 : this.canonicalType | MAGMA_BIT;
		boolean typeChanged = this.canonicalType != newType;
		this.heat = 1000;
		this.canonicalType = newType;

		if (typeChanged && this.level() instanceof ServerLevel level) {
			MiteEntityFX.smoke(level, this);   // canonical :174 / :178 → nn.spawnLargeSmokeParticles(10)
		}

		this.mite$syncRenderType();
	}

	/**
	 * R196 {@code convertToNormal(boolean):183-192}：{@code heat = 0}，且**类型位真正变化且 {@code steam}** 时
	 * {@code causeQuenchEffect()}（`:188-190` → {@code nn:1231-1233} = {@code EnumEntityFX.steam_with_hiss}）。
	 * <p>canonical 黏土分支只登记错误、**不发 FX**（`:185-186`）⇒ 仅非黏土参与。
	 */
	public void convertToNormal(boolean steam) {
		boolean typeChanged = !this.isClay() && (this.canonicalType & MAGMA_BIT) != 0;
		this.heat = 0;
		if (!this.isClay()) this.canonicalType &= ~MAGMA_BIT;

		if (typeChanged && steam && this.level() instanceof ServerLevel level) {
			MiteEntityFX.steamWithHiss(level, this);   // canonical :189 causeQuenchEffect()
		}

		this.mite$syncRenderType();
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, SpawnGroupData data) {
		// R196 a(oi):103-107：依**脚下方块**定类型（`getBlockBelow()` = `y-1`，`of:2668-2670`）；
		// 加热判据 = **脚部材质**（`of:2664-2666 getBlockMaterialAtFeet()` = 脚所在方块 `(x, footBlockPosY, z)`，
		// 注意**不是** `y-1`）：`materialAtFeet == akc.i`（`akc:49` = lava）**或**
		// `isClay() && materialAtFeet == akc.o`（`akc:55` = fire —— 仅黏土傀儡在火中直接硬化）。
		boolean lavaAtFeet = level.getFluidState(this.blockPosition()).is(FluidTags.LAVA);   // akc.i lava
		boolean fireAtFeet = level.getBlockState(this.blockPosition()).is(Blocks.FIRE);      // akc.o fire

		this.setTypeForBlock(level.getBlockState(this.blockPosition().below()).getBlock(),
				lavaAtFeet || (this.isClay() && fireAtFeet));

		SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
		this.mite$syncRenderType();
		return result;
	}

	/** R196 {@code a(sp):194-202}（雷电）：非岩浆/非硬化黏土 → 转岩浆；否则 heat 至少 1000。 */
	@Override
	public void thunderHit(ServerLevel level, net.minecraft.world.entity.LightningBolt lightningBolt) {
		super.thunderHit(level, lightningBolt);

		if (!this.isMagma() && !this.isHardenedClay()) {
			this.convertToMagma();
		} else if (this.heat < 1000) {
			this.heat = 1000;
		}
	}

	/** R196 {@code c():204-260}：加热/降温/岩浆遇水。 */
	@Override
	public void aiStep() {
		super.aiStep();

		if (!(this.level() instanceof ServerLevel level)) {
			if (!this.isInWater() && this.isMagma() && this.mite$isInPrecipitation()) {
				// nn.spawnParticles: Gaussian motion precedes three position floats.
				double dx = this.random.nextGaussian() * 0.02F;
				double dy = this.random.nextGaussian() * 0.02F;
				double dz = this.random.nextGaussian() * 0.02F;
				this.level().addParticle(net.minecraft.core.particles.ParticleTypes.POOF,
						this.getX() + this.random.nextFloat() * this.getBbWidth() * 2.0F - this.getBbWidth(),
						this.getY() + this.random.nextFloat() * this.getBbHeight(),
						this.getZ() + this.random.nextFloat() * this.getBbWidth() * 2.0F - this.getBbWidth(), dx, dy, dz);
			}
			return;
		}

		if (this.isInWater()) {
			// R196 c():219-224：入水 → 岩浆转回 + heat 归零。
			if (this.isMagma()) {
				this.convertToNormal(true);
			}

			this.heat = 0;
		} else if (MiteFluidQuery.isInLava(this) || this.isClay() && this.mite$isInEnvironmentalFire()) {
			// R196 c():226-229：熔岩/着火 → +1/刻，达 100 转岩浆。
			// J()(nn:1444-1446) = 盒收 0.1/0.4 后的熔岩方块材质查询（不是现代的 0.001 液面判定）。
			if (this.heat < 1000 && ++this.heat == 100) {
				this.convertToMagma();
			}
		} else if (this.heat > 0) {
			// R196 c():230-260：降温（基 1；降水 +1；生物群系冰冻 +1；脚下/下方冰冻方块各 +1）。
			boolean wasMagma = this.isMagma();
			int cooling = 1;
			net.minecraft.core.BlockPos foot = this.blockPosition();

			if (this.mite$isInPrecipitation()) {
				cooling++;
			}

			if (mite$freezingBiome(level, foot)) {
				cooling++; // abw.isFreezing(x,z) = biome.isFreezing()
			}

			if (mite$freezingBlock(level.getBlockState(foot))) {
				cooling++; // q.g(x,y,z).isFreezing()（akc:670-672 = 雪/冰材质）
			}

			if (mite$freezingBlock(level.getBlockState(foot.below()))) {
				cooling++; // q.g(x,y-1,z).isFreezing()
			}

			this.heat -= cooling;

			if (this.heat < 0) {
				this.heat = 0;
			}

			if (wasMagma && !this.isMagma()) {
				this.convertToNormal(this.mite$isInPrecipitation());
			}
		}

		if (this.isMagma() && this.mite$isInPrecipitation() && --this.ticksUntilNextFizz <= 0) {
			// canonical EntityEarthElemental.java:263 `this.a("random.fizz", 0.7F, 1.6F + (ab.nextFloat()-ab.nextFloat())*0.4F)`
			// ⇒ mite:random.fizz（R196 原包 fizz.ogg ⇒ MiteSounds.RANDOM_FIZZ）；音高用实体随机两次。
			this.playSound(MiteSounds.RANDOM_FIZZ, 0.7F,
					1.6F + (this.random.nextFloat() - this.random.nextFloat()) * 0.4F);
			this.ticksUntilNextFizz = this.random.nextInt(7) + 2;
		}

		this.mite$syncRenderType();
	}

	/** nn:2531-2533 {@code isInPrecipitation()} = {@code abw.isPrecipitatingAt:5300-5302}:
	 * {@code (biome.G > 0.0F || isBloodMoon24HourPeriod()) && isPrecipitating(true) && h(x,z) <= y}.
	 * <p>{@code h(x,z)} is the precipitation-height column ({@code adr:1551-1594}), not the sky
	 * visibility flag: canonical tests only the foot column against that height, so a mob under a
	 * non-precipitation-blocking overhang still counts as precipitating. Snow counts —
	 * {@code isPrecipitatingAt} never consults {@code isFreezing()} (that gate is {@code isInRain}).
	 */
	private boolean mite$isInPrecipitation() {
		var pos = this.blockPosition();
		var biome = MiteBiomeCatalog.find(MiteAgricultureClimate.biomeId(this.level(), pos));
		return biome != null && (biome.rainfall > 0.0F || MiteMoon.isBloodMoon(this.level().getOverworldClockTime(), false))
				&& this.level().getRainLevel(1.0F) > 0.2F
				&& MiteAiWorld.precipitationHeight(this.level(), pos.getX(), pos.getZ()) <= pos.getY();
	}

	/** nn.isInFire:798-802: expanded mantle box, otherwise contracted fire box. */
	private boolean mite$isInEnvironmentalFire() {
		net.minecraft.world.phys.AABB box = this.getBoundingBox();
		boolean underworld = MitePortalContract.UNDERWORLD_KEY.equals(this.level().dimension());
		boolean mantleBand = underworld && box.minY <= 3.0
				|| this.level().dimension().equals(Level.NETHER) && (box.minY <= 1.0 || box.maxY >= 123.0);
		if (mantleBand && this.mite$containsFireBlock(box.inflate(0.001), true)) return true;
		return this.mite$containsFireBlock(box.deflate(0.001), false);
	}

	private boolean mite$containsFireBlock(net.minecraft.world.phys.AABB box, boolean mantle) {
		for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.ceil(box.maxX) - 1; x++)
			for (int y = net.minecraft.util.Mth.floor(box.minY); y <= net.minecraft.util.Mth.ceil(box.maxY) - 1; y++)
				for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.ceil(box.maxZ) - 1; z++) {
					BlockState state = this.level().getBlockState(new net.minecraft.core.BlockPos(x, y, z));
					if (mantle ? state.is(MiteBlocks.MANTLE) || state.is(MiteBlocks.CORE) : state.is(Blocks.FIRE)) return true;
				}
		return false;
	}

	@Override
	protected void playStepSound(net.minecraft.core.BlockPos pos, BlockState state) {
		// EntityAnimalWatcher/og's default step is silent; EarthElemental adds exactly this sound.
		this.playSound(net.minecraft.sounds.SoundEvents.IRON_GOLEM_STEP, 0.25F, 1.0F);
	}

	/**
	 * R196 {@code abw.isFreezing(x,z):3492-3493} = {@code acq.isFreezing():247-249} = {@code biome.F <= 0.15F}
	 * （**基础温度、闭区间**，不含海拔修正）。现代 {@code coldEnoughToSnow(pos, seaLevel)} 既走带海拔的
	 * {@code getTemperature(pos, seaLevel)} 又用严格 {@code < 0.15F}，故改用 {@code getBaseTemperature() <= 0.15F}。
	 */
	private static boolean mite$freezingBiome(ServerLevel level, net.minecraft.core.BlockPos pos) {
		return level.getBiome(pos).value().getBaseTemperature() <= 0.15F;
	}

	/** R196 {@code akc.isFreezing():670-672} = 雪/冰材质（{@code akc.w}=ice、{@code x}=snow、{@code y}=crafted_snow）。 */
	private static boolean mite$freezingBlock(BlockState state) {
		return state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)
				|| state.is(Blocks.FROSTED_ICE) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK);
	}

	/** R196 {@code s():293-297} + {@code dropFewItems:299-302}：掉 1 个自身方块（石 → 圆石）。 */
	@Override
	protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		// EntityEarthElemental overrides few-items; never run iron-golem flowers/nuggets.
		Block block = this.getBlock();
		this.spawnAtLocation(level, new ItemStack(block == Blocks.STONE ? Blocks.COBBLESTONE : block),
				this.getBbHeight() * 0.5F);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		MiteArrowRecovery.dropContainedItems(this, level);
		MiteEquipmentDrops.drop(level, this, source, killedByPlayer);
	}

	/**
	 * R196 {@code attackEntityAsMob:274-287}：命中且目标受负面影响、自身为岩浆且
	 * {@code rand < 0.4F} → 点燃目标 {@code 1 + rand.nextInt(8)} <b>秒</b>。
	 *
	 * <p>点火必须走权威秒入口 {@code Entity.igniteForSeconds(float)}（= canonical
	 * {@code nn.d(int):618-627}）：手写刻数 {@code (1+nextInt(8))*20} 会漏掉 {@code +10} 与
	 * {@code abg.a(nn,int):146-153} 的护甲防火减时（该减时由 W04 的
	 * {@code EntityFireProtectionMixin} 统一挂在 {@code igniteForTicks} 上，见 integration-notes I-010）。
	 * RNG 抽取次数与次序不变：先 {@code nextFloat()} 过 0.4F 门，命中后再 {@code nextInt(8)}。
	 */
	@Override
	public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
		this.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
		ItemStack weapon = this.getWeaponItem();
		DamageSource source = weapon.getDamageSource(this);
		float amount = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
		if (MiteFrenzy.isFrenzied(this)) {
			amount += (float) this.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 0.5F;
		}
		float damage = net.minecraft.world.item.enchantment.EnchantmentHelper.modifyDamage(level, weapon, target, source, amount);
		damage += weapon.getItem().getAttackDamageBonus(target, damage, source);
		var oldMovement = target.getDeltaMovement();
		float oldHealth = target instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : 0.0F;
		int fireAspect = MiteEnchantments.itemLevel(weapon, "minecraft:fire_aspect");
		if (fireAspect > 0) source = MiteDamageImmunity.withFireAspect(source);
		boolean hurt = target.hurtServer(level, source, damage);
		float inflicted = target instanceof net.minecraft.world.entity.LivingEntity living
				? Math.max(0.0F, oldHealth - living.getHealth()) : 0.0F;
		if (hurt) {
			this.causeExtraKnockback(target, this.getKnockback(target, source), oldMovement, source, damage, true);
			MiteMobAttack.beforeThorns(level, this, target, fireAspect);
			net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffects(level, target, source);
			MiteMobAttack.stunAndVampiric(level, this, target, inflicted);
			this.setLastHurtMob(target);
		}

		// EntityEarthElemental.attackEntityAsMob:278-281：result 为 null 或目标已被摧毁 ⇒ 不抽随机数；
		// 仅「负面影响」且岩浆态才 0.4 点燃（与 EntityHellhound:56-60 同一结果对象口径，载体 R196HurtObservation）。
		if (target instanceof net.minecraft.world.entity.LivingEntity living) {
			R196HurtObservation.Observation observation = R196HurtObservation.take(living);
			if (hurt && observation != null && !observation.entityWasDestroyed()
					&& observation.entityWasNegativelyAffected() && this.isMagma()
					&& this.random.nextFloat() < 0.4F) {
				MiteMobAttack.ignite(living, 1 + this.random.nextInt(8)); // nn.d(int):618-627
			}
		}

		return hurt;
	}

	/**
	 * R196 {@code EntityEarthElemental} 目标档位（{@code :28-30}）：
	 * <pre>
	 * this.d.a(1, new qx(this, true));               // 复仇目标（callForHelp）—— 现代基类 HurtByTargetGoal 已承担（档位 2，登记）
	 * this.d.a(2, new qy(this, uf.class, 0, true));  // 玩家：chance 0（无随机门）+ 视线检查
	 * this.d.a(2, new qy(this, ub.class, 0, false)); // 村民（preysUpon:269-272）：chance 0 + 不做视线检查
	 * </pre>
	 * {@code qy:107} 「{@code b > 0 && rand.nextInt(b) != 0 ⇒ skip}」⇒ {@code b = 0} = **每刻判定**
	 * （= 现代 {@code randomInterval 0}）；{@code qy:20 super(creature, par4, par5)} ⇒ par4 = 视线检查（{@code mustSee}）、
	 * par5 = {@code nearbyOnly}（{@code mustReach}）。
	 */
	@Override
	protected void registerGoals() {
		// AI-M05（2026-11-11 修复）：EntityEarthElemental extends EntityAnimalWatcher ⇒
		// EntityAnimalWatcher.java:12 super ctor 先登记 c.a(1, EntityAIWatchAnimal)（先于 EntityEarthElemental.java:20-27）。
		this.goalSelector.addGoal(1, new MiteWatchAnimalGoal(this, this.mite$watcher()));
		this.goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
		// AI-M03：canonical EntityEarthElemental.java:21 `c.a(1, new pj(this))`（破木门/门洞）。
		this.goalSelector.addGoal(1, new MiteBreakWoodenDoorGoal(this));
		this.goalSelector.addGoal(2, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.player.Player.class, 1.0, false));
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.npc.villager.Villager.class, 1.0, true));
		this.goalSelector.addGoal(4, new W07R196GoalSupport.Home(this, 1.0));	// qd（EntityEarthElemental:24）
		this.goalSelector.addGoal(6, new com.mite.content.MiteR196WanderGoal(this, 1.0));
		// AI-M06：canonical EntityEarthElemental.java:26 px(this, uf.class, 8.0F) → R196 px 实现
		this.goalSelector.addGoal(7, new W07R196GoalSupport.LookPlayer(this, 8.0F));
		// AI-M07：canonical EntityEarthElemental.java:28 qx(this, true) → R196 qx 实现
		this.targetSelector.addGoal(1, new W07R196GoalSupport.Retaliate(this, true));
		this.goalSelector.addGoal(7, new com.mite.content.MiteR196LookAroundGoal(this));	// ql:7
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(
				this, net.minecraft.world.entity.player.Player.class, 0, true, false, null));
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(
				this, net.minecraft.world.entity.npc.villager.Villager.class, 0, false, false, null));
	}

	/**
	 * canonical {@code EntityEarthElemental.a(int x, int y, int z):84-87}：
	 * <pre>{@code
	 * @Override
	 * public float a(int x, int y, int z) {
	 *    return 0.0F;
	 * }
	 * }</pre>
	 *
	 * <p>R196 的路径候选权重（{@code rh.c} 里 {@code creature.a(x,y,z)}）对土元素恒为 {@code 0.0F}
	 * —— 所有通过方向/家域门的候选权重相同，{@code rh} 保留<strong>第一个</strong>过门候选
	 * （后续候选 {@code 0 > 0} 为假，不替换）。现代 {@code getWalkTargetValue(BlockPos, LevelReader)}
	 * 是 {@code randomPosition} 权重分支（{@link W07R196GoalSupport#randomPosition} 第三支）的默认来源，
	 * 若不覆写会走现代 path-cost/brightness 语义，破坏 canonical 的 RNG 序列与首过门选择。
	 * 覆写后 qd（{@link W07R196GoalSupport.Home}，档位 4）与 qm（{@link MiteR196WanderGoal}）共用此权重。
	 */
	@Override
	public float getWalkTargetValue(net.minecraft.core.BlockPos pos, net.minecraft.world.level.LevelReader level) {
		return 0.0F;
	}

	/** R196 {@code of.c():2034-2037} + {@code healsWithTime():2009-2011}：已由全局
	 *  {@link com.mite.mixin.R196LivingTimeHealMixin}（LivingEntity.tick TAIL）统一实现，此处不再重复。 */
	@Override
	public void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
	}

	/**
	 * R196 {@code getCanSpawnHere:99-101} + {@code isValidBlock:94-96}：脚下须石/黑曜石/地狱岩/末地石。
	 */
	@Override
	public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level, EntitySpawnReason reason) {
		if (!(level instanceof ServerLevelAccessor server)) return false;
		boolean fromSpawner = reason == EntitySpawnReason.SPAWNER
				|| this.getAttached(MiteAttachments.SPAWNER_ORIGIN) != null;
		return MiteSpawnLight.passesR196SpeciesRules(this, server, true, fromSpawner)
				&& MiteWorldGenSpawning.passesR196MobSpace(this, server);
	}

	/**
	 * R196 {@code EntityEarthElemental.isValidBlock:94-96} 的**多态**入口：石材族 = 石/黑曜石/地狱岩/末地石；
	 * 黏土傀儡覆写为「仅黏土」（{@code EntityClayGolem.isValidBlock:19-21} = {@code aqz.bb}）。
	 *
	 * <p>MOB-AUDIT（2026-10-29，元素/傀儡链 P1-1）：旧实现把石材族判定写死在
	 * {@code MiteSpawnLight.passesR196SpeciesRules:61-71} 里按 {@code instanceof MiteEarthElemental} 命中，
	 * 连 {@code MiteClayGolem} 也被强制要求石基底 ⇒ 黏土上刷不出、石上反而能刷。改为在此按类多态。
	 */
	public boolean acceptsSpawnBlockBelow(Block blockBelow) {
		return blockBelow == Blocks.STONE || blockBelow == Blocks.OBSIDIAN
				|| blockBelow == Blocks.NETHERRACK || blockBelow == Blocks.END_STONE;
	}

	protected boolean isValidBlockBelow(net.minecraft.world.level.LevelAccessor level) {
		BlockState below = level.getBlockState(this.blockPosition().below());

		return this.acceptsSpawnBlockBelow(below.getBlock());
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityEarthElemental.az():38-44：followRange 20、movementSpeed 0.2、attackDamage 12、maxHealth 30。
		return net.minecraft.world.entity.LivingEntity.createLivingAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.2)
				.add(Attributes.ATTACK_DAMAGE, 12.0);
	}

	/** canonical {@code EntityEarthElemental.java:315-317}：土元素**回**血（显式 true）。 */
	@Override
	public boolean mite$healsWithTime() {
		return true;
	}
}
