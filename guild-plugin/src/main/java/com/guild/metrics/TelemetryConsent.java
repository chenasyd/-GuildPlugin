package com.guild.metrics;

/**
 * 服务器级 bStats 遥测同意状态（存于 {@code telemetry-consent.yml}）。
 */
public enum TelemetryConsent {
    UNSET,
    ACCEPTED,
    DECLINED;

    public static TelemetryConsent fromString(String raw) {
        if (raw == null) {
            return UNSET;
        }
        return switch (raw.trim().toLowerCase()) {
            case "accepted", "allow", "true" -> ACCEPTED;
            case "declined", "deny", "false" -> DECLINED;
            default -> UNSET;
        };
    }

    public String toStorageValue() {
        return switch (this) {
            case ACCEPTED -> "accepted";
            case DECLINED -> "declined";
            case UNSET -> "unset";
        };
    }
}