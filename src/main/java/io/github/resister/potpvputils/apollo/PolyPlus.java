package io.github.resister.potpvputils.apollo;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.fabricmc.loader.api.FabricLoader;

// PolyPlus (part of OneClient) reads Lunar's Apollo messages itself since 2.7.8 (2026-12-21). What it shows is left to it, so
// nothing is on the screen twice; what is switched off there, or isn't in an older PolyPlus, is shown by us.
// Its switches are asked every time: they can change while playing. Colored Fire is not left to it: ours replaces the flames,
// so it can't double, and PolyPlus only tints the orange texture.
// Without PolyPlus, or with one that looks different inside, every question is answered with no: we show everything.
public final class PolyPlus {

	private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("polyplus");
	// PolyPlus hands waypoints to wWaypoints and shows none without it
	private static final boolean WAYPOINT_MOD = FabricLoader.getInstance().isModLoaded("wwaypoints");
	private static final MethodHandle LISTENING = listening();
	private static final MethodHandle COOLDOWNS = getter("getApolloCooldowns");
	private static final MethodHandle TEAM_MARKERS = getter("getApolloTeamMarkers");

	private PolyPlus() {
	}

	// null: no PolyPlus, or one without this
	private static MethodHandle getter(String name) {
		if (!LOADED) return null;
		try {
			Class<?> config = Class.forName("org.polyfrost.polyplus.client.PolyPlusConfig", false, PolyPlus.class.getClassLoader());
			return MethodHandles.publicLookup().findStatic(config, name, MethodType.methodType(boolean.class));
		} catch (ReflectiveOperationException | LinkageError e) {
			return null;
		}
	}

	// Whether it reads the messages right now. Not its main switch: that one only counts from the next join on, and says
	// nothing about its server support having failed to start.
	private static MethodHandle listening() {
		if (getter("getApolloEnabled") == null) return null;
		try {
			Class<?> channels = Class.forName("org.polyfrost.polyplus.server.ServerChannels", false, PolyPlus.class.getClassLoader());
			MethodHandle active = MethodHandles.publicLookup().findVirtual(channels, "isActive", MethodType.methodType(boolean.class, String.class));
			MethodHandle instance = MethodHandles.publicLookup().findStaticGetter(channels, "INSTANCE", channels);
			return MethodHandles.foldArguments(MethodHandles.insertArguments(active, 1, "lunar:apollo"), instance);
		} catch (ReflectiveOperationException | LinkageError e) {
			return null;
		}
	}

	private static boolean on(MethodHandle getter) {
		if (getter == null) return false;
		try {
			return (boolean) getter.invokeExact();
		} catch (Throwable t) {
			return false;
		}
	}

	public static boolean showsCooldowns() {
		return on(LISTENING) && on(COOLDOWNS);
	}

	public static boolean showsTeams() {
		return on(LISTENING) && on(TEAM_MARKERS);
	}

	// Glow, nametags and notifications have no switch of their own there
	public static boolean showsPlayerLooks() {
		return on(LISTENING);
	}

	public static boolean showsNotifications() {
		return on(LISTENING);
	}

	public static boolean showsWaypoints() {
		return WAYPOINT_MOD && on(LISTENING);
	}
}
