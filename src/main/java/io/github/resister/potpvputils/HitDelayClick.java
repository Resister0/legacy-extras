package io.github.resister.potpvputils;

// Hit Delay Fix, click only: set when the attack key really was clicked (KeyMappingClickMixin), used once by the next
// startAttack. Holding left click without clicking no longer resets the miss delay, so it can't auto-hit.
public final class HitDelayClick {

	public static boolean clicked;

	private HitDelayClick() {
	}
}
