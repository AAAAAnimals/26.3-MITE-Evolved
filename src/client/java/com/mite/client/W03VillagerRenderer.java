package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mite.content.MiteProfessionHolder;
import java.util.OptionalInt;
import net.minecraft.client.renderer.entity.AgeableMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;

/**
 * R196 村民渲染器（F-0930）——按 {@code bhu} 复原「单模型 + 职业贴图 + 0.9375 缩放」。
 *
 * <p><b>canonical 证据</b>：
 * <ul>
 *   <li>构造：{@code bhu.java:12-14 super(new bch(0.0F), 0.5F)} —— **成年与幼年共用同一个模型实例**
 *       （没有 26.3 的 {@code BabyVillagerModel}）；</li>
 *   <li>缩放/阴影：{@code bhu.java:55-64} —— {@code float var3 = 0.9375F;} 幼年（{@code b() < 0}）时
 *       {@code var3 *= 0.5F} 且 {@code this.d = 0.25F}，否则 {@code this.d = 0.5F}，随后
 *       {@code glScalef(var3)} ⇒ 成年 **0.9375**，阴影 **0.5**；幼年 **0.46875**，阴影 **0.25**；</li>
 *   <li>贴图：{@code bhu.java:16-24} 六个槽 {@code villager/farmer/librarian/priest/smith/butcher}，
 *       选择见 {@code bhu.java:25-52}（职业 0..4 → farmer..butcher，其余 → villager），
 *       与本仓库 {@code R196VillagerCareerRendererMixin} 同规则，故此处逐字复用同一映射；</li>
 *   <li>装备/持物：{@code bhe}（1.6.4 RenderBiped 系）绘制护甲/头盔与手持物 ⇒ 对应 26.3 的
 *       {@link CustomHeadLayer} 与 {@link CrossedArmsItemLayer}；**不**加
 *       {@code VillagerProfessionLayer}（R196 无现代职业围裙/徽章层，该层现由
 *       {@code R196VillagerCareerRendererMixin} 移除，换用本渲染器后不再需要那条移除）。</li>
 * </ul>
 *
 * <p><b>装配方式（proposal，由主窗决定落地）</b>：本类不在任何注册表里自行替换宿主渲染器——
 * 需主窗在 {@code EntityRenderersEvent.RegisterRenderers} 里把 {@code Villager} 的渲染器注册为
 * {@link W03VillagerRenderer}（或在既有注册点改一行）。换用后 {@code R196VillagerCareerRendererMixin}
 * 的 {@code getTextureLocation}/职业状态捕获职责已被本类吸收，可一并退役（见 F-0930 回执的 proposal）。
 */
public class W03VillagerRenderer extends AgeableMobRenderer<Villager, VillagerRenderState, MiteVillagerModel> {
	/** {@code bhu.java:18-23} 的槽 1..5；槽 0（{@code villager}）是兜底。 */
	private static final String[] MITE_CAREER_TEXTURES = {
			"farmer", "librarian", "priest", "smith", "butcher"
	};

	/** canonical 只用**一个**模型实例（{@code bhu.java:13}）；骨架烘焙不依赖 context，故静态复用。 */
	private static final MiteVillagerModel MODEL =
			new MiteVillagerModel(MiteVillagerModel.createBodyLayer().bakeRoot());

	public W03VillagerRenderer(EntityRendererProvider.Context context) {
		super(context, MODEL, MODEL, 0.5F);
		this.addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache(),
				VillagerRenderer.CUSTOM_HEAD_TRANSFORMS));
		this.addLayer(new CrossedArmsItemLayer<>(this));
	}

	@Override
	public VillagerRenderState createRenderState() {
		return new VillagerRenderState();
	}

	@Override
	public void extractRenderState(Villager entity, VillagerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		if (!state.isInvisible && state.distanceToCameraSq < 4096.0
				&& entity instanceof com.mite.content.MiteVillageVillager villager && villager.mite$isShowingBreedReadiness()) {
			state.nameTag = net.minecraft.network.chat.Component.literal("可繁育")
					.withStyle(net.minecraft.ChatFormatting.WHITE);
			state.nameTagAttachment = entity.getAttachments().getNullable(
					net.minecraft.world.entity.EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
		}
		HoldingEntityRenderState.extractHoldingEntityRenderState(entity, state, this.itemModelResolver);
		state.isUnhappy = entity.getUnhappyCounter() > 0;
		state.villagerData = entity.getVillagerData();
		((MiteProfessionRenderState) state).mite$setProfessionId(-1);

		if (entity instanceof MiteProfessionHolder holder) {
			OptionalInt id = holder.mite$getProfessionId();

			if (id.isPresent()) {
				((MiteProfessionRenderState) state).mite$setProfessionId(id.getAsInt());
			}
		}
	}

	@Override
	public Identifier getTextureLocation(VillagerRenderState state) {
		int id = ((MiteProfessionRenderState) state).mite$getProfessionId();
		String texture = id >= 0 && id < MITE_CAREER_TEXTURES.length ? MITE_CAREER_TEXTURES[id] : "villager";
		return Identifier.fromNamespaceAndPath("mite", "textures/entity/villager/" + texture + ".png");
	}

	/** {@code bhu.java:55-64}：成年 0.9375、幼年 0.46875（同一模型，仅整模缩放）。 */
	@Override
	protected void scale(VillagerRenderState state, PoseStack poseStack) {
		float scale = state.isBaby ? 0.46875F : 0.9375F;
		poseStack.scale(scale, scale, scale);
	}

	/** {@code bhu.java:56-62}：{@code this.d}（阴影半径）成年 0.5、幼年 0.25，绝对值而非再乘 0.5。 */
	@Override
	protected float getShadowRadius(VillagerRenderState state) {
		return state.isBaby ? 0.25F : 0.5F;
	}
}
