package dev.rimumuru.volleycore.listener;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaRuntime;
import dev.rimumuru.volleycore.input.InputAction;
import dev.rimumuru.volleycore.match.HitInput;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public final class MatchInteractionListener implements Listener {

    private final VolleyCorePlugin plugin;

    public MatchInteractionListener(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.matchSession().sideOf(event.getPlayer()) == dev.rimumuru.volleycore.match.TeamSide.NONE) {
                continue;
            }
            if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                plugin.inputTracker().record(event.getPlayer(), InputAction.USE_PLACE);
                if (runtime.matchSession().isCaptainReadyItem(event.getPlayer().getInventory().getItemInMainHand())) {
                    if (runtime.captainToggleReady(event.getPlayer())) {
                        event.setCancelled(true);
                    }
                    return;
                }
                if (runtime.matchSession().handleServeUse(event.getPlayer())) {
                    event.setCancelled(true);
                    return;
                }
                if (runtime.matchSession().tryHit(event.getPlayer(), HitInput.RIGHT)
                        || runtime.matchSession().isTechniqueTool(event.getPlayer().getInventory().getItemInMainHand())) {
                    event.setCancelled(true);
                }
                return;
            }
            if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
                if (!plugin.inputTracker().record(event.getPlayer(), InputAction.ATTACK_DESTROY)) {
                    return;
                }
                if (runtime.matchSession().tryHit(event.getPlayer(), HitInput.LEFT)
                        || runtime.matchSession().isTechniqueTool(event.getPlayer().getInventory().getItemInMainHand())) {
                    event.setCancelled(true);
                }
                return;
            }
        }
    }

    @EventHandler
    public void onArmSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        if (!plugin.inputTracker().record(event.getPlayer(), InputAction.ATTACK_DESTROY)) {
            return;
        }
        handleAttackDestroy(event.getPlayer());
    }

    @EventHandler
    public void onBlockDamage(BlockDamageEvent event) {
        if (!plugin.inputTracker().record(event.getPlayer(), InputAction.ATTACK_DESTROY)) {
            return;
        }
        if (handleAttackDestroy(event.getPlayer()) || hasTechniqueTool(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private boolean handleAttackDestroy(org.bukkit.entity.Player player) {
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.matchSession().sideOf(player) == dev.rimumuru.volleycore.match.TeamSide.NONE) {
                continue;
            }
            return runtime.matchSession().tryHit(player, HitInput.LEFT);
        }
        return false;
    }

    private boolean hasTechniqueTool(org.bukkit.entity.Player player) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            if (runtime.matchSession().isTechniqueTool(stack)) {
                return true;
            }
        }
        return false;
    }
}
