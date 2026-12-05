package com.mite.mixin;

import com.mite.content.MiteEntities;
import com.mite.content.MiteMobArmor;
import com.mite.content.MitePortalContract;
import com.mite.content.MiteSkeletonTypeHolder;
import com.mite.content.MiteSpawnBonus;

import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 蜘蛛出生链（{@code EntitySpider.a(oi):23-46}）整链重写，对齐骷髅坐骑与药水效果。
 *
 * <p><b>待主窗注册</b>：需在 {@code mite-mod/src/main/resources/mite.mixins.json} 的 {@code mixins} 数组里加入
 * {@code "R196SpiderSpawnMixin"}。未注册时行为等价于现状（宿主 {@code Spider.finalizeSpawn}）。
 *
 * <p>canonical（{@code reference/MITE-R196-verified-src/tt.java}）：
 *
 * <pre>
 * :24   super.a(data)                                              // og:1116-1119 = 出生加成唯一入口
 * :25   if (q.s.nextInt(100) == 0) {                              // 世界随机，1 次，无条件
 * :26-27    tr var2 = getMountedSkeleton(); q.d(var2); var2.a(this);
 *       }
 * :29   if (data == null) {
 * :30      data = new tu();
 * :31      if (q.r &gt; 2 &amp;&amp; q.s.nextFloat() &lt; 0.1F * q.b(u, v, w)) ((tu)data).a(q.s);
 *       }
 * :37-41 if (data instanceof tu) { int var4 = tu.a; if (var4 &gt; 0 &amp;&amp; ni.a[var4] != null) this.c(new nj(var4, Integer.MAX_VALUE)); }
 * </pre>
 *
 * <p><b>随机消耗顺序（逐次记录，逐条对应上面行号）</b>：
 * <ol>
 *   <li><b>实体 RNG</b> 1 次：{@code nextGaussian()}（{@code tt:24} 的 {@code super.a}，走唯一入口
 *       {@link MiteSpawnBonus#applyR196(net.minecraft.world.entity.Mob)}）；</li>
 *   <li><b>世界 RNG</b> 1 次：{@code nextInt(100)}（{@code tt:25}）；</li>
 *   <li><b>重掷循环内</b>（{@code tt:11-20}，每轮一只候选坐骑）：候选骷髅自己的 {@code finalizeSpawn(null)} 链
 *       ——其中 <b>实体 RNG</b> 抽 {@code nextGaussian()}（候选自己的 {@code og:1116-1119}，同样走
 *       {@code MiteSpawnBonus}），另有候选类型/装备链的抽取；循环条件 {@code bV() != 0}（类型非 0 即整轮重来）；</li>
 *   <li><b>世界 RNG</b> 1 次：{@code nextFloat()}（{@code tt:31}，仅当 {@code data == null} 且难度 HARD）；</li>
 *   <li><b>世界 RNG</b> 1 次：{@code nextInt(4)}（{@code tu.a:11-19}，仅当上一行命中）；</li>
 *   <li>其余无随机。</li>
 * </ol>
 * 注意：{@code tt:31} 的 {@code nextFloat()} 在 {@code q.r > 2} 为假时**不抽**（短路），因此非 HARD 难度下
 * 世界随机只被 {@code nextInt(100)} 消耗 1 次。
 *
 * <p>与 26.3 宿主的四处差异（宿主 {@code Spider.finalizeSpawn:146-175}）：
 * <ul>
 *   <li>{@code :151-158} 坐骑只尝试**一次**且强制 {@code EntityTypes.SKELETON}：canonical 是
 *       {@code do { 生成候选; 若 bV() != 0 重来 } while}，且 {@code q.isUnderworld()} 时用
 *       {@code EntityLongdead}（端口 {@code MiteEntities.LONGDEAD}）；</li>
 *   <li>{@code :162} 概率标量用 {@code difficulty.getSpecialMultiplier()}：canonical 用
 *       {@code q.b(u,v,w)} = 区块 tension（{@link MiteMobArmor#tension}）；</li>
 *   <li>{@code :207-218} 效果抽取界是 {@code nextInt(5)}（含 invisibility）：canonical {@code nextInt(4)}
 *       ⇒ 0-1 speed、2 strength、3 regeneration，invisibility **永不出现**；</li>
 *   <li>{@code :170} 时长用 {@code -1}（无限）：canonical {@code nj(var4, Integer.MAX_VALUE)} 是**极大有限值**
 *       ⇒ 本类写 {@code Integer.MAX_VALUE}，与 R196 一同逐 tick 递减。</li>
 * </ul>
 */
@Mixin(Spider.class)
public abstract class R196SpiderSpawnMixin {
	/** canonical 的 do-while 无上界；端口在「类型恒 1」的配置（宿主 nether 维度）下会死循环 ⇒ 见下方说明。 */
	@Unique private static final int MITE_R196_MOUNT_MAX_ATTEMPTS = 64;

	/** canonical {@code nj(var4, Integer.MAX_VALUE)}：极大有限时长（不是 {@code -1} 的无限哨兵）。 */
	@Unique private static final int MITE_R196_EFFECT_DURATION_TICKS = Integer.MAX_VALUE;

	@Inject(method = "finalizeSpawn", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalSpiderSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, SpawnGroupData groupData,
			CallbackInfoReturnable<SpawnGroupData> cir) {
		Spider self = (Spider) (Object) this;
		RandomSource worldRandom = level.getRandom(); // canonical q.s

		// tt:24 = super.a(data) = og:1116-1119（EntityMob 出生加成），唯一入口。
		MiteSpawnBonus.applyR196(self);

		// R196 special arachnids are siblings of tt, not ordinary spiders.
		if (self.getClass() != Spider.class) {
			cir.setReturnValue(groupData);
			return;
		}


		// tt:25-27
		if (worldRandom.nextInt(100) == 0) {
			Skeleton mount = this.mite$canonicalMountedSkeleton(level, difficulty, reason);
			if (mount != null) {
				// 宿主自身（Spider.java:156）同样不显式加入世界，乘客挂载由 startRiding 承担。
				mount.startRiding(self, false, false);
			}
		}

		// tt:29-34
		SpawnGroupData result = groupData;
		if (result == null) {
			result = new Spider.SpiderEffectsGroupData();
			if (level.getDifficulty() == Difficulty.HARD // canonical q.r > 2
					&& worldRandom.nextFloat() < 0.1F * MiteMobArmor.tension(self)) { // canonical q.b(u,v,w)
				((Spider.SpiderEffectsGroupData) result).effect = mite$canonicalSpiderEffect(worldRandom.nextInt(4));
			}
		}

		// tt:37-41
		if (result instanceof Spider.SpiderEffectsGroupData spiderEffects && spiderEffects.effect != null) {
			self.addEffect(new MobEffectInstance(spiderEffects.effect, MITE_R196_EFFECT_DURATION_TICKS));
		}

		cir.setReturnValue(result);
	}

	/**
	 * canonical {@code tt:11-20} {@code getMountedSkeleton()}：{@code do { 造候选; 定位; finalizeSpawn(null); }
	 * while (候选.bV() != 0)}，即**类型不为 0 就整轮重来**（类型 0 = 普通骷髅，1/2 = 领主/守卫形态）。
	 *
	 * <p>端口类型载体 = {@link MiteSkeletonTypeHolder}（{@code R196SkeletonTypeMixin} 挂在 {@code Mob} 上，
	 * 值由装备链在 {@code populateDefaultEquipmentSlots} 里落）。
	 *
	 * <p>上界说明：canonical 的 {@code do-while} 无上界，靠「类型 0 概率 ≥ 0.5」必然终止；端口在
	 * {@code dimension == Level.NETHER} 时装备链会**恒**给类型 1（该映射属骷髅链 owner，不在本类范围），
	 * 因此本循环加上界 64 轮并在耗尽时返回 {@code null}（= 本次不生成坐骑），避免服务端 tick 死循环。
	 * 该分支只在上述「恒为类型 1」的病态配置下可达（正常概率下 20 轮不出的概率约 1e-6 量级以下）。
	 */
	@Unique
	private Skeleton mite$canonicalMountedSkeleton(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason) {
		Spider self = (Spider) (Object) this;
		boolean underworld = self.level().dimension().equals(MitePortalContract.UNDERWORLD_KEY); // canonical q.isUnderworld()

		for (int attempt = 0; attempt < MITE_R196_MOUNT_MAX_ATTEMPTS; attempt++) {
			Skeleton candidate = underworld
					? MiteEntities.LONGDEAD.create(self.level(), EntitySpawnReason.JOCKEY) // canonical new EntityLongdead(q)
					: EntityTypes.SKELETON.create(self.level(), EntitySpawnReason.JOCKEY); // canonical new tr(q)

			if (candidate == null) {
				return null; // 26.3 的 create() 在 PEACEFUL 下返回 null；R196 无此门，但和平难度本就无敌对刷怪。
			}

			// canonical var2.b(u, v, w, A, 0.0F)
			candidate.snapTo(self.getX(), self.getY(), self.getZ(), self.getYRot(), 0.0F);
			// canonical var2.a((oi)null)：现代 create() 不触发 finalizeSpawn，必须显式补调。
			candidate.finalizeSpawn(level, difficulty, reason, null);

			if (((MiteSkeletonTypeHolder) candidate).mite$getSkeletonType() == 0) {
				return candidate;
			}
		}

		return null;
	}

	/** canonical {@code tu.a(Random):11-19} 的映射，但抽取界为 {@code nextInt(4)}（0-1 speed、2 strength、3 regeneration）。 */
	@Unique
	private static Holder<MobEffect> mite$canonicalSpiderEffect(int selection) {
		if (selection <= 1) {
			return MobEffects.SPEED;      // ni.c
		}

		if (selection <= 2) {
			return MobEffects.STRENGTH;   // ni.g
		}

		return MobEffects.REGENERATION;   // ni.l（selection == 3；canonical 的 <=4 分支不可达）
	}
}
