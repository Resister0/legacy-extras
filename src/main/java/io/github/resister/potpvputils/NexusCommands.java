package io.github.resister.potpvputils;

import java.util.function.Supplier;

import com.mojang.brigadier.CommandDispatcher;
import io.github.resister.potpvputils.config.PotPvPConfigScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;

// /nexusclassic and /packs, for Lunar Client and plain Fabric only (PotPvPUtils registers them only when OneConfig
// isn't there: OneClient has its own right shift menu). Client commands: they are never sent to the server, and when a
// server has a command of the same name, these win. The screen is opened on the next client tick: a screen opened from
// inside chat gets closed again when chat closes.
// Registered through Fabric API's client command API; it was renamed for 26.x (ClientCommandManager -> ClientCommands), so
// every use of it is in here and register() is called inside a try/catch for Throwable: if the API isn't there the mod runs without the commands.
public final class NexusCommands {

	private static Supplier<Screen> pending;
	private static int waited;

	private NexusCommands() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((CommandDispatcher<FabricClientCommandSource> dispatcher, net.minecraft.commands.CommandBuildContext context) -> {
			dispatcher.register(ClientCommands.literal("nexusclassic").executes(c -> {
				open(() -> new PotPvPConfigScreen(null));
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("packs").executes(c -> {
				open(NexusCommands::packScreen);
				return 1;
			}));
		});
	}

	// The resource pack screen built the way OptionsScreen does (26.3 and 26.4.1 alike: javap of OptionsScreen.lambda$init$6 / applyPacks), with
	// no parent screen: Done goes back to the game. Pack Manager on: Gui.setScreen (GuiMixin) swaps it for PackManagerScreen
	// and its Done button calls this same apply callback; off: it's vanilla's pack screen (or Lunar's own organiser).
	private static Screen packScreen() {
		Minecraft mc = Minecraft.getInstance();
		return new PackSelectionScreen(mc.getResourcePackRepository(), repository -> {
			mc.options.updateResourcePacks(repository);
			mc.gui.setScreen(null);
		}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title"));
	}

	private static void open(Supplier<Screen> screen) {
		pending = screen;
		waited = 0;
	}

	// Every client tick (PotPvPUtils): the chat screen has closed by now
	public static void tick(Minecraft mc) {
		Supplier<Screen> next = pending;
		if (next == null) return;
		if (mc.gui.screen() != null) { // chat is still closing: try again next tick, give up after 2 s
			if (++waited > 40) pending = null;
			return;
		}
		pending = null;
		try {
			Screen screen = next.get();
			if (screen != null) mc.gui.setScreen(screen);
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't open the screen for a command ({})", t.toString());
		}
	}
}
