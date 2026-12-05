package com.mite.mixin.client;

import com.mite.content.MiteSessionStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-03 P3/P4：R196 General 统计页单行绘制（canonical {@code awu.a(int,int,int,int,bfq)}，awu.java:37-50）。
 *
 * <p>P3（双视图）：R196 {@code awr.this_world_only} 默认 true，且每次 {@code awr.A_()}（awr.java:23-24）重置为 true；
 * 切换按钮 id 4 只在 {@code atv.inDevMode()} 时加入（awr.java:47-54）。“所有世界”视图读取的是 profile 级
 * {@code blv}（.minecraft/stats/ 文件，awr.c(this.a).a(var6)），26.3 没有该存储 ⇒ 非 dev 模式下 R196 玩家
 * 永远只看到 this-world 视图，本端口按此实现；dev 切换与 profile 视图登记为缺口。
 * this-world 取值（awu.java:41-47）：值 = {@code PlayerStatsHelper.getValueOnClient(stat)}（= 客户端同步的
 * 当前世界玩家统计，宿主 {@code StatsScreen.stats}）；createWorld 行 = {@code MinecraftServer.F()==null ? "0" : "1"}
 * （集成服务器存在 ⇔ 宿主 {@code Minecraft.getSingleplayerServer()!=null}）；leaveGame 行 = startGame 值 - 1。
 *
 * <p>P4（布局）：awg 槽位 x0 = 屏宽/2 - 92 - 16（awg.java:255），行高 10（awu ctor 最后参数），标签 x = x0+2，
 * 值右对齐到 x0+2+213，y = 行顶 + 1，奇偶行色 0xFFFFFF / 0x909090（awu.java:39/50）。
 */
@Mixin(targets = "net.minecraft.client.gui.screens.achievement.StatsScreen$GeneralStatisticsList$Entry")
public abstract class R196StatisticsGeneralRowMixin {
	/** canonical awr.this_world_only（awr.java:12，A_() 中重置为 true）；26.3 无 profile 统计文件，恒 true。 */
	private static final boolean MITE_THIS_WORLD_ONLY = true;

	@Shadow @Final private Stat<Identifier> stat;
	@Shadow @Final private Component statDisplay;
	/** awu.a(par1,...) 的 par1 = la.c 序号；列表构造时按 addEntry 顺序编号（计数器由 R196StatisticsGeneralMixin 在列表 <init> HEAD 清零）。 */
	@org.spongepowered.asm.mixin.Unique private int mite$rowIndex;

	@Inject(method = "<init>", at = @At("RETURN"), require = 1)
	private void mite$assignIndex(CallbackInfo ci) {
		this.mite$rowIndex = com.mite.client.R196GeneralStatsRowIndex.next();
	}

	@Inject(method = "extractContent", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196Row(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		Font font = mc.font;
		StatsCounter counter = mc.player.getStats();
		Object self = this;
		net.minecraft.client.gui.components.ObjectSelectionList.Entry<?> entry =
				(net.minecraft.client.gui.components.ObjectSelectionList.Entry<?>) self;
		// 行左 = 列表中心 - 280/2（宿主 getRowWidth()=280）⇒ 中心 = entry.getX()+140
		int center = entry.getX() + 140;
		int par2 = center - 92 - 16;            // awg.java:255
		int par3 = entry.getY();                // awg.java:261 var19（行顶）
		int index = mite$index(entry);
		int color = index % 2 == 0 ? 0xFFFFFFFF : 0xFF909090; // awu.java:39/50 16777215 : 9474192
		graphics.text(font, this.statDisplay, par2 + 2, par3 + 1, color);
		String value;
		if (MITE_THIS_WORLD_ONLY) {
			value = this.stat.format(counter.getValue(this.stat)); // awu.java:43
			Identifier id = this.stat.getValue();
			if (id.equals(MiteSessionStats.CREATE_WORLD)) {        // awu.java:44-45 la.g
				value = mc.getSingleplayerServer() == null ? "0" : "1";
			} else if (this.stat == Stats.CUSTOM.get(Stats.LEAVE_GAME)) { // awu.java:46-47 la.j
				value = "" + ((long) counter.getValue(Stats.CUSTOM.get(MiteSessionStats.START_GAME)) - 1L);
			}
		} else {
			value = this.stat.format(counter.getValue(this.stat));
		}
		graphics.text(font, value, par2 + 2 + 213 - font.width(value), par3 + 1, color); // awu.java:50
		ci.cancel();
	}

	private static int mite$index(net.minecraft.client.gui.components.ObjectSelectionList.Entry<?> entry) {
		return ((R196StatisticsGeneralRowMixin) (Object) entry).mite$rowIndex;
	}
}
