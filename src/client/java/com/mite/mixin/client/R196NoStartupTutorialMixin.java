package com.mite.mixin.client;

import net.minecraft.client.tutorial.Tutorial;
import net.minecraft.client.tutorial.TutorialStepInstance;
import net.minecraft.client.tutorial.TutorialSteps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** R196 has no startup tutorial. Keep other toast systems untouched. */
@Mixin(Tutorial.class)
public abstract class R196NoStartupTutorialMixin {
    @Redirect(method = {"start", "setStep"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/tutorial/TutorialSteps;create(Lnet/minecraft/client/tutorial/Tutorial;)Lnet/minecraft/client/tutorial/TutorialStepInstance;"), require = 2)
    private TutorialStepInstance mite$disableStartupTutorial(TutorialSteps step, Tutorial tutorial) {
        return TutorialSteps.NONE.create(tutorial);
    }
}
