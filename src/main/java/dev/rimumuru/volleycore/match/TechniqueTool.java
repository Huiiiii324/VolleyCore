package dev.rimumuru.volleycore.match;

import org.bukkit.ChatColor;
import org.bukkit.Material;

public enum TechniqueTool {
    RECEIVE(0, "receive", Material.SHIELD, ChatColor.AQUA + "Прием", HitType.RECEIVE),
    SET(2, "set", Material.FEATHER, ChatColor.GREEN + "Пас", HitType.SET),
    ATTACK(4, "attack", Material.IRON_SWORD, ChatColor.RED + "Атака", HitType.SPIKE),
    BLOCK(6, "block", Material.IRON_BARS, ChatColor.BLUE + "Блок", HitType.BLOCK),
    SERVE(8, "serve", Material.SLIME_BALL, ChatColor.GOLD + "Подача", HitType.SERVE);

    private final int slot;
    private final String key;
    private final Material material;
    private final String displayName;
    private final HitType preferredHit;

    TechniqueTool(int slot, String key, Material material, String displayName, HitType preferredHit) {
        this.slot = slot;
        this.key = key;
        this.material = material;
        this.displayName = displayName;
        this.preferredHit = preferredHit;
    }

    public int slot() {
        return slot;
    }

    public String key() {
        return key;
    }

    public Material material() {
        return material;
    }

    public String displayName() {
        return displayName;
    }

    public HitType preferredHit() {
        return preferredHit;
    }

    public static TechniqueTool fromKey(String key) {
        if (key == null) {
            return null;
        }
        for (TechniqueTool tool : values()) {
            if (tool.key.equalsIgnoreCase(key)) {
                return tool;
            }
        }
        return null;
    }
}
