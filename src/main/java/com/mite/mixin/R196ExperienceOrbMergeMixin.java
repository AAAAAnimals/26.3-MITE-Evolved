package com.mite.mixin;

import com.mite.content.MiteExperienceOrbDrops;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 造经验球时**不消耗世界随机**（canonical {@code aqz.java:1396-1404}、{@code oa.java:12-23}）。
 *
 * <pre>
 * aqz.java:1396-1404  protected void j(abw world, int x, int y, int z, int total) {
 *    while (total &gt; 0) {
 *       int split = oa.a(total);              // oa:235-251 纯阈值表 ⇒ 0 次随机
 *       total -= split;
 *       world.d(new oa(world, x+0.5, y+0.5, z+0.5, split));
 *    }
 * }
 * oa.java:18-22       this.x = (float)(Math.random()*0.2F - 0.1F)*2.0F;   // 全局 Math.random，不是世界随机
 *                     this.y = (float)(Math.random()*0.2)*2.0F;
 *                     this.z = (float)(Math.random()*0.2F - 0.1F)*2.0F;
 * </pre>
 *
 * <p>canonical 里**根本没有经验球合并**：1.6.4 的 {@code EntityXPOrb} 只有
 * {@code getClosestPlayerToEntity}（{@code oa.java:94}），一次 {@code j(...)} 调用就是按阈值表拆成若干独立球，
 * 全程 0 次世界随机。26.3 的 {@code ExperienceOrb.awardWithDirection:194-201} 在造球前先调
 * {@code tryMergeToExisting:204-216}，后者第一件事就是 {@code level.getRandom().nextInt(40)}（{@code :206}），
 * 还会用这个分组号去 {@code canMerge} 里做 {@code (orb.getId() - id) % 40 == 0} 判定。
 *
 * <p>后果是**世界随机流整体偏移 1 次**：同一 tick 内后续抽取（第二次爆炸音高 {@code sr}、
 * 火焰循环候选骰、其它 {@code level.getRandom()} 消费者）全部错位，因此这不是「观感差异」而是随机序列差异。
 *
 * <p>修法：在 {@code tryMergeToExisting} 的 HEAD 直接返回 false（不合并、不抽随机）。这样
 * {@code awardWithDirection} 走 {@code level.addFreshEntity(new ExperienceOrb(...))} 分支，与 canonical
 * 「拆几个就造几个球」一致；球与球之间**仍然**会由 {@code scanForMerges:182-188} 在贴近时合并，
 * 那条路径只用 {@code this.getId()}、0 次随机，与 R196 无冲突。
 *
 * <p>注意：{@code ExperienceOrb} 构造器里的 {@code :56 this.random.nextDouble()} 用的是**实体自带**的
 * {@code RandomSource}（{@code Entity.random}），不是 {@code level.getRandom()}，故不需要动 —— 与
 * canonical 用全局 {@code Math.random()} 属同类（都不污染世界随机流）。
 */
@Mixin(ExperienceOrb.class)
public class R196ExperienceOrbMergeMixin {
	/**
	 * 改前：每造一个球 ⇒ {@code level.getRandom().nextInt(40)} 消耗 **1 次**世界随机。
	 * 改后：直接返回 false ⇒ **0 次**世界随机。
	 */
	@Inject(method = "awardWithDirection", at = @At("HEAD"), cancellable = true)
	private static void mite$largeAwardsUseShortSafeOrbs(ServerLevel level, Vec3 pos, Vec3 roughDirection, int amount, CallbackInfo ci) {
		if (MiteExperienceOrbDrops.awardLargeIfNeeded(level, pos, roughDirection, amount)) {
			ci.cancel();
		}
	}

	@Inject(method = "tryMergeToExisting", at = @At("HEAD"), cancellable = true)
	private static void mite$r196ExperienceOrbNoWorldRandom(ServerLevel level, Vec3 pos, int value, CallbackInfoReturnable<Boolean> ci) {
		ci.setReturnValue(false);
		ci.cancel();
	}
}
