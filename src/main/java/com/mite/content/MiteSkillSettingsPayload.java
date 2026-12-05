package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * R196 {@code Packet85SimpleSignal(EnumSignal.skills).setBoolean(x)}（命令 {@code aa:185}/{@code aa:195}
 * 在 {@code /skills on|off} 切换后 `player.sendPacket(...)`）在端口的等价包。
 *
 * <p>R196 发送方向：**仅发给执行命令的玩家**（不是广播）——用于把服务端的 {@code are_skills_enabled}
 * 同步到该玩家的客户端 {@code WorldInfoShared.are_skills_enabled}。端口默认关闭技能系统（D-0059 A 案），
 * 且无 UI 消费该值；本包只负责"开关变化时通知客户端"这一 canonical 语义，由
 * {@link com.mite.client.MiteSkillSettingsClient} 作只读镜像。
 */
public record MiteSkillSettingsPayload(boolean enabled) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteSkillSettingsPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "skill_settings"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteSkillSettingsPayload> CODEC =
			CustomPacketPayload.codec(MiteSkillSettingsPayload::write, MiteSkillSettingsPayload::new);

	private MiteSkillSettingsPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readBoolean());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBoolean(this.enabled);
	}

	@Override
	public CustomPacketPayload.Type<MiteSkillSettingsPayload> type() {
		return TYPE;
	}
}
