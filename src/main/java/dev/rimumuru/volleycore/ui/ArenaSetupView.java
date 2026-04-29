package dev.rimumuru.volleycore.ui;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.bukkit.WorldEditPlugin;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaBounds;
import dev.rimumuru.volleycore.arena.ArenaId;
import dev.rimumuru.volleycore.arena.ArenaProfile;
import dev.rimumuru.volleycore.arena.NetAxis;
import dev.rimumuru.volleycore.support.WorldEditGateway;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ArenaSetupView {

    public static final String TITLE = ChatColor.DARK_AQUA + "Arena Setup";

    private final VolleyCorePlugin plugin;
    private final Map<UUID, Draft> drafts = new HashMap<>();
    private final Set<UUID> reopening = new HashSet<>();

    public ArenaSetupView(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public Map<UUID, Draft> drafts() {
        return drafts;
    }

    public boolean isSetupInventory(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof SetupHolder;
    }

    public boolean isSetupView(InventoryView view) {
        return view != null && TITLE.equals(view.getTitle());
    }

    public boolean hasDraft(Player player) {
        return drafts.containsKey(player.getUniqueId());
    }

    public boolean consumeReopen(Player player) {
        return reopening.remove(player.getUniqueId());
    }

    public void openCreate(Player player, String rawId) {
        Draft draft = new Draft(new ArenaId(rawId), rawId, 6, 21, 2, 3, null, true);
        drafts.put(player.getUniqueId(), draft);
        open(player, draft);
    }

    public void openEdit(Player player, ArenaProfile profile) {
        Draft draft = new Draft(profile.id(), profile.displayName(), profile.playersPerTeam(), profile.pointsToWinSet(), profile.setsToWinMatch(), profile.maxSets(), profile.bounds(), true);
        drafts.put(player.getUniqueId(), draft);
        open(player, draft);
    }

    public boolean handleClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return false;
        }
        if (!hasDraft(player)) {
            return false;
        }
        Inventory topInventory = event.getView().getTopInventory();
        if (!isSetupView(event.getView())) {
            return false;
        }
        event.setCancelled(true);
        plugin.getLogger().info("Setup click from " + player.getName() + " rawSlot=" + event.getRawSlot() + " click=" + event.getClick());
        Draft draft = drafts.get(player.getUniqueId());
        if (draft == null || event.getRawSlot() < 0 || event.getRawSlot() >= topInventory.getSize()) {
            return true;
        }
        switch (event.getRawSlot()) {
            case 10 -> draft.playersPerTeam = clamp(adjust(draft.playersPerTeam, event.getClick(), 1), 1, 6);
            case 12 -> draft.pointsToWinSet = clamp(adjust(draft.pointsToWinSet, event.getClick(), event.getClick().isShiftClick() ? 5 : 1), 5, 50);
            case 14 -> draft.setsToWinMatch = clamp(adjust(draft.setsToWinMatch, event.getClick(), 1), 1, draft.maxSets);
            case 16 -> {
                int next = adjust(draft.maxSets, event.getClick(), 2);
                draft.maxSets = Math.max(1, next % 2 == 0 ? next + 1 : next);
                draft.setsToWinMatch = Math.min(draft.setsToWinMatch, draft.maxSets);
            }
            case 20 -> applySelection(player, draft);
            case 22 -> draft.previewEnabled = !draft.previewEnabled;
            case 24 -> saveDraft(player, draft);
            case 26 -> {
                drafts.remove(player.getUniqueId());
                player.closeInventory();
                return true;
            }
            default -> {
            }
        }
        open(player, draft);
        return true;
    }

    public void open(Player player, Draft draft) {
        reopening.add(player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(new SetupHolder(), 27, TITLE);
        inventory.setItem(4, item(Material.NAME_TAG, ChatColor.AQUA + draft.id.value()));
        inventory.setItem(10, item(Material.ARMOR_STAND, ChatColor.GOLD + "Players: " + draft.playersPerTeam));
        inventory.setItem(12, item(Material.REDSTONE, ChatColor.RED + "Points: " + draft.pointsToWinSet));
        inventory.setItem(14, item(Material.NETHER_STAR, ChatColor.AQUA + "Sets To Win: " + draft.setsToWinMatch));
        inventory.setItem(16, item(Material.BOOK, ChatColor.YELLOW + "Max Sets: " + draft.maxSets));
        inventory.setItem(20, item(Material.IRON_BARS, ChatColor.WHITE + "Apply WorldEdit Split", draft.bounds == null ? "No selection applied" : "Selection applied"));
        inventory.setItem(22, item(draft.previewEnabled ? Material.LIME_DYE : Material.GRAY_DYE, ChatColor.GREEN + "Preview " + (draft.previewEnabled ? "On" : "Off")));
        inventory.setItem(24, item(Material.EMERALD_BLOCK, ChatColor.GREEN + "Save Arena"));
        inventory.setItem(26, item(Material.BARRIER, ChatColor.RED + "Cancel"));
        player.openInventory(inventory);
    }

    public void close(Player player) {
        drafts.remove(player.getUniqueId());
        reopening.remove(player.getUniqueId());
    }

    private void saveDraft(Player player, Draft draft) {
        if (draft.bounds == null) {
            player.sendMessage(ChatColor.RED + "Apply a WorldEdit split first.");
            return;
        }
        plugin.upsertArena(new ArenaProfile(draft.id, draft.displayName, draft.bounds, draft.playersPerTeam, draft.pointsToWinSet, draft.setsToWinMatch, draft.maxSets));
        player.sendMessage(ChatColor.GREEN + plugin.message("arena-saved").replace("{name}", draft.id.value()));
        player.closeInventory();
    }

    private void applySelection(Player player, Draft draft) {
        WorldEditPlugin worldEdit = WorldEditGateway.plugin();
        if (worldEdit == null) {
            player.sendMessage(ChatColor.RED + "WorldEdit/FAWE is not available.");
            return;
        }
        LocalSession session = worldEdit.getSession(player);
        Region selection;
        try {
            selection = session.getSelection(session.getSelectionWorld());
        } catch (IncompleteRegionException exception) {
            player.sendMessage(ChatColor.RED + "Select the full arena with WorldEdit first.");
            return;
        }
        BlockVector3 min = selection.getMinimumPoint();
        BlockVector3 max = selection.getMaximumPoint();
        int xWidth = max.x() - min.x() + 1;
        int zWidth = max.z() - min.z() + 1;
        boolean splitX = xWidth >= zWidth;
        int splitWidth = splitX ? xWidth : zWidth;
        if (splitWidth % 2 == 0) {
            player.sendMessage(ChatColor.RED + "Make the selection width odd on the longer axis.");
            return;
        }
        Vector redMin;
        Vector redMax;
        Vector blueMin;
        Vector blueMax;
        NetAxis axis;
        if (splitX) {
            int divider = min.x() + (xWidth / 2);
            redMin = new Vector(min.x(), min.y(), min.z());
            redMax = new Vector(divider - 1, max.y(), max.z());
            blueMin = new Vector(divider + 1, min.y(), min.z());
            blueMax = new Vector(max.x(), max.y(), max.z());
            axis = NetAxis.X;
        } else {
            int divider = min.z() + (zWidth / 2);
            redMin = new Vector(min.x(), min.y(), min.z());
            redMax = new Vector(max.x(), max.y(), divider - 1);
            blueMin = new Vector(min.x(), min.y(), divider + 1);
            blueMax = new Vector(max.x(), max.y(), max.z());
            axis = NetAxis.Z;
        }
        draft.bounds = new ArenaBounds(player.getWorld().getName(), redMin, redMax, blueMin, blueMax, 320.0, axis);
        player.sendMessage(ChatColor.GREEN + "Arena split applied.");
    }

    private static int adjust(int value, ClickType clickType, int amount) {
        return clickType.isRightClick() ? value - amount : value + amount;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static ItemStack item(Material material, String name, String... loreLines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(loreLines));
        stack.setItemMeta(meta);
        return stack;
    }

    public static final class Draft {
        private final ArenaId id;
        private final String displayName;
        private int playersPerTeam;
        private int pointsToWinSet;
        private int setsToWinMatch;
        private int maxSets;
        private ArenaBounds bounds;
        private boolean previewEnabled;

        public Draft(ArenaId id, String displayName, int playersPerTeam, int pointsToWinSet, int setsToWinMatch, int maxSets, ArenaBounds bounds, boolean previewEnabled) {
            this.id = id;
            this.displayName = displayName;
            this.playersPerTeam = playersPerTeam;
            this.pointsToWinSet = pointsToWinSet;
            this.setsToWinMatch = setsToWinMatch;
            this.maxSets = maxSets;
            this.bounds = bounds;
            this.previewEnabled = previewEnabled;
        }

        public ArenaBounds bounds() {
            return bounds;
        }

        public boolean previewEnabled() {
            return previewEnabled;
        }
    }

    private static final class SetupHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
