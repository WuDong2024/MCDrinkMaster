package com.example.drinkplugin;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class CustomDrink {
    private final String id;
    private final String displayName;
    private final List<String> lore;
    private final Material material;
    private final Color color;
    private final boolean glow;
    private final int customModelData;
    private final int maxStack;
    private final boolean unbreakable;
    private final String drinkMessage;
    private final String particle;
    private final int particleCount;
    private final double particleOffset;
    private final List<DrinkManager.DrinkEffect> effects;
    private final int foodLevel;
    private final float saturation;
    private final int saturationChance;
    private final int cooldown;
    private final String permission;
    private final List<String> worldWhitelist;
    private final boolean requireEmptyHand;
    private final String cooldownBypassPermission;
    private final Sound drinkSound;
    private final float drinkVolume;
    private final float drinkPitch;
    private final Sound finishSound;
    private final float finishVolume;
    private final float finishPitch;
    private final DrinkManager.DrinkRecipe recipe;

    public CustomDrink(String id, String displayName, List<String> lore, Material material,
                       Color color, boolean glow, int customModelData, int maxStack,
                       boolean unbreakable, String drinkMessage, String particle,
                       int particleCount, double particleOffset, List<DrinkManager.DrinkEffect> effects,
                       int foodLevel, float saturation, int saturationChance, int cooldown,
                       String permission, List<String> worldWhitelist, boolean requireEmptyHand,
                       String cooldownBypassPermission, Sound drinkSound, float drinkVolume,
                       float drinkPitch, Sound finishSound, float finishVolume, float finishPitch,
                       DrinkManager.DrinkRecipe recipe) {
        this.id = id;
        this.displayName = displayName;
        this.lore = lore;
        this.material = material;
        this.color = color;
        this.glow = glow;
        this.customModelData = customModelData;
        this.maxStack = maxStack;
        this.unbreakable = unbreakable;
        this.drinkMessage = drinkMessage;
        this.particle = particle;
        this.particleCount = particleCount;
        this.particleOffset = particleOffset;
        this.effects = effects;
        this.foodLevel = foodLevel;
        this.saturation = saturation;
        this.saturationChance = saturationChance;
        this.cooldown = cooldown;
        this.permission = permission;
        this.worldWhitelist = worldWhitelist;
        this.requireEmptyHand = requireEmptyHand;
        this.cooldownBypassPermission = cooldownBypassPermission;
        this.drinkSound = drinkSound;
        this.drinkVolume = drinkVolume;
        this.drinkPitch = drinkPitch;
        this.finishSound = finishSound;
        this.finishVolume = finishVolume;
        this.finishPitch = finishPitch;
        this.recipe = recipe;
    }

    public ItemStack createItem() {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.setLore(lore);

            if (customModelData > 0) {
                meta.setCustomModelData(customModelData);
            }

            if (glow) {
                // 使用耐久附魔实现发光效果 (Paper 1.21.8 使用 UNBREAKING)
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }

            if (unbreakable) {
                meta.setUnbreakable(true);
            }

            if (meta instanceof PotionMeta) {
                PotionMeta potionMeta = (PotionMeta) meta;
                potionMeta.setColor(color);
            }

            item.setItemMeta(meta);
        }

        return item;
    }

    public void applyEffects(Player player) {
        // 播放饮用音效
        player.playSound(player.getLocation(), drinkSound, drinkVolume, drinkPitch);

        // 应用药水效果
        for (DrinkManager.DrinkEffect effect : effects) {
            if (ThreadLocalRandom.current().nextInt(100) < effect.getChance()) {
                player.addPotionEffect(new PotionEffect(
                        effect.getType(),
                        effect.getDuration() * 20,
                        effect.getAmplifier(),
                        true, true, true
                ));
            }
        }

        // 恢复饱食度
        if (foodLevel > 0) {
            int newFoodLevel = Math.min(20, player.getFoodLevel() + foodLevel);
            player.setFoodLevel(newFoodLevel);
        }

        // 恢复饱和度
        if (saturation > 0 && ThreadLocalRandom.current().nextInt(100) < saturationChance) {
            float newSaturation = Math.min(20, player.getSaturation() + saturation);
            player.setSaturation(newSaturation);
        }

        // 显示粒子效果
        showParticles(player);

        // 显示饮用消息
        if (!drinkMessage.isEmpty()) {
            player.sendMessage(drinkMessage);
        }

        // 播放完成音效
        player.playSound(player.getLocation(), finishSound, finishVolume, finishPitch);
    }

    private void showParticles(Player player) {
        try {
            Particle particleType = Particle.valueOf(particle);
            Location loc = player.getLocation().add(0, 1, 0);
            double offset = particleOffset;

            for (int i = 0; i < particleCount; i++) {
                Vector direction = new Vector(
                        (Math.random() - 0.5) * offset,
                        (Math.random() - 0.5) * offset,
                        (Math.random() - 0.5) * offset
                );
                player.spawnParticle(particleType, loc, 1, direction.getX(), direction.getY(), direction.getZ());
            }
        } catch (IllegalArgumentException e) {
            // 无效的粒子类型，忽略
        }
    }

    // Getters
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public List<String> getLore() { return lore; }
    public int getCooldown() { return cooldown; }
    public String getPermission() { return permission; }
    public List<String> getWorldWhitelist() { return worldWhitelist; }
    public boolean requiresEmptyHand() { return requireEmptyHand; }
    public String getCooldownBypassPermission() { return cooldownBypassPermission; }
    public DrinkManager.DrinkRecipe getRecipe() { return recipe; }
}