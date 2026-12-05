package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * MITE 亡魂战士。出处：{@code EntityRevenant}（{@code extends tw}＝僵尸）。
 *
 * <ul>
 *   <li>{@code az():10-17}：followRange 40、movementSpeed 0.26、attackDamage 7、maxHealth 30、
 *       {@code bp}(spawnReinforcements) {@code = rand*0.1}。</li>
 *   <li>{@code addRandomWeapon:20-33}：权重 {锈铁剑 2}，世界天数 ≥10 加 {锈铁战斧 1}、≥20 加 {锈铁战锤 1}；
 *       用 {@code mi.a(Random,Collection)}（{@code nextInt(Σ权重)} 后逐项减权）选取。</li>
 *   <li>{@code addRandomEquipment:36-42}：另给锈铁靴/腿/胸/头。</li>
 *   <li>{@code bv():66-68} = 1（生成组大小）。{@code getExperienceValue} ×3（{@code of:2521}=5 → 15）。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：{@code randomizeForMob}（R196 随机耐久/品质）以裸物品近似；
 * {@code isInTournamentMode} 端口无对应（恒 false）。锈铁护甲已按 R196 装备（图标取自 R196 资源包；
 * 穿戴层贴图来源待查）。
 */
public class MiteRevenant extends Zombie {
	public MiteRevenant(EntityType<? extends Zombie> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196
	}

	@Override
	public EntityType<? extends Zombie> getType() {
		return MiteEntities.REVENANT;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityRevenant.az():10-17：followRange 40、movementSpeed 0.26、attackDamage 7、maxHealth 30。
		// `zombie.spawnReinforcements = rand*0.1`（tw:6）由现代 Zombie:539 同式赋值（`random.nextDouble()*0.1F`）。
		return Zombie.createAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.ARMOR, 0.0);
	}

	/** R196 {@code bv():66-68} = 1。 */
	@Override
	public int getMaxSpawnClusterSize() {
		return 1;
	}

	/** R196 {@code addRandomWeapon:20-33}（权重选取，RNG 顺序按 {@code mi.a}）。 */
	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		// 不调用 super：R196 addRandomEquipment 完整设定装备，避免现代僵尸默认装备混入。
		long day = MiteWorldAchievements.dayOfWorld(this.level());
		List<Item> items = new ArrayList<>();
		List<Integer> weights = new ArrayList<>();

		items.add(item("mite:rusted_iron_sword"));
		weights.add(2);

		if (day >= 10) {
			items.add(item("mite:rusted_iron_battleaxe"));
			weights.add(1);
		}

		if (day >= 20) {
			items.add(item("mite:rusted_iron_warhammer"));
			weights.add(1);
		}

		int total = 0;
		for (int weight : weights) {
			total += weight;
		}

		int roll = random.nextInt(total);

		for (int i = 0; i < items.size(); i++) {
			roll -= weights.get(i);

			if (roll < 0) {
				Item chosen = items.get(i);

				if (chosen != null) {
					ItemStack weapon = new ItemStack(chosen);
					weapon = MiteMobEquipment.randomizeForMob(this, weapon, true); // R196 randomizeForMob
					this.setItemSlot(EquipmentSlot.MAINHAND, weapon);
				}

				break;
			}
		}

		// R196 addRandomEquipment:36-42：另给锈铁靴/腿/胸/头（顺序同 R196）。
		setArmor(EquipmentSlot.FEET, "mite:rusted_iron_boots");
		setArmor(EquipmentSlot.LEGS, "mite:rusted_iron_leggings");
		setArmor(EquipmentSlot.CHEST, "mite:rusted_iron_chestplate");
		setArmor(EquipmentSlot.HEAD, "mite:rusted_iron_helmet");
	}

	private void setArmor(EquipmentSlot slot, String id) {
		Item armor = item(id);

		if (armor != null) {
			ItemStack stack = new ItemStack(armor);
			stack = MiteMobEquipment.randomizeForMob(this, stack, true); // R196 randomizeForMob
			this.setItemSlot(slot, stack);
		}
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
	}
}
