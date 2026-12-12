package com.guild.services;

import com.guild.GuildPlugin;
import com.guild.core.database.DatabaseManager;
import com.guild.core.permissions.GuildMembershipRules;
import com.guild.core.permissions.PermissionManager;
import com.guild.models.Guild;
import com.guild.models.GuildApplication;
import com.guild.models.GuildInvitation;
import com.guild.models.GuildMember;
import com.guild.models.GuildLog;
import com.guild.services.repository.GuildApplicationRepository;
import com.guild.services.repository.GuildInvitationRepository;
import com.guild.services.repository.GuildRepositories;
import org.bukkit.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GuildMemberService 授权、容量与邀请/申请路径单测（Mockito spy，仓库可 mock）。
 */
class GuildMemberServiceTest {

    private static final int GUILD_ID = 1;
    private static final UUID LEADER_UUID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID OFFICER_UUID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID TARGET_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private GuildPlugin plugin;
    private GuildMembershipRules membershipRules;
    private GuildService service;
    private GuildMemberService members;

    @BeforeEach
    void setUp() {
        plugin = mock(GuildPlugin.class);
        when(plugin.getDatabaseManager()).thenReturn(mock(DatabaseManager.class));
        when(plugin.getLogger()).thenReturn(Logger.getLogger("GuildMemberServiceTest"));
        when(plugin.getPermissionManager()).thenReturn(mock(PermissionManager.class));
        membershipRules = mock(GuildMembershipRules.class);
        when(plugin.getMembershipRules()).thenReturn(membershipRules);
        when(plugin.getServer()).thenReturn(mock(Server.class));

        service = spy(new GuildService(plugin));
        service.ctx.serviceRef = service;
        members = service.ctx.members;
    }

    @Test
    void addGuildMemberAsync_rejectsWhenPlayerAlreadyInGuild() {
        Guild otherGuild = new Guild("Other", "OT", "d", LEADER_UUID, "Leader");
        otherGuild.setId(99);
        doReturn(CompletableFuture.completedFuture(otherGuild)).when(service).getPlayerGuildAsync(TARGET_UUID);

        assertFalse(members.addGuildMemberAsync(
                GUILD_ID, TARGET_UUID, "Target", GuildMember.Role.MEMBER).join());
    }

    @Test
    void addGuildMemberAsync_rejectsWhenGuildFull() {
        Guild guild = sampleGuild();
        guild.setMaxMembers(6);
        doReturn(CompletableFuture.completedFuture(null)).when(service).getPlayerGuildAsync(TARGET_UUID);
        doReturn(CompletableFuture.completedFuture(guild)).when(service).getGuildByIdAsync(GUILD_ID);
        doReturn(CompletableFuture.completedFuture(6)).when(service).getGuildMemberCountAsync(GUILD_ID);

        assertFalse(members.addGuildMemberAsync(
                GUILD_ID, TARGET_UUID, "Target", GuildMember.Role.MEMBER).join());
    }

    @Test
    void removeGuildMemberAsync_rejectsKickLeaderByOfficer() {
        GuildMember leader = new GuildMember(GUILD_ID, LEADER_UUID, "Leader", GuildMember.Role.LEADER);
        GuildMember officer = new GuildMember(GUILD_ID, OFFICER_UUID, "Officer", GuildMember.Role.OFFICER);
        doReturn(CompletableFuture.completedFuture(leader)).when(service).getGuildMemberAsync(LEADER_UUID);
        doReturn(CompletableFuture.completedFuture(officer)).when(service).getGuildMemberAsync(OFFICER_UUID);

        assertFalse(members.removeGuildMemberAsync(LEADER_UUID, OFFICER_UUID).join());
    }

    @Test
    void removeGuildMemberAsync_rejectsWhenRequesterNotInSameGuild() {
        GuildMember target = new GuildMember(GUILD_ID, TARGET_UUID, "Target", GuildMember.Role.MEMBER);
        UUID outsiderUuid = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
        GuildMember outsider = new GuildMember(2, outsiderUuid, "Outsider", GuildMember.Role.OFFICER);
        doReturn(CompletableFuture.completedFuture(target)).when(service).getGuildMemberAsync(TARGET_UUID);
        doReturn(CompletableFuture.completedFuture(outsider)).when(service).getGuildMemberAsync(outsiderUuid);

        assertFalse(members.removeGuildMemberAsync(TARGET_UUID, outsiderUuid).join());
    }

    @Test
    void processInvitationDirectAsync_rejectsAcceptWhenGuildFull() {
        GuildInvitation invitation = new GuildInvitation(
                GUILD_ID, LEADER_UUID, "Leader", TARGET_UUID, "Target");
        invitation.setId(10);
        doReturn(CompletableFuture.completedFuture(true)).when(service).isGuildFullAsync(GUILD_ID);

        assertFalse(members.processInvitationDirectAsync(invitation, true).join());
    }

