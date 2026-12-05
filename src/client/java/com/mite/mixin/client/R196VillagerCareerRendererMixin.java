package com.mite.mixin.client;

import com.mite.client.MiteProfessionRenderState;
import com.mite.content.MiteProfessionHolder;
import java.util.OptionalInt;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code bhu.java:22-52}：职业号 0..4 依次取 farmer/librarian/priest/smith/butcher，
 * 其余原始职业号取 {@code villager}；婴儿同样按原始职业号选皮肤。
 */
@Mixin(VillagerRenderer.class)
public abstract class R196VillagerCareerRendererMixin extends net.minecraft.client.renderer.entity.AgeableMobRenderer<Villager, VillagerRenderState, net.minecraft.client.model.npc.VillagerModel> {
	protected R196VillagerCareerRendererMixin(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context,
			net.minecraft.client.model.npc.VillagerModel adultModel, net.minecraft.client.model.npc.VillagerModel babyModel, float shadow) {
		super(context, adultModel, babyModel, shadow);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$noModernCareerClothes(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, CallbackInfo ci) {
		this.layers.removeIf(layer -> layer instanceof net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer<?, ?>);
	}
	private static final String[] MITE_CAREER_TEXTURES = {
		"farmer", "librarian", "priest", "smith", "butcher"
	};

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$captureCareer(Villager entity, VillagerRenderState state, float partialTicks, CallbackInfo ci) {
		((MiteProfessionRenderState) state).mite$setProfessionId(-1);
		if (entity instanceof MiteProfessionHolder holder) {
			OptionalInt id = holder.mite$getProfessionId();
			if (id.isPresent()) {
				((MiteProfessionRenderState) state).mite$setProfessionId(id.getAsInt());
			}
		}
	}

	@Inject(method = "getTextureLocation", at = @At("HEAD"), cancellable = true)
	private void mite$careerTexture(VillagerRenderState state, CallbackInfoReturnable<Identifier> cir) {
		int id = ((MiteProfessionRenderState) state).mite$getProfessionId();
		String texture = id >= 0 && id < MITE_CAREER_TEXTURES.length ? MITE_CAREER_TEXTURES[id] : "villager";
		cir.setReturnValue(Identifier.fromNamespaceAndPath("mite", "textures/entity/villager/" + texture + ".png"));
	}
}