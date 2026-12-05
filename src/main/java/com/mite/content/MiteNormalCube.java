package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196「普通立方体」（{@code is_normal_cube}）：仅用于**铁傀儡生成落点**的 {@code w×h×d} 体积检查
 * （{@code rj.b(x,y,z,w,h,d):68-87} → {@code abw.u} = {@code aqz.l}）。
 *
 * <ul>
 *   <li>{@code aqz:466}：{@code is_normal_cube = is_always_solid_opaque_standard_form_cube && !this.f()}；</li>
 *   <li>{@code aqz.isNormalCube(aqz block):721-723} = {@code block != null && block.is_normal_cube}；</li>
 *   <li>{@code is_always_solid_opaque_standard_form_cube = is_always_solid && is_always_opaque_standard_form_cube}
 *       （{@code aqz:444}），后者 = {@code is_always_standard_form_cube && !neverHidesAdjacentFaces}（{@code aqz:440}）。</li>
 * </ul>
 *
 * <p>现代等价映射：
 * <ul>
 *   <li>{@code is_always_solid_standard_form_cube}（实心整立方碰撞）↔ {@code state.isRedstoneConductor(level,pos)}
 *       （默认 {@code isCollisionShapeFullBlock}，含 vanilla 对个别方块显式 {@code never/always} 调整）；</li>
 *   <li>{@code is_always_opaque_standard_form_cube}（遮挡所有相邻面）↔ {@code state.isSolidRender()}
 *       （{@code occlusionShape} 为整块：{@code BlockBehaviour:515-516}，{@code noOcclusion()} 使其 empty）；</li>
 *   <li>{@code f()} 基准返回 {@code false}（{@code aqz:1610-1612}）；R196 覆盖为 {@code true} 的**整立方体**仅
 *       {@code apu}（红石方块，{@code aqz.ct}）——现代 {@code REDSTONE_BLOCK} 已显式 {@code isRedstoneConductor(never)} → 一致。</li>
 * </ul>
 *
 * <p><b>登记（等价性假设，未逐一穷举）</b>：上述两组映射非逐方块形式化验证；差异点集中在
 * 「非遮挡整碰撞」方块（如 {@code minecraft:spawner}，R196 {@code api} 设 {@code setNeverHidesAdjacentFaces} 故非普通立方体，
 * 现代 {@code noOcclusion} → {@code isSolidRender()==false} → 本实现判定一致）。真正需要游戏内验证的边界留待用户测试。
 */
public final class MiteNormalCube {
	private MiteNormalCube() {
	}

	/** R196 {@code aqz.isNormalCube(aqz)} / {@code abw.u(x,y,z)} 的现代等价。 */
	public static boolean isNormalCube(BlockState state, BlockGetter level, BlockPos pos) {
		return state.isRedstoneConductor(level, pos) && state.isSolidRender();
	}
}
