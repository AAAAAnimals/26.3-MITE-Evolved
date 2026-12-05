package com.mite.client;

import com.mite.content.MiteSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;

import java.util.Random;

/**
 * R196 主菜单的两个「特效」：{@code guten_tag} 7 帧动画（含枪声）与弹孔小游戏 —— canonical {@code blt.java}。
 *
 * <p><b>逐句对应</b>
 * <ul>
 *   <li>状态机：{@code blt.java:632-676}（{@code enum_special_splash == guten_tag} 分支）：先以 {@code 0.001F} 音量
 *       预载一次枪声；画第 {@code animated_texture_index} 帧（28x28 @ (-10,-16)）；{@code now >= next_animated_texture_ms}
 *       时按 R196 的转移表推进：{@code index<3 → index++ 且 250ms}（{@code index==2} 时 {@code makeHeavyStepSound()} = 空方法）、
 *       {@code index==3 → nextInt(5)==0 ? (index++, 500ms, minimum_firing_loops=4) : (index=0, 250ms)}、
 *       {@code index==4/5 → index++ 且 125ms + fireBullet()}、否则
 *       {@code --minimum_firing_loops>0 || nextFloat()<0.8F ? (index=5,125ms,fireBullet()) :
 *        nextFloat()<0.5F ? (index=0,250ms) : (index=4, nextInt(2)==0?250:500, minimum_firing_loops=2)}。</li>
 *   <li>{@code fireBullet()}：{@code blt.java:522-527} — 播枪声 {@code 0.1F}/{@code 0.5F}；{@code nextInt(8)==0} 时加一个弹孔。</li>
 *   <li>{@code addBulletHole()}：{@code blt.java:514-533} — 取第一个空槽；{@code x=nextInt(width)}、{@code y=nextInt(height)}；
 *       与已有弹孔距离² < 512 则**直接放弃**（不占槽）；{@code rotation=nextFloat()*360}；记时间；播 {@code random.glass}
 *       {@code 1.0F}、音调 {@code nextFloat()*0.2+0.8}。</li>
 *   <li>{@code drawBulletHoles()/drawBulletHole()}：{@code blt.java:495-520} — 透明度 {@code alpha = 5.0F - (now-created)*5.0E-4F}，
 *       {@code <0} 即回收槽位；贴 {@code bullet_hole.png}（288x250）**缩放到 0.2 倍**（{@code (int)(288*0.2)=57} × {@code (int)(250*0.2)=50}），
 *       以孔位为中心、按 {@code rotation} 旋转绘制（本类在屏幕坐标下画，故无 splash 的旋转/缩放矩阵）。</li>
 * </ul>
 *
 * <p><b>登记（适配）</b>：① R196 的 {@code Random b} 是**静态共享**（`blt.java:11`）；端口为每个标题屏持有一个
 * {@code Random}，行为在「同一时刻只有一个标题屏」下等价（多屏不会再出现跨屏共享序列）；② {@code random.glass} 是 1.6.4
 * 的原版事件名，26.3 对应 {@code SoundEvents.GLASS_BREAK}（登记为映射，不是自造音效）；③ {@code makeHeavyStepSound()}
 * 在 R196 本身即空实现，端口同样留空。
 */
public final class MiteTitleEffects {
	/** R196 {@code blt.java:49} {@code max_bullet_holes = 16}。 */
	private static final int MAX_BULLET_HOLES = 16;
	/** R196 {@code blt.java:39} {@code bulletHoleTexture}（288x250）。 */
	private static final Identifier BULLET_HOLE = Identifier.fromNamespaceAndPath("mite", "textures/gui/title/bullet_hole.png");
	/** R196 {@code blt.java:515} {@code image_actual_width/height} + {@code image_scaling = 0.2F}。 */
	private static final int HOLE_WIDTH = (int) (288 * 0.2F);
	private static final int HOLE_HEIGHT = (int) (250 * 0.2F);

	private final Random random = new Random();
	private final int[] holeX = new int[MAX_BULLET_HOLES];
	private final int[] holeY = new int[MAX_BULLET_HOLES];
	private final float[] holeRotation = new float[MAX_BULLET_HOLES];
	private final long[] holeCreatedMs = new long[MAX_BULLET_HOLES];

	private int animatedTextureIndex;
	private long nextAnimatedTextureMs = System.currentTimeMillis();
	private boolean gunshotPreloaded;
	private int minimumFiringLoops;
	private int screenWidth = 320;
	private int screenHeight = 240;

	/** 每帧开始时由 {@code R196TitleScreenMixin} 写入当前 GUI 尺寸（R196 用 {@code this.g/this.h}）。 */
	public void setScreenSize(int width, int height) {
		this.screenWidth = width;
		this.screenHeight = height;
	}

