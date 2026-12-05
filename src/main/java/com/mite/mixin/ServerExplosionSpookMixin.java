package com.mite.mixin;

import com.mite.content.MiteLivestock;
import com.mite.content.MiteSpooked;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code abr:194-205}：爆炸后对**非对称**盒内的每只家畜置
 * {@code spooked_until = world.time + 400 + nextInt(400)}（世界 RNG）。
 *
 * <p>边界严格照抄 {@code abr:194-199}，乘 4.0 在括号**外**，因此 -X/-Y/-Z 比 +X/+Y/+Z 各窄 8.0：
 * <pre>
 * abr:194  minX = this.c - (E - 1.0) * 4.0
 * abr:195  maxX = this.c + (E + 1.0) * 4.0
 * abr:196  minY = this.d - (E - 1.0) * 4.0
 * abr:197  maxY = this.d + (E + 1.0) * 4.0
 * abr:198  minZ = this.e - (E - 1.0) * 4.0
 * abr:199  maxZ = this.e + (E + 1.0) * 4.0
 * </pre>
 * 其中 {@code E = effective_explosion_size_vs_entities = explosion_size_vs_living_entities * 4.0F}
 * （{@code abr:147}）。端口 {@code size} 变量即该 E（已含 abr:147 的 ×4），故四个边界只需再乘外层 4.0；
 * 不可把 E 前的 ×4 去掉（会整体缩小 4 倍），也不可改成对称盒。</p>
 */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionSpookMixin {
	@Inject(method = "explode", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/ServerExplosion;hurtEntities()V", shift = At.Shift.AFTER))
	private void mite$spookLivestock(CallbackInfoReturnable<Integer> cir) {
		ServerExplosion self = (ServerExplosion) (Object) this;
		ServerLevel level = self.level();
		Vec3 center = self.center();
		var profile = com.mite.content.MiteExplosionSizes.of(self.getDirectSourceEntity(), self.radius());
		float size = (profile == null ? self.radius() : profile.entity()) * 4.0F;

		double minX = center.x - (size - 1.0) * 4.0;
		double maxX = center.x + (size + 1.0) * 4.0;
		double minY = center.y - (size - 1.0) * 4.0;
		double maxY = center.y + (size + 1.0) * 4.0;
		double minZ = center.z - (size - 1.0) * 4.0;
		double maxZ = center.z + (size + 1.0) * 4.0;

		for (Entity entity : level.getEntities((Entity) null, new AABB(minX, minY, minZ, maxX, maxY, maxZ))) {
			if (!entity.isRemoved() && MiteLivestock.isR196Livestock(entity) && entity instanceof MiteSpooked spooked) {
				spooked.mite$setSpookedUntil(level.getGameTime() + 400L + level.getRandom().nextInt(400));
			}
		}
	}
}
