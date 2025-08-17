package com.example.drinkplugin;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.*;

import java.util.*;
import java.util.stream.Collectors;

public class RecipeManager {
    private static final Map<NamespacedKey, Recipe> registeredRecipes = new HashMap<>();

    public static void registerRecipes(DrinkPlugin plugin) {
        for (CustomDrink drink : plugin.getDrinkManager().getAllDrinks().values()) {
            registerDrinkRecipe(plugin, drink);
        }
    }

    public static void unregisterRecipes(DrinkPlugin plugin) {
        for (NamespacedKey key : registeredRecipes.keySet()) {
            Bukkit.removeRecipe(key);
        }
        registeredRecipes.clear();
    }

    private static void registerDrinkRecipe(DrinkPlugin plugin, CustomDrink drink) {
        if (drink.getRecipe() == null) {
            plugin.getLogger().warning("饮料 " + drink.getId() + " 没有配方定义，跳过注册");
            return;
        }

        DrinkManager.DrinkRecipe recipeConfig = drink.getRecipe();
        ItemStack result = drink.createItem();
        NamespacedKey key = new NamespacedKey(plugin, "drink_" + drink.getId());

        // 详细的调试日志
        plugin.getLogger().info("=== 注册饮料配方 ===");
        plugin.getLogger().info("饮料ID: " + drink.getId());
        plugin.getLogger().info("配方类型: " + recipeConfig.getType());
        plugin.getLogger().info("形状: " + (recipeConfig.getShape() != null
                ? String.join("|", recipeConfig.getShape()) : "null"));
        plugin.getLogger().info("材料: " + recipeConfig.getIngredients());

        Recipe recipe = null;
        try {
            switch (recipeConfig.getType().toLowerCase()) {
                case "shaped":
                    recipe = createShapedRecipe(plugin, key, result, recipeConfig);
                    break;
                case "shapeless":
                    recipe = createShapelessRecipe(key, result, recipeConfig); // 修复：移除多余的 plugin 参数
                    break;
                case "furnace":
                case "smoking":
                case "campfire":
                case "blasting":
                    recipe = createCookingRecipe(key, result, recipeConfig); // 修复：移除多余的 plugin 参数
                    break;
                default:
                    plugin.getLogger().warning("未知配方类型: " + recipeConfig.getType());
            }
        } catch (Exception e) {
            plugin.getLogger().severe("创建配方时发生错误: " + e.getMessage());
            e.printStackTrace();
        }

        if (recipe == null) {
            plugin.getLogger().warning("配方创建失败，跳过注册");
            return;
        }

        try {
            Bukkit.addRecipe(recipe);
            registeredRecipes.put(key, recipe);
            plugin.getLogger().info("✅ 成功注册配方: " + drink.getId());
        } catch (Exception e) {
            plugin.getLogger().severe("注册配方时发生严重错误: " + e.getMessage());
            e.printStackTrace();

            // 特殊处理：尝试使用安全方法注册形状配方
            if (recipe instanceof ShapedRecipe) {
                tryRegisterShapedRecipeSafely(plugin, key, (ShapedRecipe) recipe);
            }
        }
    }

    /**
     * 安全注册形状配方的替代方法
     */
    private static void tryRegisterShapedRecipeSafely(DrinkPlugin plugin, NamespacedKey key, ShapedRecipe recipe) {
        try {
            // 1. 创建新的形状数组，移除非字母字符
            String[] shape = recipe.getShape();
            String[] cleanedShape = Arrays.stream(shape)
                    .map(row -> row.replaceAll("[^A-Z]", " "))
                    .toArray(String[]::new);

            // 2. 创建新配方
            ShapedRecipe safeRecipe = new ShapedRecipe(key, recipe.getResult());
            safeRecipe.shape(cleanedShape);

            // 3. 复制材料映射
            Map<Character, RecipeChoice> choiceMap = new HashMap<>();
            recipe.getChoiceMap().forEach((ch, choice) -> {
                if (ch != ' ' && String.valueOf(ch).matches("[A-Z]")) {
                    choiceMap.put(ch, choice);
                }
            });

            // 4. 使用反射设置材料映射
            try {
                java.lang.reflect.Field choiceMapField = ShapedRecipe.class.getDeclaredField("ingredients");
                choiceMapField.setAccessible(true);
                choiceMapField.set(safeRecipe, choiceMap);
            } catch (Exception e) {
                plugin.getLogger().warning("无法设置材料映射: " + e.getMessage());
                return;
            }

            // 5. 尝试注册安全配方
            Bukkit.addRecipe(safeRecipe);
            registeredRecipes.put(key, safeRecipe);
            plugin.getLogger().info("🛡️ 使用安全方法注册配方: " + key.getKey());
        } catch (Exception e) {
            plugin.getLogger().severe("安全注册方法也失败: " + e.getMessage());
        }
    }

