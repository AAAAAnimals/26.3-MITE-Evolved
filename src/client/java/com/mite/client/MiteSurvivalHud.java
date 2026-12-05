package com.mite.client;

import com.mite.content.MiteArmorProtection;
import com.mite.content.MiteStatsPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * R196 生存状态行（心 / 吸收 / 装甲 / 营养 / 空气 / 骑乘生命）的**唯一绘制者**。
 *
 * <p>canonical：{@code avj.a(int,int):653-846}（渲染入口 {@code avj:141-143}）。
 * 由 {@link com.mite.mixin.client.R196SurvivalHudMixin} 在 {@code Hud.extractPlayerHealth} 位置调用，
 * 并抑制 {@code Hud.extractVehicleHealth}，避免骑乘生命被画两遍。
 *
 * <p>坐标口径（{@code avj:665-672}）：W/H = GUI 尺寸，L=W/2-91、R=W/2+91、Y=H-39；
 * A = **属性最大生命**（R196 玩家恒 20，**不是** getMaxHealth）、B = 吸收量（{@code bn()}）。
 * 行数 = {@code ceil((A+B)/2/10)}、行距 = {@code max(10-(rows-2),3)}、装甲行 y = {@code Y-(rows-1)*行距-10}。
 *
 * <p><b>单一随机游标（统筹硬要求）</b>：每帧一次 {@code setSeed(tick*312871)}，随后按
 * canonical 顺序消费：先心行（{@code ceil(生命)<=4} 时每次遍历 {@code nextInt(2)}），再营养行
 * （{@code isHungry} 且 {@code tick%(营养*3+1)==0} 时 {@code nextInt(3)}）。两期不各自重置 seed。
 *
 * <p>数据来源：营养值/营养上限**只消费服务端同步的权威快照** {@link MiteClientStats}
 * （{@code MiteStatsPayload.nutrition()/nutritionLimit()}），**不按客户端等级另算**。
 * 生命上限由 {@code R196PlayerMaxHealthMixin}（{@code of.aT:1352}）施加到 {@code Player.getMaxHealth()}。
 */
public final class MiteSurvivalHud {
	/** R196 {@code avk.m} = {@code textures/gui/icons.png}；逐字节原包副本置于 mite 命名空间（不覆盖现代全局）。 */
	public static final Identifier ICONS = Identifier.fromNamespaceAndPath("mite", "textures/gui/icons.png");

	private static final int TEXTURE_SIZE = 256;
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	/** {@code of.ax}：本次受击前的生命（用于受伤闪烁覆盖心）。 */
	private static float lastSeenHealth = -1.0F;
	private static float oldHealth = 0.0F;

	private MiteSurvivalHud() {
	}

