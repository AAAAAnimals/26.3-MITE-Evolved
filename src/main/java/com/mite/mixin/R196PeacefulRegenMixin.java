package com.mite.mixin;

import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 主线 01 P1-3：和平难度每秒回 1 HP。
 *
 * <p><b>canonical</b>（{@code reference/MITE-R196-verified-src/uf.java:665-667}，位于
 * {@code uf.java:650 public void c()} 内、{@code :669 this.bn.k()} 与 {@code :671 super.c()} 之前）：
 * <pre>
 * if (this.q.r == 0 &amp;&amp; this.aN() &lt; this.aT() &amp;&amp; this.q.O().b("naturalRegeneration") &amp;&amp; this.ac % 20 * 12 == 0) {
 *    this.f(1.0F);
 * }
 * </pre>
 * 其中 {@code q.r} = 世界难度序号（0 = 和平）、{@code aN()/aT()} = 当前/最大生命、{@code q.O().b(...)} = 游戏规则
 * {@code naturalRegeneration}、{@code ac} = {@code ticksExisted}、{@code f(float)} = {@code of.java:650 heal(amount, getHealFX())}
 * （{@code of.java:641-648} 仅在 {@code 当前生命 > 0} 时生效）。
 *
 * <p><b>现代落点</b>：{@code Player.tick()} 头部（{@code Player.java:233}，早于 {@code :262 super.tick()}）。
 * canonical 的检查在 {@code EntityPlayer.c()} 顶部、{@code super.c()} 之前，故同 tick 内先回血后结算伤害；
 * 现代若挂在 {@code ServerPlayer.tick} 尾部则顺序相反（同 tick 致命伤会先致死再回血，属于可观察差异）。
 *
 * <p><b>相位</b>：canonical 的 {@code ac} 在 {@code World.updateEntities} 里先自增
 * （{@code abw.java:2514 var2.ac++;} / {@code :2678 par1Entity.ac++;}）再调实体 tick，
 * 故 {@code uf:665} 读到的是**本 tick 序号**（1 起算）；现代 {@code tickCount} 在
 * {@code Entity.baseTick}（{@code Entity.java:532 this.tickCount++;}，由 {@code :262 super.tick()} 触发）才自增，
 * 此处 HEAD 仍是上一值 ⇒ 用 {@code tickCount + 1} 对齐相位。
 *
 * <p><b>侧别</b>：canonical 客户端也执行（无 {@code isRemote} 门）；现代服务端权威，客户端重复回血会被同步覆盖，
 * 故仅在服务端结算（登记为现代适配，不改变任何可观察数值）。
 */
@Mixin(Player.class)
public abstract class R196PeacefulRegenMixin {

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$peacefulRegeneration(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (!(self.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
			return;
		}

		if (serverLevel.getDifficulty() == Difficulty.PEACEFUL                     // uf:665 this.q.r == 0
				&& self.getHealth() < self.getMaxHealth()                           // uf:665 this.aN() < this.aT()
				&& serverLevel.getGameRules().get(GameRules.NATURAL_HEALTH_REGENERATION) // uf:665 this.q.O().b("naturalRegeneration")
				&& (self.tickCount + 1) % 20 == 0) {                                // uf:665 this.ac % 20 * 12 == 0
			self.heal(1.0F);                                                    // uf:666 this.f(1.0F)
		}
	}
}
