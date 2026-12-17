package io.github.resister.potpvputils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;

import org.junit.jupiter.api.Test;

class CatchUpTest {

	// A copy of 26.3's SteppedInterpolationHandler.InterpolationData for 1-D positions (interpolationSteps 2, as players),
	// with the mod's rule run at the start of each tick like InterpolationDataMixin
	static final class Queue {
		final ArrayDeque<double[]> steps = new ArrayDeque<>(); // {pos, ticks}
		double last, current, target;
		float cur, rem, speed = 1.0F;
		int backlog;
		final int k;

		Queue(double pos, int k) {
			this.last = this.current = this.target = pos;
			this.k = k;
		}

		void receive(double pos, int ticks) {
			if (this.steps.isEmpty()) { // setStartingPoint
				this.last = this.current;
				this.cur = 1.0F;
			}
			this.steps.addLast(new double[] {pos, ticks});
			this.rem += ticks;
			this.target = pos;
		}

		double tick() {
			if (this.steps.isEmpty()) {
				this.rem = 0;
				this.speed = 1.0F;
				return this.current;
			}
			boolean oneTick = this.steps.stream().allMatch(s -> s[1] == 1);
			this.backlog = CatchUp.backlog(this.backlog, this.k, CatchUp.behind(this.steps.size(), oneTick, this.rem, this.cur));
			if (CatchUp.skip(this.backlog, this.k)) {
				double[] s = this.steps.removeFirst();
				this.last = s[0];
				this.rem -= (float) s[1];
				this.backlog = 0;
			}
			double pos = this.target;
			while (!this.steps.isEmpty()) {
				double[] s = this.steps.peekFirst();
				if (this.cur < s[1]) {
					pos = this.last + (s[0] - this.last) * (this.cur / s[1]);
					break;
				}
				this.cur -= (float) s[1];
				this.last = s[0];
				this.steps.removeFirst();
			}
			this.current = pos;
			float targetSpeed = Math.max(this.rem / 2, 1.0F);
			this.speed += (targetSpeed - this.speed) / 2;
			float t = 1.0F;
			if (t * this.speed < this.rem) {
				t *= this.speed;
			} else {
				t = this.rem;
				this.speed = 1.0F;
			}
			this.cur += t;
			this.rem -= t;
			return pos;
		}
	}

	// A player walking 1 block per tick; steps arrive one per client tick, except once two arrive in one tick (jitter)
	static double[] walk(int k) {
		Queue q = new Queue(0, k);
		double[] drawn = new double[30];
		int sent = 0;
		for (int tick = 0; tick < 30; tick++) {
			int arriving = tick == 5 ? 0 : tick == 6 ? 2 : 1; // a late packet: none in tick 5, two in tick 6
			for (int i = 0; i < arriving; i++) q.receive(++sent, 1);
			drawn[tick] = q.tick();
			drawn[tick] = sent - drawn[tick]; // how far behind the newest received position
		}
		return drawn;
	}

	@Test
	void vanillaStaysOneTickBehindAfterJitter() {
		double[] behind = walk(0);
		assertEquals(0.0, behind[3], 1e-9);
		assertEquals(1.0, behind[20], 1e-9); // the queue kept the extra step
		assertEquals(1.0, behind[29], 1e-9);
	}

	@Test
	void catchUpPlaysTheBacklogAfterKTicks() {
		for (int k : new int[] {1, 2, 4, 8}) {
			double[] behind = walk(k);
			int caughtUp = 6;
			while (behind[caughtUp] > 1e-9) caughtUp++;
			assertEquals(5 + k, caughtUp, "k=" + k); // the extra step waits k - 1 ticks, then is played (k = 1: at once)
			for (int t = caughtUp; t < 30; t++) assertEquals(0.0, behind[t], 1e-9, "k=" + k + " tick " + t);
		}
	}

	@Test
	void onlyQueuesOfOneTickSteps() {
		assertFalse(CatchUp.behind(3, false, 5.0F, 1.0F)); // 3-tick steps (players the server doesn't smooth): vanilla
		assertFalse(CatchUp.behind(1, true, 1.0F, 1.0F)); // one step: nothing to skip
		assertFalse(CatchUp.behind(2, true, 2.0F, 1.5F)); // less than a whole tick behind
		assertTrue(CatchUp.behind(2, true, 2.0F, 1.0F));
	}

	@Test
	void offMeansNothing() {
		assertEquals(0, CatchUp.backlog(5, 0, true));
		assertFalse(CatchUp.skip(100, 0));
		assertEquals(0, CatchUp.backlog(3, 4, false));
		assertTrue(CatchUp.skip(4, 4));
		assertFalse(CatchUp.skip(3, 4));
	}
}
