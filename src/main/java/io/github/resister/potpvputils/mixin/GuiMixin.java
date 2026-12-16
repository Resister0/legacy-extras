package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.KeepScreens;
import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.respack.PackManagerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Keep Menus Open on World Change (KeepScreens), and:
// Opening the resource pack screen (from Options, or any mod's button) opens Nexus Classic's pack manager instead.
// Data pack screens (different folder) are left alone.
@Mixin(Gui.class)
public abstract class GuiMixin {

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
	private Screen potpvputils$usePackManager(Screen screen) {
		// A pause menu with no world behind it (Server List -> join -> Cancel -> Back: the list's "back" screen is the
		// pause menu of the server you already left) is blank; go to the title screen instead, like vanilla would
		if (screen instanceof net.minecraft.client.gui.screens.PauseScreen && Minecraft.getInstance().level == null) {
			screen = new net.minecraft.client.gui.screens.TitleScreen();
		}
		screen = KeepScreens.onSetScreen(((Gui) (Object) this).screen(), screen);
		screen = PackManagerScreen.redirectAfterEscape(screen);
		if (!(screen instanceof PackSelectionScreen vanilla)) return screen;
		if (PotPvPUtils.config == null || !PotPvPUtils.config.packManager) return screen;
		Minecraft mc = Minecraft.getInstance();
		try {
			PackSelectionScreenAccessor access = (PackSelectionScreenAccessor) vanilla;
			if (!access.potpvputils$getPackDir().toAbsolutePath().normalize()
					.equals(mc.getResourcePackDirectory().toAbsolutePath().normalize())) {
				return screen;
			}
			PackSelectionModelAccessor model = (PackSelectionModelAccessor) access.potpvputils$getModel();
			Screen ours = new PackManagerScreen(((Gui) (Object) this).screen(), model.potpvputils$getRepository(),
				model.potpvputils$getOutput(), access.potpvputils$getPackDir());
			access.potpvputils$closeWatcher();
			return ours;
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Pack manager: couldn't replace the resource pack screen, using vanilla's", t);
			return screen;
		}
	}
}
