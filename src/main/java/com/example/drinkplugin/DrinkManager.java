package com.example.drinkplugin;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public class DrinkManager {
    private final Map<String, CustomDrink> drinks = new HashMap<>();
    private final JavaPlugin plugin;

    private boolean globalCooldownEnabled;
    private int defaultCooldown;
    private boolean particleEnabled;
    private String defaultParticle;
    private int defaultParticleCount;
    private boolean permissionRequired;
    private boolean consumeAnimation;
    private boolean preventThrow;
    private List<String> worldBlacklist;
    private Sound defaultDrinkSound;

    public DrinkManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadDrinks() {
        drinks.clear();
        FileConfiguration config = plugin.getConfig();

        // 加载全局设置
        loadGlobalSettings(config);

        // 加载饮料配置
        ConfigurationSection drinksSection = config.getConfigurationSection("drinks");

        if (drinksSection == null) {
            plugin.getLogger().warning("未找到饮料配置!");
            return;
        }

        for (String drinkId : drinksSection.getKeys(false)) {
            try {
                ConfigurationSection drinkConfig = drinksSection.getConfigurationSection(drinkId);
                if (drinkConfig == null) continue;

                CustomDrink drink = createDrinkFromConfig(drinkId, drinkConfig);
                drinks.put(drinkId, drink);
                plugin.getLogger().info("已加载饮料: " + drink.getDisplayName());
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "加载饮料 " + drinkId + " 失败", e);
            }
        }
    }

    private void loadGlobalSettings(FileConfiguration config) {
        ConfigurationSection globalSection = config.getConfigurationSection("global-settings");
        if (globalSection == null) return;

        globalCooldownEnabled = globalSection.getBoolean("cooldown-enabled", true);
        defaultCooldown = globalSection.getInt("default-cooldown", 10);

        try {
            defaultDrinkSound = Sound.valueOf(globalSection.getString("drink-sound", "ENTITY_GENERIC_DRINK"));
        } catch (IllegalArgumentException e) {
            defaultDrinkSound = Sound.ENTITY_GENERIC_DRINK;
        }

        particleEnabled = globalSection.getBoolean("particle-enabled", true);
        defaultParticle = globalSection.getString("default-particle", "HEART");
        defaultParticleCount = globalSection.getInt("default-particle-count", 5);
        permissionRequired = globalSection.getBoolean("permission-required", true);
        consumeAnimation = globalSection.getBoolean("consume-animation", true);
        preventThrow = globalSection.getBoolean("prevent-throw", false);
        worldBlacklist = globalSection.getStringList("world-blacklist");
    }

    private CustomDrink createDrinkFromConfig(String id, ConfigurationSection config) {
        // 基础属性
        String name = config.getString("name", "未命名饮料").replace('&', '§');
        Material material = Material.valueOf(config.getString("material", "POTION"));
        int customModelData = config.getInt("custom-model-data", 0);
        int maxStack = config.getInt("max-stack", 64);
        boolean unbreakable = config.getBoolean("unbreakable", false);

        // 描述和提示
        List<String> lore = config.getStringList("lore");
        lore.replaceAll(line -> line.replace('&', '§'));
        String drinkMessage = config.getString("drink-message", "").replace('&', '§');

        // 视觉效果
        String colorHex = config.getString("color", "#FFFFFF");
        Color color = parseColor(colorHex);
        boolean glow = config.getBoolean("glow", false);
        String particle = config.getString("particle", defaultParticle);
        int particleCount = config.getInt("particle-count", defaultParticleCount);
        double particleOffset = config.getDouble("particle-offset", 0.5);

        // 效果系统 - 使用自定义效果类
        List<DrinkEffect> drinkEffects = new ArrayList<>();
        ConfigurationSection effectsSection = config.getConfigurationSection("effects");
        if (effectsSection != null) {
            for (String effectKey : effectsSection.getKeys(false)) {
                ConfigurationSection effectConfig = effectsSection.getConfigurationSection(effectKey);
                PotionEffectType type = PotionEffectType.getByName(effectConfig.getString("type", "SATURATION"));
                int duration = effectConfig.getInt("duration", 30);
                int amplifier = effectConfig.getInt("amplifier", 0);
                int chance = effectConfig.getInt("chance", 100);

                if (type != null) {
                    drinkEffects.add(new DrinkEffect(type, duration, amplifier, chance));
                }
            }
        }

        int foodLevel = config.getInt("food.level", 0);
        float saturation = (float) config.getDouble("food.saturation", 0.0);
        int saturationChance = config.getInt("food.saturation-chance", 100);

        // 使用限制
        int cooldown = config.getInt("cooldown", defaultCooldown);
        String permission = config.getString("permission", "drinkmaster.drink." + id);
        List<String> worldWhitelist = config.getStringList("world-whitelist");
        boolean requireEmptyHand = config.getBoolean("require-empty-hand", false);
        String cooldownBypassPermission = config.getString("cooldown-bypass-permission", "drinkmaster.cooldown.bypass");

        // 音效
        Sound drinkSound = parseSound(config, "sounds.drink.sound", defaultDrinkSound);
        float drinkVolume = (float) config.getDouble("sounds.drink.volume", 1.0);
        float drinkPitch = (float) config.getDouble("sounds.drink.pitch", 1.0);

        Sound finishSound = parseSound(config, "sounds.finish.sound", Sound.ENTITY_PLAYER_BURP);
        float finishVolume = (float) config.getDouble("sounds.finish.volume", 1.0);
        float finishPitch = (float) config.getDouble("sounds.finish.pitch", 1.0);

        // 酿造配方
        DrinkRecipe recipe = parseRecipe(config.getConfigurationSection("recipe"));

        return new CustomDrink(
                id, name, lore, material, color, glow, customModelData, maxStack, unbreakable,
                drinkMessage, particle, particleCount, particleOffset, drinkEffects, foodLevel, saturation, saturationChance,
                cooldown, permission, worldWhitelist, requireEmptyHand, cooldownBypassPermission,
                drinkSound, drinkVolume, drinkPitch, finishSound, finishVolume, finishPitch, recipe
        );
    }

    private Color parseColor(String hex) {
        try {
            return Color.fromRGB(
                    Integer.parseInt(hex.substring(1, 3), 16),
                    Integer.parseInt(hex.substring(3, 5), 16),
                    Integer.parseInt(hex.substring(5, 7), 16)
            );
        } catch (Exception e) {
            return Color.WHITE;
        }
    }

    private Sound parseSound(ConfigurationSection config, String path, Sound defaultValue) {
        try {
            return Sound.valueOf(config.getString(path, defaultValue.name()));
        } catch (IllegalArgumentException e) {
            return defaultValue;
        }
    }

    private DrinkRecipe parseRecipe(ConfigurationSection config) {
        if (config == null) return null;

        String type = config.getString("type", "shapeless");
        List<String> ingredients = config.getStringList("ingredients");
        List<String> shape = config.getStringList("shape");
        int experience = config.getInt("experience", 0);
        int cookingTime = config.getInt("cooking-time", 0);

        return new DrinkRecipe(type, ingredients, shape, experience, cookingTime);
    }

    public CustomDrink getDrink(String id) {
        return drinks.get(id);
    }

    public Map<String, CustomDrink> getAllDrinks() {
        return new HashMap<>(drinks);
    }

    public ItemStack createDrinkItem(String drinkId, int amount) {
        CustomDrink drink = drinks.get(drinkId);
        if (drink == null) return null;

        ItemStack item = drink.createItem();
        item.setAmount(amount);
        return item;
    }

    // 全局设置访问器
    public boolean isGlobalCooldownEnabled() {
        return globalCooldownEnabled;
    }

    public boolean isParticleEnabled() {
        return particleEnabled;
    }

    public boolean isPermissionRequired() {
        return permissionRequired;
    }

    public boolean shouldPreventThrow() {
        return preventThrow;
    }

    public List<String> getWorldBlacklist() {
        return worldBlacklist;
    }

    public boolean shouldShowConsumeAnimation() {
        return consumeAnimation;
    }

    public static class DrinkRecipe {
        private final String type;
        private final List<String> ingredients;
        private final List<String> shape;
        private final int experience;
        private final int cookingTime;

        public DrinkRecipe(String type, List<String> ingredients, List<String> shape,
                           int experience, int cookingTime) {
            this.type = type;
            this.ingredients = ingredients;
            this.shape = shape;
            this.experience = experience;
            this.cookingTime = cookingTime;
        }

        // Getters
        public String getType() { return type; }
        public List<String> getIngredients() { return ingredients; }
        public List<String> getShape() { return shape; }
        public int getExperience() { return experience; }
        public int getCookingTime() { return cookingTime; }
    }

    // 自定义效果类
    public static class DrinkEffect {
        private final PotionEffectType type;
        private final int duration;
        private final int amplifier;
        private final int chance;

        public DrinkEffect(PotionEffectType type, int duration, int amplifier, int chance) {
            this.type = type;
            this.duration = duration;
            this.amplifier = amplifier;
            this.chance = chance;
        }

        public PotionEffectType getType() { return type; }
        public int getDuration() { return duration; }
        public int getAmplifier() { return amplifier; }
        public int getChance() { return chance; }
    }
}