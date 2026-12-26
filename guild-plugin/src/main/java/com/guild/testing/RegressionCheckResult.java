package com.guild.testing;

/**
 * 单条线上问题回归检查结果。
 */
public record RegressionCheckResult(
        String name,
        Status status,
        String detail,
        long elapsedMs
) {
    public enum Status {
        PASS,
        FAIL,
        SKIP,
        SLOW
    }

    public static RegressionCheckResult pass(String name, String detail, long elapsedMs) {
        return new RegressionCheckResult(name, Status.PASS, detail, elapsedMs);
    }

    public static RegressionCheckResult fail(String name, String detail, long elapsedMs) {
        return new RegressionCheckResult(name, Status.FAIL, detail, elapsedMs);
    }

    public static RegressionCheckResult skip(String name, String detail) {
        return new RegressionCheckResult(name, Status.SKIP, detail, 0L);
    }

    public static RegressionCheckResult slow(String name, String detail, long elapsedMs) {
        return new RegressionCheckResult(name, Status.SLOW, detail, elapsedMs);
    }

    public boolean failed() {
        return status == Status.FAIL;
    }
}
