package com.mite.mixin.client;

import com.mite.content.MiteStatusResistance;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 鼠标灵敏度「加速/减速」除子（工单 O-195 · SC-03 同族）。
 *
 * <p><b>canonical {@code bfe.java:738-756}（鼠标视角更新）</b>：
 * <pre>
 *    float var3 = this.q.u.c * 0.6F + 0.2F;                       // 灵敏度曲线
 *    float var4 = var3 * var3 * var3 * 8.0F;
 *    if (this.q.h.zoomed) {
 *       var4 /= 4.0F;                                             // ← O-193（R196ZoomMouseMixin）已接
 *    }
 *    ...
 *    float overall_speed_modifier = this.q.h.getSpeedBoostVsSlowDown();   // bfe.java:749
 *    if (overall_speed_modifier < 0.0F) {                                 // bfe.java:750（只在 <0 时生效）
 *       if (overall_speed_modifier < -0.8F) {                             // bfe.java:751
 *          overall_speed_modifier = -0.8F;                                // bfe.java:752（下夹 -0.8F）
 *       }
 *       var4 /= 1.0F - overall_speed_modifier * 15.0F;                     // bfe.java:755（÷(1+15|m|)，最多 ÷13）
 *    }
 * </pre>
 *
 * <p>26.3 同一曲线的落点 = {@code MouseHandler.turnPlayer(double):319-322} 的 {@code sens}（该方法内第 3 个
 * double 局部，ordinal=2）⇒ 本 mixin 与 {@link R196ZoomMouseMixin}（zoom ÷4）**作用在同一个局部**，
 * 两者都是"除法"⇒ 数值上与 canonical「先 ÷4 再 ÷(1−m·15)」等价（除法可交换）。
 *
 * <p>值来源 = 端口既有 {@link MiteStatusResistance#speedBoostVsSlowDown(LivingEntity)}
 * （R196 {@code of.java:2013-2028}；减速药水 −0.2/级、迅捷 +0.2/级、蛛网 −0.75、麻痹抗性折减）⇒ **本处只接消费点**。
 * 范围：仅本地玩家（canonical {@code this.q.h}）。
 */
@Mixin(MouseHandler.class)
public class R196MouseSlowdownMixin {
	/** R196 {@code bfe.java:751-752}：下夹 {@code -0.8F}。 */
	private static final float MIN_SPEED_MODIFIER = -0.8F;
	/** R196 {@code bfe.java:755}：除数系数 {@code 15.0F}。 */
	private static final float SENSITIVITY_SLOWDOWN_FACTOR = 15.0F;

	@ModifyVariable(method = "turnPlayer", at = @At("STORE"), ordinal = 2)
	private double mite$slowdownMouseSpeed(double sens) {
		Minecraft minecraft = Minecraft.getInstance();

		if (!(minecraft.player instanceof LocalPlayer player)) {
			return sens;
		}

		float modifier = MiteStatusResistance.speedBoostVsSlowDown(player);

		if (modifier >= 0.0F) {
			return sens;                       // canonical bfe.java:750：非负不加成
		}

		if (modifier < MIN_SPEED_MODIFIER) {
			modifier = MIN_SPEED_MODIFIER;     // canonical bfe.java:751-752
		}

		return sens / (1.0F - modifier * SENSITIVITY_SLOWDOWN_FACTOR);   // canonical bfe.java:755
	}
}
