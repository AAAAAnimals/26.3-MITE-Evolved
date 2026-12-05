package com.mite.mixin;

import com.mite.content.MiteR196BlockFaces;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 雪层可放置性：把现代的 {@code SnowLayerBlock.canSurvive}（标签 + {@code isFaceFull(UP)} +
 * 同类 LAYERS==8）换成 canonical 的支撑面判定链。
 *
 * <p>canonical 证据链（逐行已读）：
 * <ul>
 *   <li>{@code reference/MITE-R196-verified-src/aqz.java:1529-1531} ——
 *       {@code BlockSnow.canOccurAt(world,x,y,z,metadata) = world.c(x,y,z) && canBePlacedAt(...)}：
 *       先要求目标格本身为空（{@code abw.java:951-953} {@code c(x,y,z) = a(x,y,z)==0}），
 *       再走放置合法性。</li>
 *   <li>{@code reference/MITE-R196-verified-src/arf.java:49-53} —— {@code isLegalOn}：
 *       {@code getDepth(metadata)==getMaxDepth() ? aqz.aZ.isLegalOn(...) : 下方块 != null &&
 *       下方块.isTopFlatAndSolid(下方 metadata)}；放雪用 metadata 0 ⇒ depth 1 ≠ 8 ⇒ 走 TOP 平整分支。</li>
 *   <li>{@code reference/MITE-R196-verified-src/arf.java:59-69} ——
 *       {@code getDepth(metadata) = (metadata & 7) + 1}、{@code getMaxDepth() = getDepthBits() + 1 = 8}。</li>
 *   <li>{@code reference/MITE-R196-verified-src/aqz.java:1493} ——
 *       {@code isTopFlatAndSolid(metadata) = isFaceFlatAndSolid(metadata, EnumFace.TOP)}。</li>
 * </ul>
 *
 * <p>现代谓词为什么不等价（逐例，均属真实偏差）：
 * <ol>
 *   <li>下方是下半台阶：现代 {@code isFaceFull(below.collisionShape, UP) == false} ⇒ 拒放；
 *       canonical 判 TOP 面平整（{@code BlockSlab.java:80-82}）⇒ 可放。</li>
 *   <li>下方是关闭的下半活板门：现代拒放；canonical {@code ari.java:222-228} 判 TOP 可放。</li>
 *   <li>下方是雪层 depth≥2：现代只在 {@code LAYERS==8} 时认；canonical 在 {@code depth==maxDepth}
 *       时认 TOP（{@code arf.java:150-153}，depth 2..7 只认 BOTTOM ⇒ TOP 不平整），两者仅在 depth 8 上重合。</li>
 *   <li>现代额外挂了 {@code CANNOT_SUPPORT_SNOW_LAYER} / {@code SUPPORT_OVERRIDE_SNOW_LAYER}
 *       两个数据包标签；canonical 无此概念。</li>
 * </ol>
 *
 * <p><b>注册待主窗</b>：{@code "R196SnowLayerSurvivalMixin"} 需加入
 * {@code mite-mod/src/main/resources/mite.mixins.json} 的 {@code mixins} 列表（该文件主窗独占）。
 */
@Mixin(SnowLayerBlock.class)
public abstract class R196SnowLayerSurvivalMixin {

	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$r196SnowLayerCanSurvive(BlockState state, net.minecraft.world.level.LevelReader level,
			BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		BlockGetter getter = level;
		BlockState below = getter.getBlockState(pos.below());
		// arf.java:49-53：depth == maxDepth 时走 aqz.aZ（雪块 onTopOf 分支，现代无对应物，退化为 TOP 平整）；
		// 其余 depth 一律要求下方块 TOP 面平整坚实。
		if (below.is(state.getBlock()) && state.getValue(BlockStateProperties.LAYERS) == SnowLayerBlock.MAX_HEIGHT) {
			cir.setReturnValue(true);
			return;
		}
		cir.setReturnValue(MiteR196BlockFaces.isTopFlatAndSolid(below));
	}
}
