package voidfront.engine.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TimeTest {

    private static final long MS = 1_000_000L;

    /** A clock the test moves by hand. */
    private static final class FakeClock {
        long now = 1_000 * MS;

        long get() {
            return now;
        }
    }

    @Test
    void deltaIsTimeSinceLastFrame() {
        FakeClock clock = new FakeClock();
        Time time = new Time(clock::get);

        clock.now += 16 * MS;
        time.beginFrame();
        assertEquals(16 * MS, time.deltaNanos());
        assertEquals(0.016, time.deltaSeconds(), 1e-12);

        clock.now += 33 * MS;
        time.beginFrame();
        assertEquals(33 * MS, time.deltaNanos());
        assertEquals(0.049, time.totalSeconds(), 1e-12);
        assertEquals(2, time.frameCount());
    }

    @Test
    void clockGoingBackwardsGivesZeroDelta() {
        FakeClock clock = new FakeClock();
        Time time = new Time(clock::get);
        clock.now -= 5 * MS;
        time.beginFrame();
        assertEquals(0, time.deltaNanos());
    }

    @Test
    void statsAreAveragedOverTheInterval() {
        FakeClock clock = new FakeClock();
        Time time = new Time(clock::get);

        // 49 frames of 10 ms (each with one tick), then a 50th frame that reaches the 0.5 s mark.
        for (int frame = 0; frame < 49; frame++) {
            clock.now += 10 * MS;
            time.beginFrame();
            time.countTick();
            assertFalse(time.statsUpdated());
        }
        clock.now += 10 * MS;
        time.beginFrame();
        assertTrue(time.statsUpdated());

        assertEquals(100.0, time.fps(), 1e-9);         // 50 frames in 0.5 s
        assertEquals(98.0, time.tps(), 1e-9);          // 49 ticks in 0.5 s
        assertEquals(10.0, time.frameTimeAvgMs(), 1e-9);
        assertEquals(10.0, time.frameTimeMaxMs(), 1e-9);

        // Next frame starts a new window.
        clock.now += 10 * MS;
        time.beginFrame();
        assertFalse(time.statsUpdated());
    }

    @Test
    void maxFrameTimeShowsAStutter() {
        FakeClock clock = new FakeClock();
        Time time = new Time(clock::get);

        // 40 frames of 10 ms plus one 100 ms stutter = exactly 500 ms, the end of one stats window.
        int frames = 41;
        for (int frame = 0; frame < frames; frame++) {
            clock.now += (frame == 2 ? 100 : 10) * MS;
            time.beginFrame();
        }
        assertTrue(time.statsUpdated());
        assertEquals(100.0, time.frameTimeMaxMs(), 1e-9);
        assertEquals(500.0 / frames, time.frameTimeAvgMs(), 1e-9);
    }

    @Test
    void startResetsEverything() {
        FakeClock clock = new FakeClock();
        Time time = new Time(clock::get);
        clock.now += 600 * MS;
        time.beginFrame();
        time.countTick();

        time.start();
        assertEquals(0, time.frameCount());
        assertEquals(0, time.tickCount());
        assertEquals(0.0, time.totalSeconds(), 1e-12);
        assertEquals(0.0, time.fps(), 1e-12);
    }
}
