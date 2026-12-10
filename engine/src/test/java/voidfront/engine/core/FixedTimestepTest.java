package voidfront.engine.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class FixedTimestepTest {

    private static final long MS = 1_000_000L;

    @Test
    void stepLengthFollowsTickRate() {
        FixedTimestep timestep = new FixedTimestep(20);
        assertEquals(50 * MS, timestep.stepNanos());
        assertEquals(0.05, timestep.stepSeconds(), 1e-12);
    }

    @Test
    void framesShorterThanAStepAccumulate() {
        FixedTimestep timestep = new FixedTimestep(20); // 50 ms steps
        assertEquals(0, timestep.advance(20 * MS));
        assertEquals(0.4, timestep.alpha(), 1e-9);
        assertEquals(0, timestep.advance(20 * MS));
        assertEquals(0.8, timestep.alpha(), 1e-9);
        assertEquals(1, timestep.advance(20 * MS)); // 60 ms total: one step, 10 ms left
        assertEquals(0.2, timestep.alpha(), 1e-9);
        assertEquals(40 * MS, timestep.nanosUntilNextStep());
    }

    @Test
    void longFrameRunsSeveralSteps() {
        FixedTimestep timestep = new FixedTimestep(20);
        assertEquals(3, timestep.advance(175 * MS));
        assertEquals(0.5, timestep.alpha(), 1e-9);
    }

    @Test
    void hugeFrameIsClampedToAvoidSpiralOfDeath() {
        FixedTimestep timestep = new FixedTimestep(20); // max 250 ms per frame = 5 steps
        assertEquals(5, timestep.advance(10_000 * MS));
        assertEquals(0.0, timestep.alpha(), 1e-9);
    }

    @Test
    void negativeFrameTimeCountsAsZero() {
        FixedTimestep timestep = new FixedTimestep(20);
        assertEquals(0, timestep.advance(-5 * MS));
        assertEquals(0.0, timestep.alpha(), 1e-9);
    }

    @Test
    void stepsAddUpExactlyOverManyFrames() {
        // 60 fps frames of 16_666_667 ns for 10 seconds at 30 ticks/s -> 300 steps, no drift.
        FixedTimestep timestep = new FixedTimestep(30);
        int steps = 0;
        long frameNanos = 1_000_000_000L / 60 + 1;
        for (int frame = 0; frame < 600; frame++) {
            steps += timestep.advance(frameNanos);
        }
        assertEquals(300, steps);
    }

    @Test
    void resetDropsLeftoverTime() {
        FixedTimestep timestep = new FixedTimestep(20);
        timestep.advance(30 * MS);
        timestep.reset();
        assertEquals(0.0, timestep.alpha(), 1e-9);
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new FixedTimestep(0));
        assertThrows(IllegalArgumentException.class, () -> new FixedTimestep(20, 10 * MS));
    }
}
