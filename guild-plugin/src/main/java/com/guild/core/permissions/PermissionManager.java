package com.guild.core.permissions;

import com.guild.GuildPlugin;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import com.guild.services.GuildService;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * 权限管理器 - 提供插件独立的权限功能
 */
public class PermissionManager {
    
    private final GuildPlugin plugin;
    private final Logger logger;
    private final Map<UUID, PlayerPermissions> playerPermissions = new HashMap<>();
    // 配置驱动的角色权限矩阵
    private RolePermissions defaultPermissions;
    private RolePermissions memberPermissions;
    private RolePermissions officerPermissions;
    private RolePermissions leaderPermissions;
    
    public PermissionManager(GuildPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        reloadFromConfig();
    }
    
    /**
     * 检查玩家是否有指定权限
     */
    public boolean hasPermission(Player player, String permission) {
        if (player == null || permission == null) {
            return false;
        }
        
        // 首先检查Bukkit权限系统
        if (player.hasPermission(permission)) {
            return true;
        }
        
        // 检查插件内置权限
        return hasInternalPermission(player, permission);
    }
    
    /**
     * 检查插件内置权限
     */
    private boolean hasInternalPermission(Player player, String permission) {
        UUID playerUuid = player.getUniqueId();
        
        // 获取玩家权限
        PlayerPermissions permissions = getPlayerPermissions(playerUuid);
        
        // 检查具体权限
        switch (permission) {
            case "guild.use":
                return true; // 所有玩家都可以使用公会系统
                
            case "guild.create":
                return permissions.canCreateGuild();
                
            case "guild.invite":
                return permissions.canInviteMembers();
                
            case "guild.kick":
                return permissions.canKickMembers();
                
            case "guild.promote":
                return permissions.canPromoteMembers();
                
            case "guild.demote":
                return permissions.canDemoteMembers();
                
            case "guild.delete":
                return permissions.canDeleteGuild();
                
            case "guild.admin":
                return permissions.isAdmin();
                
            case "guild.territory.info":
                return isInGuildCached(playerUuid);
                
            case "guild.territory.claim":
            case "guild.territory.unclaim":
                return plugin.getMembershipRules().canManageGuild(player);
                
            case "guild.territory.admin":
                return false;
                
            default:
                return false;
        }
    }
    
    /**
     * 获取玩家权限。主线程只读缓存快照；快照尚未就绪时返回默认权限且不写入缓存。
     */
    private PlayerPermissions getPlayerPermissions(UUID playerUuid) {
        PlayerPermissions cached = playerPermissions.get(playerUuid);
        if (cached != null) {
            return cached;
        }
        MembershipLookup lookup = lookupMembership(playerUuid);
        PlayerPermissions resolved = toPlayerPermissions(lookup.role);
        if (lookup.ready) {
            playerPermissions.put(playerUuid, resolved);
        }
        return resolved;
    }

    private PlayerPermissions toPlayerPermissions(GuildMember.Role role) {
        PlayerPermissions resolved = new PlayerPermissions();
        RolePermissions rp = resolveRolePermissions(role);
        resolved.setCanCreateGuild(rp.canCreate);
        resolved.setCanInviteMembers(rp.canInvite);
        resolved.setCanKickMembers(rp.canKick);
        resolved.setCanDeleteGuild(rp.canDelete);
        resolved.setCanPromoteMembers(rp.canPromote);
        resolved.setCanDemoteMembers(rp.canDemote);
        return resolved;
    }

    private RolePermissions resolveRolePermissions(GuildMember.Role role) {
        if (role == null) {
            return defaultPermissions;
        }
        switch (role) {
            case LEADER:
                return leaderPermissions;
            case OFFICER:
                return officerPermissions;
            case MEMBER:
            default:
                return memberPermissions;
        }
    }
    
    /**
     * 更新玩家权限（当公会状态改变时调用）
     */
    public void updatePlayerPermissions(UUID playerUuid) {
        playerPermissions.remove(playerUuid);
        try {
            if (plugin.getGuildPlayerDataCache() != null) {
                plugin.getGuildPlayerDataCache().invalidate(playerUuid);
            }
        } catch (Exception ignored) {}
        // 重新计算权限
        getPlayerPermissions(playerUuid);
    }

