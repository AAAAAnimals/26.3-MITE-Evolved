package com.mite.content;

/**
 * R196 金属桶材质（canonical {@code EnumEquipmentMaterial} + {@code wr.getChanceOfMeltingWhenFilledWithLava:379-382}）。
 *
 * <p>材质名 = {@code EnumEquipmentMaterial.name}，同时是 R196 贴图子目录名（{@code wr.java:12}
 * {@code "buckets/" + material.name + "/"}）；{@code durability} 见 {@code EnumEquipmentMaterial:7-13}
 * （copper/silver/gold=4、iron=8、ancient_metal=16、mithril=64、adamantium=256）。
 */
public enum MiteBucketMetal {
	COPPER("copper", 4.0F),
	SILVER("silver", 4.0F),
	GOLD("gold", 4.0F),
	IRON("iron", 8.0F),
	MITHRIL("mithril", 64.0F),
	ADAMANTIUM("adamantium", 256.0F),
	ANCIENT_METAL("ancient_metal", 16.0F);

	private final String textureName;
	private final float durability;

	MiteBucketMetal(String textureName, float durability) {
		this.textureName = textureName;
		this.durability = durability;
	}

	public String textureName() {
		return this.textureName;
	}

	public float durability() {
		return this.durability;
	}

	/** 工具台/配方门槛档位（= 该材质耐久，{@code MiteToolTable} 常量同值）。 */
	public int tier() {
		return switch (this) {
			case COPPER -> MiteToolTable.COPPER;
			case SILVER -> MiteToolTable.SILVER;
			case GOLD -> MiteToolTable.GOLD;
			case IRON -> MiteToolTable.IRON;
			case MITHRIL -> MiteToolTable.MITHRIL;
			case ADAMANTIUM -> MiteToolTable.ADAMANTIUM;
			case ANCIENT_METAL -> MiteToolTable.ANCIENT_METAL;
		};
	}

	/**
	 * canonical {@code wr.getChanceOfMeltingWhenFilledWithLava:379-382}：
	 * {@code adamantium = 0.0F}；{@code gold = 0.2F}；其余 {@code 0.01F * (akc.mithril.durability / material.durability)}。
	 * ⇒ copper=silver=0.16、iron=0.08、mithril=0.01、ancient_metal=0.04、adamantium=0.0、gold=0.2。
	 */
	public float meltChance() {
		if (this == ADAMANTIUM) {
			return 0.0F;
		}
		if (this == GOLD) {
			return 0.2F;
		}
		return 0.01F * (64.0F / this.durability);
	}
}