	public static void extract(GuiGraphicsExtractor graphics, Minecraft minecraft, int tickCount, RandomSource random) {
		Player player = minecraft.player;

		if (player == null) {
			lastSeenHealth = -1.0F;
			oldHealth = 0.0F;
			return;
		}

		float health = player.getHealth();

		if (lastSeenHealth >= 0.0F && health < lastSeenHealth) {
			oldHealth = lastSeenHealth;
		}

		lastSeenHealth = health;

		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		int xLeft = width / 2 - 91;
		int xRight = width / 2 + 91;
		int yBase = height - 39;

		// avj:654-657：受伤闪烁（af/3%2==1 且 af>=10）。
		boolean blink = player.hurtTime / 3 % 2 == 1;
		if (player.hurtTime < 10) {
			blink = false;
		}

		int currentHealth = ceil(health);            // var4 = ls.f(aN())
		int displayedOldHealth = ceil(oldHealth);    // var5 = ls.f(ax)

		random.setSeed(tickCount * 312871);          // avj:661

		MiteStatsPayload stats = MiteClientStats.get();
		// 权威营养值/上限；首包前后一律不伪造（stats==null 时不画营养槽、不消费随机）。
		int nutrition = stats != null ? stats.nutrition() : 0;
		int nutritionLimit = stats != null ? stats.nutritionLimit() : 0;
		boolean hungry = stats != null && stats.satiation() == 0; // uf:1882 isHungry = getSatiation()==0

		float attributeMaxHealth = (float) player.getAttributeValue(Attributes.MAX_HEALTH); // var14
		float absorption = player.getAbsorptionAmount();                                    // var15
		int rows = ceil((attributeMaxHealth + absorption) / 2.0F / 10.0F);                  // var16
		int spacing = Math.max(10 - (rows - 2), 3);                                         // var17
		int armorY = yBase - (rows - 1) * spacing - 10;                                     // var18
		float remainingAbsorption = absorption;                                             // var19

		// of:1146-1180 getTotalProtection(null)：自然防御（玩家 0）+ 护甲（含 protection 附魔，容差贴合）
		// + 抗性药水每级 +5；火抗在 null 源下不计。
		float armorProtection = MiteArmorProtection.tryFitToNearestInteger(
				MiteArmorProtection.totalProtection(player), 1.0E-4F);
		float potionProtection = 0.0F;

		if (player.hasEffect(MobEffects.RESISTANCE)) {
			potionProtection += (player.getEffect(MobEffects.RESISTANCE).getAmplifier() + 1) * 5.0F;
		}

		float totalProtection = armorProtection + potionProtection;
		int protectionUnits = ceil(totalProtection); // var20

		int regenIndex = -1; // var21
		if (player.hasEffect(MobEffects.REGENERATION)) {
			regenIndex = tickCount % ceil(attributeMaxHealth + 5.0F);
		}

		// ---- 装甲行 avj:681-698（10 槽固定；显示门 = 总防护>0 或穿着护甲身份）----
		if (totalProtection > 0.0F || isWearingArmor(player)) {
			for (int i = 0; i < 10; i++) {
				int x = xLeft + i * 8;

				if (i * 2 + 1 < protectionUnits) {
					blit(graphics, x, armorY, 34, 9);
				}

				if (i * 2 + 1 == protectionUnits) {
					blit(graphics, x, armorY, 25, 9);
				}

				if (i * 2 + 1 > protectionUnits) {
					blit(graphics, x, armorY, 16, 9);
				}
			}
		}

		// ---- 心行 + 吸收层 avj:702-762 ----
		int heartBase = 16;
		if (player.hasEffect(MobEffects.POISON)) {
			heartBase += 36;      // ni.u
		} else if (player.hasEffect(MobEffects.WITHER)) {
			heartBase += 72;      // ni.v
		}

		int heartV = player.level().getLevelData().isHardcore() ? 45 : 0;

		for (int i = ceil((attributeMaxHealth + absorption) / 2.0F) - 1; i >= 0; i--) {
			int blinkU = blink ? 9 : 0;
			int row = ceil((i + 1) / 10.0F) - 1;
			int x = xLeft + i % 10 * 8;
			int y = yBase - row * spacing;

			if (currentHealth <= 4) {
				y += random.nextInt(2);
			}

			if (i == regenIndex) {
				y -= 2;
			}

			// 空心背景门：仅画到当前生命上限的一半（用户 spec「灰槽不得超出上限、随等级增减」）。
			if (i < player.getMaxHealth() / 2.0F) {
				blit(graphics, x, y, 16 + blinkU, heartV);
			}

			// 受伤闪烁的旧生命高亮。
			if (blink) {
				if (i * 2 + 1 < displayedOldHealth) {
					blit(graphics, x, y, heartBase + 54, heartV);
				}

				if (i * 2 + 1 == displayedOldHealth) {
					blit(graphics, x, y, heartBase + 63, heartV);
				}
			}

			// 吸收层优先覆盖（B 剩余>0），否则当前生命。
			if (remainingAbsorption > 0.0F) {
				if (remainingAbsorption == absorption && absorption % 2.0F == 1.0F) {
					blit(graphics, x, y, heartBase + 153, heartV);
				} else {
					blit(graphics, x, y, heartBase + 144, heartV);
				}

				remainingAbsorption -= 2.0F;
			} else {
				if (i * 2 + 1 < currentHealth) {
					blit(graphics, x, y, heartBase + 36, heartV);
				}

				if (i * 2 + 1 == currentHealth) {
					blit(graphics, x, y, heartBase + 45, heartV);
				}
			}
		}

		// ---- 骑乘生命（有坐骑）或营养行（无坐骑）avj:764-827 ----
		Entity vehicle = player.getVehicle();

		if (vehicle instanceof LivingEntity mount) {
			int mountHealth = ceil(mount.getHealth());
			int mountHearts = (int) (mount.getMaxHealth() + 0.5F) / 2;
			if (mountHearts > 30) {
				mountHearts = 30;
			}

			int y = yBase;

			for (int base = 0; mountHearts > 0; base += 20) {
				int rowHearts = Math.min(mountHearts, 10);
				mountHearts -= rowHearts;

				for (int i = 0; i < rowHearts; i++) {
					int x = xRight - i * 8 - 9;
					blit(graphics, x, y, 52, 9);

					if (i * 2 + 1 + base < mountHealth) {
						blit(graphics, x, y, 88, 9);
					}

					if (i * 2 + 1 + base == mountHealth) {
						blit(graphics, x, y, 97, 9);
					}
				}

				y -= 10;
			}
		} else {
			for (int i = 0; i < 10; i++) {
				int y = yBase;
				int foodBase = 16;
				int hungerOffset = 0;

				if (player.hasEffect(MobEffects.HUNGER)) {
					foodBase += 36;   // ni.s
					hungerOffset = 13;
				}

				if (hungry && tickCount % (nutrition * 3 + 1) == 0) {
					y = yBase + (random.nextInt(3) - 1);
				}

				int x = xRight - i * 8 - 9;

				// 空心背景门：仅画到当前营养上限的一半。
				if (i < nutritionLimit / 2) {
					blit(graphics, x, y, 16 + hungerOffset * 9, 27);
				}

				if (i * 2 + 1 < nutrition) {
					blit(graphics, x, y, foodBase + 36, 27);
				}

				if (i * 2 + 1 == nutrition) {
					blit(graphics, x, y, foodBase + 45, 27);
				}
			}
		}

		// ---- 空气 avj:830-843（水中时；位于装甲行 y）----
		if (player.isEyeInFluid(FluidTags.WATER)) {
			int air = player.getAirSupply();
			int fullBubbles = ceil((air - 2) * 10.0F / 300.0F);
			int partialBubbles = ceil(air * 10.0F / 300.0F) - fullBubbles;

			for (int i = 0; i < fullBubbles + partialBubbles; i++) {
				if (i < fullBubbles) {
					blit(graphics, xRight - i * 8 - 9, armorY, 16, 18);
				} else {
					blit(graphics, xRight - i * 8 - 9, armorY, 25, 18);
				}
			}
		}
	}

	/** R196 {@code avk.b(int,int,int,int,int,int):98-108}：icons.png 为 256×256，uv 为整数像素。 */
	private static void blit(GuiGraphicsExtractor graphics, int x, int y, int u, int v) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, (float) u, (float) v, 9, 9,
				TEXTURE_SIZE, TEXTURE_SIZE);
	}

	/** R196 {@code ls.f(float):49-52}（向正无穷取整，负值为向零截断）。 */
	private static int ceil(float value) {
		int truncated = (int) value;
		return value > (float) truncated ? truncated + 1 : truncated;
	}

	/** R196 {@code of:1129-1140 isWearingArmor()}：按护甲身份（{@code instanceof wh}）判断，非按保护值。 */
	private static boolean isWearingArmor(Player player) {
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (MiteArmorProtection.isR196Armor(player.getItemBySlot(slot))) {
				return true;
			}
		}

		return false;
	}
}
