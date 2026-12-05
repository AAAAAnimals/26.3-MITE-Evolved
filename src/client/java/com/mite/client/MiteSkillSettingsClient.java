package com.mite.client;

/**
 * R196 客户端 {@code WorldInfoShared.are_skills_enabled} 的只读镜像（canonical {@code aa:185}/{@code aa:195}
 * 的 {@code Packet85SimpleSignal(EnumSignal.skills)} 接收侧）。
 *
 * <p>端口技能系统默认关闭且无 UI 消费（D-0059 A 案）；本类只作为同源只读来源存在，
 * 不自行推导、不暴露玩法入口。
 */
public final class MiteSkillSettingsClient {
	private MiteSkillSettingsClient() {
	}

	private static boolean skillsEnabled;

	/** R196 {@code Packet85SimpleSignal(EnumSignal.skills).setBoolean(x)}。 */
	public static void set(boolean enabled) {
		skillsEnabled = enabled;
	}

	public static boolean skillsEnabled() {
		return skillsEnabled;
	}

	/** 断线/换世界清理（客户端 WorldInfo 随连接重建）。 */
	public static void clear() {
		skillsEnabled = false;
	}
}