    /**
     * 从配置重载权限矩阵，并清空缓存
     */
    public void reloadFromConfig() {
        FileConfiguration cfg = plugin.getConfigManager().getMainConfig();
        this.defaultPermissions = readRolePermissions(cfg, "permissions.default",
                new RolePermissions(false, false, false, false, false, false, false));
        this.memberPermissions = readRolePermissions(cfg, "permissions.member",
                new RolePermissions(true, false, false, false, false, false, false));
        this.officerPermissions = readRolePermissions(cfg, "permissions.officer",
                new RolePermissions(true, true, true, false, false, false, true));
        // leader 未配置时，采用全开作为回退
        RolePermissions leaderFallback = new RolePermissions(true, true, true, true, true, true, true);
        this.leaderPermissions = readRolePermissions(cfg, "permissions.leader", leaderFallback);
        playerPermissions.clear();
        try {
            if (plugin.getGuildPlayerDataCache() != null) {
                plugin.getGuildPlayerDataCache().invalidateAll();
            }
        } catch (Exception ignored) {}
        logger.info("Permission matrix reloaded from config, player permission cache cleared");
    }

    private RolePermissions readRolePermissions(FileConfiguration cfg, String path, RolePermissions fallback) {
        if (cfg == null) return fallback;
        boolean canCreate = cfg.getBoolean(path + ".can-create", fallback.canCreate);
        boolean canInvite = cfg.getBoolean(path + ".can-invite", fallback.canInvite);
        boolean canKick = cfg.getBoolean(path + ".can-kick", fallback.canKick);
        boolean canPromote = cfg.getBoolean(path + ".can-promote", fallback.canPromote);
        boolean canDemote = cfg.getBoolean(path + ".can-demote", fallback.canDemote);
        boolean canDelete = cfg.getBoolean(path + ".can-delete", fallback.canDelete);
        boolean canWarehouse = cfg.getBoolean(path + ".can-warehouse", fallback.canWarehouse);
        return new RolePermissions(canCreate, canInvite, canKick, canPromote, canDemote, canDelete, canWarehouse);
    }

    /**
     * Config default for opening guild warehouse (per-guild overrides handled by GuildWarehouseService).
     */
    public boolean getDefaultCanWarehouse(GuildMember.Role role) {
        return resolveRolePermissions(role).canWarehouse;
    }
    
    /**
     * 检查玩家是否可以邀请成员
     */
    public boolean canInviteMembers(Player player) {
        if (!hasPermission(player, "guild.invite")) {
            return false;
        }
        return isInGuildCached(player.getUniqueId())
                && getPlayerPermissions(player.getUniqueId()).canInviteMembers();
    }
    
    /**
     * 检查玩家是否可以踢出成员
     */
    public boolean canKickMembers(Player player) {
        if (!hasPermission(player, "guild.kick")) {
            return false;
        }
        return isInGuildCached(player.getUniqueId())
                && getPlayerPermissions(player.getUniqueId()).canKickMembers();
    }
    
    /**
     * 检查玩家是否可以删除公会
     */
    public boolean canDeleteGuild(Player player) {
        if (!hasPermission(player, "guild.delete")) {
            return false;
        }
        return isInGuildCached(player.getUniqueId())
                && getPlayerPermissions(player.getUniqueId()).canDeleteGuild();
    }

    /**
     * 检查玩家是否可以提升成员
     */
    public boolean canPromoteMembers(Player player) {
        if (!hasPermission(player, "guild.promote")) {
            return false;
        }
        return isInGuildCached(player.getUniqueId())
                && getPlayerPermissions(player.getUniqueId()).canPromoteMembers();
    }

    /**
     * 检查玩家是否可以降级成员
     */
    public boolean canDemoteMembers(Player player) {
        if (!hasPermission(player, "guild.demote")) {
            return false;
        }
        return isInGuildCached(player.getUniqueId())
                && getPlayerPermissions(player.getUniqueId()).canDemoteMembers();
    }

    /**
     * 官员级公会管理权限（config 中 can-invite 或 can-kick 任一即可）
     */
    public boolean hasGuildManagementPermission(Player player) {
        return canInviteMembers(player) || canKickMembers(player);
    }

    public boolean roleCanInvite(GuildMember.Role role) {
        return resolveRolePermissions(role).canInvite;
    }

    public boolean roleCanKick(GuildMember.Role role) {
        return resolveRolePermissions(role).canKick;
    }

    public boolean roleCanPromote(GuildMember.Role role) {
        return resolveRolePermissions(role).canPromote;
    }

