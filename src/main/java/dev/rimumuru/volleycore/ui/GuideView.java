package dev.rimumuru.volleycore.ui;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public final class GuideView {

    private static final int PLAYER_GUIDE_SLOT = 11;
    private static final int ADMIN_GUIDE_SLOT = 15;
    private final VolleyCorePlugin plugin;

    public GuideView(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        Inventory inventory = Bukkit.createInventory(new Holder(), 27, ChatColor.DARK_AQUA + "VolleyCore: гайд");
        inventory.setItem(PLAYER_GUIDE_SLOT, item(
                Material.WRITABLE_BOOK,
                ChatColor.AQUA + "Гайд игрока",
                ChatColor.GRAY + "Команда, позиции, ready и приемы"
        ));
        inventory.setItem(ADMIN_GUIDE_SLOT, item(
                Material.COMMAND_BLOCK,
                ChatColor.GOLD + "Гайд админа",
                ChatColor.GRAY + "Арены, WorldEdit, физика и бот"
        ));
        player.openInventory(inventory);
    }

    public boolean handleClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder) || !(event.getWhoClicked() instanceof Player player)) {
            return false;
        }
        event.setCancelled(true);
        if (event.getRawSlot() == PLAYER_GUIDE_SLOT) {
            player.closeInventory();
            sendPlayerGuide(player);
            return true;
        }
        if (event.getRawSlot() == ADMIN_GUIDE_SLOT) {
            player.closeInventory();
            sendAdminGuide(player);
            return true;
        }
        return true;
    }

    private void sendPlayerGuide(Player player) {
        player.sendMessage(ChatColor.AQUA + "VolleyCore: гайд игрока");
        player.sendMessage(ChatColor.GRAY + "1. Создай/вступи в команду: " + ChatColor.WHITE + "/vc team create <name>, /vc team invite <player>, /vc team accept <name>");
        player.sendMessage(ChatColor.GRAY + "2. Капитан заходит на арену, назначает позиции и жмет ready-предмет.");
        player.sendMessage(ChatColor.GRAY + "3. Хотбар: " + ChatColor.WHITE + "1 прием, 3 пас, 5 атака, 7 блок, 9 подача.");
        player.sendMessage(ChatColor.GRAY + "4. Блок: выбери предмет блока и прыгни у сетки; контакт с мячом сработает автоматически.");
        player.sendMessage(ChatColor.GRAY + "5. Подача: выбери подачу, ПКМ ставит frozen-мяч, затем ЛКМ/ПКМ подает.");
    }

    private void sendAdminGuide(Player player) {
        player.sendMessage(ChatColor.GOLD + "VolleyCore: гайд админа");
        player.sendMessage(ChatColor.GRAY + "1. Выдели арену WorldEdit/FAWE с нечетной длиной по длинной оси.");
        player.sendMessage(ChatColor.GRAY + "2. Создание: " + ChatColor.WHITE + "/vc arena create <id>" + ChatColor.GRAY + ", затем Apply WorldEdit Split и Save Arena.");
        player.sendMessage(ChatColor.GRAY + "3. Управление: " + ChatColor.WHITE + "/vc arena list, /vc arena edit <id>, /vc arena delete <id>");
        player.sendMessage(ChatColor.GRAY + "4. Физика мяча: " + ChatColor.WHITE + "/vc ball scale <size>, /vc ball tune <key> <value>");
        player.sendMessage(ChatColor.GRAY + "5. Тренировка: " + ChatColor.WHITE + "/vc bot on [red|blue]" + ChatColor.GRAY + " и " + ChatColor.WHITE + "/vc bot off");
    }

    private ItemStack item(Material material, String name, String lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(lore));
        stack.setItemMeta(meta);
        return stack;
    }

    private static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
