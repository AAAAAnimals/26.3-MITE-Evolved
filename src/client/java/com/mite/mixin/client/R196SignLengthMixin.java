package com.mite.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * canonical R196 告示牌编辑：**每行固定 15 字符**上限（关闭时发 {@code fz} 四行数据；
 * 链记录 {@code chains-raycast-intercepts.md:7762}）。
 *
 * <p>现代 {@code AbstractSignEditScreen} 按**像素宽度**截断（宽度随字体/缩放变化），
 * 窄字符可能容 20+、宽字符只容 8-10；且分 front/back 两面。</p>
 *
 * <p>这里在 {@code setMessage(newMessage)}（{@code AbstractSignEditScreen.java:250-257}）
 * 写入前把整行硬截到 15 个字符，回到 R196 的“按字符数”语义。注意：R196 另有“允许字符表”过滤，
 * 与 1.6.4 聊天过滤不可等价，未在本 mixin 复刻（已在 FIX-VERIFY 备注）。</p>
 */
@Mixin(AbstractSignEditScreen.class)
public class R196SignLengthMixin {
	@ModifyVariable(method = "setMessage", at = @At("HEAD"), argsOnly = true)
	private String mite$limitFifteenChars(String newMessage) {
		if (newMessage == null) {
			return null;
		}

		// 按码点截断，避免拆坏代理对（R196 是 UTF-16 单字符计，等价于按 char 计；此处用码点更安全）
		if (newMessage.length() <= 15) {
			return newMessage;
		}

		int end = 15;
		if (Character.isHighSurrogate(newMessage.charAt(end - 1))) {
			end -= 1;
		}

		return newMessage.substring(0, end);
	}
}
