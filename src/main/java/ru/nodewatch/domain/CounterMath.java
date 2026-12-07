package ru.nodewatch.domain;

import java.math.BigInteger;

/** Расчёт двух отсчётов без подстановки нулей при пропуске, сбросе или первом измерении. */
public final class CounterMath {
    private CounterMath() { }

    public static Double rate(BigInteger previous, BigInteger current, BigInteger previousTime,
                              BigInteger currentTime, BigInteger frequency) {
        if (previous == null || current == null || previousTime == null || currentTime == null
                || frequency == null || previous.signum() < 0 || current.compareTo(previous) < 0
                || currentTime.compareTo(previousTime) <= 0 || frequency.signum() <= 0) return null;
        double value = current.subtract(previous).doubleValue() * frequency.doubleValue()
                / currentTime.subtract(previousTime).doubleValue();
        return Double.isFinite(value) && value >= 0 ? value : null;
    }

    public static Double cpu(BigInteger previousIdle, BigInteger idle, BigInteger previousTime, BigInteger time) {
        Double idleFraction = rate(previousIdle, idle, previousTime, time, BigInteger.ONE);
        if (idleFraction == null || idleFraction > 1) return null;
        return 100 * (1 - idleFraction);
    }
}
