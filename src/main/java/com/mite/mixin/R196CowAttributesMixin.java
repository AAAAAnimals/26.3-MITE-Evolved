package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.AbstractCow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-300（FS-MOB-ATTR-01）：牛的最大生命 = R196 {@code rr.az():33-37} 的 20，而不是现代的 10。
 *
 * <pre>
 * canonical rr:34-37
 *   protected void az() { super.az();
 *      this.setEntityAttribute(tp.a, 20.0);    // tp.a = MAX_HEALTH
 *      this.a(tp.d).a(0.2F); }                 // tp.d = MOVEMENT_SPEED = 0.2F（现代默认同为 0.2F）
 *
 * modern AbstractCow.createAttributes:56-58
 *   Animal.createAnimalAttributes().add(MAX_HEALTH, 10.0).add(MOVEMENT_SPEED, 0.2F)
 * </pre>
 *
 * <p>只改 MAX_HEALTH（移动速度 0.2F 已一致）。{@code MushroomCow} 继承 {@code AbstractCow} 且不覆写
 * {@code createAttributes} ⇒ 一并生效（R196 蘑菇牛的属性来源同为 {@code rr}）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AbstractCow.class)
public abstract class R196CowAttributesMixin {
	@Inject(method = "createAttributes", at = @At("RETURN"), cancellable = true)
	private static void mite$r196CowAttributes(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
		cir.setReturnValue(Animal.createAnimalAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.2F));
	}
}
