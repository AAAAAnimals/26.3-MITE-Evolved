package com.mite.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

/** R196 bez.a(sg,boolean):7-12 and avj.d():848-868, independent of the modern EndDragonFight. */
public final class MiteW10DragonBossHud {
    private static float healthRatio;
    private static int framesRemaining;
    private static String name;

    private MiteW10DragonBossHud() { }

    public static void refresh(EnderDragon dragon) {
        healthRatio = dragon.getHealth() / dragon.getMaxHealth();
        framesRemaining = 100;
        name = dragon.getName().getString();
    }

    public static void extract(GuiGraphicsExtractor graphics) {
        if (name == null || framesRemaining <= 0) return;
        framesRemaining--;
        Minecraft minecraft = Minecraft.getInstance();
        int width = graphics.guiWidth();
        int x = width / 2 - 182 / 2;
        int progress = (int) (healthRatio * (182 + 1));
        blit(graphics, x, 12, 0, 74, 182, 5);
        blit(graphics, x, 12, 0, 74, 182, 5);
        if (progress > 0) blit(graphics, x, 12, 0, 79, progress, 5);
        graphics.text(minecraft.font, name, width / 2 - minecraft.font.width(name) / 2, 2, 0xFFFFFFFF, true);
    }

    private static void blit(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, MiteSurvivalHud.ICONS, x, y, (float) u, (float) v,
                width, height, 256, 256);
    }
}
