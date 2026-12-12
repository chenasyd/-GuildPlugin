package com.guild.metrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TelemetryConsentTest {

    @Test
    void fromString_parsesValues() {
        assertEquals(TelemetryConsent.ACCEPTED, TelemetryConsent.fromString("accepted"));
        assertEquals(TelemetryConsent.DECLINED, TelemetryConsent.fromString("declined"));
        assertEquals(TelemetryConsent.UNSET, TelemetryConsent.fromString("unset"));
        assertEquals(TelemetryConsent.UNSET, TelemetryConsent.fromString(null));
    }
}