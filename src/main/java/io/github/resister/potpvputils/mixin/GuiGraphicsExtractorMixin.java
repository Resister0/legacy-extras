package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.ShinyPots;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Shiny Pots: draw the slot shine right BEFORE the item, so it sits behind the item like on CheatBreaker. (It used to be
// drawn before the stack count, i.e. over the item, which washed the potion out.) The private item(...) method is the one
// every hotbar / inventory / fake item goes through.
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {

	@Inject(method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
		at = @At("HEAD"), require = 0)
	private void potpvputils$shinyPots(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, CallbackInfo ci) {
		ShinyPots.drawBehind((GuiGraphicsExtractor) (Object) this, stack, x, y);
	}

	// Backup: if a mod draws items without going through item(...) above, the shine is drawn here instead (before the
	// stack count, so over the item). Skipped when item(...) already drew this stack at this spot.
	@Inject(method = "itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
		at = @At("HEAD"), require = 0)
	private void potpvputils$shinyPotsBackup(Font font, ItemStack stack, int x, int y, String text, CallbackInfo ci) {
		ShinyPots.drawBackup((GuiGraphicsExtractor) (Object) this, stack, x, y);
	}
}