    private static ShapedRecipe createShapedRecipe(DrinkPlugin plugin, NamespacedKey key, ItemStack result, DrinkManager.DrinkRecipe config) {
        // 1. 获取形状配置
        List<String> shapeList = config.getShape();
        if (shapeList == null || shapeList.isEmpty()) {
            plugin.getLogger().severe("形状数组为空");
            return null;
        }

        // 2. 清理和验证形状
        List<String> cleanedShape = shapeList.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        if (cleanedShape.isEmpty()) {
            plugin.getLogger().severe("有效形状为空");
            return null;
        }

        // 3. 检查行长度一致性
        int firstRowLength = cleanedShape.get(0).length();
        boolean validShape = cleanedShape.stream()
                .allMatch(row -> row.length() == firstRowLength);

        if (!validShape) {
            plugin.getLogger().severe("行长度不一致");
            return null;
        }

        // 4. 检查行数和列数
        int rows = cleanedShape.size();
        int cols = firstRowLength;

        if (rows < 1 || rows > 3 || cols < 1 || cols > 3) {
            plugin.getLogger().severe("无效的行列数: " + rows + "x" + cols);
            return null;
        }

        // 5. 创建配方
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(cleanedShape.toArray(new String[0]));

        // 6. 处理材料
        Map<Character, Material> ingredientMap = new HashMap<>();
        for (String ingredient : config.getIngredients()) {
            String[] parts = ingredient.split(":", 2);
            if (parts.length == 2) {
                try {
                    char symbol = parts[0].charAt(0);
                    Material material = Material.valueOf(parts[1].toUpperCase());
                    ingredientMap.put(symbol, material);
                } catch (Exception e) {
                    plugin.getLogger().warning("无效材料: " + ingredient);
                }
            }
        }

        // 7. 设置材料并验证符号
        for (Map.Entry<Character, Material> entry : ingredientMap.entrySet()) {
            char symbol = entry.getKey();
            boolean symbolUsed = cleanedShape.stream()
                    .anyMatch(row -> row.indexOf(symbol) >= 0);

            if (symbolUsed) {
                recipe.setIngredient(symbol, entry.getValue());
            } else {
                plugin.getLogger().warning("未使用符号: " + symbol);
            }
        }

        return recipe;
    }

    // 修复：还原为原始参数列表
    private static ShapelessRecipe createShapelessRecipe(NamespacedKey key, ItemStack result, DrinkManager.DrinkRecipe config) {
        ShapelessRecipe recipe = new ShapelessRecipe(key, result);

        for (String ingredient : config.getIngredients()) {
            try {
                recipe.addIngredient(Material.valueOf(ingredient.toUpperCase()));
            } catch (IllegalArgumentException e) {
                // 忽略无效材料
            }
        }

        return recipe;
    }

    // 修复：还原为原始参数列表
    private static CookingRecipe<?> createCookingRecipe(NamespacedKey key, ItemStack result, DrinkManager.DrinkRecipe config) {
        Material input = null;
        for (String ingredient : config.getIngredients()) {
            try {
                input = Material.valueOf(ingredient.toUpperCase());
                break;
            } catch (IllegalArgumentException e) {
                // 忽略无效材料
            }
        }

        if (input == null) return null;

        float exp = config.getExperience();
        int time = config.getCookingTime() > 0 ? config.getCookingTime() : 200;

        switch (config.getType().toLowerCase()) {
            case "furnace":
                return new FurnaceRecipe(key, result, new RecipeChoice.MaterialChoice(input), exp, time);
            case "smoking":
                return new SmokingRecipe(key, result, new RecipeChoice.MaterialChoice(input), exp, time);
            case "campfire":
                return new CampfireRecipe(key, result, new RecipeChoice.MaterialChoice(input), exp, time);
            case "blasting":
                return new BlastingRecipe(key, result, new RecipeChoice.MaterialChoice(input), exp, time);
            default:
                return null;
        }
    }
}