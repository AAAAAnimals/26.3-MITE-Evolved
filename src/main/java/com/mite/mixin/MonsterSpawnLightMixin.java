package com.mite.mixin;

import com.mite.content.MiteSpawnLight;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code tm.isValidLightLevel(og):189-219} → 现代 {@code Monster.isDarkEnoughToSpawn:84-97}
 * **整段取代**（{@code HEAD} + cancel）。
 *
 * <p><b>取代理由（旧门为自造，2026-10-14 取证）</b>：本 mixin 旧版在 {@code RETURN} 处加
 * {@code brightness > 4 ⇒ false}，注释自称「MITE R108 光照上限 7 → 4」。取证结论 —— **R196 无此门**：
 * <ul>
 *   <li>{@code tm:189-219} 的尾判是 {@code blv <= rand.nextInt(isUnderOpenSky() ? 8 : 5)}
 *       （开阔天空 0..7、非开阔天空 0..4），**没有**独立的 {@code > 4} 上限；「4」只是**非开阔天空**分支
 *       {@code nextInt(5)} 的上界，旧版把它**无条件**应用（开阔天空下也砍到 4）；</li>
 *   <li>R196 全树唯一的刷怪光度门就是 {@code tm.isValidLightLevel}（生产点 {@code aci:227/232-250}、
 *       {@code js:326/388}）；{@code aci.canCreatureTypeSpawnAtLocation:506-557} 与
 *       {@code og.getCanSpawnHere:878-910} 均**无**光度判定；也无 {@code spawn_light}/{@code light_level}
 *       配置项（全树检索）。</li>
 * </ul>
 * 故按 canonical 收敛为完整等价改写（见 {@link MiteSpawnLight}）。
 *
 * <p>现代 {@code isDarkEnoughToSpawn} 三段（{@code mc-26.3-src:84-97}）中，第 1 段与 R196 同构、
 * 第 3 段相当于 R196 的 {@code world.j = 10}（但只绑 {@code isThundering()}，缺「群系有降雨 ∨ 血月」门）、
 * 第 2 段（{@code monsterSpawnBlockLightLimit}）为 R196 不存在的规则 ⇒ 整段取代最忠实。
 */
@Mixin(Monster.class)
public class MonsterSpawnLightMixin {
	@Inject(method = "isDarkEnoughToSpawn", at = @At("HEAD"), cancellable = true)
	private static void mite$r196IsValidLightLevel(ServerLevelAccessor level, BlockPos pos, RandomSource random,
			CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(MiteSpawnLight.isValidLightLevel(level, pos, random));
		cir.cancel();
	}
}
