package me.rexsystems.rexBosses.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * An item written in a config file: material, amount (or a range like {@code 1-3}), name, lore, enchantments, glow,
 * unbreakable, custom model data, leather colour and item flags.
 */
public final class ItemSpec {

    private final Material material;
    private final int minAmount;
    private final int maxAmount;
    private final String name;
    private final List<String> lore;
    private final Map<Enchantment, Integer> enchantments;
    private final boolean unbreakable;
    private final Boolean glow;
    private final Integer customModelData;
    private final Color color;
    private final List<ItemFlag> flags;

    private ItemSpec(Material material, int minAmount, int maxAmount, String name, List<String> lore,
                     Map<Enchantment, Integer> enchantments, boolean unbreakable, Boolean glow,
                     Integer customModelData, Color color, List<ItemFlag> flags) {
        this.material = material;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.name = name;
        this.lore = lore;
        this.enchantments = enchantments;
        this.unbreakable = unbreakable;
        this.glow = glow;
        this.customModelData = customModelData;
        this.color = color;
        this.flags = flags;
    }

    public static ItemSpec simple(Material material, String name, List<String> lore) {
        return new ItemSpec(material, 1, 1, name, lore == null ? List.of() : List.copyOf(lore), Map.of(), false, null,
                null, null, List.of(ItemFlag.HIDE_ATTRIBUTES));
    }

    /**
     * Reads a section. A plain string like {@code DIAMOND_SWORD} works too, through {@link #parse(Object, List, String)}.
     */
    public static ItemSpec read(ConfigurationSection section, List<String> problems, String where) {
        if (section == null) {
            return null;
        }
        String materialName = section.getString("material", section.getString("type", "STONE"));
        Material material = Registries.material(materialName);
        if (material == null || isAir(material)) {
            if (problems != null) {
                problems.add(where + ": unknown material '" + materialName + "'");
            }
            return null;
        }
        int min = 1;
        int max = 1;
        String amount = section.getString("amount", "1");
        if (amount != null && amount.contains("-")) {
            String[] parts = amount.split("-", 2);
            min = Numbers.parseInt(parts[0], 1);
            max = Numbers.parseInt(parts[1], min);
        } else {
            min = Numbers.parseInt(amount, 1);
            max = min;
        }
        min = Math.max(1, min);
        max = Math.max(min, max);

        Map<Enchantment, Integer> enchants = new LinkedHashMap<>();
        for (String entry : section.getStringList("enchantments")) {
            String[] parts = entry.split("[:\\s]+");
            Enchantment enchantment = Registries.enchantment(parts[0]);
            if (enchantment == null) {
                if (problems != null) {
                    problems.add(where + ": unknown enchantment '" + parts[0] + "'");
                }
                continue;
            }
            int level = parts.length > 1 ? Numbers.parseInt(parts[parts.length - 1], 1) : 1;
            enchants.put(enchantment, Math.max(1, level));
        }

        List<ItemFlag> flags = new ArrayList<>();
        for (String flag : section.getStringList("flags")) {
            try {
                flags.add(ItemFlag.valueOf(flag.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException failure) {
                if (problems != null) {
                    problems.add(where + ": unknown item flag '" + flag + "'");
                }
            }
        }

        Integer modelData = section.isInt("custom-model-data") ? section.getInt("custom-model-data") : null;
        Boolean glow = section.isSet("glow") ? section.getBoolean("glow") : null;
        Color color = Effects.parseColor(section.getString("color"), null);
        return new ItemSpec(material, min, max, section.getString("name"), List.copyOf(section.getStringList("lore")),
                enchants, section.getBoolean("unbreakable", false), glow, modelData, color, flags);
    }

    /**
     * Accepts either a section or a plain material name.
     */
    public static ItemSpec parse(Object value, List<String> problems, String where) {
        if (value instanceof ConfigurationSection section) {
            return read(section, problems, where);
        }
        if (value instanceof String text) {
            Material material = Registries.material(text);
            if (material == null || isAir(material)) {
                if (problems != null) {
                    problems.add(where + ": unknown material '" + text + "'");
                }
                return null;
            }
            return new ItemSpec(material, 1, 1, null, List.of(), Map.of(), false, null, null, null, List.of());
        }
        return null;
    }

    /**
     * Name check instead of {@code Material#isAir()}, which needs a running server on newer APIs.
     */
    static boolean isAir(Material material) {
        String name = material.name();
        return name.equals("AIR") || name.endsWith("_AIR");
    }

    public Material material() {
        return material;
    }

    public ItemStack build() {
        return build(Map.of());
    }

    private int roll() {
        return minAmount == maxAmount ? minAmount : ThreadLocalRandom.current().nextInt(minAmount, maxAmount + 1);
    }

    public ItemStack build(Map<String, String> placeholders) {
        ItemStack item = template(placeholders);
        item.setAmount(Math.max(1, Math.min(roll(), item.getMaxStackSize())));
        return item;
    }

    /**
     * Rolls the amount once and splits it into full stacks, so {@code amount: 100} gives 64 + 36.
     */
    public List<ItemStack> buildStacks(Map<String, String> placeholders) {
        ItemStack template = template(placeholders);
        int max = Math.max(1, template.getMaxStackSize());
        int left = Math.min(roll(), 64 * 36);
        List<ItemStack> stacks = new ArrayList<>();
        while (left > 0) {
            ItemStack stack = template.clone();
            int size = Math.min(max, left);
            stack.setAmount(size);
            stacks.add(stack);
            left -= size;
        }
        return stacks;
    }

    private ItemStack template(Map<String, String> placeholders) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (name != null && !name.isEmpty()) {
            meta.displayName(noItalic(TextParser.parse(TextParser.applyRaw(name, placeholders))));
        }
        if (!lore.isEmpty()) {
            List<Component> lines = new ArrayList<>(lore.size());
            for (String line : lore) {
                lines.add(noItalic(TextParser.parse(TextParser.applyRaw(line, placeholders))));
            }
            meta.lore(lines);
        }
        for (Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
            meta.addEnchant(entry.getKey(), entry.getValue(), true);
        }
        if (unbreakable) {
            meta.setUnbreakable(true);
        }
        if (glow != null) {
            try {
                meta.setEnchantmentGlintOverride(glow);
            } catch (Throwable ignored) {
                // Older servers: no glint override.
            }
        }
        if (customModelData != null) {
            try {
                meta.setCustomModelData(customModelData);
            } catch (Throwable ignored) {
                // Removed on some future server; ignore.
            }
        }
        if (color != null && meta instanceof LeatherArmorMeta leather) {
            leather.setColor(color);
        }
        if (!flags.isEmpty()) {
            meta.addItemFlags(flags.toArray(new ItemFlag[0]));
        }
        item.setItemMeta(meta);
        return item;
    }

    public static Component noItalic(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
