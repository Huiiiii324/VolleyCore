package dev.rimumuru.volleycore.command;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaRuntime;
import dev.rimumuru.volleycore.config.GameplayConfigRepository;
import dev.rimumuru.volleycore.match.TeamSide;
import dev.rimumuru.volleycore.match.TechniqueLanguage;
import dev.rimumuru.volleycore.team.TeamProfile;
import dev.rimumuru.volleycore.team.TeamRegistry;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class CoreRootCommand implements CommandExecutor, TabCompleter {

    private final VolleyCorePlugin plugin;

    public CoreRootCommand(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        plugin.getLogger().info("CoreRootCommand invoked label=" + label + " args=" + String.join(" ", args));
        if (args.length == 0) {
            sender.sendMessage(ChatColor.AQUA + "/vc arena list");
            sender.sendMessage(ChatColor.AQUA + "/vc arena create <id>");
            sender.sendMessage(ChatColor.AQUA + "/vc arena edit <id>");
            sender.sendMessage(ChatColor.AQUA + "/vc arena delete <id>");
            sender.sendMessage(ChatColor.AQUA + "/vc ball scale <0.15-1.5>");
            sender.sendMessage(ChatColor.AQUA + "/vc ball tune <key> <value>");
            sender.sendMessage(ChatColor.AQUA + "/vc bot on [red|blue]");
            sender.sendMessage(ChatColor.AQUA + "/vc bot off");
            sender.sendMessage(ChatColor.AQUA + "/vc team create|invite|accept|leave|captain|disband|info");
            sender.sendMessage(ChatColor.AQUA + "/vc guide");
            sender.sendMessage(ChatColor.AQUA + "/vc translate [ru|en]");
            return true;
        }
        return switch (args[0].toLowerCase()) {
            case "arena" -> handleArena(sender, args);
            case "ball" -> handleBall(sender, args);
            case "bot" -> handleBot(sender, args);
            case "team" -> handleTeam(sender, args);
            case "guide", "help" -> handleGuide(sender);
            case "translate" -> handleTranslate(sender, args);
            case "spawnball" -> handleSpawnBall(sender);
            case "debugui" -> handleDebugUi(sender);
            default -> false;
        };
    }

    private boolean handleGuide(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.AQUA + "Player guide: /vc team create <name>, join an arena, choose positions, use hotbar slots 1/3/5/7/9.");
            sender.sendMessage(ChatColor.AQUA + "Admin guide: /vc arena create <id>, apply WorldEdit split, save arena.");
            return true;
        }
        plugin.guideView().open(player);
        return true;
    }

    private boolean handleTranslate(CommandSender sender, String[] args) {
        TechniqueLanguage requested = args.length >= 2 ? TechniqueLanguage.fromArgument(args[1]) : null;
        if (args.length >= 2 && requested == null) {
            sender.sendMessage(ChatColor.RED + "Use /vc translate, /vc translate ru or /vc translate en.");
            return true;
        }
        TechniqueLanguage language = requested == null ? plugin.toggleTechniqueLanguage() : plugin.setTechniqueLanguage(requested);
        sender.sendMessage(ChatColor.GREEN + "Technique item language: " + language.displayName() + ".");
        return true;
    }

    private boolean handleArena(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length == 2 && "list".equalsIgnoreCase(args[1])) {
            if (plugin.arenaProfiles().isEmpty()) {
                player.sendMessage(ChatColor.YELLOW + "No arenas saved yet.");
                return true;
            }
            player.sendMessage(ChatColor.GOLD + "Saved arenas:");
            plugin.arenaProfiles().values().forEach(profile ->
                    player.sendMessage(ChatColor.AQUA + "- " + profile.id().value() + ChatColor.GRAY + " (" + profile.displayName() + ")"));
            return true;
        }
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Use /vc arena list, /vc arena create <id>, /vc arena edit <id> or /vc arena delete <id>.");
            return true;
        }
        if ("create".equalsIgnoreCase(args[1])) {
            plugin.arenaSetupView().openCreate(player, args[2]);
            return true;
        }
        if ("edit".equalsIgnoreCase(args[1])) {
            ArenaRuntime runtime = plugin.findArenaById(args[2]);
            if (runtime == null) {
                player.sendMessage(ChatColor.RED + plugin.message("arena-missing").replace("{name}", args[2]));
                return true;
            }
            plugin.arenaSetupView().openEdit(player, runtime.profile());
            return true;
        }
        if ("delete".equalsIgnoreCase(args[1])) {
            if (!plugin.deleteArena(args[2])) {
                player.sendMessage(ChatColor.RED + plugin.message("arena-missing").replace("{name}", args[2]));
                return true;
            }
            player.sendMessage(ChatColor.GREEN + "Arena " + args[2] + " deleted.");
            return true;
        }
        return false;
    }

    private boolean handleBall(CommandSender sender, String[] args) {
        if (args.length == 1) {
            sender.sendMessage(ChatColor.AQUA + "Ball scale: " + plugin.gameplay().ballScale());
            sender.sendMessage(ChatColor.AQUA + "Use /vc ball scale <0.15-1.5>");
            sender.sendMessage(ChatColor.AQUA + "Use /vc ball tune <key> <value>");
            return true;
        }
        if (args.length >= 3 && "tune".equalsIgnoreCase(args[1])) {
            return handleBallTune(sender, args);
        }
        if (args.length < 3 || !"scale".equalsIgnoreCase(args[1])) {
            sender.sendMessage(ChatColor.RED + "Use /vc ball scale <0.15-1.5> or /vc ball tune <key> <value>.");
            return true;
        }
        double scale;
        try {
            scale = Double.parseDouble(args[2]);
        } catch (NumberFormatException exception) {
            sender.sendMessage(ChatColor.RED + "Scale must be a number.");
            return true;
        }
        GameplayConfigRepository repository = new GameplayConfigRepository(plugin);
        GameplayConfigRepository.Gameplay updated = repository.withBallScale(plugin.gameplay(), scale);
        plugin.updateGameplay(updated);
        sender.sendMessage(ChatColor.GREEN + "Ball scale set to " + updated.ballScale() + ". New balls will use this size.");
        return true;
    }

    private boolean handleBot(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        ArenaRuntime runtime = findRuntimeFor(player);
        if (runtime == null) {
            player.sendMessage(ChatColor.RED + "Stand inside or near an arena first.");
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(ChatColor.AQUA + "Use /vc bot on [red|blue] or /vc bot off.");
            return true;
        }
        if ("off".equalsIgnoreCase(args[1])) {
            runtime.stopSoloPractice();
            player.sendMessage(ChatColor.YELLOW + "Practice bot disabled.");
            return true;
        }
        if (!"on".equalsIgnoreCase(args[1])) {
            player.sendMessage(ChatColor.AQUA + "Use /vc bot on [red|blue] or /vc bot off.");
            return true;
        }
        TeamSide botSide = parseSide(args.length >= 3 ? args[2] : null);
        if (botSide == TeamSide.NONE) {
            TeamSide currentSide = runtime.matchSession().sideOf(player);
            botSide = currentSide == TeamSide.NONE ? TeamSide.BLUE : currentSide.opposite();
        }
        if (!runtime.startSoloPractice(player, botSide)) {
            player.sendMessage(ChatColor.RED + "Could not start practice bot here.");
            return true;
        }
        player.sendMessage(ChatColor.GREEN + "Practice bot is on " + botSide.name().toLowerCase() + " side.");
        return true;
    }

    private ArenaRuntime findRuntimeFor(Player player) {
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.matchSession().sideOf(player) != TeamSide.NONE) {
                return runtime;
            }
        }
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.profile().bounds().contains(player.getLocation())
                    || runtime.profile().bounds().isWithinArenaEnvelope(player.getLocation(), 8.0)) {
                return runtime;
            }
        }
        return null;
    }

    private TeamSide parseSide(String raw) {
        if (raw == null) {
            return TeamSide.NONE;
        }
        return switch (raw.toLowerCase()) {
            case "red", "r", "красный", "красные" -> TeamSide.RED;
            case "blue", "b", "синий", "синие" -> TeamSide.BLUE;
            default -> TeamSide.NONE;
        };
    }

    private boolean handleBallTune(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(ChatColor.AQUA + "Keys: gravity, drag, horizontal-drag, vertical-drag, range, cone, receive-speed, set-speed, spike-speed, serve-speed, receive-lift, set-lift, spike-lift, serve-lift, max-speed, rise-speed, fall-speed, vertical, downforce, aim-assist, substeps, hit-radius, contact-forgiveness, movement, spin, court-min, court-max, court-exp, bot-power");
            return true;
        }
        double value;
        try {
            value = Double.parseDouble(args[3]);
        } catch (NumberFormatException exception) {
            sender.sendMessage(ChatColor.RED + "Value must be a number.");
            return true;
        }
        GameplayConfigRepository repository = new GameplayConfigRepository(plugin);
        GameplayConfigRepository.Gameplay updated;
        try {
            updated = repository.withTuning(plugin.gameplay(), args[2], value);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(ChatColor.RED + exception.getMessage());
            return true;
        }
        plugin.updateGameplay(updated);
        sender.sendMessage(ChatColor.GREEN + "Ball tuning updated: " + args[2].toLowerCase() + " = " + value + ". Restart the current rally to feel it cleanly.");
        return true;
    }

    private boolean handleTeam(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        TeamRegistry registry = plugin.teamRegistry();
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Use /vc team create|invite|accept|leave|captain|disband|info");
            return true;
        }
        switch (args[1].toLowerCase()) {
            case "create" -> {
                if (args.length < 3) {
                    player.sendMessage(ChatColor.RED + "Use /vc team create <name>.");
                    return true;
                }
                if (registry.teamOf(player) != null) {
                    player.sendMessage(ChatColor.RED + "You are already in a team.");
                    return true;
                }
                if (registry.teamExists(args[2])) {
                    TeamProfile existing = registry.get(args[2]);
                    if (existing != null && existing.isMember(player.getUniqueId())) {
                        player.sendMessage(ChatColor.YELLOW + "You are already a member of that team. Use /vc team info.");
                        return true;
                    }
                    player.sendMessage(ChatColor.RED + "That team already exists.");
                    return true;
                }
                TeamProfile team = registry.createTeam(player, args[2]);
                player.sendMessage(ChatColor.GREEN + plugin.message("team-created").replace("{name}", team.displayName()));
                return true;
            }
            case "invite" -> {
                if (args.length < 3) {
                    return true;
                }
                TeamProfile team = registry.teamOf(player);
                if (team == null || !team.isCaptain(player)) {
                    player.sendMessage(ChatColor.RED + "Only the captain can invite players.");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    player.sendMessage(ChatColor.RED + "That player is not online.");
                    return true;
                }
                registry.invite(team, target);
                target.sendMessage(ChatColor.AQUA + plugin.message("team-invite")
                        .replace("{player}", player.getName())
                        .replace("{team}", team.displayName()));
                player.sendMessage(ChatColor.GREEN + "Invitation sent.");
                return true;
            }
            case "accept" -> {
                if (args.length < 3) {
                    return true;
                }
                if (!registry.accept(player, args[2])) {
                    player.sendMessage(ChatColor.RED + "Could not accept that invitation.");
                    return true;
                }
                player.sendMessage(ChatColor.GREEN + plugin.message("team-joined").replace("{team}", args[2]));
                return true;
            }
            case "leave" -> {
                plugin.arenaRuntimes().values().forEach(runtime -> runtime.unregister(player));
                if (!registry.leave(player)) {
                    player.sendMessage(ChatColor.RED + "You are not in a team.");
                    return true;
                }
                player.sendMessage(ChatColor.YELLOW + "You left the team.");
                return true;
            }
            case "captain" -> {
                if (args.length < 3) {
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null || !registry.transferCaptain(player, target)) {
                    player.sendMessage(ChatColor.RED + "Could not transfer captain role.");
                    return true;
                }
                player.sendMessage(ChatColor.GREEN + "Captain role transferred.");
                return true;
            }
            case "disband" -> {
                TeamProfile team = args.length >= 3 ? registry.get(args[2]) : registry.teamOf(player);
                List<UUID> members = team == null ? List.of() : new ArrayList<>(team.members());
                boolean disbanded = args.length >= 3 ? registry.disband(player, args[2]) : registry.disband(player);
                if (!disbanded) {
                    player.sendMessage(ChatColor.RED + "Only the captain can disband the team.");
                    return true;
                }
                for (UUID memberId : members) {
                    Player member = Bukkit.getPlayer(memberId);
                    if (member != null) {
                        plugin.arenaRuntimes().values().forEach(runtime -> runtime.unregister(member));
                    }
                }
                player.sendMessage(ChatColor.YELLOW + "Team disbanded.");
                return true;
            }
            case "info" -> {
                TeamProfile team = registry.teamOf(player);
                if (team == null) {
                    player.sendMessage(ChatColor.RED + "You are not in a team.");
                    return true;
                }
                player.sendMessage(ChatColor.GOLD + "Team: " + team.displayName());
                player.sendMessage(ChatColor.GOLD + "Captain: " + Bukkit.getOfflinePlayer(team.captainId()).getName());
                player.sendMessage(ChatColor.GOLD + "Members: " + team.members().size());
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private boolean handleSpawnBall(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.profile().bounds().contains(player.getLocation())) {
                runtime.spawnTrainingBall(player.getLocation().add(0, 1.2, 0));
                player.sendMessage(ChatColor.GREEN + "Training ball spawned.");
                return true;
            }
        }
        player.sendMessage(ChatColor.RED + "Stand inside an arena first.");
        return true;
    }

    private boolean handleDebugUi(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        plugin.arenaSetupView().openCreate(player, "debug");
        player.sendMessage(ChatColor.AQUA + "Debug setup UI opened.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (args.length == 1) {
            suggestions.add("arena");
            suggestions.add("ball");
            suggestions.add("bot");
            suggestions.add("team");
            suggestions.add("guide");
            suggestions.add("translate");
            suggestions.add("spawnball");
            suggestions.add("debugui");
        } else if (args.length == 2 && "ball".equalsIgnoreCase(args[0])) {
            suggestions.add("scale");
            suggestions.add("tune");
        } else if (args.length == 2 && "bot".equalsIgnoreCase(args[0])) {
            suggestions.add("on");
            suggestions.add("off");
        } else if (args.length == 2 && "translate".equalsIgnoreCase(args[0])) {
            suggestions.add("ru");
            suggestions.add("en");
        } else if (args.length == 3 && "bot".equalsIgnoreCase(args[0]) && "on".equalsIgnoreCase(args[1])) {
            suggestions.add("red");
            suggestions.add("blue");
        } else if (args.length == 3 && "ball".equalsIgnoreCase(args[0]) && "tune".equalsIgnoreCase(args[1])) {
            suggestions.add("gravity");
            suggestions.add("drag");
            suggestions.add("horizontal-drag");
            suggestions.add("vertical-drag");
            suggestions.add("range");
            suggestions.add("cone");
            suggestions.add("receive-speed");
            suggestions.add("set-speed");
            suggestions.add("spike-speed");
            suggestions.add("serve-speed");
            suggestions.add("receive-lift");
            suggestions.add("set-lift");
            suggestions.add("spike-lift");
            suggestions.add("serve-lift");
            suggestions.add("max-speed");
            suggestions.add("rise-speed");
            suggestions.add("fall-speed");
            suggestions.add("vertical");
            suggestions.add("downforce");
            suggestions.add("aim-assist");
            suggestions.add("substeps");
            suggestions.add("hit-radius");
            suggestions.add("contact-forgiveness");
            suggestions.add("movement");
            suggestions.add("spin");
            suggestions.add("court-min");
            suggestions.add("court-max");
            suggestions.add("court-exp");
            suggestions.add("bot-power");
        }
        return suggestions;
    }
}
