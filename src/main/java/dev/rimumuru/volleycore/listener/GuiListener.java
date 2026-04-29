package dev.rimumuru.volleycore.listener;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaRuntime;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class GuiListener implements Listener {

    private final VolleyCorePlugin plugin;

    public GuiListener(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (isBlockedMatchToolClick(event)) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                repairMatchToolsLater(player);
            }
            return;
        }
        if (event.getView() != null && event.getView().getTitle() != null && !event.getView().getTitle().isBlank()) {
            plugin.getLogger().info("InventoryClickEvent title=" + event.getView().getTitle() + " rawSlot=" + event.getRawSlot() + " click=" + event.getClick() + " player=" + event.getWhoClicked().getName());
        }
        if (plugin.arenaSetupView().handleClick(event)) {
            return;
        }
        if (plugin.guideView().handleClick(event)) {
            return;
        }
        plugin.lineupView().handleClick(event);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (isMatchTool(event.getOldCursor())) {
            boolean blocked = !event.getRawSlots().stream().allMatch(slot -> isPlayerHotbarRawSlot(event, slot));
            event.setCancelled(blocked);
            if (blocked && event.getWhoClicked() instanceof Player player) {
                repairMatchToolsLater(player);
            }
            return;
        }
        if (plugin.arenaSetupView().isSetupView(event.getView())
                || plugin.lineupView().isLineupView(event.getView())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (plugin.lineupView().handleClose(event)) {
            return;
        }
        if (event.getPlayer() instanceof Player player
                && plugin.arenaSetupView().isSetupView(event.getView())) {
            if (plugin.arenaSetupView().consumeReopen(player)) {
                return;
            }
            plugin.arenaSetupView().close(player);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (isMatchTool(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            repairMatchToolsLater(event.getPlayer());
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (isMatchTool(event.getMainHandItem()) || isMatchTool(event.getOffHandItem())) {
            event.setCancelled(true);
            repairMatchToolsLater(event.getPlayer());
        }
    }

    private boolean isBlockedMatchToolClick(InventoryClickEvent event) {
        boolean currentTool = isMatchTool(event.getCurrentItem());
        boolean cursorTool = isMatchTool(event.getCursor());
        boolean hotbarTool = false;
        int hotbarButton = event.getHotbarButton();
        if (hotbarButton >= 0 && event.getWhoClicked() instanceof Player player) {
            hotbarTool = isMatchTool(player.getInventory().getItem(hotbarButton));
        }
        if (!currentTool && !cursorTool && !hotbarTool) {
            return false;
        }
        return !isHotbarOnlyMove(event, hotbarButton);
    }

    private boolean isHotbarOnlyMove(InventoryClickEvent event, int hotbarButton) {
        Inventory clicked = event.getClickedInventory();
        if (!(event.getWhoClicked() instanceof Player player) || clicked == null || clicked != player.getInventory()) {
            return false;
        }
        if (event.isShiftClick() || !isSafeHotbarAction(event.getAction())) {
            return false;
        }
        int clickedSlot = event.getSlot();
        if (clickedSlot < 0 || clickedSlot > 8) {
            return false;
        }
        return hotbarButton < 0 || hotbarButton <= 8;
    }

    private boolean isSafeHotbarAction(InventoryAction action) {
        return switch (action) {
            case PICKUP_ALL, PICKUP_SOME, PICKUP_HALF, PICKUP_ONE,
                    PLACE_ALL, PLACE_SOME, PLACE_ONE,
                    SWAP_WITH_CURSOR, HOTBAR_SWAP -> true;
            default -> false;
        };
    }

    private boolean isPlayerHotbarRawSlot(InventoryDragEvent event, int rawSlot) {
        if (rawSlot < event.getView().getTopInventory().getSize()) {
            return false;
        }
        int playerSlot = event.getView().convertSlot(rawSlot);
        return playerSlot >= 0 && playerSlot <= 8;
    }

    private boolean isMatchTool(ItemStack stack) {
        if (stack == null) {
            return false;
        }
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.matchSession().isMatchTool(stack)) {
                return true;
            }
        }
        return false;
    }

    private void repairMatchToolsLater(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
                runtime.matchSession().repairTechniqueTools(player);
            }
        });
    }
}
