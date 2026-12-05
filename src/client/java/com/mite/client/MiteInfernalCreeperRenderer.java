package com.mite.client;


import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.resources.Identifier;

/**
 * R196 地狱苦力怕贴图 + 体型接线（工单 O-196 · #15 批次 A2）。
 *
 * <p><b>canonical 证据</b>：
 * <ul>
 *   <li>渲染器：{@code bgl.java:50} {@code q.put(EntityInfernalCreeper.class, new RenderInfernalCreeper())}；
 *       {@code RenderInfernalCreeper.java:5-6} 以 {@code EntityInfernalCreeper.getScale()} 作基准缩放；</li>
 *   <li>贴图：{@code bgg.java:17-19} {@code setTexture(0, "textures/entity/creeper/" + getSubtypeName())}，
 *       {@code RenderInfernalCreeper.java:8-10} {@code getSubtypeName() = "infernal_creeper"}；</li>
 *   <li>体型：{@code EntityInfernalCreeper.java:5} {@code this.bs *= 2.0F;} ⇒ **模型为普通苦力怕的 2 倍**；</li>
 * </ul>
 * **模型族相同**（R196 {@code bgg} 用苦力怕模型）⇒ 本类只换**贴图**。
 *
 * <p><b>纠错（2026-10-30，用户实机反馈“地狱苦力怕模型过大”）</b>：canonical
 * {@code EntityInfernalCreeper.java:5} 的 {@code this.bs *= 2.0F} 是**爆炸半径**（{@code tf.java:5}
 * {@code bs} 默认 1.0F，{@code tf.java:101-102} 用 {@code bs*0.715F / bs*1.1F} 算爆炸范围），**不是模型缩放**；
 * 构造器里的 {@code this.a(O*getScale(), P*getScale())} 与 {@code of.java:2448 getScale()=1.0F} 相加仍是原尺寸；
 * {@code RenderInfernalCreeper.java:3} 的 {@code this.d = this.d * (this.scale = getScale())} 只作用**影子尺寸**且乘 1.0F。
 * ⇒ 模型与普通苦力怕**同尺寸**，此前的 2× 模型缩放是误读，已删除；爆炸半径 ×2 改由
 * {@code R196InfernalCreeperExplosionMixin} 承担。
 */
public class MiteInfernalCreeperRenderer extends CreeperRenderer {
	/** {@code bgg.java:18} 子类型贴图（原包已按 O-173 逐字节拷入）。 */
	private static final Identifier INFERNAL_CREEPER = Identifier.fromNamespaceAndPath("mite", "textures/entity/creeper/infernal_creeper.png");

	public MiteInfernalCreeperRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(CreeperRenderState state) {
		return INFERNAL_CREEPER;
	}
}
