package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.util.ItemSpec;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Gear for a boss or minion. Drop chance is 0 unless set, so bosses never hand out their own weapons by accident.
 */
public final class EquipmentSet {

    public enum Slot {
        HELMET, CHESTPLATE, LEGGINGS, BOOTS, MAIN_HAND, OFF_HAND
    }

    public record Piece(ItemSpec item, float dropChance) {
    }

    public static final EquipmentSet EMPTY = new EquipmentSet(new EnumMap<>(Slot.class));

    private final Map<Slot, Piece> pieces;

    private EquipmentSet(Map<Slot, Piece> pieces) {
        this.pieces = pieces;
    }

    public static EquipmentSet read(ConfigurationSection section, List<String> problems, String where) {
        if (section == null) {
            return EMPTY;
        }
        Map<Slot, Piece> pieces = new EnumMap<>(Slot.class);
        for (String key : section.getKeys(false)) {
            Slot slot = slot(key);
            if (slot == null) {
                problems.add(where + ": unknown slot '" + key + "' (use helmet, chestplate, leggings, boots, main-hand, off-hand)");
                continue;
            }
            Object value = section.get(key);
            ItemSpec item = ItemSpec.parse(value, problems, where + "." + key);
            if (item == null) {
                continue;
            }
            float chance = 0F;
            if (value instanceof ConfigurationSection sub) {
                chance = (float) Math.max(0D, Math.min(1D, sub.getDouble("drop-chance", 0D)));
            }
            pieces.put(slot, new Piece(item, chance));
        }
        return new EquipmentSet(pieces);
    }

    private static Slot slot(String key) {
        return switch (key.toLowerCase(Locale.ROOT).replace('_', '-')) {
            case "helmet", "head" -> Slot.HELMET;
            case "chestplate", "chest" -> Slot.CHESTPLATE;
            case "leggings", "legs" -> Slot.LEGGINGS;
            case "boots", "feet" -> Slot.BOOTS;
            case "main-hand", "hand", "weapon", "mainhand" -> Slot.MAIN_HAND;
            case "off-hand", "offhand", "shield" -> Slot.OFF_HAND;
            default -> null;
        };
    }

    public boolean isEmpty() {
        return pieces.isEmpty();
    }

    public void apply(LivingEntity entity) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }
        for (Map.Entry<Slot, Piece> entry : pieces.entrySet()) {
            Piece piece = entry.getValue();
            switch (entry.getKey()) {
                case HELMET -> {
                    equipment.setHelmet(piece.item().build());
                    equipment.setHelmetDropChance(piece.dropChance());
                }
                case CHESTPLATE -> {
                    equipment.setChestplate(piece.item().build());
                    equipment.setChestplateDropChance(piece.dropChance());
                }
                case LEGGINGS -> {
                    equipment.setLeggings(piece.item().build());
                    equipment.setLeggingsDropChance(piece.dropChance());
                }
                case BOOTS -> {
                    equipment.setBoots(piece.item().build());
                    equipment.setBootsDropChance(piece.dropChance());
                }
                case MAIN_HAND -> {
                    equipment.setItemInMainHand(piece.item().build());
                    equipment.setItemInMainHandDropChance(piece.dropChance());
                }
                case OFF_HAND -> {
                    equipment.setItemInOffHand(piece.item().build());
                    equipment.setItemInOffHandDropChance(piece.dropChance());
                }
            }
        }
    }

    /**
     * Mobs that spawn with gear of their own (skeleton bows, zombie tools) keep nothing that wasn't configured
     * unless the boss file has no equipment at all.
     */
    public static void clearDropChances(LivingEntity entity) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }
        equipment.setHelmetDropChance(0F);
        equipment.setChestplateDropChance(0F);
        equipment.setLeggingsDropChance(0F);
        equipment.setBootsDropChance(0F);
        equipment.setItemInMainHandDropChance(0F);
        equipment.setItemInOffHandDropChance(0F);
    }
}
