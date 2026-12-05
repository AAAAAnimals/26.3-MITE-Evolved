package com.mite.mixin;

import java.time.LocalDate;

import com.mite.content.MiteR196BlockFaces;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 蝙蝠的完整出生门（canonical {@code ro.java:317-347}），整段替换宿主
 * {@code Bat.checkBatSpawnRules:222-234}。
 *
 * <pre>
 * ro:317-347  public boolean getCanSpawnHere(boolean perform_light_check) {
 *   318-321      int var1x = ls.c(this.E.b);
 *                if (this.q.isOverworld() &amp;&amp; var1x &gt;= 63) return false;
 *   323-325      int var2/var3 = ls.c(this.u / this.w);
 *                int var4 = this.q.n(var2, var1x, var3);        // 脚部基准亮度
 *   326-334      byte var5 = 4; Calendar var6 = this.q.W();
 *                if (不在 10/20..11/3 窗口) { if (this.ab.nextBoolean()) return false; }
 *                else var5 = 7;                                  // 窗口内**不抽** nextBoolean
 *   336-345      while (var1x &gt; 0) {
 *                   if (this.q.isBlockStandardFormOpaqueCube(var2, --var1x, var3)) break;
 *                   int blv = this.q.n(var2, var1x, var3); if (blv &gt; var4) var4 = blv;
 *                }
 *   347          return var4 &gt; this.ab.nextInt(var5) ? false : super.getCanSpawnHere(perform_light_check);
 * </pre>
 *
 * <p><b>句序判定（主窗要求写清「为什么是 A 不是 B」）</b>：亮度读到「门」的行序是
 * {@code 325（脚部基准）→ 328（万圣节窗口）→ 336-345（向下扫描补全 var4）→ 347（最终 nextInt(var5) 比较）}。
 * 325 的 {@code q.n} 是一次**无副作用**的纯读取，其返回值不参与任何分支选择（只喂 347 的比较），
 * 而「要不要走 nextBoolean 这条链」「{@code var5} 取 4 还是 7」在 328 就已由日历定完，
 * 扫描（真正补全 var4）在窗口之后 ⇒ 属「窗口判定先于亮度门」的 A 序，故可实现：
 * 结构、RNG 顺序、阈值选择都逐句忠实，只有亮度**数值来源**是宿主语义（见下 knownDifferences）。
 *
 * <p><b>RNG 顺序</b>（与 canonical 完全一致）：非窗口 ⇒ {@code nextBoolean()}（抽 1 次，为真即拒绝）；
 * 窗口内 ⇒ **不抽**；随后无条件 {@code nextInt(4)} 或 {@code nextInt(7)}（抽 1 次）；之后宿主尾段
 * {@code checkMobSpawnRules} 可能再抽（canonical {@code og.getCanSpawnHere} 不抽）。
 *
 * <p><b>knownDifferences（平台边界，已登记）</b>
 * <ul>
 *   <li>亮度：canonical {@code q.n = abw.b(x,y,z,true):1366-1416} 是「per-face neighbor-brightness 取最大 +
 *       天气/雨雷扣减」；此处用宿主 {@code LevelReader.getMaxLocalRawBrightness(pos)}
 *       （{@code LevelReader.java:148-150} = {@code max(block, sky - getSkyDarken())}），
 *       与 {@code MiteSunlightIgnition} 等既有移植同一口径；26.3 光照引擎已按传播算过邻面贡献。
 *   <li>尾段：canonical {@code super.getCanSpawnHere} = {@code og.java:878-909}（包围盒可生成 / 无实体碰撞 /
 *       树叶族判定 / 非液体 / 非岩浆）；宿主对应面只有 {@code BlockTags.BATS_SPAWNABLE_ON}
 *       （{@code BlockTags.java:198}）+ {@code Mob.checkMobSpawnRules}（{@code Mob.java:805-810}），
 *       按原实现保留，未自造 {@code og} 的包围盒/树叶逻辑。
 *   <li>宿主 {@code Bat.java:225} 的「{@code pos.getY() >= 该列 WORLD_SURFACE}」高度图门**不再保留**：
 *       canonical 无此门（地表禁刷由 319 的 {@code y >= 63} 承担，且仅主世界），保留它会连带禁掉
 *       非主世界与 y&lt;63 的低洼地表。
 *   <li>日历来源：canonical {@code this.q.W()}（服务端 Calendar）→ 宿主 {@code LocalDate.now()}（同机本地时区）。
 * </ul>
 */
@Mixin(Bat.class)
public class R196BatSpawnRulesMixin {
	/** canonical {@code ro:319}：主世界 {@code y >= 63} 不刷。 */
	@Unique
	private static final int R196_BAT_MAX_SPAWN_Y = 63;

	/** canonical {@code ro:326}：{@code var5 = 4}。 */
	@Unique
	private static final int R196_BAT_NORMAL_LIGHT_THRESHOLD = 4;

	/** canonical {@code ro:333}：万圣节窗口内 {@code var5 = 7}。 */
	@Unique
	private static final int R196_BAT_HALLOWEEN_LIGHT_THRESHOLD = 7;

	@Inject(method = "checkBatSpawnRules", at = @At("HEAD"), cancellable = true)
	private static void mite$r196BatSpawnRules(EntityType<Bat> type, LevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();

		// ro:319-321：主世界 y >= 63 直接拒绝（无 RNG）。
		if (level instanceof Level world && world.dimension().equals(Level.OVERWORLD) && y >= R196_BAT_MAX_SPAWN_Y) {
			cir.setReturnValue(false);
			return;
		}

		// ro:325：脚部基准亮度。
		int brightness = level.getMaxLocalRawBrightness(pos);

		// ro:326-334：窗口先判；非窗口才抽 nextBoolean；窗口内放宽阈值且不抽。
		int threshold = R196_BAT_NORMAL_LIGHT_THRESHOLD;
		if (mite$r196HalloweenWindow()) {
			threshold = R196_BAT_HALLOWEEN_LIGHT_THRESHOLD;
		} else if (random.nextBoolean()) {
			cir.setReturnValue(false);
			return;
		}

		// ro:336-345：向下扫描，遇标准形态不透明立方体即停，沿途取最亮。
		BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
		int scanY = y;
		while (scanY > 0) {
			scanY--;
			probe.set(x, scanY, z);
			BlockState state = level.getBlockState(probe);
			if (MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(state)) {
				break;
			}

			int light = level.getMaxLocalRawBrightness(probe);
			if (light > brightness) {
				brightness = light;
			}
		}

		// ro:347：最终比较（抽 nextInt(4|7)），通过后交给宿主尾段。
		if (brightness > random.nextInt(threshold)) {
			cir.setReturnValue(false);
			return;
		}

		cir.setReturnValue(level.getBlockState(pos.below()).is(BlockTags.BATS_SPAWNABLE_ON)
				&& Mob.checkMobSpawnRules(type, level, reason, pos, random));
	}

	/** canonical {@code ro:328}：窗口 = 10 月 20 日至 11 月 3 日（含端点）。 */
	@Unique
	private static boolean mite$r196HalloweenWindow() {
		LocalDate today = LocalDate.now();
		int month = today.getMonthValue();
		int day = today.getDayOfMonth();
		return (month == 10 && day >= 20) || (month == 11 && day <= 3);
	}
}
