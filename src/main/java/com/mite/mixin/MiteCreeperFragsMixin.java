package com.mite.mixin;

import com.mite.content.MiteFragItems;
import com.mite.content.MiteFragParticles;
import com.mite.content.MiteInfernalCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code tf.java:112-114} + {@code EntityInfernalCreeper.java:34-37}：苦力怕爆炸判定成功后
 * {@code has_exploded = true;} {@code this.entityFX(EnumEntityFX.frags);}。
 *
 * <p>宿主把整段收在 {@code Creeper.explodeCreeper()}（{@code net/minecraft/world/entity/monster/Creeper.java:230-239}，
 * private）里，且 {@code swell}/{@code maxSwell} 也是 private ⇒ 子类无法覆写或判定，只能注入该私有方法。
 * 选 {@code @At("TAIL")}：无论宿主后续版本是否改写方法体，只要爆炸分支走完就发一次 FX；
 * 此时 {@code discard()} 已调用，但 {@code getX/Y/Z}、{@code getBbWidth/Height} 仍读实体自身字段，
 * 与 R196 {@code nn.spawnFragParticles} 读 {@code u/v/w/O/P} 同值。
 *
 * <p>注册点：{@code MiteMod} 需调用 {@link MiteFragItems#register()}，否则三件碎片物品查不到、
 * 本注入自动跳过（{@link MiteFragParticles#frags} 对 {@code null} 物品直接返回 false）。
 */
@Mixin(Creeper.class)
public abstract class MiteCreeperFragsMixin {
	@Inject(method = "explodeCreeper", at = @At("TAIL"))
	private void mite$r196CreeperFrags(CallbackInfo ci) {
		Creeper self = (Creeper) (Object) this;
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		// tf:190 getFragParticle() -> yc.fragsCreeper；EntityInfernalCreeper:34-37 覆写为 yc.fragsInfernalCreeper
		Item fragItem = self instanceof MiteInfernalCreeper
				? MiteFragItems.fragsInfernalCreeper()
				: MiteFragItems.fragsCreeper();
		MiteFragParticles.frags(level, self, fragItem);
	}
}
