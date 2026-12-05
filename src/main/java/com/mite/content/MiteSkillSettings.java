package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * R196 世界级「技能是否启用」开关（canonical {@code acd.are_skills_enabled}，由 {@code abw.areSkillsEnabled():6125-6126}
 * → {@code this.x.areSkillsEnabled()} 读取；命令 {@code aa:181-199} 可 enable/disable）。
 *
 * <p><b>默认关闭</b>：R196 技能系统是**默认关闭的半成品**——世界创建界面 {@code avb} 的 "Professions" 勾选
 * 默认 false（{@code avb:60/137/252}），且专用服务器 {@code is.java:90-91} 读完 {@code professions} 后**硬覆盖为 false**。
 * **A 案（董事长 D-0059）**：R196 把该控件**建出来就立刻隐藏**（{@code avb:90} 建按钮 → {@code avb:91 button_skills.i = false}；
 * {@code avb:264-271} 展开"更多世界选项"后又置 false）⇒ 原版**从未让玩家看到/使用**它。故端口**不暴露任何 UI 入口**，
 * 开启技能只能走命令 {@code /miteskills}（开发/对照，不进玩法）；**无自动成长**（{@code uf.addSkill} 全库唯一调用点 = {@code /learn}）。
 * 以独立 {@code SavedData}（{@code mite:skill_settings}）承载，避免改动既有 {@code mite:world_info} 的 int 编解码而破坏旧存档。
 *
 * <p><b>登记（有意收窄，不是缺项）</b>：R196 的隐藏开关在端口**不重建**——重建出来就会打破"玩家永远碰不到半成品技能系统"
 * 这一裁定。语言键 {@code selectWorld.professions} 属 R196 原包数据，保留不删。
 */
public final class MiteSkillSettings extends SavedData {
	public static final Codec<MiteSkillSettings> CODEC = Codec.BOOL.xmap(
			MiteSkillSettings::new,
			MiteSkillSettings::skillsEnabled);

	public static final SavedDataType<MiteSkillSettings> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "skill_settings"),
			MiteSkillSettings::new,
			CODEC,
			DataFixTypes.LEVEL);

	private boolean skillsEnabled;

	public MiteSkillSettings() {
		this.skillsEnabled = false; // R196 默认关闭（avb 勾选默认 false；is.java:90-91 硬覆盖 false）
	}

	private MiteSkillSettings(boolean skillsEnabled) {
		this.skillsEnabled = skillsEnabled;
	}

	public boolean skillsEnabled() {
		return this.skillsEnabled;
	}

	public void setSkillsEnabled(boolean enabled) {
		this.skillsEnabled = enabled;
		this.setDirty();
	}

	public static MiteSkillSettings of(ServerLevel level) {
		return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
	}
}