    @Test
    void processInvitationAsync_acceptUsesPendingRecord_notInviterOnlineState() {
        UUID inviterUuid = LEADER_UUID;
        GuildInvitation invitation = new GuildInvitation(
                GUILD_ID, inviterUuid, "Leader", TARGET_UUID, "Target");
        invitation.setId(11);

        doReturn(CompletableFuture.completedFuture(invitation))
                .when(service).getPendingInvitationAsync(TARGET_UUID, inviterUuid);

        GuildMemberService membersSpy = spy(members);
        service.ctx.members = membersSpy;
        doReturn(CompletableFuture.completedFuture(true))
                .when(membersSpy).processInvitationDirectAsync(invitation, true);

        assertTrue(service.processInvitationAsync(TARGET_UUID, inviterUuid, true).join());
        verify(service).getPendingInvitationAsync(TARGET_UUID, inviterUuid);
        verify(membersSpy).processInvitationDirectAsync(invitation, true);
    }

    @Test
    void processInvitationDirectAsync_acceptSucceedsWhenInviterOffline() throws Exception {
        GuildInvitation invitation = new GuildInvitation(
                GUILD_ID, LEADER_UUID, "Leader", TARGET_UUID, "Target");
        invitation.setId(10);

        GuildInvitationRepository invitationRepo = mock(GuildInvitationRepository.class);
        when(invitationRepo.updateStatusAsync(10, "ACCEPTED"))
                .thenReturn(CompletableFuture.completedFuture(true));
        GuildRepositories repos = mock(GuildRepositories.class);
        when(repos.invitations()).thenReturn(invitationRepo);
        injectRepos(repos);

        members = spy(members);
        service.ctx.members = members;

        doReturn(CompletableFuture.completedFuture(false)).when(service).isGuildFullAsync(GUILD_ID);
        doReturn(CompletableFuture.completedFuture(sampleGuild())).when(service).getGuildByIdAsync(GUILD_ID);
        doReturn(CompletableFuture.completedFuture(true)).when(service).logGuildActionAsync(
                anyInt(), anyString(), anyString(), anyString(),
                any(GuildLog.LogType.class), anyString(), anyString());
        doReturn(CompletableFuture.completedFuture(true)).when(members).addGuildMemberAsync(
                eq(GUILD_ID), eq(TARGET_UUID), eq("Target"), eq(GuildMember.Role.MEMBER));

        assertTrue(members.processInvitationDirectAsync(invitation, true).join());
        verify(members).addGuildMemberAsync(GUILD_ID, TARGET_UUID, "Target", GuildMember.Role.MEMBER);
    }

    @Test
    void processApplicationAsync_approveSucceedsWhenApplicantOffline() throws Exception {
        GuildApplication application = new GuildApplication(GUILD_ID, TARGET_UUID, "Applicant", "hello");
        application.setId(7);

        GuildApplicationRepository applicationRepo = mock(GuildApplicationRepository.class);
        when(applicationRepo.updateStatusAsync(7, GuildApplication.ApplicationStatus.APPROVED))
                .thenReturn(CompletableFuture.completedFuture(true));
        GuildRepositories repos = mock(GuildRepositories.class);
        when(repos.applications()).thenReturn(applicationRepo);
        injectRepos(repos);

        members = spy(members);
        service.ctx.members = members;

        GuildMember officer = new GuildMember(GUILD_ID, OFFICER_UUID, "Officer", GuildMember.Role.OFFICER);
        doReturn(CompletableFuture.completedFuture(application)).when(service).getApplicationByIdAsync(7);
        doReturn(CompletableFuture.completedFuture(officer)).when(service).getGuildMemberAsync(OFFICER_UUID);
        doReturn(CompletableFuture.completedFuture(false)).when(service).isGuildFullAsync(GUILD_ID);
        doReturn(CompletableFuture.completedFuture(sampleGuild())).when(service).getGuildByIdAsync(GUILD_ID);
        doReturn(CompletableFuture.completedFuture(true)).when(members).addGuildMemberAsync(
                eq(GUILD_ID), eq(TARGET_UUID), eq("Applicant"), eq(GuildMember.Role.MEMBER));

        assertTrue(members.processApplicationAsync(
                7, GuildApplication.ApplicationStatus.APPROVED, OFFICER_UUID).join());
        verify(members).addGuildMemberAsync(GUILD_ID, TARGET_UUID, "Applicant", GuildMember.Role.MEMBER);
    }

    private void injectRepos(GuildRepositories repos) throws Exception {
        Field field = GuildServiceContext.class.getDeclaredField("repos");
        field.setAccessible(true);
        field.set(service.ctx, repos);
    }

    private Guild sampleGuild() {
        Guild guild = new Guild("TestGuild", "TG", "desc", LEADER_UUID, "Leader");
        guild.setId(GUILD_ID);
        return guild;
    }
}
