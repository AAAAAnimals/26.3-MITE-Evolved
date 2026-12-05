package com.mite.content;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;

/** aet.d:315-317 -> adr.pending_sand_falls -> aee 的交错整数对；旧版本待邻居处理前不能丢失。 */
public final class MitePendingSandFalls {
	public static final AttachmentType<List<Integer>> TYPE = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "pending_sand_falls"), Codec.INT.listOf());

	public static List<Integer> encode(Map<Integer, Integer> pending) {
		java.util.ArrayList<Integer> pairs = new java.util.ArrayList<>(pending.size() * 2);
		for (Map.Entry<Integer, Integer> entry : pending.entrySet()) {
			pairs.add(entry.getKey());
			pairs.add(entry.getValue());
		}
		return List.copyOf(pairs);
	}

	public static Map<Integer, Integer> decode(List<Integer> pairs) {
		Map<Integer, Integer> pending = new HashMap<>();
		for (int i = 0; i < pairs.size(); i += 2) pending.put(pairs.get(i), pairs.get(i + 1));
		return pending;
	}

	public static void register() { }
	private MitePendingSandFalls() { }
}