	/** canonical {@code blt.java:632-676}：画 guten_tag 当前帧并推进状态机（须在 splash 的旋转/缩放矩阵内调用）。 */
	public void drawGutenTag(GuiGraphicsExtractor graphics, Identifier[] frames) {
		if (!this.gunshotPreloaded) {
			// canonical blt.java:634-637。（枪声路径 = MiteSounds.RANDOM_GUNSHOT）
			play(MiteSounds.RANDOM_GUNSHOT, 0.5F, 0.001F);
			this.gunshotPreloaded = true;
		}

		if (frames.length == 0) {
			return;
		}

		graphics.blit(frames[Math.min(this.animatedTextureIndex, frames.length - 1)], -10, -16, 18, 12, 0.0F, 1.0F, 0.0F, 1.0F);

		long now = System.currentTimeMillis();

		if (now < this.nextAnimatedTextureMs) {
			return;
		}

		long delayMs = 500;

		if (this.animatedTextureIndex < 3) {
			this.animatedTextureIndex++;
			delayMs = 250;

			if (this.animatedTextureIndex == 2) {
				makeHeavyStepSound();
			}
		} else if (this.animatedTextureIndex == 3) {
			if (this.random.nextInt(5) == 0) {
				this.animatedTextureIndex++;
				delayMs = 500;
				this.minimumFiringLoops = 4;
			} else {
				this.animatedTextureIndex = 0;
				delayMs = 250;
				this.makeHeavyStepSound();
			}
		} else if (this.animatedTextureIndex == 4) {
			this.animatedTextureIndex++;
			delayMs = 125;
			fireBullet();
		} else if (this.animatedTextureIndex == 5) {
			this.animatedTextureIndex++;
			delayMs = 125;
			fireBullet();
		} else if (--this.minimumFiringLoops > 0 || this.random.nextFloat() < 0.8F) {
			this.animatedTextureIndex = 5;
			delayMs = 125;
			fireBullet();
		} else if (this.random.nextFloat() < 0.5F) {
			this.animatedTextureIndex = 0;
			delayMs = 250;
		} else {
			this.animatedTextureIndex = 4;
			delayMs = this.random.nextInt(2) == 0 ? 250 : 500;
			this.minimumFiringLoops = 2;
		}

		this.nextAnimatedTextureMs = now + delayMs;
	}

	/** canonical {@code blt.java:522-527} {@code fireBullet()}。 */
	private void fireBullet() {
		play(MiteSounds.RANDOM_GUNSHOT, 0.5F, 0.1F);

		if (this.random.nextInt(8) == 0) {
			addBulletHole();
		}
	}

	/** canonical {@code blt.java:529-547} {@code addBulletHole()}。 */
	private void addBulletHole() {
		for (int i = 0; i < MAX_BULLET_HOLES; i++) {
			if (this.holeCreatedMs[i] != 0L) {
				continue;
			}

			this.holeX[i] = this.random.nextInt(Math.max(1, this.screenWidth));
			this.holeY[i] = this.random.nextInt(Math.max(1, this.screenHeight));

			for (int j = 0; j < MAX_BULLET_HOLES; j++) {
				if (j == i || this.holeCreatedMs[j] == 0L) {
					continue;
				}

				int dx = this.holeX[j] - this.holeX[i];
				int dy = this.holeY[j] - this.holeY[i];

				if (dx * dx + dy * dy < 512) {
					return; // canonical: 太近就整次放弃（不占槽、不播玻璃声）
				}
			}

			this.holeRotation[i] = this.random.nextFloat() * 360.0F;
			this.holeCreatedMs[i] = System.currentTimeMillis();
			play(SoundEvents.GLASS_BREAK, this.random.nextFloat() * 0.2F + 0.8F, 1.0F);
			return;
		}
	}

	/** canonical {@code blt.java:495-520}（屏幕坐标；须在 widget 之后调用）。 */
	public void drawBulletHoles(GuiGraphicsExtractor graphics) {
		long now = System.currentTimeMillis();

		for (int i = 0; i < MAX_BULLET_HOLES; i++) {
			if (this.holeCreatedMs[i] == 0L) {
				continue;
			}

			float alpha = 5.0F - (float) (now - this.holeCreatedMs[i]) * 5.0E-4F;

			if (alpha < 0.0F) {
				this.holeCreatedMs[i] = 0L;
				continue;
			}

			graphics.pose().pushMatrix();
			graphics.pose().translate(this.holeX[i], this.holeY[i]);
			graphics.pose().rotate((float) Math.toRadians(this.holeRotation[i]));
			// canonical blt.drawBulletHole:288x250 缩到 0.2 倍（57x50），以孔位为中心绘制
			graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, BULLET_HOLE,
					-HOLE_WIDTH / 2, -HOLE_HEIGHT / 2, 0.0F, 0.0F, HOLE_WIDTH, HOLE_HEIGHT, 288, 250, 288, 250,
					ARGB.white(Math.min(1.0F, alpha)));
			graphics.pose().popMatrix();
		}
	}

	/** canonical {@code blt.java:676} {@code makeHeavyStepSound()} —— R196 本身就是空实现。 */
	private void makeHeavyStepSound() {
	}

	private static void play(net.minecraft.sounds.SoundEvent event, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
	}
}
