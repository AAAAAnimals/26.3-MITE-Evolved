package com.mite.client;

import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * R196 骷髅族贴图接线（工单 O-196 · #15 批次 A）。
 *
 * <p><b>canonical 证据</b>：R196 骷髅族**共用** {@code bhm} 渲染器（{@code bgl.java:62,63,69,70}），
 * 贴图槽 {@code bhm.java:16-22}：
 * <pre>
 *    setTexture(0, "textures/entity/skeleton/skeleton");
 *    setTexture(1, "textures/entity/skeleton/wither_skeleton");
 *    setTexture(2, "textures/entity/skeleton/longdead");            // isLongdead()
 *    setTexture(3, "textures/entity/skeleton/longdead_guardian");   // isLongdeadGuardian() || isAncientBoneLord()
 *    setTexture(4, "textures/entity/skeleton/bone_lord");           // isBoneLord()
 * </pre>
 * 选择式 {@code bhm.java:32-38}：{@code isLongdead() ? (isLongdeadGuardian() ? 3 : 2) : (isBoneLord() ? (isAncientBoneLord() ? 3 : 4) : ...)}。
 * 自发光：{@code bgm.java:29-38} 以主路径为基推导 {@code <path>_glow.png}（原包内存在 longdead_guardian_glow / bone_lord_glow）
 * ⇒ 端口以 {@code EyesLayer} + {@code RenderTypes.eyes} 复刻（同 {@code MiteHellhoundRenderer} 既有做法）。
 *
 * <p>**模型族本就相同**（R196 {@code bhm} 用骷髅模型）⇒ 本类只换**贴图**与自发光层，不动几何。
 */
public class MiteSkeletonRenderer extends SkeletonRenderer {
	public MiteSkeletonRenderer(EntityRendererProvider.Context context, Identifier texture) {
		super(context);
		this.texture = texture;
	}

	public MiteSkeletonRenderer(EntityRendererProvider.Context context, Identifier texture, Identifier glow) {
		this(context, texture);
		this.addLayer(new EyesLayer<SkeletonRenderState, SkeletonModel<SkeletonRenderState>>(this) {
			@Override
			public RenderType renderType() {
				return RenderTypes.eyes(glow);
			}
		});
	}

	private final Identifier texture;

	@Override
	public Identifier getTextureLocation(SkeletonRenderState state) {
		return this.texture;
	}
}
