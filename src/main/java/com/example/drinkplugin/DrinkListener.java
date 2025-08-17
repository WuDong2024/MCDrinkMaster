package com.example.drinkplugin;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DrinkListener implements Listener {
    private final DrinkPlugin plugin;
    private final DrinkManager drinkManager;

    public DrinkListener(DrinkPlugin plugin) {
        this.plugin = plugin;
        this.drinkManager = plugin.getDrinkManager();
    }

    @EventHandler
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        // 检查世界黑名单
        if (isWorldBlacklisted(player)) {
            return;
        }

        // 检查是否为自定义饮料
        for (CustomDrink drink : drinkManager.getAllDrinks().values()) {
            ItemStack drinkItem = drink.createItem();

            if (isSimilar(item, drinkItem)) {
                // 检查权限
                if (!hasPermission(player, drink)) {
                    player.sendMessage("§c你没有权限饮用这种饮料!");
                    event.setCancelled(true);
                    return;
                }

                // 检查冷却时间
                if (isOnCooldown(player, drink)) {
                    long remaining = getRemainingCooldown(player, drink);
                    player.sendMessage("§c饮料冷却中，请等待 " + remaining + " 秒");
                    event.setCancelled(true);
                    return;
                }

                // 检查是否需要空手
                if (drink.requiresEmptyHand() && !player.getInventory().getItemInOffHand().getType().isAir()) {
                    player.sendMessage("§c你必须空着手才能饮用这种饮料!");
                    event.setCancelled(true);
                    return;
                }

                // 检查世界白名单
                if (!isWorldAllowed(player, drink)) {
                    player.sendMessage("§c你不能在这个世界饮用这种饮料!");
                    event.setCancelled(true);
                    return;
                }

                // 应用饮料效果
                drink.applyEffects(player);

                // 设置冷却时间
                if (drinkManager.isGlobalCooldownEnabled() && drink.getCooldown() > 0) {
                    setCooldown(player, drink);
                }

                // 防止原版效果
                event.setCancelled(true);

                // 减少物品数量
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                    player.getInventory().setItemInMainHand(item);
                } else {
                    player.getInventory().setItemInMainHand(null);
                }

                // 是否显示消耗动画
                if (!drinkManager.shouldShowConsumeAnimation()) {
                    event.setCancelled(true);
                }

                break;
            }
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        if (!drinkManager.shouldPreventThrow()) return;

        Player player = event.getPlayer();
        ItemStack item = event.getItemDrop().getItemStack();

        // 检查是否为自定义饮料
        for (CustomDrink drink : drinkManager.getAllDrinks().values()) {
            ItemStack drinkItem = drink.createItem();

            if (isSimilar(item, drinkItem)) {
                if (player.getGameMode() != GameMode.CREATIVE) {
                    player.sendMessage("§c你不能丢弃这种饮料!");
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    private boolean isSimilar(ItemStack item1, ItemStack item2) {
        if (item1 == null || item2 == null) return false;
        if (item1.getType() != item2.getType()) return false;

        ItemMeta meta1 = item1.getItemMeta();
        ItemMeta meta2 = item2.getItemMeta();

        if (meta1 == null || meta2 == null) return false;

        // 检查显示名称
        if (!meta1.hasDisplayName() || !meta2.hasDisplayName() ||
                !meta1.getDisplayName().equals(meta2.getDisplayName())) {
            return false;
        }

        // 检查自定义模型数据
        if (meta1.hasCustomModelData() && meta2.hasCustomModelData()) {
            return meta1.getCustomModelData() == meta2.getCustomModelData();
        }

        // 检查药水颜色
        if (meta1 instanceof PotionMeta && meta2 instanceof PotionMeta) {
            PotionMeta potionMeta1 = (PotionMeta) meta1;
            PotionMeta potionMeta2 = (PotionMeta) meta2;
            return potionMeta1.getColor().equals(potionMeta2.getColor());
        }

        return true;
    }

    private boolean hasPermission(Player player, CustomDrink drink) {
        // 如果全局不需要权限，则跳过检查
        if (!drinkManager.isPermissionRequired()) return true;

        return player.hasPermission(drink.getPermission()) ||
                player.hasPermission("drinkmaster.drink.*");
    }

    private boolean isWorldBlacklisted(Player player) {
        return drinkManager.getWorldBlacklist().contains(player.getWorld().getName());
    }

    private boolean isWorldAllowed(Player player, CustomDrink drink) {
        List<String> whitelist = drink.getWorldWhitelist();
        return whitelist.isEmpty() || whitelist.contains(player.getWorld().getName());
    }

    private boolean isOnCooldown(Player player, CustomDrink drink) {
        if (player.hasPermission(drink.getCooldownBypassPermission())) {
            return false;
        }

        Map<UUID, Map<String, Long>> cooldowns = plugin.getCooldowns();
        Map<String, Long> playerCooldowns = cooldowns.getOrDefault(player.getUniqueId(), new HashMap<>());

        if (!playerCooldowns.containsKey(drink.getId())) {
            return false;
        }

        long lastUsed = playerCooldowns.get(drink.getId());
        return System.currentTimeMillis() < lastUsed + (drink.getCooldown() * 1000L);
    }

    private long getRemainingCooldown(Player player, CustomDrink drink) {
        Map<UUID, Map<String, Long>> cooldowns = plugin.getCooldowns();
        Map<String, Long> playerCooldowns = cooldowns.getOrDefault(player.getUniqueId(), new HashMap<>());

        if (!playerCooldowns.containsKey(drink.getId())) {
            return 0;
        }

        long lastUsed = playerCooldowns.get(drink.getId());
        long remaining = (lastUsed + (drink.getCooldown() * 1000L) - System.currentTimeMillis()) / 1000;
        return Math.max(0, remaining);
    }

    private void setCooldown(Player player, CustomDrink drink) {
        Map<UUID, Map<String, Long>> cooldowns = plugin.getCooldowns();
        Map<String, Long> playerCooldowns = cooldowns.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        playerCooldowns.put(drink.getId(), System.currentTimeMillis());
    }
}