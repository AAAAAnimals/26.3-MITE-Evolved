package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;

/**
 * R196 爆炸的**源 → 双尺寸**表。R196 每次爆炸携带两个尺寸（{@code abr:18-30}
 * {@code explosion_size_vs_blocks} 与 {@code explosion_size_vs_living_entities}），
 * 现代 {@code ServerExplosion} 只有单一 {@code radius}。
 *
 * <p>canonical 各爆炸源：
 * <ul>
 *   <li>苦力怕 {@code tf:101-102}：{@code blocks = bs*0.715F}、{@code entity = bs*1.1F}；
 *       {@code bs} 默认 {@code 1.0F}（{@code tf:5}）；充能（{@code tf:103-110 bT()}）两者 {@code ×2.0}。
 *       {@code EntityInfernalCreeper:5} {@code bs *= 2.0F}。</li>
 *   <li>TNT {@code tc:67-70}：{@code 2.0F / 2.0F}。</li>
 *   <li>凋灵 {@code sm:179}：{@code 7.0F / 7.0F}。</li>
 *   <li>凋灵之首 {@code uv:57}：{@code 1.0F / 1.0F}。</li>
 *   <li>火球 {@code um:31}（{@code e=1}）：{@code 1.0F / 1.0F}。</li>
 *   <li>下界蠹虫 {@code EntityNetherspawn:62}：{@code 1.0F / 1.0F}。</li>
 * </ul>
 *
 * <p>R196 另有 {@code tb}（TNT 矿车，{@code MinecartTNT}，{@code tb.c:57-65}，尺寸
 * {@code 4.0 + rand*1.5*min(sqrt(v²),5)}）与 {@code sj}（末影水晶，{@code EndCrystal}，{@code sj:92} = {@code 6.0F/6.0F}）——
 * 端口以**现代自身已算出的 {@code radius}** 作为其双尺寸（{@code blocks == entity == radius}）：
 * 现代 {@code MinecartTNT.java:111} 已按同一式算出 {@code radius} 且源实体 = {@code this}，
 * 现代 {@code EndCrystal} 传 {@code 6.0F} 且源实体 = {@code this}。纳入后这两类也走 R196 实体伤害式（{@code abr:147-192}）。
 */
public final class MiteExplosionSizes {
	private MiteExplosionSizes() {
	}

	public record Size(float blocks, float entity) {
	}

	private static final ThreadLocal<Size> EXPLICIT_SIZE = new ThreadLocal<>();

	/** Null-source um:31 retains e/e without inventing an entity damage owner. */
	public static Size setExplicit(Size size) {
		Size previous = EXPLICIT_SIZE.get();
		if (size == null) EXPLICIT_SIZE.remove(); else EXPLICIT_SIZE.set(size);
		return previous;
	}

	public static Size of(Entity source, float radius) {
		Size explicit = EXPLICIT_SIZE.get();
		if (explicit != null) return explicit;
		if (source == null) {
			return null;
		}

		// R196 tb（TNT 矿车）/ sj（末影水晶）：双尺寸 == 现代已算出的 radius（blocks == entity == radius）。
		if (source instanceof net.minecraft.world.entity.vehicle.minecart.MinecartTNT
				|| source instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) {
			return new Size(radius, radius);
		}

		if (source instanceof Creeper creeper) {
			float bs = creeper instanceof MiteInfernalCreeper ? 2.0F : 1.0F;
			float power = creeper.isPowered() ? 2.0F : 1.0F;
			return new Size(bs * 0.715F * power, bs * 1.1F * power);
		}

		if (source instanceof PrimedTnt) {
			return new Size(2.0F, 2.0F);
		}

		if (source instanceof WitherBoss) {
			return new Size(7.0F, 7.0F);
		}

		if (source instanceof WitherSkull) {
			return new Size(1.0F, 1.0F);
		}

		if (source instanceof Fireball) {
			return new Size(1.0F, 1.0F);
		}

		if (source instanceof MiteNetherspawn) {
			return new Size(1.0F, 1.0F);
		}

		return null;
	}
}
