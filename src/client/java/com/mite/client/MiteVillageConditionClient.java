package com.mite.client;

/**
 * R196 客户端 {@code WorldInfoShared.village_conditions} 的镜像（canonical {@code bcw:159} 登录赋值、
 * {@code bcw:1119-1120} 广播赋值）。
 *
 * <p>R196 客户端仅在 {@code hn:76} 之外无独立玩法消费者（{@code aa.villages} 命令读服务端共享值）；
 * 本类作为同源只读来源供后续 HUD/GUI（附属窗）消费，不自行推导。
 */
public final class MiteVillageConditionClient {
	private MiteVillageConditionClient() {
	}

	private static int villageConditions;

	/** R196 {@code setVillageConditions(byte)}（登录 {@code bcw:159} / 广播 {@code bcw:1119-1120}）。 */
	public static void set(int conditions) {
		villageConditions = conditions;
	}

	public static int villageConditions() {
		return villageConditions;
	}

	/** 断线/换世界清理（客户端 WorldInfo 随连接重建）。 */
	public static void clear() {
		villageConditions = 0;
	}
}
