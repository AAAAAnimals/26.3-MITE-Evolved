package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.resources.Identifier;

/** om:2-52 declaration order, sizes and rarity; ol:14-25 consumes this order. */
public final class MitePaintings {
	public record Art(Identifier id, int width, int height, int rarity, String name) {}
	public static final List<Art> ARTS = load();
	public static final Set<Identifier> IDS = ARTS.stream().map(Art::id).collect(Collectors.toUnmodifiableSet());

	private MitePaintings() {}

	private static List<Art> load() {
		try (var input = MitePaintings.class.getResourceAsStream("/mite/r196_paintings.tsv")) {
			if (input == null) throw new IllegalStateException("Missing R196 painting table");
			try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
				List<Art> arts = reader.lines().filter(line -> !line.isBlank() && !line.startsWith("#"))
						.map(line -> {
							String[] fields = line.split("\t");
							return new Art(Identifier.parse(fields[0]), Integer.parseInt(fields[1]),
									Integer.parseInt(fields[2]), Integer.parseInt(fields[3]), fields[4]);
						}).toList();
				if (arts.size() != 51 || arts.stream().map(Art::id).distinct().count() != 51) {
					throw new IllegalStateException("R196 requires 51 distinct paintings");
				}
				return arts;
			}
		} catch (java.io.IOException error) {
			throw new ExceptionInInitializerError(error);
		}
	}
}
