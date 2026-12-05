package com.mite.mixin;

import com.mite.content.MiteGelatinousContact;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 {@code of.collided_with_gelatinous_cube} 的**玩家侧**两段（canonical {@code uf.java:712} 清位 +
 * {@code uf.java:1630-1633} 消费），对应 W01 的 F-0689 半边。置位侧在立方体血统：
 * {@code EntityCubic.java:322-324} ⇒ 端口 {@code R196AbstractCubeMobMixin:129-131} 调
 * {@link MiteGelatinousContact#mark(Player)}（W05 已落）。
 *
 * <h2>canonical</h2>
 * <pre>
 * uf:704-720（moveEntityWithHeading 内，aN() &gt; 0 时）
 *   Box var4 = 有乘客 ? E.a(o.E).b(1.0, 0.0, 1.0) : E.b(1.0, 0.5, 1.0);
 *   this.collided_with_gelatinous_cube = false;          // :712 清位
 *   List var5 = this.q.b(this, var4);                     // :713 实体扫描 → 立方体 b_(uf) 可能置位
 *   for (...) this.r(var7);                               // :715-719
 * uf:1630-1635（moveEntityWithHeading 的普通分支）
 *   if (this.collided_with_gelatinous_cube) { par1 *= 0.4F; par2 *= 0.4F; }   // :1630-1633
 *   super.e(par1, par2);                                 // :1635
 * </pre>
 *
 * <h2>端口映射</h2>
 * <p>消费点：26.3 的 {@code Player.travel(Vec3 input)}（{@code Player.java:1389}）等价于
 * {@code moveEntityWithHeading} 的输入合成阶段，故用 {@code @ModifyVariable(argsOnly=true)} 把入参的水平分量
 * 乘 0.4（canonical 缩放的是 strafe/forward 两个**输入分量**）。竖直分量不动（canonical 也不缩放竖直）。
 *
 * <p><b>为什么没有单独的「tick 头清位」注入</b>：canonical 的清位、置位、消费三段都在**同一次**
 * {@code moveEntityWithHeading} 调用内完成（清位 → 扫描 → 消费）。26.3 的立方体置位发生在立方体自己的
 * tick（{@code R196AbstractCubeMobMixin} 的接触处理）而**不在** {@code travel} 内，所以若在
 * {@code Player.tick} 头清位，会把上一 tick 立方体刚置的位在消费前抹掉 ⇒ 标志永不生效。故这里只保留
 * 「读后清」的原子消费（{@link MiteGelatinousContact#slowDown(Player)}，与 {@code uf:1630} 的读位等价，
 * 且保证一次置位只换一次减速），清位职责由消费本身承担。这一相位差已登记进回执的 knownDifferences。
 *
 * <h2>登记（knownDifferences）</h2>
 * <ul>
 *   <li>相位差：canonical 同一调用内「清位→扫描→消费」，端口是「立方体 tick 置位 → 下一次 {@code travel}
 *       读后清并缩放」⇒ 生效时间最多晚 1 tick（同 tick 内的遮挡/分离判定不受影响，因为置位仍受
 *       reach/LoS 门约束，见 {@code R196AbstractCubeMobMixin:122-131}）。</li>
 *   <li>缩放对象：canonical 缩的是输入分量后再由 {@code super.e} 施加加速/摩擦；26.3 缩放的是
 *       {@code travel} 收到的合成位移 ⇒ 恒定输入下等效为水平 ×0.4，加减速项不完全等价。</li>
 *   <li>客户端：{@link MiteGelatinousContact} 只在服务端被置位（26.3 的 {@code dealDamage} 走
 *       {@code hurtServer}），故客户端 {@code travel} 不会减速 —— 服务端位移权威，仅缺少客户端预测手感，
 *       已由 {@code MiteGelatinousContact} 类 javadoc 的「登记」节记录。</li>
 * </ul>
 *
 * <p><b>需主窗把本类登记进 {@code mite.mixins.json}（本窗口不改注册文件）。</b>
 */
@Mixin(Player.class)
public abstract class R196GelatinousContactMixin {
	/**
	 * canonical {@code uf:1630-1633}：按位把水平输入乘 0.4；读后清位（对应 {@code uf:712} 的「重新计数」语义）。
	 *
	 * @param input {@code Player.travel} 的入参（合成位移）
	 * @return 命中减速时水平分量 ×0.4 的新向量，竖直分量不变
	 */
	@ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
	private Vec3 mite$r196SlowDownOnGelatinousContact(Vec3 input) {
		Player self = (Player) (Object) this;
		if (!MiteGelatinousContact.slowDown(self)) {
			return input;
		}
		return new Vec3(input.x * 0.4D, input.y, input.z * 0.4D);
	}
}
