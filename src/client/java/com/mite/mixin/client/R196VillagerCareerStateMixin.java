package com.mite.mixin.client;

import com.mite.client.MiteProfessionRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VillagerRenderState.class)
public class R196VillagerCareerStateMixin implements MiteProfessionRenderState {
	@Unique
	private int mite$professionId = -1;

	@Override
	public int mite$getProfessionId() {
		return this.mite$professionId;
	}

	@Override
	public void mite$setProfessionId(int id) {
		this.mite$professionId = id;
	}
}