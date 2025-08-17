package com.example.drinkplugin;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DrinkPlugin extends JavaPlugin {
    private DrinkManager drinkManager;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        // 保存默认配置
        saveDefaultConfig();
        reloadConfig();

        // 初始化管理器
        drinkManager = new DrinkManager(this);
        drinkManager.loadDrinks();

        // 注册事件监听器
        getServer().getPluginManager().registerEvents(new DrinkListener(this), this);

        // 注册命令执行器
        getCommand("givedrink").setExecutor(new DrinkCommand(this));
        getCommand("listdrinks").setExecutor(new DrinkCommand(this));
        getCommand("reloaddrinks").setExecutor(new DrinkCommand(this));

        // 注册酿造配方
        RecipeManager.registerRecipes(this);

        getLogger().info("饮料插件已启用！");
    }

    @Override
    public void onDisable() {
        cooldowns.clear();
        getLogger().info("饮料插件已禁用");
    }

    public DrinkManager getDrinkManager() {
        return drinkManager;
    }

    public Map<UUID, Map<String, Long>> getCooldowns() {
        return cooldowns;
    }

    public void reloadDrinks() {
        reloadConfig();
        drinkManager.loadDrinks();
        RecipeManager.unregisterRecipes(this);
        RecipeManager.registerRecipes(this);
        getLogger().info("饮料配置已重载");
    }
}