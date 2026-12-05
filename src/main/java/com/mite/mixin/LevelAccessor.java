package com.mite.mixin;

import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问 {@link Level} 的回放相关字段（canonical {@code abw} 同名语义）。
 *
 * <ul>
 *   <li>{@code skyDarken} ↔ {@code abw.j}（天空光减弱量，0..11）；</li>
 *   <li>{@code randValue} ↔ {@code abw.k}（世界级 LCG 种子，{@code k*3+1013904223}；现代原版即 R196 同构）；</li>
 *   <li>{@code oRainLevel/rainLevel} ↔ {@code abw.m/n}（前一/当前降雨强度）；</li>
 *   <li>{@code oThunderLevel/thunderLevel} ↔ {@code abw.o/p}（前一/当前雷暴强度）。</li>
 * </ul>
 */
@Mixin(Level.class)
public interface LevelAccessor {
	@Accessor("skyDarken")
	int mite$getSkyDarken();

	@Accessor("skyDarken")
	void mite$setSkyDarken(int value);

	@Accessor("randValue")
	int mite$getRandValue();

	@Accessor("randValue")
	void mite$setRandValue(int value);

	@Accessor("oRainLevel")
	float mite$getORainLevel();

	@Accessor("oRainLevel")
	void mite$setORainLevel(float value);

	@Accessor("rainLevel")
	float mite$getRainLevel();

	@Accessor("rainLevel")
	void mite$setRainLevel(float value);

	@Accessor("oThunderLevel")
	float mite$getOThunderLevel();

	@Accessor("oThunderLevel")
	void mite$setOThunderLevel(float value);

	@Accessor("thunderLevel")
	float mite$getThunderLevel();

	@Accessor("thunderLevel")
	void mite$setThunderLevel(float value);
}
