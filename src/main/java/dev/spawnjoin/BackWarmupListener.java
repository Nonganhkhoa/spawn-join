package dev.spawnjoin;

import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;

public final class BackWarmupListener implements Listener {
    private final SpawnJoin plugin;
    BackWarmupListener(SpawnJoin p){plugin=p;}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){if(!plugin.settings().cancelMove||!BackCommand.pending(e.getPlayer().getUniqueId())||e.getTo()==null)return;
        if(e.getFrom().getWorld()!=e.getTo().getWorld()||e.getFrom().distanceSquared(e.getTo())>plugin.settings().tolerance*plugin.settings().tolerance)
            BackCommand.cancelWarmup(plugin,e.getPlayer(),"moved");
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void damage(EntityDamageEvent e){if(plugin.settings().cancelDamage&&e.getEntity() instanceof Player p)BackCommand.cancelWarmup(plugin,p,"damaged");}
    @EventHandler(priority=EventPriority.MONITOR)
    public void world(PlayerChangedWorldEvent e){BackCommand.cancelWarmup(plugin,e.getPlayer(),null);}
    @EventHandler(priority=EventPriority.MONITOR)
    public void death(org.bukkit.event.entity.PlayerDeathEvent e){BackCommand.cancelWarmup(plugin,e.getEntity(),null);}
}
