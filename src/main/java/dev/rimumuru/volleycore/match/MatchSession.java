package dev.rimumuru.volleycore.match;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaBounds;
import dev.rimumuru.volleycore.arena.ArenaProfile;
import dev.rimumuru.volleycore.ball.ArenaBall;
import dev.rimumuru.volleycore.ball.BallContact;
import dev.rimumuru.volleycore.ball.BallHitDetector;
import dev.rimumuru.volleycore.ball.BallPhysics;
import dev.rimumuru.volleycore.ball.BallRenderer;
import dev.rimumuru.volleycore.config.RuleConfigRepository;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MatchSession {

    private static final String SCORE_TAG_PREFIX = "volleycore_score_";
    private static final long SPIKE_CHARGE_MAX_MILLIS = 1100L;
    private static final long SPIKE_CHARGE_TIMEOUT_MILLIS = 2600L;
    private static final long RIGHT_HOLD_WINDOW_TICKS = 7L;
    private static final long PRACTICE_BOT_COOLDOWN_MILLIS = 520L;
    private static final int CHARGE_BAR_SEGMENTS = 18;

    private final VolleyCorePlugin plugin;
    private final ArenaProfile profile;
    private final BallRenderer ballRenderer;
    private final BallPhysics ballPhysics;
    private final BallHitDetector hitDetector;
    private final HitResolver hitResolver;
    private final RuleConfigRepository.Rules rules;
    private final Map<TeamSide, Map<UUID, RotationSlot>> lineups = new EnumMap<>(TeamSide.class);
    private final Map<TeamSide, Boolean> sideReadyStates = new EnumMap<>(TeamSide.class);
    private final Map<UUID, PlayerRole> roles = new HashMap<>();
    private final Map<UUID, Long> lastHitAt = new HashMap<>();
    private final Map<UUID, Long> spikeChargeStartedAt = new HashMap<>();
    private final Map<UUID, Integer> pendingRightTapTasks = new HashMap<>();
    private final NamespacedKey serveKey;
    private final NamespacedKey captainReadyKey;
    private final NamespacedKey techniqueKey;
    private ArenaBall activeBall;
    private TeamSide servingSide = TeamSide.RED;
    private TeamSide lastTouchSide = TeamSide.NONE;
    private UUID currentServer;
    private int touchCount;
    private int redPoints;
    private int bluePoints;
    private int redSets;
    private int blueSets;
    private int auraTick;
    private boolean active;
    private boolean practiceMode;
    private TeamSide practiceBotSide = TeamSide.NONE;
    private UUID practicePlayerId;
    private long nextPracticeBotHitAt;
    private ServeState serveState = ServeState.WAITING_FOR_SERVER;
    private TextDisplay redBoard;
    private TextDisplay blueBoard;

    public MatchSession(VolleyCorePlugin plugin, ArenaProfile profile) {
        this.plugin = plugin;
        this.profile = profile;
        this.rules = plugin.rules();
        this.ballRenderer = new BallRenderer(plugin);
        this.ballPhysics = new BallPhysics(plugin);
        this.hitDetector = new BallHitDetector(plugin);
        this.hitResolver = new HitResolver(plugin);
        this.ballRenderer.purgeStrayBalls(profile.bounds());
        this.serveKey = new NamespacedKey(plugin, "serve_ball");
        this.captainReadyKey = new NamespacedKey(plugin, "captain_ready_tool");
        this.techniqueKey = new NamespacedKey(plugin, "technique_tool");
        lineups.put(TeamSide.RED, new HashMap<>());
        lineups.put(TeamSide.BLUE, new HashMap<>());
        sideReadyStates.put(TeamSide.RED, false);
        sideReadyStates.put(TeamSide.BLUE, false);
        removeScoreDisplays();
    }

    public ArenaProfile profile() {
        return profile;
    }

    public boolean active() {
        return active;
    }

    public TeamSide sideOf(Player player) {
        return sideOf(player.getUniqueId());
    }

    public TeamSide sideOf(UUID playerId) {
        if (lineups.get(TeamSide.RED).containsKey(playerId)) {
            return TeamSide.RED;
        }
        if (lineups.get(TeamSide.BLUE).containsKey(playerId)) {
            return TeamSide.BLUE;
        }
        return TeamSide.NONE;
    }

    public boolean register(Player player, TeamSide side) {
        if (active || side == TeamSide.NONE) {
            return false;
        }
        lineups.get(side).putIfAbsent(player.getUniqueId(), null);
        resetReady(side);
        return true;
    }

    public void unregister(Player player) {
        TeamSide side = sideOf(player);
        if (side == TeamSide.NONE) {
            return;
        }
        lineups.get(side).remove(player.getUniqueId());
        roles.remove(player.getUniqueId());
        clearInputState(player.getUniqueId());
        resetReady(side);
    }

    public boolean assignSlot(Player player, RotationSlot slot) {
        return assignSlot(player.getUniqueId(), slot);
    }

    public boolean assignSlot(UUID playerId, RotationSlot slot) {
        TeamSide side = sideOf(playerId);
        if (side == TeamSide.NONE) {
            return false;
        }
        if (lineups.get(side).values().stream().anyMatch(slot::equals) && lineups.get(side).get(playerId) != slot) {
            return false;
        }
        lineups.get(side).put(playerId, slot);
        resetReady(side);
        return true;
    }

    public RotationSlot slotOf(Player player) {
        return slotOf(player.getUniqueId());
    }

    public RotationSlot slotOf(UUID playerId) {
        TeamSide side = sideOf(playerId);
        return side == TeamSide.NONE ? null : lineups.get(side).get(playerId);
    }

    public void assignRole(Player player, PlayerRole role) {
        roles.put(player.getUniqueId(), role);
    }

    public PlayerRole roleOf(Player player) {
        return roles.getOrDefault(player.getUniqueId(), PlayerRole.FLEX);
    }

    public void setReady(Player player, boolean ready) {
        TeamSide side = sideOf(player);
        if (side != TeamSide.NONE) {
            sideReadyStates.put(side, ready);
        }
    }

    public boolean isReady(Player player) {
        TeamSide side = sideOf(player);
        return side != TeamSide.NONE && Boolean.TRUE.equals(sideReadyStates.get(side));
    }

    public boolean sideReady(TeamSide side) {
        return sideLineupComplete(side) && Boolean.TRUE.equals(sideReadyStates.get(side));
    }

    public void tryAutoStart() {
        if (!active && sideReady(TeamSide.RED) && sideReady(TeamSide.BLUE)) {
            active = true;
            practiceMode = false;
            practiceBotSide = TeamSide.NONE;
            practicePlayerId = null;
            createBoards();
            giveTechniqueToolsToRegisteredPlayers();
            beginServe(servingSide);
            broadcast(plugin.message("match-live"));
        }
    }

    public void tick() {
        if (!active) {
            return;
        }
        updateTechniqueAuras();
        updateSpikeChargeBars();
        if (activeBall != null) {
            ballPhysics.tick(activeBall);
            tryPassiveBlocks();
            tryPracticeBotHit();
            ballRenderer.sync(activeBall);
            evaluateBall();
        }
        updateBoards();
    }

    public void shutdown() {
        clearMatchItemsForRegisteredPlayers();
        clearInputStates();
        if (activeBall != null) {
            ballRenderer.remove(activeBall);
            activeBall = null;
        }
        ballRenderer.purgeStrayBalls(profile.bounds());
        if (redBoard != null) {
            redBoard.remove();
            redBoard = null;
        }
        if (blueBoard != null) {
            blueBoard.remove();
            blueBoard = null;
        }
        removeScoreDisplays();
    }

    public boolean hasRegisteredPlayers() {
        return !lineups.get(TeamSide.RED).isEmpty() || !lineups.get(TeamSide.BLUE).isEmpty();
    }

    public void resetForEmptyArena() {
        clearMatchItemsForRegisteredPlayers();
        shutdown();
        lineups.get(TeamSide.RED).clear();
        lineups.get(TeamSide.BLUE).clear();
        sideReadyStates.put(TeamSide.RED, false);
        sideReadyStates.put(TeamSide.BLUE, false);
        roles.clear();
        lastHitAt.clear();
        clearInputStates();
        servingSide = TeamSide.RED;
        lastTouchSide = TeamSide.NONE;
        currentServer = null;
        touchCount = 0;
        redPoints = 0;
        bluePoints = 0;
        redSets = 0;
        blueSets = 0;
        active = false;
        practiceMode = false;
        practiceBotSide = TeamSide.NONE;
        practicePlayerId = null;
        nextPracticeBotHitAt = 0L;
        serveState = ServeState.WAITING_FOR_SERVER;
    }

    public boolean practiceMode() {
        return practiceMode;
    }

    public TeamSide practiceBotSide() {
        return practiceBotSide;
    }

    public boolean startSoloPractice(Player player, TeamSide playerSide, TeamSide botSide) {
        if (player == null || playerSide == TeamSide.NONE || botSide == TeamSide.NONE || playerSide == botSide) {
            return false;
        }
        clearMatchItemsForRegisteredPlayers();
        if (activeBall != null) {
            ballRenderer.remove(activeBall);
            activeBall = null;
        }
        lineups.get(TeamSide.RED).clear();
        lineups.get(TeamSide.BLUE).clear();
        sideReadyStates.put(TeamSide.RED, false);
        sideReadyStates.put(TeamSide.BLUE, false);
        roles.clear();
        lastHitAt.clear();
        clearInputStates();
        lineups.get(playerSide).put(player.getUniqueId(), RotationSlot.FRONT_CENTER);
        redPoints = 0;
        bluePoints = 0;
        redSets = 0;
        blueSets = 0;
        touchCount = 0;
        lastTouchSide = TeamSide.NONE;
        active = true;
        practiceMode = true;
        practiceBotSide = botSide;
        practicePlayerId = player.getUniqueId();
        nextPracticeBotHitAt = 0L;
        createBoards();
        giveTechniqueTools(player);
        beginServe(playerSide);
        player.teleport(assignedLocation(player));
        player.sendMessage(ChatColor.GREEN + "Practice bot enabled. Serve the ball, then train receives on your side.");
        return true;
    }

    public void disablePracticeBot() {
        practiceMode = false;
        practiceBotSide = TeamSide.NONE;
        practicePlayerId = null;
        nextPracticeBotHitAt = 0L;
    }

    public boolean sideLineupComplete(TeamSide side) {
        Map<UUID, RotationSlot> lineup = lineups.get(side);
        return lineup.size() == profile.playersPerTeam() && !lineup.containsValue(null);
    }

    public void setSideReady(TeamSide side, boolean ready) {
        if (side != TeamSide.NONE) {
            sideReadyStates.put(side, ready);
        }
    }

    public void resetReady(TeamSide side) {
        if (side != TeamSide.NONE) {
            sideReadyStates.put(side, false);
        }
    }

    public ItemStack captainReadyItem(TeamSide side) {
        boolean ready = sideReady(side);
        ItemStack stack = new ItemStack(ready ? Material.LIME_DYE : Material.ORANGE_DYE);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(ready ? ChatColor.GREEN + "Команда готова" : ChatColor.GOLD + "Отметить готовность");
        meta.getPersistentDataContainer().set(captainReadyKey, PersistentDataType.STRING, side.name());
        meta.setLore(ready
                ? java.util.List.of(ChatColor.GRAY + "ПКМ, чтобы отменить готовность")
                : java.util.List.of(ChatColor.GRAY + "ПКМ, когда сторона готова к матчу"));
        stack.setItemMeta(meta);
        return stack;
    }

    public boolean isCaptainReadyItem(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer().has(captainReadyKey, PersistentDataType.STRING);
    }

    public boolean isServeItem(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR || !stack.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta.getPersistentDataContainer().has(serveKey, PersistentDataType.BYTE)) {
            return true;
        }
        return stack.getType() == Material.BLAZE_ROD
                && meta.hasDisplayName()
                && (ChatColor.GOLD + "Serve Ball").equals(meta.getDisplayName());
    }

    public boolean isMatchTool(ItemStack stack) {
        return isCaptainReadyItem(stack) || isServeItem(stack) || isTechniqueTool(stack);
    }

    public TechniqueTool techniqueTool(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR || !stack.hasItemMeta()) {
            return null;
        }
        String key = stack.getItemMeta().getPersistentDataContainer().get(techniqueKey, PersistentDataType.STRING);
        return TechniqueTool.fromKey(key);
    }

    public boolean isTechniqueTool(ItemStack stack) {
        return techniqueTool(stack) != null;
    }

    public void giveTechniqueTools(Player player) {
        if (player == null) {
            return;
        }
        for (TechniqueTool tool : TechniqueTool.values()) {
            player.getInventory().setItem(tool.slot(), techniqueItem(tool));
        }
    }

    public void repairTechniqueTools(Player player) {
        if (player == null) {
            return;
        }
        if (!shouldCarryTechniqueTools(player)) {
            clearMatchItems(player);
            return;
        }
        EnumSet<TechniqueTool> present = EnumSet.noneOf(TechniqueTool.class);
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            TechniqueTool tool = techniqueTool(stack);
            if (tool == null) {
                if (isCaptainReadyItem(stack) || isServeItem(stack)) {
                    player.getInventory().setItem(slot, null);
                }
                continue;
            }
            if (slot >= 0 && slot <= 8 && !present.contains(tool)) {
                present.add(tool);
                continue;
            }
            player.getInventory().setItem(slot, null);
        }
        if (isMatchTool(player.getInventory().getItemInOffHand())) {
            player.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
        }
        for (TechniqueTool tool : TechniqueTool.values()) {
            if (!present.contains(tool)) {
                player.getInventory().setItem(firstRepairSlot(player, tool.slot()), techniqueItem(tool));
            }
        }
        player.updateInventory();
    }

    public void refreshTechniqueToolsForOnlinePlayers() {
        lineups.get(TeamSide.RED).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                repairTechniqueTools(player);
            }
        });
        lineups.get(TeamSide.BLUE).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                repairTechniqueTools(player);
            }
        });
        if (practicePlayerId != null) {
            Player player = Bukkit.getPlayer(practicePlayerId);
            if (player != null) {
                repairTechniqueTools(player);
            }
        }
    }

    private boolean shouldCarryTechniqueTools(Player player) {
        return active && (sideOf(player) != TeamSide.NONE || player.getUniqueId().equals(practicePlayerId));
    }

    private int firstRepairSlot(Player player, int preferredSlot) {
        ItemStack preferred = player.getInventory().getItem(preferredSlot);
        if (preferred == null || preferred.getType() == Material.AIR) {
            return preferredSlot;
        }
        for (int slot = 0; slot <= 8; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack == null || stack.getType() == Material.AIR) {
                return slot;
            }
        }
        return preferredSlot;
    }

    private void giveTechniqueToolsToRegisteredPlayers() {
        lineups.get(TeamSide.RED).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                giveTechniqueTools(player);
            }
        });
        lineups.get(TeamSide.BLUE).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                giveTechniqueTools(player);
            }
        });
    }

    private ItemStack techniqueItem(TechniqueTool tool) {
        ItemStack stack = new ItemStack(tool.material());
        ItemMeta meta = stack.getItemMeta();
        TechniqueLanguage language = plugin.techniqueLanguage();
        meta.setDisplayName(tool.displayName(language));
        meta.getPersistentDataContainer().set(techniqueKey, PersistentDataType.STRING, tool.key());
        meta.setItemModel(new NamespacedKey(plugin, tool.key()));
        meta.setLore(techniqueLore(tool, language));
        stack.setItemMeta(meta);
        return stack;
    }

    private java.util.List<String> techniqueLore(TechniqueTool tool, TechniqueLanguage language) {
        if (language == TechniqueLanguage.RUSSIAN) {
            return switch (tool) {
                case RECEIVE -> java.util.List.of(
                        ChatColor.GRAY + "Выбери предмет и отбивай мяч.",
                        ChatColor.DARK_GRAY + "Shift: более контролируемый прием"
                );
                case SET -> java.util.List.of(
                        ChatColor.GRAY + "Пас работает в переднем секторе игрока.",
                        ChatColor.DARK_GRAY + "Лучше подходит для подготовки атаки"
                );
                case ATTACK -> java.util.List.of(
                        ChatColor.GRAY + "ЛКМ в прыжке начинает заряд атаки.",
                        ChatColor.DARK_GRAY + "Повторный ЛКМ выпускает удар"
                );
                case BLOCK -> java.util.List.of(
                        ChatColor.GRAY + "Прыгни у сетки с выбранным блоком.",
                        ChatColor.DARK_GRAY + "Контакт с мячом происходит автоматически"
                );
                case SERVE -> java.util.List.of(
                        ChatColor.GRAY + "ПКМ ставит frozen-мяч перед тобой.",
                        ChatColor.DARK_GRAY + "Затем подай ЛКМ или ПКМ"
                );
            };
        }
        return switch (tool) {
            case RECEIVE -> java.util.List.of(
                    ChatColor.GRAY + "Select this item and receive the ball.",
                    ChatColor.DARK_GRAY + "Sneak: more controlled receive"
            );
            case SET -> java.util.List.of(
                    ChatColor.GRAY + "Set works in the front cone.",
                    ChatColor.DARK_GRAY + "Best for preparing an attack"
            );
            case ATTACK -> java.util.List.of(
                    ChatColor.GRAY + "Left click while jumping to charge.",
                    ChatColor.DARK_GRAY + "Left click again to release"
            );
            case BLOCK -> java.util.List.of(
                    ChatColor.GRAY + "Jump near the net with Block selected.",
                    ChatColor.DARK_GRAY + "Ball contact is handled automatically"
            );
            case SERVE -> java.util.List.of(
                    ChatColor.GRAY + "Right click to place a frozen ball.",
                    ChatColor.DARK_GRAY + "Then serve with left or right click"
            );
        };
    }

    public void clearMatchItems(Player player) {
        if (player == null) {
            return;
        }
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (isMatchTool(player.getInventory().getItem(slot))) {
                player.getInventory().setItem(slot, null);
            }
        }
        if (isMatchTool(player.getInventory().getItemInOffHand())) {
            player.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
        }
    }

    public boolean canUseServeCorridor(Player player) {
        return active
                && player != null
                && player.getUniqueId().equals(currentServer)
                && serveState != ServeState.RALLY_LIVE;
    }

    public void spawnTrainingBall(Location location) {
        if (activeBall != null) {
            ballRenderer.remove(activeBall);
        }
        activeBall = ballRenderer.spawn(location, true);
    }

    public boolean handleServeUse(Player player) {
        if (!active || player.getInventory().getItemInMainHand().getType() == Material.AIR) {
            return false;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        ItemMeta meta = hand.getItemMeta();
        boolean serveItem = meta != null && meta.getPersistentDataContainer().has(serveKey, PersistentDataType.BYTE);
        boolean serveTechnique = techniqueTool(hand) == TechniqueTool.SERVE;
        if (!serveItem && !serveTechnique) {
            return false;
        }
        if (!player.getUniqueId().equals(currentServer)) {
            return false;
        }
        if (activeBall == null) {
            activeBall = ballRenderer.spawn(player.getEyeLocation().add(player.getLocation().getDirection().normalize().multiply(0.8)), true);
            serveState = ServeState.BALL_PLACED;
            if (serveItem && !serveTechnique) {
                player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
            }
            return true;
        }
        return false;
    }

    public boolean tryHit(Player player, HitInput input) {
        if (!active || activeBall == null) {
            return false;
        }
        TechniqueTool selectedTool = selectedTechnique(player);
        if (selectedTool == TechniqueTool.BLOCK) {
            return false;
        }
        if (input == HitInput.LEFT
                && selectedTool == TechniqueTool.ATTACK
                && !player.isOnGround()
                && serveState == ServeState.RALLY_LIVE) {
            Double charge = handleSpikeCharge(player);
            if (charge == null) {
                return true;
            }
            return executeHit(player, HitInput.LEFT, charge);
        }
        if (input == HitInput.RIGHT && shouldDelayJumpRightInput(player)) {
            return handleJumpRightInput(player);
        }
        return executeHit(player, input, 0.0);
    }

    private boolean executeHit(Player player, HitInput input, double charge) {
        if (!active || activeBall == null) {
            return false;
        }
        Optional<BallContact> contact = hitDetector.contact(player, activeBall);
        if (contact.isEmpty()) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastHitAt.getOrDefault(player.getUniqueId(), 0L) < rules.hitDebounceMillis()) {
            return false;
        }
        TeamSide side = sideOf(player);
        if (side == TeamSide.NONE) {
            return false;
        }
        TechniqueTool selectedTool = selectedTechnique(player);
        if (serveState != ServeState.RALLY_LIVE && selectedTool != null && selectedTool != TechniqueTool.SERVE) {
            sendActionBar(player, ChatColor.GOLD + "Select Serve to start the rally");
            return false;
        }
        HitType hitType = resolveHitType(player, side, input, charge, selectedTool);
        if (!canUseTechnique(player, side, hitType)) {
            return false;
        }
        if (serveState == ServeState.RALLY_LIVE
                && hitType != HitType.BLOCK
                && profile.bounds().sideOf(activeBall.location()) == side.opposite()) {
            player.sendMessage(ChatColor.RED + plugin.message("wrong-side"));
            return false;
        }
        if (serveState != ServeState.RALLY_LIVE) {
            serveState = ServeState.RALLY_LIVE;
        }
        HitOutcome outcome = hitResolver.resolve(new HitContext(
                profile,
                side,
                hitType,
                contact.get(),
                activeBall.velocity(),
                player.getVelocity(),
                player.getEyeLocation().getDirection(),
                targetDirectionFor(player, hitType),
                charge,
                false
        ));
        activeBall.velocity(outcome.velocity());
        activeBall.spinVector(outcome.spinVector());
        touchCount = side == lastTouchSide ? touchCount + 1 : 1;
        lastTouchSide = side;
        lastHitAt.put(player.getUniqueId(), now);
        if (touchCount > rules.maxTouches()) {
            awardPoint(side.opposite());
        }
        sendHitFeedback(player, outcome);
        return true;
    }

    private TechniqueTool selectedTechnique(Player player) {
        TechniqueTool tool = techniqueTool(player.getInventory().getItemInMainHand());
        if (tool != null) {
            return tool;
        }
        return techniqueTool(player.getInventory().getItem(player.getInventory().getHeldItemSlot()));
    }

    private Double handleSpikeCharge(Player player) {
        long now = System.currentTimeMillis();
        UUID playerId = player.getUniqueId();
        Long startedAt = spikeChargeStartedAt.get(playerId);
        if (startedAt == null || now - startedAt > SPIKE_CHARGE_TIMEOUT_MILLIS) {
            spikeChargeStartedAt.put(playerId, now);
            sendActionBar(player, ChatColor.GOLD + "Attack charge " + chargeBar(0.0) + ChatColor.GRAY + " click again to release");
            return null;
        }
        spikeChargeStartedAt.remove(playerId);
        double charge = clamp((now - startedAt) / (double) SPIKE_CHARGE_MAX_MILLIS, 0.25, 1.0);
        sendActionBar(player, ChatColor.RED + "Spike " + chargeBar(charge) + ChatColor.GRAY + " released");
        return charge;
    }

    private void tryPassiveBlocks() {
        if (serveState != ServeState.RALLY_LIVE || activeBall == null || activeBall.frozen()) {
            return;
        }
        if (tryPassiveBlocksForSide(TeamSide.RED)) {
            return;
        }
        tryPassiveBlocksForSide(TeamSide.BLUE);
    }

    private boolean tryPassiveBlocksForSide(TeamSide side) {
        for (UUID playerId : lineups.get(side).keySet()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && tryPassiveBlock(player, side)) {
                return true;
            }
        }
        return false;
    }

    private boolean tryPassiveBlock(Player player, TeamSide side) {
        if (selectedTechnique(player) != TechniqueTool.BLOCK) {
            return false;
        }
        BlockWindow window = blockWindow(player, side);
        if (window == null || !ballInsideBlockWindow(window) || !ballApproachesBlock(window)) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastHitAt.getOrDefault(player.getUniqueId(), 0L) < rules.hitDebounceMillis()) {
            return false;
        }
        HitOutcome outcome = passiveBlockOutcome(window);
        activeBall.velocity(outcome.velocity());
        activeBall.spinVector(outcome.spinVector());
        lastTouchSide = side;
        touchCount = 0;
        lastHitAt.put(player.getUniqueId(), now);
        sendHitFeedback(player, outcome);
        return true;
    }

    private BlockWindow blockWindow(Player player, TeamSide side) {
        if (!canAttemptBlock(player, side, false)) {
            return null;
        }
        Vector toOpponent = directionTowardOppositeSide(player).setY(0.0);
        if (toOpponent.lengthSquared() < 0.0001) {
            return null;
        }
        toOpponent.normalize();
        Vector alongNet = new Vector(-toOpponent.getZ(), 0.0, toOpponent.getX()).normalize();
        return new BlockWindow(player, side, toOpponent, alongNet);
    }

    private boolean ballInsideBlockWindow(BlockWindow window) {
        Location eye = window.player().getEyeLocation();
        Location ball = activeBall.location();
        Vector relative = ball.toVector().subtract(eye.toVector());
        double sideOffset = relative.dot(window.alongNet());
        double depth = relative.clone().setY(0.0).dot(window.toOpponent());
        double verticalOffset = ball.getY() - eye.getY();
        if (Math.abs(sideOffset) > 1.18) {
            return false;
        }
        if (depth < 0.15 || depth > 1.25) {
            return false;
        }
        return verticalOffset >= -0.55 && verticalOffset <= 1.35;
    }

    private boolean ballApproachesBlock(BlockWindow window) {
        Vector velocity = activeBall.velocity().setY(0.0);
        if (velocity.lengthSquared() < 0.0025) {
            return true;
        }
        return velocity.dot(window.toOpponent()) <= 0.08;
    }

    private HitOutcome passiveBlockOutcome(BlockWindow window) {
        Player player = window.player();
        Location eye = player.getEyeLocation();
        Location ball = activeBall.location();
        Vector relative = ball.toVector().subtract(eye.toVector());
        double sideOffset = relative.dot(window.alongNet());
        double depth = relative.clone().setY(0.0).dot(window.toOpponent());
        double verticalOffset = ball.getY() - eye.getY();
        double quality = clamp(1.0 - Math.abs(sideOffset) * 0.22 - Math.abs(depth - 0.72) * 0.18, 0.48, 0.94);
        Vector sideDeflection = window.alongNet().multiply(clamp(sideOffset * 0.10, -0.16, 0.16));
        double incomingSpeed = activeBall.velocity().length();
        double speed = clamp(0.56 + incomingSpeed * 0.28, 0.62, 1.18) * (0.82 + quality * 0.22);
        Vector velocity = window.toOpponent().multiply(speed).add(sideDeflection);
        velocity.setY(clamp(-0.30 - Math.max(0.0, verticalOffset) * 0.05, -0.44, -0.12));
        String debug = "BLOCK wall " + Math.round(quality * 100.0) + "%";
        return new HitOutcome(HitType.BLOCK, velocity, new Vector(), quality, 1.0, debug);
    }

    private void updateSpikeChargeBars() {
        if (spikeChargeStartedAt.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> iterator = spikeChargeStartedAt.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline() || sideOf(entry.getKey()) == TeamSide.NONE) {
                iterator.remove();
                continue;
            }
            long elapsed = now - entry.getValue();
            if (elapsed > SPIKE_CHARGE_TIMEOUT_MILLIS) {
                iterator.remove();
                sendActionBar(player, ChatColor.GRAY + "Attack charge expired");
                continue;
            }
            double charge = clamp(elapsed / (double) SPIKE_CHARGE_MAX_MILLIS, 0.0, 1.0);
            sendActionBar(player, ChatColor.GOLD + "Attack charge " + chargeBar(charge) + ChatColor.YELLOW + " " + Math.round(charge * 100.0) + "%");
        }
    }

    private String chargeBar(double charge) {
        int filled = (int) Math.round(clamp(charge, 0.0, 1.0) * CHARGE_BAR_SEGMENTS);
        StringBuilder builder = new StringBuilder(ChatColor.DARK_GRAY + "[");
        for (int index = 0; index < CHARGE_BAR_SEGMENTS; index++) {
            builder.append(index < filled ? ChatColor.GOLD : ChatColor.DARK_GRAY).append('|');
        }
        builder.append(ChatColor.DARK_GRAY).append(']');
        return builder.toString();
    }

    private void sendHitFeedback(Player player, HitOutcome outcome) {
        sendActionBar(player, ChatColor.AQUA + outcome.debugText());
    }

    private void sendActionBar(Player player, String message) {
        try {
            Class<?> chatTypeClass = Class.forName("net.md_5.bungee.api.ChatMessageType");
            Class<?> baseComponentClass = Class.forName("net.md_5.bungee.api.chat.BaseComponent");
            Class<?> textComponentClass = Class.forName("net.md_5.bungee.api.chat.TextComponent");
            Object actionBar = Enum.valueOf(chatTypeClass.asSubclass(Enum.class), "ACTION_BAR");
            Object component = textComponentClass.getConstructor(String.class).newInstance(message);
            player.spigot().getClass()
                    .getMethod("sendMessage", chatTypeClass, baseComponentClass)
                    .invoke(player.spigot(), actionBar, component);
        } catch (ReflectiveOperationException | LinkageError exception) {
            // Older or stripped API builds may not expose action bars; avoid chat spam during charge ticks.
        }
    }

    private boolean shouldDelayJumpRightInput(Player player) {
        if (player.isOnGround() || serveState != ServeState.RALLY_LIVE || activeBall == null) {
            return false;
        }
        TeamSide side = sideOf(player);
        return side != TeamSide.NONE
                && isNearNet(activeBall.location(), 2.0)
                && profile.bounds().sideOf(activeBall.location()) == side.opposite();
    }

    private boolean handleJumpRightInput(Player player) {
        UUID playerId = player.getUniqueId();
        Integer pendingTask = pendingRightTapTasks.remove(playerId);
        if (pendingTask != null) {
            Bukkit.getScheduler().cancelTask(pendingTask);
            return executeHit(player, HitInput.RIGHT_HOLD, 0.0);
        }
        int taskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pendingRightTapTasks.remove(playerId);
            Player online = Bukkit.getPlayer(playerId);
            if (online != null && online.isOnline()) {
                executeHit(online, HitInput.RIGHT_TAP, 0.0);
            }
        }, RIGHT_HOLD_WINDOW_TICKS).getTaskId();
        pendingRightTapTasks.put(playerId, taskId);
        return true;
    }

    private boolean canUseTechnique(Player player, TeamSide side, HitType hitType) {
        if (hitType == HitType.BLOCK) {
            if (!canAttemptBlock(player, side, true)) {
                return false;
            }
        }
        if ((hitType == HitType.SERVE || hitType == HitType.UNDERHAND_SERVE) && serveState == ServeState.RALLY_LIVE) {
            sendActionBar(player, ChatColor.GOLD + "Serve is only available before the rally starts");
            return false;
        }
        if ((hitType == HitType.SERVE || hitType == HitType.UNDERHAND_SERVE)
                && serveState != ServeState.RALLY_LIVE
                && !player.getUniqueId().equals(currentServer)) {
            sendActionBar(player, ChatColor.GOLD + "Only the serving player can serve");
            return false;
        }
        return true;
    }

    private boolean canAttemptBlock(Player player, TeamSide side, boolean feedback) {
        if (activeBall == null || serveState != ServeState.RALLY_LIVE) {
            if (feedback) {
                sendActionBar(player, ChatColor.BLUE + "Блок доступен только во время розыгрыша");
            }
            return false;
        }
        if (player.isOnGround()) {
            if (feedback) {
                sendActionBar(player, ChatColor.BLUE + "Блок: прыгни у сетки");
            }
            return false;
        }
        if (netDistance(player.getLocation()) > 1.55) {
            if (feedback) {
                sendActionBar(player, ChatColor.BLUE + "Блок: подойди ближе к сетке");
            }
            return false;
        }
        Location ballLocation = activeBall.location();
        if (!isNearNet(ballLocation, 1.45) || profile.bounds().sideOf(ballLocation) != side.opposite()) {
            if (feedback) {
                sendActionBar(player, ChatColor.BLUE + "Блок: мяч должен быть над сеткой со стороны соперника");
            }
            return false;
        }
        return true;
    }

    private HitType resolveHitType(Player player, TeamSide side, HitInput input, double charge, TechniqueTool selectedTool) {
        if (selectedTool != null) {
            return resolveSelectedTechnique(player, input, charge, selectedTool);
        }
        if (serveState != ServeState.RALLY_LIVE) {
            return input == HitInput.RIGHT ? HitType.UNDERHAND_SERVE : HitType.SERVE;
        }
        Location ballLocation = activeBall.location();
        boolean nearNet = isNearNet(ballLocation, 2.0);
        boolean opponentSideBall = profile.bounds().sideOf(ballLocation) == side.opposite();
        if (input == HitInput.RIGHT_HOLD && nearNet && opponentSideBall && !player.isOnGround()) {
            return HitType.BLOCK;
        }
        if (input == HitInput.LEFT && charge > 0.0) {
            return HitType.SPIKE;
        }
        if (input == HitInput.LEFT) {
            return HitType.SOFT_HIT;
        }
        if (player.isSneaking()) {
            return HitType.CONTROLLED_RECEIVE;
        }
        if (isInFrontSetCone(player, ballLocation)) {
            return HitType.SET;
        }
        return HitType.RECEIVE;
    }

    private HitType resolveSelectedTechnique(Player player, HitInput input, double charge, TechniqueTool selectedTool) {
        if (serveState != ServeState.RALLY_LIVE) {
            return selectedTool == TechniqueTool.SERVE && input == HitInput.RIGHT ? HitType.UNDERHAND_SERVE : HitType.SERVE;
        }
        return switch (selectedTool) {
            case RECEIVE -> player.isSneaking() ? HitType.CONTROLLED_RECEIVE : HitType.RECEIVE;
            case SET -> HitType.SET;
            case ATTACK -> charge > 0.0 ? HitType.SPIKE : HitType.SOFT_HIT;
            case BLOCK -> HitType.BLOCK;
            case SERVE -> HitType.SERVE;
        };
    }

    private Vector targetDirectionFor(Player player, HitType hitType) {
        return switch (hitType) {
            case SET -> directionTowardOwnCenter(player);
            case BLOCK -> directionTowardOwnSide(player).multiply(-1.0);
            case SPIKE -> directionTowardOppositeSide(player);
            default -> directionTowardOppositeSide(player);
        };
    }

    private Vector directionTowardOppositeSide(Player player) {
        TeamSide side = sideOf(player);
        Location from = profile.bounds().center(side);
        Location to = profile.bounds().center(side.opposite());
        if (from == null || to == null) {
            return player.getLocation().getDirection().setY(0.0);
        }
        Vector direction = to.toVector().subtract(from.toVector()).setY(0.0);
        return direction.lengthSquared() < 0.0001 ? new Vector(1.0, 0.0, 0.0) : direction;
    }

    private Vector directionTowardOwnCenter(Player player) {
        TeamSide side = sideOf(player);
        Location ballLocation = activeBall == null ? player.getLocation() : activeBall.location();
        Location center = profile.bounds().center(side);
        if (center == null) {
            return directionTowardOppositeSide(player);
        }
        Vector direction = center.toVector().subtract(ballLocation.toVector()).setY(0.0);
        return direction.lengthSquared() < 0.0001 ? directionTowardOppositeSide(player) : direction;
    }

    private Vector directionTowardOwnSide(Player player) {
        TeamSide side = sideOf(player);
        Location opponent = profile.bounds().center(side.opposite());
        Location own = profile.bounds().center(side);
        if (opponent == null || own == null) {
            return directionTowardOppositeSide(player).multiply(-1.0);
        }
        Vector direction = own.toVector().subtract(opponent.toVector()).setY(0.0);
        return direction.lengthSquared() < 0.0001 ? new Vector(-1.0, 0.0, 0.0) : direction;
    }

    private boolean isNearNet(Location location, double distance) {
        return netDistance(location) <= distance;
    }

    private double netDistance(Location location) {
        Vector redMax = profile.bounds().redMax();
        Vector blueMin = profile.bounds().blueMin();
        double netCoordinate = profile.bounds().netAxis() == dev.rimumuru.volleycore.arena.NetAxis.X
                ? (redMax.getX() + blueMin.getX()) / 2.0
                : (redMax.getZ() + blueMin.getZ()) / 2.0;
        double ballCoordinate = profile.bounds().netAxis() == dev.rimumuru.volleycore.arena.NetAxis.X
                ? location.getX()
                : location.getZ();
        return Math.abs(ballCoordinate - netCoordinate);
    }

    private boolean isInFrontSetCone(Player player, Location ballLocation) {
        Vector look = player.getEyeLocation().getDirection().setY(0.0);
        Vector toBall = ballLocation.toVector().subtract(player.getEyeLocation().toVector()).setY(0.0);
        if (look.lengthSquared() < 0.0001 || toBall.lengthSquared() < 0.0001) {
            return true;
        }
        double dot = look.normalize().dot(toBall.normalize());
        return dot >= Math.cos(Math.toRadians(50.0));
    }

    private void clearInputState(UUID playerId) {
        spikeChargeStartedAt.remove(playerId);
        Integer taskId = pendingRightTapTasks.remove(playerId);
        if (taskId != null) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
    }

    private void clearInputStates() {
        spikeChargeStartedAt.clear();
        for (Integer taskId : pendingRightTapTasks.values()) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
        pendingRightTapTasks.clear();
    }

    public ScoreSnapshot scoreSnapshot() {
        return new ScoreSnapshot(redPoints, bluePoints, redSets, blueSets);
    }

    private void updateTechniqueAuras() {
        if ((auraTick++ % 5) != 0) {
            return;
        }
        showTechniqueAurasForSide(TeamSide.RED);
        showTechniqueAurasForSide(TeamSide.BLUE);
    }

    private void showTechniqueAurasForSide(TeamSide side) {
        for (UUID playerId : lineups.get(side).keySet()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                showTechniqueAura(player, side);
            }
        }
    }

    private void showTechniqueAura(Player player, TeamSide side) {
        if (side == TeamSide.NONE || player.getWorld() != profile.bounds().world()) {
            return;
        }
        TechniqueTool tool = selectedTechnique(player);
        if (tool == null) {
            return;
        }
        switch (tool) {
            case RECEIVE -> drawAuraRing(player, side, 1.55, Color.AQUA, 0.72F);
            case SET -> drawAuraArc(player, side, 2.05, 100.0, Color.LIME, 0.72F);
            case ATTACK -> drawAuraArc(player, side, 1.85, 82.0, Color.ORANGE, 0.78F);
            case BLOCK -> drawBlockAura(player, side);
            case SERVE -> drawAuraArc(player, side, 1.65, 72.0, Color.YELLOW, 0.72F);
        }
    }

    private void drawAuraRing(Player player, TeamSide side, double radius, Color color, float size) {
        Location base = auraBase(player);
        for (int index = 0; index < 18; index++) {
            double angle = Math.PI * 2.0 * index / 18.0;
            Location point = base.clone().add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
            spawnAuraParticle(player, side, point, color, size);
        }
    }

    private void drawAuraArc(Player player, TeamSide side, double radius, double angleDegrees, Color color, float size) {
        Location base = auraBase(player);
        Vector forward = player.getEyeLocation().getDirection().setY(0.0);
        if (forward.lengthSquared() < 0.0001) {
            forward = directionTowardOppositeSide(player);
        }
        forward.normalize();
        int points = 13;
        double half = Math.toRadians(angleDegrees / 2.0);
        for (int index = 0; index < points; index++) {
            double t = points == 1 ? 0.0 : (index / (double) (points - 1));
            Vector direction = rotateFlat(forward, -half + (half * 2.0 * t));
            Location point = base.clone().add(direction.multiply(radius));
            spawnAuraParticle(player, side, point, color, size);
        }
        spawnAuraParticle(player, side, base.clone().add(forward.clone().multiply(radius * 0.45)), color, size);
    }

    private void drawBlockAura(Player player, TeamSide side) {
        if (netDistance(player.getLocation()) > 2.25) {
            drawAuraArc(player, side, 1.25, 70.0, Color.fromRGB(80, 150, 255), 0.7F);
            return;
        }
        ArenaBounds bounds = profile.bounds();
        Vector redMax = bounds.redMax();
        Vector blueMin = bounds.blueMin();
        boolean splitX = bounds.netAxis() == dev.rimumuru.volleycore.arena.NetAxis.X;
        double net = splitX ? (redMax.getX() + blueMin.getX()) / 2.0 : (redMax.getZ() + blueMin.getZ()) / 2.0;
        double ownOffset = side == TeamSide.RED ? -0.22 : 0.22;
        double baseY = Math.max(bounds.floorY() + 1.2, player.getLocation().getY() + 1.05);
        for (int width = -2; width <= 2; width++) {
            for (int height = 0; height <= 2; height++) {
                double x = splitX ? net + ownOffset : player.getLocation().getX() + width * 0.45;
                double z = splitX ? player.getLocation().getZ() + width * 0.45 : net + ownOffset;
                Location point = new Location(player.getWorld(), x, baseY + height * 0.42, z);
                spawnAuraParticle(player, side, point, Color.fromRGB(70, 135, 255), 0.78F);
            }
        }
    }

    private Location auraBase(Player player) {
        double y = Math.max(profile.bounds().floorY() + 0.12, player.getLocation().getY() + 0.08);
        return new Location(player.getWorld(), player.getLocation().getX(), y, player.getLocation().getZ());
    }

    private Vector rotateFlat(Vector vector, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double x = vector.getX() * cos - vector.getZ() * sin;
        double z = vector.getX() * sin + vector.getZ() * cos;
        return new Vector(x, 0.0, z);
    }

    private void spawnAuraParticle(Player player, TeamSide side, Location point, Color color, float size) {
        if (!profile.bounds().isInsideSideZone(point, side, 0.15, canUseServeCorridor(player) ? 5.0 : 0.0)) {
            return;
        }
        player.spawnParticle(
                Particle.DUST,
                point,
                1,
                0.0,
                0.0,
                0.0,
                0.0,
                new Particle.DustOptions(color, size)
        );
    }

    public Location assignedLocation(Player player) {
        RotationSlot slot = slotOf(player);
        TeamSide side = sideOf(player);
        if (slot == null || side == TeamSide.NONE) {
            Location center = profile.bounds().center(side == TeamSide.NONE ? TeamSide.RED : side);
            return center == null ? player.getLocation() : center;
        }
        ArenaBounds bounds = profile.bounds();
        Location center = bounds.center(side);
        double x = center.getX();
        double z = center.getZ();
        double step = 1.75;
        switch (slot) {
            case BACK_RIGHT -> {
                x += side == TeamSide.RED ? -step : step;
                z -= step;
            }
            case FRONT_RIGHT -> x += side == TeamSide.RED ? -step : step;
            case FRONT_CENTER -> {
            }
            case FRONT_LEFT -> x += side == TeamSide.RED ? step : -step;
            case BACK_LEFT -> {
                x += side == TeamSide.RED ? step : -step;
                z += step;
            }
            case BACK_CENTER -> z += step;
        }
        return new Location(center.getWorld(), x, center.getY(), z);
    }

    private void beginServe(TeamSide side) {
        serveState = ServeState.WAITING_FOR_SERVER;
        servingSide = side;
        touchCount = 0;
        lastTouchSide = TeamSide.NONE;
        giveTechniqueToolsToRegisteredPlayers();
        if (activeBall != null) {
            ballRenderer.remove(activeBall);
            activeBall = null;
        }
        if (active && !practiceMode) {
            teleportRegisteredPlayersToSlots();
        }
        currentServer = serverForSide(side);
        if (currentServer != null) {
            Player server = Bukkit.getPlayer(currentServer);
            if (server != null) {
                server.getInventory().setHeldItemSlot(TechniqueTool.SERVE.slot());
                server.sendMessage(ChatColor.GOLD + plugin.message("serve-prompt"));
            }
        }
    }

    private UUID serverForSide(TeamSide side) {
        Map<UUID, RotationSlot> lineup = lineups.get(side);
        if (lineup == null || lineup.isEmpty()) {
            return null;
        }
        RotationSlot serveSlot = RotationSlot.layoutFor(profile.playersPerTeam()).get(0);
        return lineup.entrySet().stream()
                .filter(entry -> entry.getValue() == serveSlot)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseGet(() -> lineup.keySet().stream().findFirst().orElse(null));
    }

    private void rotateSide(TeamSide side) {
        Map<UUID, RotationSlot> lineup = lineups.get(side);
        if (lineup == null || lineup.size() <= 1) {
            return;
        }
        java.util.List<RotationSlot> order = RotationSlot.layoutFor(profile.playersPerTeam());
        Map<UUID, RotationSlot> snapshot = new HashMap<>(lineup);
        snapshot.forEach((playerId, slot) -> {
            int index = order.indexOf(slot);
            if (index >= 0) {
                lineup.put(playerId, order.get((index - 1 + order.size()) % order.size()));
            }
        });
        broadcast(ChatColor.AQUA + side.name() + " rotation.");
    }

    private void teleportRegisteredPlayersToSlots() {
        lineups.get(TeamSide.RED).keySet().forEach(this::teleportToAssignedSlot);
        lineups.get(TeamSide.BLUE).keySet().forEach(this::teleportToAssignedSlot);
    }

    private void teleportToAssignedSlot(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            player.teleport(assignedLocation(player));
        }
    }

    private ItemStack serveItem() {
        ItemStack stack = new ItemStack(Material.BLAZE_ROD);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + "Мяч подачи");
        meta.getPersistentDataContainer().set(serveKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    private void clearMatchItemsForRegisteredPlayers() {
        lineups.get(TeamSide.RED).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                clearMatchItems(player);
            }
        });
        lineups.get(TeamSide.BLUE).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                clearMatchItems(player);
            }
        });
        if (currentServer != null) {
            Player server = Bukkit.getPlayer(currentServer);
            if (server != null) {
                clearMatchItems(server);
            }
        }
    }

    private void evaluateBall() {
        if (activeBall == null) {
            return;
        }
        Location location = activeBall.location();
        if (location.getY() <= profile.bounds().floorY() + 0.35) {
            TeamSide landingSide = profile.bounds().sideOf(location);
            TeamSide winner = landingSide == TeamSide.NONE
                    ? (lastTouchSide == TeamSide.NONE ? servingSide.opposite() : lastTouchSide.opposite())
                    : landingSide.opposite();
            awardPoint(winner);
            return;
        }
        if (profile.bounds().isBallUnrecoverable(location)) {
            awardPoint(lastTouchSide == TeamSide.NONE ? servingSide.opposite() : lastTouchSide.opposite());
        }
    }

    private void tryPracticeBotHit() {
        if (practiceBotSide == TeamSide.NONE || activeBall == null || activeBall.frozen() || serveState != ServeState.RALLY_LIVE) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextPracticeBotHitAt) {
            return;
        }
        Location ballLocation = activeBall.location();
        if (profile.bounds().sideOf(ballLocation) != practiceBotSide) {
            return;
        }
        double height = ballLocation.getY() - profile.bounds().floorY();
        if (height < 0.72 || height > 4.2) {
            return;
        }
        Vector incoming = activeBall.velocity();
        if (incoming.getY() > 0.22 && height > 1.6) {
            return;
        }
        HitOutcome outcome = practiceBotReturnOutcome(ballLocation);
        activeBall.velocity(outcome.velocity());
        activeBall.spinVector(outcome.spinVector());
        touchCount = 1;
        lastTouchSide = practiceBotSide;
        nextPracticeBotHitAt = now + PRACTICE_BOT_COOLDOWN_MILLIS;
    }

    private HitOutcome practiceBotReturnOutcome(Location ballLocation) {
        Location target = practiceTargetLocation();
        Vector targetDirection = target.toVector().subtract(ballLocation.toVector()).setY(0.0);
        if (targetDirection.lengthSquared() < 0.0001) {
            Location botCenter = profile.bounds().center(practiceBotSide);
            Location playerCenter = profile.bounds().center(practiceBotSide.opposite());
            if (botCenter != null && playerCenter != null) {
                targetDirection = playerCenter.toVector().subtract(botCenter.toVector()).setY(0.0);
            }
        }
        if (targetDirection.lengthSquared() < 0.0001) {
            targetDirection = new Vector(1.0, 0.0, 0.0);
        }
        return hitResolver.resolve(new HitContext(
                profile,
                practiceBotSide,
                HitType.CONTROLLED_RECEIVE,
                BallContact.bot(ballLocation, 0.88),
                activeBall.velocity(),
                new Vector(),
                targetDirection,
                targetDirection,
                0.0,
                true
        ));
    }

    private Location practiceTargetLocation() {
        Location sideCenter = profile.bounds().center(practiceBotSide.opposite());
        Player player = practicePlayerId == null ? null : Bukkit.getPlayer(practicePlayerId);
        if (player != null && player.isOnline() && sideCenter != null) {
            Vector target = sideCenter.toVector().multiply(0.62).add(player.getLocation().toVector().multiply(0.38));
            return profile.bounds().clampInsideSide(new Location(sideCenter.getWorld(), target.getX(), sideCenter.getY() + 0.8, target.getZ()), practiceBotSide.opposite(), 2.0);
        }
        if (sideCenter != null) {
            return sideCenter;
        }
        Location arenaCenter = profile.bounds().arenaCenter();
        return arenaCenter == null ? ballFallbackLocation() : arenaCenter;
    }

    private Location ballFallbackLocation() {
        return activeBall == null ? new Location(profile.bounds().world(), 0.0, profile.bounds().floorY() + 2.0, 0.0) : activeBall.location();
    }

    private void awardPoint(TeamSide winner) {
        if (winner == TeamSide.NONE) {
            return;
        }
        if (winner == TeamSide.RED) {
            redPoints++;
            broadcast(plugin.message("point-red"));
        } else if (winner == TeamSide.BLUE) {
            bluePoints++;
            broadcast(plugin.message("point-blue"));
        }
        if (practiceMode && practiceBotSide != TeamSide.NONE) {
            beginServe(practiceBotSide.opposite());
            return;
        }
        int leaderPoints = winner == TeamSide.RED ? redPoints : bluePoints;
        int trailPoints = winner == TeamSide.RED ? bluePoints : redPoints;
        if (leaderPoints >= profile.pointsToWinSet() && leaderPoints - trailPoints >= rules.pointsWinBy()) {
            if (winner == TeamSide.RED) {
                redSets++;
            } else if (winner == TeamSide.BLUE) {
                blueSets++;
            }
            redPoints = 0;
            bluePoints = 0;
        }
        if (redSets >= profile.setsToWinMatch() || blueSets >= profile.setsToWinMatch()) {
            active = false;
            shutdown();
            return;
        }
        if (winner != servingSide) {
            rotateSide(winner);
        }
        sideReadyStates.put(TeamSide.RED, false);
        sideReadyStates.put(TeamSide.BLUE, false);
        beginServe(winner);
    }

    private void createBoards() {
        if (profile.bounds().world() == null) {
            return;
        }
        redBoard = null;
        blueBoard = null;
        removeScoreDisplays();
        redBoard = profile.bounds().world().spawn(scoreLocation(TeamSide.RED), TextDisplay.class);
        blueBoard = profile.bounds().world().spawn(scoreLocation(TeamSide.BLUE), TextDisplay.class);
        configureBoard(redBoard);
        configureBoard(blueBoard);
        redBoard.addScoreboardTag(scoreTag(TeamSide.RED));
        blueBoard.addScoreboardTag(scoreTag(TeamSide.BLUE));
        updateBoards();
    }

    private void configureBoard(TextDisplay board) {
        board.setSeeThrough(false);
        board.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
        board.setBackgroundColor(org.bukkit.Color.fromARGB(120, 0, 0, 0));
        board.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.35F, 1.35F, 1.35F), new Quaternionf()));
    }

    private Location scoreLocation(TeamSide side) {
        ArenaBounds bounds = profile.bounds();
        Location center = bounds.center(side);
        if (center == null) {
            return new Location(bounds.world(), 0, bounds.floorY() + 4.0, 0);
        }
        Vector redMin = bounds.redMin();
        Vector redMax = bounds.redMax();
        Vector blueMin = bounds.blueMin();
        Vector blueMax = bounds.blueMax();
        double x = center.getX();
        double z = center.getZ();
        if (bounds.netAxis() == dev.rimumuru.volleycore.arena.NetAxis.X) {
            double sideZ = Math.min(redMin.getZ(), blueMin.getZ()) - 3.5;
            z = sideZ;
        } else {
            double sideX = Math.min(redMin.getX(), blueMin.getX()) - 3.5;
            x = sideX;
        }
        return new Location(center.getWorld(), x, bounds.floorY() + 3.4, z);
    }

    private String scoreTag(TeamSide side) {
        return SCORE_TAG_PREFIX + profile.id().value() + "_" + side.name().toLowerCase();
    }

    private void removeScoreDisplays() {
        if (profile.bounds().world() == null) {
            return;
        }
        String redTag = scoreTag(TeamSide.RED);
        String blueTag = scoreTag(TeamSide.BLUE);
        profile.bounds().world().getEntitiesByClass(TextDisplay.class).stream()
                .filter(entity -> entity.getScoreboardTags().contains(redTag)
                        || entity.getScoreboardTags().contains(blueTag)
                        || looksLikeOldScoreDisplay(entity))
                .forEach(TextDisplay::remove);
    }

    private boolean looksLikeOldScoreDisplay(TextDisplay entity) {
        String text = entity.getText();
        return text != null
                && text.contains("Sets:")
                && text.contains("Points:")
                && profile.bounds().isWithinArenaEnvelope(entity.getLocation(), 16.0);
    }

    private void updateBoards() {
        if (redBoard == null || blueBoard == null) {
            return;
        }
        redBoard.setText("RED\nSets: " + redSets + "\nPoints: " + redPoints);
        blueBoard.setText("BLUE\nSets: " + blueSets + "\nPoints: " + bluePoints);
    }

    private void broadcast(String message) {
        lineups.get(TeamSide.RED).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendMessage(ChatColor.YELLOW + message);
            }
        });
        lineups.get(TeamSide.BLUE).keySet().forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendMessage(ChatColor.YELLOW + message);
            }
        });
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record BlockWindow(Player player, TeamSide side, Vector toOpponent, Vector alongNet) {}
}
