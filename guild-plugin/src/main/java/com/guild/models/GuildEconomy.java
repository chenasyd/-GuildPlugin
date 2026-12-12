package com.guild.models;

import com.guild.GuildPlugin;
import com.guild.services.GuildLevelPolicy;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 公会经济系统数据模型
 */
public class GuildEconomy {
    
    private int id;
    private int guildId;
    private double balance;
    private int level;
    private double experience;
    private double maxExperience;
    private int maxMembers;
    private LocalDateTime lastUpdated;
    
    public GuildEconomy() {}
    
    public GuildEconomy(int guildId) {
        this.guildId = guildId;
        this.balance = 0.0;
        this.level = 1;
        this.experience = 0.0;
        this.maxExperience = 5000.0;
        this.maxMembers = 6;
        this.lastUpdated = LocalDateTime.now();
    }
    
    // Getters and Setters
    public int getId() {
        return id;
    }
    
    public void setId(int id) {
        this.id = id;
    }
    
    public int getGuildId() {
        return guildId;
    }
    
    public void setGuildId(int guildId) {
        this.guildId = guildId;
    }
    
    public double getBalance() {
        return balance;
    }
    
    public void setBalance(double balance) {
        this.balance = balance;
        this.lastUpdated = LocalDateTime.now();
    }
    
    public int getLevel() {
        return level;
    }
    
    public void setLevel(int level) {
        this.level = level;
        this.lastUpdated = LocalDateTime.now();
    }
    
    public double getExperience() {
        return experience;
    }
    
    public void setExperience(double experience) {
        this.experience = experience;
        this.lastUpdated = LocalDateTime.now();
    }
    
    public double getMaxExperience() {
        return maxExperience;
    }
    
    public void setMaxExperience(double maxExperience) {
        this.maxExperience = maxExperience;
    }
    
    public int getMaxMembers() {
        return maxMembers;
    }
    
    public void setMaxMembers(int maxMembers) {
        this.maxMembers = maxMembers;
    }
    
    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }
    
    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
    
    /**
     * 添加资金
     */
    public void addBalance(double amount) {
        this.balance += amount;
        this.lastUpdated = LocalDateTime.now();
    }
    
    /**
     * 扣除资金
     */
    public boolean deductBalance(double amount) {
        if (this.balance >= amount) {
            this.balance -= amount;
            this.lastUpdated = LocalDateTime.now();
            return true;
        }
        return false;
    }
    
    /**
     * 检查是否可以升级
     */
    public boolean canLevelUp() {
        return this.balance >= this.maxExperience && this.level < 10;
    }
    
    /**
     * 升级公会
     */
    public boolean levelUp() {
        if (canLevelUp()) {
            this.level++;
            this.balance -= this.maxExperience;
            this.experience = this.balance;
            
            // 计算下一级所需经验
            this.maxExperience = calculateNextLevelExperience();
            this.maxMembers = calculateMaxMembers();
            
            this.lastUpdated = LocalDateTime.now();
            return true;
        }
        return false;
    }
    
    /**
     * 计算下一级所需经验
     */
    private double calculateNextLevelExperience() {
        GuildLevelPolicy policy = resolveLevelPolicy();
        if (policy != null) {
            double req = policy.getRequirementForNextLevel(this.level);
            return req > 0 ? req : Double.MAX_VALUE;
        }
        return GuildLevelPolicy.defaultRequirementForLevel(this.level);
    }

    private int calculateMaxMembers() {
        GuildLevelPolicy policy = resolveLevelPolicy();
        if (policy != null) {
            return policy.capMembersForLevel(this.level);
        }
        return GuildLevelPolicy.defaultMembersForLevel(this.level);
    }

    private static GuildLevelPolicy resolveLevelPolicy() {
        GuildPlugin plugin = GuildPlugin.getInstance();
        return plugin != null ? plugin.getGuildLevelPolicy() : null;
    }
    
    /**
     * 获取升级进度百分比
     */
    public double getUpgradeProgress() {
        GuildLevelPolicy policy = resolveLevelPolicy();
        if (policy != null && policy.isAtMaxLevel(this.level)) {
            return 100.0;
        }
        if (policy == null && this.level >= 10) {
            return 100.0;
        }
        return (this.balance / this.maxExperience) * 100.0;
    }
    
    @Override
    public String toString() {
        return "GuildEconomy{" +
                "id=" + id +
                ", guildId=" + guildId +
                ", balance=" + balance +
                ", level=" + level +
                ", maxMembers=" + maxMembers +
                '}';
    }
}
