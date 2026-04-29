package dev.rimumuru.volleycore.ui;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaRuntime;
import dev.rimumuru.volleycore.match.PlayerRole;
import dev.rimumuru.volleycore.match.RotationSlot;
import dev.rimumuru.volleycore.match.TeamSide;
import dev.rimumuru.volleycore.team.TeamProfile;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class LineupView {

    public static final String TITLE = ChatColor.BLUE + "Lineup";

    private static final int ROLE_SLOT = 8;
    private static final int BACK_SLOT = 18;
    private static final int CLOSE_SLOT = 26;
    private static final int[] PLAYER_SLOTS = {10, 11, 12, 14, 15, 16};

    private static final Map<RotationSlot, Integer> POSITION_SLOTS = Map.of(
            RotationSlot.FRONT_LEFT, 10,
            RotationSlot.FRONT_CENTER, 13,
            RotationSlot.FRONT_RIGHT, 16,
            RotationSlot.BACK_LEFT, 19,
            RotationSlot.BACK_CENTER, 22,
            RotationSlot.BACK_RIGHT, 25
    );

    private final VolleyCorePlugin plugin;
    private final Map<UUID, ViewState> openStates = new HashMap<>();
    private final Set<UUID> internalReopens = new HashSet<>();

    public LineupView(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isLineupInventory(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof Holder;
    }

    public boolean isLineupView(InventoryView view) {
        return view != null && TITLE.equals(view.getTitle());
    }

    public void open(Player player, ArenaRuntime runtime) {
        TeamSide side = runtime.matchSession().sideOf(player);
        TeamProfile team = runtime.team(side);
        boolean captain = team != null && team.isCaptain(player);
        ViewState state = captain
                ? new ViewState(runtime, Mode.CAPTAIN_PLAYERS, side, null)
                : new ViewState(runtime, Mode.PLAYER_STATUS, side, null);
        openStates.put(player.getUniqueId(), state);
        openForState(player, state);
    }

    public boolean handleClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return false;
        }
        ViewState state = openStates.get(player.getUniqueId());
        if (state == null || !isLineupView(event.getView())) {
            return false;
        }
        event.setCancelled(true);
        plugin.getLogger().info("Lineup click from " + player.getName() + " rawSlot=" + event.getRawSlot() + " click=" + event.getClick());
        if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return true;
        }
        return switch (state.mode()) {
            case PLAYER_STATUS -> handlePlayerStatusClick(player, state, event.getRawSlot());
            case CAPTAIN_PLAYERS -> handleCaptainPlayersClick(player, state, event.getRawSlot());
            case CAPTAIN_POSITIONS -> handleCaptainPositionsClick(player, state, event.getRawSlot());
        };
    }

    public boolean handleClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !isLineupView(event.getView())) {
            return false;
        }
        UUID playerId = player.getUniqueId();
        if (internalReopens.remove(playerId)) {
            return true;
        }
        ViewState state = openStates.get(playerId);
        if (state == null) {
            return false;
        }
        if (state.mode() != Mode.PLAYER_STATUS && !state.runtime().matchSession().sideLineupComplete(state.side())) {
            player.sendMessage(ChatColor.RED + "Сначала полностью расставь позиции команды.");
            ViewState next = new ViewState(state.runtime(), Mode.CAPTAIN_PLAYERS, state.side(), null);
            openStates.put(playerId, next);
            Bukkit.getScheduler().runTask(plugin, () -> openForState(player, next));
            return true;
        }
        openStates.remove(playerId);
        return true;
    }

    private boolean handlePlayerStatusClick(Player player, ViewState state, int rawSlot) {
        if (rawSlot == ROLE_SLOT) {
            PlayerRole[] roles = PlayerRole.values();
            PlayerRole current = state.runtime().matchSession().roleOf(player);
            PlayerRole next = roles[(current.ordinal() + 1) % roles.length];
            state.runtime().matchSession().assignRole(player, next);
            player.sendMessage(ChatColor.YELLOW + "Role set to " + next.name().toLowerCase());
            open(player, state.runtime());
        }
        return true;
    }

    private boolean handleCaptainPlayersClick(Player player, ViewState state, int rawSlot) {
        if (rawSlot == ROLE_SLOT) {
            PlayerRole[] roles = PlayerRole.values();
            PlayerRole current = state.runtime().matchSession().roleOf(player);
            PlayerRole next = roles[(current.ordinal() + 1) % roles.length];
            state.runtime().matchSession().assignRole(player, next);
            player.sendMessage(ChatColor.YELLOW + "Role set to " + next.name().toLowerCase());
            open(player, state.runtime());
            return true;
        }
        if (rawSlot == CLOSE_SLOT) {
            if (state.runtime().matchSession().sideLineupComplete(state.side())) {
                player.closeInventory();
            } else {
                player.sendMessage(ChatColor.RED + "Assign every player before closing setup.");
            }
            return true;
        }

        List<UUID> members = orderedMembers(state.runtime(), state.side());
        for (int i = 0; i < PLAYER_SLOTS.length && i < members.size(); i++) {
            if (PLAYER_SLOTS[i] != rawSlot) {
                continue;
            }
            ViewState next = new ViewState(state.runtime(), Mode.CAPTAIN_POSITIONS, state.side(), members.get(i));
            openStates.put(player.getUniqueId(), next);
            openForState(player, next);
            return true;
        }
        return true;
    }

    private boolean handleCaptainPositionsClick(Player player, ViewState state, int rawSlot) {
        if (rawSlot == BACK_SLOT) {
            open(player, state.runtime());
            return true;
        }
        if (state.selectedPlayerId() == null) {
            open(player, state.runtime());
            return true;
        }
        for (Map.Entry<RotationSlot, Integer> entry : POSITION_SLOTS.entrySet()) {
            if (entry.getValue() != rawSlot) {
                continue;
            }
            if (state.runtime().matchSession().assignSlot(state.selectedPlayerId(), entry.getKey())) {
                state.runtime().refreshCaptainReadyItem(state.side());
                open(player, state.runtime());
            } else {
                player.sendMessage(ChatColor.RED + "That position is already taken.");
            }
            return true;
        }
        return true;
    }

    private void openForState(Player player, ViewState state) {
        Inventory inventory = Bukkit.createInventory(new Holder(), 27, TITLE);
        switch (state.mode()) {
            case PLAYER_STATUS -> buildPlayerStatusView(player, state.runtime(), inventory);
            case CAPTAIN_PLAYERS -> buildCaptainPlayersView(player, state.runtime(), state.side(), inventory);
            case CAPTAIN_POSITIONS -> buildCaptainPositionsView(state.runtime(), state.side(), state.selectedPlayerId(), inventory);
        }
        internalReopens.add(player.getUniqueId());
        player.openInventory(inventory);
        Bukkit.getScheduler().runTask(plugin, () -> internalReopens.remove(player.getUniqueId()));
    }

    private void buildPlayerStatusView(Player player, ArenaRuntime runtime, Inventory inventory) {
        TeamSide side = runtime.matchSession().sideOf(player);
        RotationSlot slot = runtime.matchSession().slotOf(player);
        inventory.setItem(4, item(Material.PAPER, ChatColor.AQUA + "Captain assigns positions", ChatColor.GRAY + "Wait for the captain to finish setup"));
        inventory.setItem(7, item(Material.MAP, ChatColor.AQUA + "Side: " + side.name()));
        inventory.setItem(ROLE_SLOT, item(Material.BOOK, ChatColor.YELLOW + "Role: " + runtime.matchSession().roleOf(player).name(), ChatColor.GRAY + "Click to cycle role"));
        inventory.setItem(13, item(slot == null ? Material.GRAY_WOOL : Material.LIME_WOOL,
                slot == null ? ChatColor.RED + "No position yet" : ChatColor.GREEN + slot.name()));
    }

    private void buildCaptainPlayersView(Player player, ArenaRuntime runtime, TeamSide side, Inventory inventory) {
        TeamProfile team = runtime.team(side);
        List<UUID> members = orderedMembers(runtime, side);
        inventory.setItem(4, item(Material.BOOKSHELF, ChatColor.GOLD + "Assign players to positions", ChatColor.GRAY + "Click a player to choose a slot"));
        inventory.setItem(7, item(Material.MAP, ChatColor.AQUA + "Side: " + side.name()));
        inventory.setItem(ROLE_SLOT, item(Material.BOOK, ChatColor.YELLOW + "Your role: " + runtime.matchSession().roleOf(player).name(), ChatColor.GRAY + "Click to cycle role"));

        for (int i = 0; i < PLAYER_SLOTS.length && i < members.size(); i++) {
            UUID memberId = members.get(i);
            OfflinePlayer member = Bukkit.getOfflinePlayer(memberId);
            RotationSlot slot = runtime.matchSession().slotOf(memberId);
            boolean captain = team != null && memberId.equals(team.captainId());
            inventory.setItem(PLAYER_SLOTS[i], item(
                    slot == null ? Material.YELLOW_WOOL : Material.LIME_WOOL,
                    ChatColor.GOLD + (member.getName() == null ? memberId.toString() : member.getName()),
                    captain ? ChatColor.AQUA + "Captain" : ChatColor.GRAY + "Team member",
                    slot == null ? ChatColor.RED + "Position: not assigned" : ChatColor.GREEN + "Position: " + slot.name(),
                    ChatColor.GRAY + "Click to assign"
            ));
        }

        boolean allAssigned = runtime.matchSession().sideLineupComplete(side);
        inventory.setItem(CLOSE_SLOT, item(
                allAssigned ? Material.EMERALD_BLOCK : Material.BARRIER,
                allAssigned ? ChatColor.GREEN + "Close Menu" : ChatColor.RED + "Keep Assigning",
                allAssigned ? ChatColor.GRAY + "All positions are set" : ChatColor.GRAY + "Assign everyone first"
        ));
    }

    private void buildCaptainPositionsView(ArenaRuntime runtime, TeamSide side, UUID selectedPlayerId, Inventory inventory) {
        OfflinePlayer member = selectedPlayerId == null ? null : Bukkit.getOfflinePlayer(selectedPlayerId);
        String memberName = member == null || member.getName() == null ? "Player" : member.getName();
        inventory.setItem(4, item(Material.NAME_TAG, ChatColor.GOLD + memberName, ChatColor.GRAY + "Choose a position"));
        inventory.setItem(BACK_SLOT, item(Material.ARROW, ChatColor.YELLOW + "Back to team list"));

        for (RotationSlot slot : RotationSlot.layoutFor(runtime.profile().playersPerTeam())) {
            UUID owner = ownerOf(runtime, side, slot);
            boolean selected = selectedPlayerId != null && selectedPlayerId.equals(owner);
            boolean occupied = owner != null && !selected;
            inventory.setItem(POSITION_SLOTS.get(slot), item(
                    selected ? Material.LIME_WOOL : occupied ? Material.RED_WOOL : Material.YELLOW_WOOL,
                    ChatColor.GOLD + slot.name(),
                    selected ? ChatColor.GREEN + "Assigned to this player" :
                            occupied ? ChatColor.RED + "Taken by " + safeName(owner) :
                                    ChatColor.GRAY + "Available"
            ));
        }
    }

    private List<UUID> orderedMembers(ArenaRuntime runtime, TeamSide side) {
        TeamProfile team = runtime.team(side);
        if (team == null) {
            return List.of();
        }
        List<UUID> members = new ArrayList<>(team.members());
        members.sort(Comparator.comparing(this::safeName, String.CASE_INSENSITIVE_ORDER));
        UUID captainId = team.captainId();
        if (captainId != null && members.remove(captainId)) {
            members.add(0, captainId);
        }
        return members;
    }

    private UUID ownerOf(ArenaRuntime runtime, TeamSide side, RotationSlot slot) {
        for (UUID memberId : orderedMembers(runtime, side)) {
            if (slot == runtime.matchSession().slotOf(memberId)) {
                return memberId;
            }
        }
        return null;
    }

    private String safeName(UUID playerId) {
        if (playerId == null) {
            return "Unknown";
        }
        OfflinePlayer player = Bukkit.getOfflinePlayer(playerId);
        return player.getName() == null ? playerId.toString() : player.getName();
    }

    private static ItemStack item(Material material, String name, String... loreLines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(loreLines));
        stack.setItemMeta(meta);
        return stack;
    }

    private record ViewState(ArenaRuntime runtime, Mode mode, TeamSide side, UUID selectedPlayerId) {
    }

    private enum Mode {
        PLAYER_STATUS,
        CAPTAIN_PLAYERS,
        CAPTAIN_POSITIONS
    }

    private static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
