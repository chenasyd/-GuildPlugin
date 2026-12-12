package com.guild.core.module;

import com.guild.sdk.GuildApiVersions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModuleApiNegotiatorTest {

    @Test
    void negotiate_compatibleWhenCoreMeetsMin() {
        ModuleApiRequirement req = ModuleApiRequirement.fromConfigValues(
                GuildApiVersions.MIN_SUPPORTED, null, GuildApiVersions.CURRENT);
        ModuleApiNegotiator.Result result = ModuleApiNegotiator.negotiate(req);
        assertEquals(ModuleApiNegotiator.Status.COMPATIBLE, result.status());
        assertEquals(GuildApiVersions.CURRENT, result.effectiveApiVersion());
    }

    @Test
    void negotiate_rejectsWhenPluginTooOld() {
        ModuleApiRequirement req = ModuleApiRequirement.fromConfigValues("99.0.0", null, "99.0.0");
        ModuleApiNegotiator.Result result = ModuleApiNegotiator.negotiate(req);
        assertEquals(ModuleApiNegotiator.Status.PLUGIN_TOO_OLD, result.status());
    }

    @Test
    void negotiate_rejectsWhenCoreAtOrAboveMax() {
        ModuleApiRequirement req = ModuleApiRequirement.fromConfigValues(
                "1.6.3", "1.6.7", "1.6.3");
        ModuleApiNegotiator.Result result = ModuleApiNegotiator.negotiate(req);
        assertEquals(ModuleApiNegotiator.Status.PLUGIN_TOO_NEW_FOR_MODULE, result.status());
    }

    @Test
    void legacyModule_withoutGuildApiMin_usesMinSupported() {
        ModuleApiRequirement req = ModuleApiRequirement.fromConfigValues(null, null, "1.6.7");
        assertEquals(GuildApiVersions.MIN_SUPPORTED, req.rawMinimum());
        assertEquals(ModuleApiNegotiator.Status.COMPATIBLE, ModuleApiNegotiator.negotiate(req).status());
    }
}