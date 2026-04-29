package dev.rimumuru.volleycore.match;

import org.bukkit.ChatColor;
import org.bukkit.Material;

public enum TechniqueTool {
    RECEIVE(0, "receive", Material.SHIELD, HitType.RECEIVE),
    SET(2, "set", Material.FEATHER, HitType.SET),
    ATTACK(4, "attack", Material.IRON_SWORD, HitType.SPIKE),
    BLOCK(6, "block", Material.IRON_BARS, HitType.BLOCK),
    SERVE(8, "serve", Material.SLIME_BALL, HitType.SERVE);

    private final int slot;
    private final String key;
    private final Material material;
    private final HitType preferredHit;

    TechniqueTool(int slot, String key, Material material, HitType preferredHit) {
        this.slot = slot;
        this.key = key;
        this.material = material;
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

    public String displayName(TechniqueLanguage language) {
        TechniqueLanguage safeLanguage = language == null ? TechniqueLanguage.ENGLISH : language;
        return switch (safeLanguage) {
            case ENGLISH -> switch (this) {
                case RECEIVE -> ChatColor.AQUA + "Receive";
                case SET -> ChatColor.GREEN + "Set";
                case ATTACK -> ChatColor.RED + "Attack";
                case BLOCK -> ChatColor.BLUE + "Block";
                case SERVE -> ChatColor.GOLD + "Serve";
            };
            case RUSSIAN -> switch (this) {
                case RECEIVE -> ChatColor.AQUA + "Прием";
                case SET -> ChatColor.GREEN + "Пас";
                case ATTACK -> ChatColor.RED + "Атака";
                case BLOCK -> ChatColor.BLUE + "Блок";
                case SERVE -> ChatColor.GOLD + "Подача";
            };
        };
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
