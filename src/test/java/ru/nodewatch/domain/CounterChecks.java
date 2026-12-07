package ru.nodewatch.domain;

import java.math.BigInteger;

public final class CounterChecks {
    private CounterChecks() { }
    private static BigInteger n(long value) { return BigInteger.valueOf(value); }
    private static void equal(Double expected, Double actual) {
        if (expected == null ? actual != null : actual == null || Math.abs(expected - actual) > 0.000001) {
            throw new AssertionError("Unexpected counter result");
        }
    }
    public static void run() {
        equal(null, CounterMath.rate(null, n(100), null, n(50), n(10)));
        equal(200.0, CounterMath.rate(n(100), n(1100), n(10), n(60), n(10)));
        equal(0.0, CounterMath.rate(n(100), n(100), n(10), n(60), n(10)));
        equal(null, CounterMath.rate(n(100), n(99), n(10), n(60), n(10)));
        equal(null, CounterMath.rate(n(100), n(200), n(10), n(10), n(10)));
        equal(null, CounterMath.rate(n(100), n(200), n(20), n(10), n(10)));
        equal(null, CounterMath.rate(n(100), n(200), n(10), n(20), n(0)));
        equal(90.0, CounterMath.cpu(n(50), n(60), n(100), n(200)));
        equal(null, CounterMath.cpu(n(50), n(200), n(100), n(200)));
        var large = new BigInteger("18446744073709550000");
        equal(10.0, CounterMath.rate(large, large.add(n(10)), n(1), n(2), n(1)));
        System.out.println("Counter checks passed: first sample, real elapsed time, reset, invalid time, CPU, uint64.");
    }
}
