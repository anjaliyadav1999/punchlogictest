package com.example;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

public class PunchLogicTestTest {

    @Test
    void splitsAcrossThresholds_basic() {
        double[] got = PunchLogicTest.allocate(3.0, 39.0);
        double[] want = new double[]{1.0, 2.0, 0.0};
        assertArrayEquals(want, got, 1e-9);
    }

    @Test
    void splitsAcrossThresholds_intoDT() {
        double[] got = PunchLogicTest.allocate(3.0, 47.0);
        double[] want = new double[]{0.0, 1.0, 2.0};
        assertArrayEquals(want, got, 1e-9);
    }

    @Test
    void bigPunchCoversAllBands() {
        double[] got = PunchLogicTest.allocate(50.0, 0.0);
        double[] want = new double[]{40.0, 8.0, 2.0};
        assertArrayEquals(want, got, 1e-9);
    }
}
