package com.mite.content;

import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;

/**
 * R196 {@code EntityArachnid} 的网数（{@code num_webs}）初始化与投掷间隔判定。
 *
 * <ul>
 *   <li>{@code EntityArachnid:7-12}：新生蜘蛛携带 {@code ab.nextInt(4)} 张网；相位蜘蛛
 *       （{@code EntityPhaseSpider}）不携带；普通蜘蛛（非 {@code te}、非 {@code EntityDemonSpider}）
 *       在 {@code num_webs > 0} 时再减 1；</li>
 *   <li>{@code EntityArachnid.getTicksBetweenWebThrows:54-55}：{@code te} 与 {@code EntityDemonSpider}
 *       为 200 tick，其余 500 tick。</li>
 * </ul>
 *
 * <p><b>AI-A16（2026-11-11 核对）</b>：抽取时机已与 R196 {@code EntityArachnid:7-8} 一致——
 * {@code SpiderWebMixin#mite$initWebs} 在 Spider 构造器 RETURN（服务端）调用本方法；读档时存档值覆盖
 * （{@code EntityArachnid.a(by):34-37} 同语义）。{@code getAttachedOrCreate} 兜底仅对旧存档无字段时生效。
 */
public final class MiteSpiderWebs {
	private MiteSpiderWebs() {
	}

	/** R196 {@code EntityArachnid:7-12}。 */
	public static int initialWebs(Spider self) {
		if (self instanceof MitePhaseSpider) {
			return 0;
		}

		int webs = self.getRandom().nextInt(4);

		if (webs > 0 && !fastThrower(self)) {
			webs--;
		}

		return webs;
	}

	/** R196 {@code EntityArachnid.getTicksBetweenWebThrows:54-55}。 */
	public static boolean fastThrower(Spider self) {
		return self instanceof CaveSpider || self instanceof MiteDemonSpider;
	}
}
