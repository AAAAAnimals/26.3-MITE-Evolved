package com.mite.content;

/** aam/aal图形及aai:50-138的线/筋任意空格规则；非无序配方。 */
public final class MiteStartingToolRecipe {
	public enum Ingredient { EMPTY, FLINT, OBSIDIAN, STICK, STRING, SINEW, OTHER }
	private MiteStartingToolRecipe() { }
	public static boolean matches(Ingredient[] slots, int width, int height, boolean hatchet) {
		return matches(slots, width, height, hatchet ? "hatchet" : "knife", Ingredient.FLINT);
	}
	public static boolean matches(Ingredient[] slots, int width, int height, String type) {
		return matches(slots, width, height, type, Ingredient.FLINT);
	}
	/** 头部材质由 {@code head} 指定（flint 或 obsidian；canonical {@code aai:51-58} 同规则覆盖 4 flint + 4 obsidian）。 */
	public static boolean matches(Ingredient[] slots, int width, int height, String type, Ingredient head) {
		if (width < 2 || height < 2 || width > 3 || height > 3 || slots.length != width * height) return false;
		int recipeHeight = type.equals("shovel") || type.equals("axe") ? 3 : 2;
		if (height < recipeHeight) return false;
		int bindings = 0;
		for (Ingredient item : slots) if (item == Ingredient.STRING || item == Ingredient.SINEW) bindings++;
		if (bindings != 1) return false;
		// knife: X / #；hatchet: #- /  -，移除s后仍保留原2×2图形和镜像。
		for (int ox = 0; ox <= width - 2; ox++) for (int oy = 0; oy <= height - recipeHeight; oy++) {
			for (boolean mirrored : new boolean[]{true, false}) {
				boolean match = true;
				for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) {
					int px = x - ox, py = y - oy;
					Ingredient expected = Ingredient.EMPTY;
					if (px >= 0 && px < 2 && py >= 0 && py < recipeHeight) {
						if (mirrored) px = 1 - px;
						expected = switch (type) {
							case "hatchet" -> px == 1 ? Ingredient.STICK : py == 0 ? head : Ingredient.EMPTY;
							case "knife", "shovel" -> px == 0 ? (py == 0 ? head : Ingredient.STICK) : Ingredient.EMPTY;
							case "axe" -> py == 0 || py == 1 && px == 0 ? head : px == 1 ? Ingredient.STICK : Ingredient.EMPTY;
							default -> Ingredient.OTHER;
						};
					}
					Ingredient actual = slots[x + y * width];
					if (actual == Ingredient.STRING || actual == Ingredient.SINEW) actual = Ingredient.EMPTY;
					if (actual != expected) match = false;
				}
				if (match) return true;
			}
		}
		return false;
	}
}
