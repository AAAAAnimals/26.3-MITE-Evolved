package com.mite.mixin;

import com.mite.content.MiteWitchCurseHolder;

import net.minecraft.world.entity.monster.Witch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * R196 女巫诅咒状态（{@code tv:32,47}）：{@code curse_random_seed = new Random().nextInt()} 于构成期生成。
 *
 * <p>本 mixin 只承载状态：{@code Witch} 自身声明的方法之外的注入（{@code addAdditionalSaveData}／
 * {@code readAdditionalSaveData}／{@code die} 在 {@code Raider}，{@code tick} 在 {@code Mob}）分别由
 * {@code R196WitchCurseSaveMixin}／{@code R196WitchCurseTickMixin} 承担——Mixin 的 {@code method=}
 * 不解析父类，必须挂声明类。
 */
@Mixin(Witch.class)
public abstract class R196WitchCurseMixin implements MiteWitchCurseHolder {
	@Unique
	private int mite$curseRandomSeed = new java.util.Random().nextInt();

	@Override
	public int mite$getCurseRandomSeed() {
		return this.mite$curseRandomSeed;
	}

	@Override
	public void mite$setCurseRandomSeed(int seed) {
		this.mite$curseRandomSeed = seed;
	}
}