    public boolean roleCanDemote(GuildMember.Role role) {
        return resolveRolePermissions(role).canDemote;
    }

    public boolean roleCanDeleteGuild(GuildMember.Role role) {
        return resolveRolePermissions(role).canDelete;
    }
    
    /**
     * 检查玩家是否可以创建公会
     */
    public boolean canCreateGuild(Player player) {
        if (!hasPermission(player, "guild.create")) {
            return false;
        }
        MembershipLookup lookup = lookupMembership(player.getUniqueId());
        return lookup.ready && !lookup.inGuild;
    }

    private boolean isInGuildCached(UUID playerUuid) {
        MembershipLookup lookup = lookupMembership(playerUuid);
        return lookup.ready && lookup.inGuild;
    }

    /**
     * Resolve guild membership without blocking the calling thread when the player cache exists.
     * Unloaded or dirty snapshots are treated as unknown: deny create/invite until the async load finishes.
     */
    private MembershipLookup lookupMembership(UUID playerUuid) {
        var cache = plugin.getGuildPlayerDataCache();
        if (cache != null) {
            var snap = cache.getForHotPath(playerUuid);
            if (!snap.isLoaded() || cache.isDirty(playerUuid)) {
                return MembershipLookup.unknown();
            }
            GuildMember.Role role = snap.member != null ? snap.member.getRole() : null;
            return new MembershipLookup(true, snap.guild != null, role);
        }
        GuildService guildService = plugin.getServiceContainer().get(GuildService.class);
        if (guildService == null) {
            return MembershipLookup.unknown();
        }
        Guild guild = guildService.getPlayerGuild(playerUuid);
        GuildMember.Role role = null;
        if (guild != null) {
            GuildMember member = guildService.getGuildMember(playerUuid);
            if (member != null) {
                role = member.getRole();
            }
        }
        return new MembershipLookup(true, guild != null, role);
    }

    private record MembershipLookup(boolean ready, boolean inGuild, GuildMember.Role role) {
        static MembershipLookup unknown() {
            return new MembershipLookup(false, false, null);
        }
    }
    
    /**
     * 玩家权限类
     */
    private static class PlayerPermissions {
        private boolean canCreateGuild = false;
        private boolean canInviteMembers = false;
        private boolean canKickMembers = false;
        private boolean canDeleteGuild = false;
        private boolean canPromoteMembers = false;
        private boolean canDemoteMembers = false;
        private boolean isAdmin = false;
        
        // Getters and Setters
        public boolean canCreateGuild() { return canCreateGuild; }
        public void setCanCreateGuild(boolean canCreateGuild) { this.canCreateGuild = canCreateGuild; }
        
        public boolean canInviteMembers() { return canInviteMembers; }
        public void setCanInviteMembers(boolean canInviteMembers) { this.canInviteMembers = canInviteMembers; }
        
        public boolean canKickMembers() { return canKickMembers; }
        public void setCanKickMembers(boolean canKickMembers) { this.canKickMembers = canKickMembers; }
        
        public boolean canDeleteGuild() { return canDeleteGuild; }
        public void setCanDeleteGuild(boolean canDeleteGuild) { this.canDeleteGuild = canDeleteGuild; }
        
        public boolean canPromoteMembers() { return canPromoteMembers; }
        public void setCanPromoteMembers(boolean canPromoteMembers) { this.canPromoteMembers = canPromoteMembers; }
        
        public boolean canDemoteMembers() { return canDemoteMembers; }
        public void setCanDemoteMembers(boolean canDemoteMembers) { this.canDemoteMembers = canDemoteMembers; }
        
        public boolean isAdmin() { return isAdmin; }
        public void setAdmin(boolean admin) { isAdmin = admin; }
    }

    // 角色权限矩阵（配置驱动）
    private static class RolePermissions {
        final boolean canCreate;
        final boolean canInvite;
        final boolean canKick;
        final boolean canPromote;
        final boolean canDemote;
        final boolean canDelete;
        final boolean canWarehouse;
        RolePermissions(boolean canCreate, boolean canInvite, boolean canKick, boolean canPromote, boolean canDemote, boolean canDelete, boolean canWarehouse) {
            this.canCreate = canCreate;
            this.canInvite = canInvite;
            this.canKick = canKick;
            this.canPromote = canPromote;
            this.canDemote = canDemote;
            this.canDelete = canDelete;
            this.canWarehouse = canWarehouse;
        }
    }
}
