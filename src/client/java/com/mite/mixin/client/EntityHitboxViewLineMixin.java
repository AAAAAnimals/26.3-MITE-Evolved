package com.mite.mixin.client;


import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Suppresses only the view-direction arrow; hitboxes are unchanged. */
@Mixin(EntityHitboxDebugRenderer.class)
public class EntityHitboxViewLineMixin {
	@Redirect(method = "showHitboxes", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/gizmos/Gizmos;arrow(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)Lnet/minecraft/gizmos/GizmoProperties;"))
	private static GizmoProperties mite$r196ToggleEntityViewLine(Vec3 from, Vec3 to, int color) {
		return null;
	}
}
