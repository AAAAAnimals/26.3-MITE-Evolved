package com.mite.client;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/**
 * R196 客户端选项 {@code aul} 的**端口最小自建持久化**（总经理 2026-10-14 裁决：端口无客户端配置设施 ⇒ 自建最小实现，不得整条登记为缺口）。
 *
 * <p>canonical {@code aul}：`:52` 默认 **true**；`:644-645` 读键 {@code heldItemTooltips}；`:729` 写
 * {@code "heldItemTooltips:" + this.D}。端口以 {@code config/mite-client.properties}（{@code java.util.Properties}，键 {@code heldItemTooltips}）
 * 承载，**默认 true**；文件缺失/不可读/无键 ⇒ 用默认。
 *
 * <p><b>登记（差异）</b>：R196 有设置界面（{@code aul}）；端口**无** MITE 设置屏 ⇒ 本批只落**持久化 + 取值 + 写回**，
 * **切入口（设置屏/按键）未接**（登记为缺口，不冒称设置界面等价）。
 */
public final class MiteClientOptions {
	private static final String FILE_NAME = "mite-client.properties";
	private static final String KEY_HELD_ITEM_TOOLTIPS = "heldItemTooltips";

	private static volatile Boolean heldItemTooltips; // OPT-33

	private MiteClientOptions() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/** canonical {@code aul:644-645}：{@code heldItemTooltips}（默认 true）。 */
	public static boolean heldItemTooltips() {
		Boolean v = heldItemTooltips;
		if (v != null) return v;
		synchronized (MiteClientOptions.class) {
			if (heldItemTooltips == null) {
				heldItemTooltips = Boolean.valueOf(load().getProperty(KEY_HELD_ITEM_TOOLTIPS, "true"));
			}
			return heldItemTooltips;
		}
	}

	/** canonical {@code aul:729}：写回 {@code "heldItemTooltips:" + D}（端口写 properties 键）。 */
	public static synchronized void setHeldItemTooltips(boolean value) {
		heldItemTooltips = value;
		Properties properties = load();
		properties.setProperty(KEY_HELD_ITEM_TOOLTIPS, Boolean.toString(value));
		save(properties);
	}

	private static Properties load() {
		Properties properties = new Properties();

		try {
			Path path = file();

			if (Files.isRegularFile(path)) {
				try (InputStream in = Files.newInputStream(path)) {
					properties.load(in);
				}
			}
		} catch (Exception ignored) {
			// 读取失败 ⇒ 用默认（R196 亦在缺文件时回落默认）
		}

		return properties;
	}

	private static void save(Properties properties) {
		try {
			Path path = file();
			Files.createDirectories(path.getParent());

			try (OutputStream out = Files.newOutputStream(path)) {
				properties.store(out, "MITE client options (R196 aul)");
			}
		} catch (Exception ignored) {
			// 写失败不致命；下次启动回默认
		}
	}
}
