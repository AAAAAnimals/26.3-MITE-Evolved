package com.mite.content;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OPT-25/26 (2026-11-11): shared, read-once cache of the shipped {@code /data/mite/reference/*.tsv} resources.
 * Several classes used to read and split the same file (e.g. {@code port_to_r196_ids.tsv}) independently.
 * Only the raw lines are shared; each caller keeps its own parsing, so the resulting tables are unchanged.
 */
public final class MiteReferenceTables {
	private static final Map<String, List<String>> LINES = new ConcurrentHashMap<>();
	private static volatile Map<String, Integer> tooltipIds;

	private MiteReferenceTables() {
	}

	/** All lines of a reference resource (absolute classpath path), cached; empty list when missing. */
	public static List<String> lines(String resource) {
		return LINES.computeIfAbsent(resource, MiteReferenceTables::read);
	}

	private static List<String> read(String resource) {
		try (InputStream in = MiteReferenceTables.class.getResourceAsStream(resource)) {
			if (in == null) {
				return List.of();
			}
			String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			return List.of(text.split("\r?\n", -1));
		} catch (IOException exception) {
			return List.of();
		}
	}

	/**
	 * Tooltip legacy id table (formerly built inside MiteItemTooltipMixin on first hover):
	 * port id → R196 id, block rows +256 (1.6.4 block item id). Same parsing as before.
	 */
	public static Map<String, Integer> tooltipIds() {
		Map<String, Integer> cached = tooltipIds;
		if (cached != null) {
			return cached;
		}
		Map<String, Integer> map = new java.util.HashMap<>();
		for (String line : lines("/data/mite/reference/port_to_r196_ids.tsv")) {
			if (line.isEmpty() || line.charAt(0) == '#') {
				continue;
			}
			String[] c = line.split("\t");
			if (c.length >= 3) {
				try {
					int id = Integer.parseInt(c[2]);
					if ("block".equals(c[1])) {
						id += 256;
					}
					map.put(c[0], id);
				} catch (NumberFormatException ignored) {
				}
			}
		}
		tooltipIds = map;
		return map;
	}
}
