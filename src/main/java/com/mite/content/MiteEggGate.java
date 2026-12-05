package com.mite.content;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/**
 * canonical {@code ze.tryEntityInteraction:43-52}（刷怪蛋作用于**成年个体** ⇒ 生成同类幼体）的
 * **蛋→父体资格门**：
 *
 * <pre>
 * if (entity instanceof nk) {                                  // nk = EntityAgeable（现代 AgeableMob）
 *    Class entity_class = nt.a(item_stack.getItemSubtype());   // 蛋的子类型 → 实体**类**（{@code nt:17-21} 的 {@code d} 表）
 *    if (entity_class == null || !entity_class.isAssignableFrom(entity.getClass())) return false;
 *    if (player.onClient()) return true;                       // 客户端：同类门通过即「已处理」（挥手）
 *    ... nk newborn = entity_ageable.a(entity_ageable);        // = sf.b(nk) 等：幼体 = 父体运行期实际类
 * }
 * </pre>
 *
 * 现代 {@link SpawnEggItem#spawnsEntity} 是**精确类型相等**
 * （{@code Objects.equals(getType(itemStack), type)}）⇒ 父类蛋对子类动物失败。
 * 现代 {@code EntityType.getBaseClass():452-455} **恒返回 {@code Entity.class}**（无子类覆写）⇒ 无法据类型取实体类；
 * 端口以注册期显式登记的「蛋类型 → 额外接受的候选类型」承载（= canonical {@code id→Class} 表 + {@code isAssignableFrom}
 * 的等价表达）。**禁止为判断类型 create 实体**（会改变实体 RNG / 初始化副作用）。
 *
 * <p><b>为何用「类型集合」而非「类」</b>：现代 26.3 的类层次与 R196 不一致 ——
 * R196 {@code rw}(MushroomCow) extends {@code rr}(Cow)，现代 {@code MushroomCow} 与 {@code Cow} 是**并列**
 * （皆 {@code extends AbstractCow}）⇒ 类比较无法表达该父子关系，必须显式登记。
 * 表外类型回退为**精确相等**（两者无父子关系时与 canonical 等价）。
 */
public final class MiteEggGate {
	private MiteEggGate() {
	}

	/** 蛋类型 → 除自身外**额外**接受（可生成同类幼体）的候选类型。 */
	private static final Map<EntityType<?>, Set<EntityType<?>>> EXTRA_ACCEPTS = new LinkedHashMap<>();

	/** 由 {@link MiteEntities#register()} 在 mod 初始化期（注册表已就绪）调用。 */
	public static void acceptAlso(EntityType<?> eggType, EntityType<?>... candidates) {
		EXTRA_ACCEPTS.put(eggType, Set.of(candidates));
	}

	/**
	 * canonical {@code ze:45-48}：该刷怪蛋能否作用于 {@code candidate}（成年个体）。
	 * 未登记蛋类型 ⇒ 精确相等（现代语义）。
	 */
	public static boolean acceptsEggFor(ItemStack eggStack, Mob candidate) {
		EntityType<?> eggType = SpawnEggItem.getType(eggStack);

		if (eggType == null) {
			return false;
		}

		if (eggType == candidate.getType()) {
			return true;
		}

		Set<EntityType<?>> extra = EXTRA_ACCEPTS.get(eggType);
		return extra != null && extra.contains(candidate.getType());
	}
}
