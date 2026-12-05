package com.mite.mixin.client;

import com.mite.content.MiteFallingCrush;
import com.mite.content.MiteSilkGlassEvent;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 破坏事件（2001 的三位语义）的客户端分派一半。
 *
 * <pre>
 * bfl:2591-2598  was_silk_harvested / suppress_sound / was_not_legal 三个位
 * bfl:2597       use_special_snow_particles = block == aqz.aX &amp;&amp; was_not_legal   // aqz.aX = 雪层
 * bfl:2602-2605  精准 + 步声 random.glass ⇒ step_sound = 石头
 * bfl:2607-2608  if (!suppress_sound) play(break_sound, x+.5,y+.5,z+.5,
 *                     (step_sound.c()+1.0F)/2.0F, step_sound.d()*0.8F)
 * bfl:2611-2619  精准且材质为玻璃/冰 ⇒ 不画碎屑；雪层非合法 ⇒ addBlockDestroyEffectsForSnow
 * beh:120-150    雪层专用碎屑：4×4×4 网格，y 用 nextFloat() 拒绝采样到 (meta+1)*0.125F 以内
 * </pre>
 *
 * <p>服务端在 {@code R196SilkGlassBreakMixin} 按位置位情况改发本类的四个 id；本 mixin 接管它们：
 * <ul>
 *   <li>{@link MiteSilkGlassEvent#ID}（位 16）— 石头破坏音 + 常规碎屑</li>
 *   <li>{@link MiteSilkGlassEvent#ID_SUPPRESS_SOUND}（位 17）— 只有碎屑，不播破坏声</li>
 *   <li>{@link MiteSilkGlassEvent#ID_NOT_LEGAL}（位 18）— 正常破坏声；雪层换专用碎屑</li>
 *   <li>{@link MiteSilkGlassEvent#ID_CRUSH_SILENT_NOT_LEGAL}（位 17|18）— 无声；雪层换专用碎屑</li>
 * </ul>
 *
 * <p>已登记差异：canonical 的粒子对象 `fx.h *= 0.8F`（缩放）与 `visible_on_tick = 世界时间+1`
 * 在 26.3 的 {@code addParticle} 路子里没有对应参数，故只能用默认尺寸/寿命；碎屑的位置、初速
 * （x/z 乘 0.4、y 归零）与网格分布均按 {@code beh:120-150} 逐行复刻。
 */
@Mixin(LevelEventHandler.class)
public class R196SilkGlassSoundMixin {
	@Shadow
	private ClientLevel level;

	@Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
	private void mite$silkGlassBreakSound(int eventType, BlockPos pos, int data, CallbackInfo ci) {
		boolean silk;
		boolean suppressSound;
		boolean notLegal;

		if (eventType == MiteSilkGlassEvent.ID) {
			silk = true;
			suppressSound = false;
			notLegal = false;
		} else if (eventType == MiteSilkGlassEvent.ID_SUPPRESS_SOUND) {
			silk = false;
			suppressSound = true;
			notLegal = false;
		} else if (eventType == MiteSilkGlassEvent.ID_NOT_LEGAL) {
			silk = false;
			suppressSound = false;
			notLegal = true;
		} else if (eventType == MiteSilkGlassEvent.ID_CRUSH_SILENT_NOT_LEGAL) {
			silk = false;
			suppressSound = true;
			notLegal = true;
		} else {
			return;
		}

		BlockState state = Block.stateById(data);

		if (!suppressSound) {
			SoundType stepSound = silk && state.getSoundType() == SoundType.GLASS ? SoundType.STONE : state.getSoundType();

			this.level
				.playLocalSound(
					pos,
					stepSound.getBreakSound(),
					SoundSource.BLOCKS,
					(stepSound.getVolume() + 1.0F) / 2.0F,
					stepSound.getPitch() * 0.8F,
					false
				);
		}

		// bfl:2611 —— 精准采集且方块材质为玻璃/冰时，canonical **不画碎屑**（只有声音被换掉）。
		if (silk && this.mite$isR196GlassOrIce(state)) {
			ci.cancel();
			return;
		}

		if (notLegal && state.is(Blocks.SNOW)) {
			this.mite$spawnSnowDestroyEffects(pos, state);
		} else {
			this.level.addDestroyBlockEffect(pos, state);
		}

		ci.cancel();
	}

	/** R196 {@code akc.w}（冰）与 {@code akc.s}（玻璃）两族材质。 */
	private boolean mite$isR196GlassOrIce(BlockState state) {
		return MiteFallingCrush.isGlassMaterial(state)
				|| state.is(Blocks.ICE)
				|| state.is(Blocks.PACKED_ICE)
				|| state.is(Blocks.BLUE_ICE)
				|| state.is(Blocks.FROSTED_ICE);
	}

	/**
	 * canonical {@code beh.java:120-150} 的雪层专用碎屑：4×4×4 网格点，y 用拒绝采样落进雪层厚度内，
	 * 初速 x/z 乘 0.4、y 归零。
	 */
	private void mite$spawnSnowDestroyEffects(BlockPos pos, BlockState state) {
		RandomSource random = this.level.getRandom();
		BlockParticleOption particle = new BlockParticleOption(ParticleTypes.BLOCK, state);
		int layers = state.getValue(SnowLayerBlock.LAYERS);
		float maxOffsetY = (layers + 1) * 0.125F;

		for (int gridX = 0; gridX < 4; gridX++) {
			for (int gridY = 0; gridY < 4; gridY++) {
				for (int gridZ = 0; gridZ < 4; gridZ++) {
					double x = pos.getX() + (gridX + 0.5) / 4.0;
					double z = pos.getZ() + (gridZ + 0.5) / 4.0;
					float offsetY;

					do {
						offsetY = random.nextFloat();
					} while (!(offsetY <= maxOffsetY));

					double y = pos.getY() + offsetY;

					this.level
						.addParticle(
							particle,
							x,
							y,
							z,
							(x - pos.getX() - 0.5) * 0.4,
							0.0,
							(z - pos.getZ() - 0.5) * 0.4
						);
				}
			}
		}
	}
}
