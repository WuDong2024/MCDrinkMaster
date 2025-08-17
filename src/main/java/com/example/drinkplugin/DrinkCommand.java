package com.example.drinkplugin;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class DrinkCommand implements CommandExecutor {
    private final DrinkPlugin plugin;

    public DrinkCommand(DrinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("givedrink")) {
            return handleGiveCommand(sender, args);
        } else if (cmd.getName().equalsIgnoreCase("listdrinks")) {
            return handleListCommand(sender);
        } else if (cmd.getName().equalsIgnoreCase("reloaddrinks")) {
            return handleReloadCommand(sender);
        }
        return false;
    }

    private boolean handleGiveCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "用法: /givedrink <玩家> <饮料ID> [数量]");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "玩家不在线或不存在!");
            return true;
        }

        String drinkId = args[1];
        int amount = 1;

        if (args.length >= 3) {
            try {
                amount = Math.min(64, Math.max(1, Integer.parseInt(args[2])));
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "无效的数量!");
                return true;
            }
        }

        CustomDrink drink = plugin.getDrinkManager().getDrink(drinkId);
        if (drink == null) {
            sender.sendMessage(ChatColor.RED + "无效的饮料ID! 使用 /listdrinks 查看可用饮料");
            return true;
        }

        ItemStack drinkItem = drink.createItem();
        drinkItem.setAmount(amount);
        target.getInventory().addItem(drinkItem);

        sender.sendMessage(ChatColor.GREEN + "已给予 " + target.getName() + " " + amount + " 个 " + drink.getDisplayName());
        return true;
    }

    private boolean handleListCommand(CommandSender sender) {
        Map<String, CustomDrink> drinks = plugin.getDrinkManager().getAllDrinks();

        if (drinks.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "没有可用的饮料!");
            return true;
        }

        sender.sendMessage(ChatColor.GOLD + "===== 可用饮料 (" + drinks.size() + ") =====");
        for (Map.Entry<String, CustomDrink> entry : drinks.entrySet()) {
            CustomDrink drink = entry.getValue();
            sender.sendMessage(ChatColor.YELLOW + "- ID: " + ChatColor.WHITE + entry.getKey());
            sender.sendMessage(ChatColor.YELLOW + "  名称: " + ChatColor.WHITE + drink.getDisplayName());
            sender.sendMessage(ChatColor.YELLOW + "  冷却: " + ChatColor.WHITE + drink.getCooldown() + "秒");
            sender.sendMessage(ChatColor.YELLOW + "  权限: " + ChatColor.WHITE + drink.getPermission());

            if (!drink.getWorldWhitelist().isEmpty()) {
                sender.sendMessage(ChatColor.YELLOW + "  世界: " + ChatColor.WHITE + String.join(", ", drink.getWorldWhitelist()));
            }

            sender.sendMessage("");
        }

        return true;
    }

    private boolean handleReloadCommand(CommandSender sender) {
        if (!sender.hasPermission("drinkmaster.admin")) {
            sender.sendMessage(ChatColor.RED + "你没有权限执行此命令!");
            return true;
        }

        plugin.reloadDrinks();
        sender.sendMessage(ChatColor.GREEN + "饮料配置已重载!");
        return true;
    }
}