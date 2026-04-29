package dev.rimumuru.volleycore;

import dev.rimumuru.volleycore.arena.ArenaId;
import dev.rimumuru.volleycore.arena.ArenaProfile;
import dev.rimumuru.volleycore.arena.ArenaRepository;
import dev.rimumuru.volleycore.arena.ArenaRuntime;
import dev.rimumuru.volleycore.arena.ArenaPreviewService;
import dev.rimumuru.volleycore.command.CoreRootCommand;
import dev.rimumuru.volleycore.config.GameplayConfigRepository;
import dev.rimumuru.volleycore.config.LocaleRepository;
import dev.rimumuru.volleycore.config.RuleConfigRepository;
import dev.rimumuru.volleycore.input.PlayerInputTracker;
import dev.rimumuru.volleycore.listener.GuiListener;
import dev.rimumuru.volleycore.listener.MatchInteractionListener;
import dev.rimumuru.volleycore.listener.PlayerFlowListener;
import dev.rimumuru.volleycore.listener.CommandFallbackListener;
import dev.rimumuru.volleycore.match.TechniqueLanguage;
import dev.rimumuru.volleycore.plugin.WorldSanitizer;
import dev.rimumuru.volleycore.team.TeamRegistry;
import dev.rimumuru.volleycore.ui.ArenaSetupView;
import dev.rimumuru.volleycore.ui.GuideView;
import dev.rimumuru.volleycore.ui.LineupView;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

public final class VolleyCorePlugin extends JavaPlugin {

    private final Map<ArenaId, ArenaProfile> arenaProfiles = new LinkedHashMap<>();
    private final Map<ArenaId, ArenaRuntime> arenaRuntimes = new LinkedHashMap<>();
    private ArenaRepository arenaRepository;
    private RuleConfigRepository.Rules rules;
    private GameplayConfigRepository.Gameplay gameplay;
    private Map<String, String> locale;
    private TeamRegistry teamRegistry;
    private PlayerInputTracker inputTracker;
    private ArenaSetupView arenaSetupView;
    private LineupView lineupView;
    private GuideView guideView;
    private ArenaPreviewService arenaPreviewService;
    private TechniqueLanguage techniqueLanguage = TechniqueLanguage.ENGLISH;

    @Override
    public void onEnable() {
        arenaRepository = new ArenaRepository(this);
        rules = new RuleConfigRepository(this).load();
        GameplayConfigRepository gameplayRepository = new GameplayConfigRepository(this);
        gameplay = gameplayRepository.load();
        gameplayRepository.save(gameplay);
        locale = new LocaleRepository(this).load();
        teamRegistry = new TeamRegistry(new File(getDataFolder(), "teams.yml"));
        inputTracker = new PlayerInputTracker();
        arenaSetupView = new ArenaSetupView(this);
        lineupView = new LineupView(this);
        guideView = new GuideView(this);
        arenaPreviewService = new ArenaPreviewService(this);
        arenaPreviewService.purgeStrayPreviewEntities();
        arenaProfiles.putAll(arenaRepository.load());
        new WorldSanitizer(this).purgeArenaRuntimeEntities(arenaProfiles.values());
        for (ArenaProfile profile : arenaProfiles.values()) {
            arenaRuntimes.put(profile.id(), new ArenaRuntime(this, profile));
        }
        CoreRootCommand rootCommand = new CoreRootCommand(this);
        if (getCommand("volleycore") != null) {
            getCommand("volleycore").setExecutor(rootCommand);
            getCommand("volleycore").setTabCompleter(rootCommand);
            getLogger().info("Registered /volleycore command executor.");
        } else {
            getLogger().warning("volleycore command was not present in plugin.yml registration.");
        }
        Bukkit.getPluginManager().registerEvents(new CommandFallbackListener(this, rootCommand), this);
        Bukkit.getPluginManager().registerEvents(new GuiListener(this), this);
        Bukkit.getPluginManager().registerEvents(new PlayerFlowListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MatchInteractionListener(this), this);
        Bukkit.getScheduler().runTaskTimer(this, () -> arenaRuntimes.values().forEach(ArenaRuntime::tick), 1L, 1L);
        Bukkit.getScheduler().runTaskTimer(this, arenaPreviewService::tick, 1L, 15L);
    }

    @Override
    public void onDisable() {
        if (arenaPreviewService != null) {
            arenaPreviewService.shutdown();
        }
        if (arenaRepository != null) {
            arenaRepository.save(arenaProfiles);
        }
        if (teamRegistry != null) {
            teamRegistry.save();
        }
        arenaRuntimes.values().forEach(ArenaRuntime::shutdown);
    }

    public Map<ArenaId, ArenaProfile> arenaProfiles() {
        return arenaProfiles;
    }

    public Map<ArenaId, ArenaRuntime> arenaRuntimes() {
        return arenaRuntimes;
    }

    public ArenaRepository arenaRepository() {
        return arenaRepository;
    }

    public RuleConfigRepository.Rules rules() {
        return rules;
    }

    public GameplayConfigRepository.Gameplay gameplay() {
        return gameplay;
    }

    public void updateGameplay(GameplayConfigRepository.Gameplay gameplay) {
        this.gameplay = gameplay;
        new GameplayConfigRepository(this).save(gameplay);
    }

    public Map<String, String> locale() {
        return locale;
    }

    public TeamRegistry teamRegistry() {
        return teamRegistry;
    }

    public PlayerInputTracker inputTracker() {
        return inputTracker;
    }

    public ArenaSetupView arenaSetupView() {
        return arenaSetupView;
    }

    public LineupView lineupView() {
        return lineupView;
    }

    public GuideView guideView() {
        return guideView;
    }

    public ArenaPreviewService arenaPreviewService() {
        return arenaPreviewService;
    }

    public TechniqueLanguage techniqueLanguage() {
        return techniqueLanguage;
    }

    public TechniqueLanguage setTechniqueLanguage(TechniqueLanguage techniqueLanguage) {
        this.techniqueLanguage = techniqueLanguage == null ? TechniqueLanguage.ENGLISH : techniqueLanguage;
        arenaRuntimes.values().forEach(runtime -> runtime.matchSession().refreshTechniqueToolsForOnlinePlayers());
        return this.techniqueLanguage;
    }

    public TechniqueLanguage toggleTechniqueLanguage() {
        return setTechniqueLanguage(techniqueLanguage.opposite());
    }

    public void upsertArena(ArenaProfile profile) {
        arenaProfiles.put(profile.id(), profile);
        ArenaRuntime existing = arenaRuntimes.remove(profile.id());
        if (existing != null) {
            existing.shutdown();
        }
        arenaRuntimes.put(profile.id(), new ArenaRuntime(this, profile));
        arenaRepository.save(arenaProfiles);
    }

    public boolean deleteArena(String rawId) {
        ArenaId id = new ArenaId(rawId);
        ArenaRuntime runtime = arenaRuntimes.remove(id);
        ArenaProfile removed = arenaProfiles.remove(id);
        if (runtime != null) {
            runtime.shutdown();
        }
        if (removed == null) {
            return false;
        }
        arenaRepository.save(arenaProfiles);
        return true;
    }

    public ArenaRuntime findArenaById(String rawId) {
        return arenaRuntimes.get(new ArenaId(rawId));
    }

    public String message(String key) {
        return locale.getOrDefault(key, key);
    }
}
