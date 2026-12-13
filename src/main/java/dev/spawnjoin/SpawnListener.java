package dev.spawnjoin;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class SpawnListener implements Listener {
    private final SpawnJoin plugin;
    private final java.util.Set<java.util.UUID> lobbyRespawns=new java.util.HashSet<>();
    SpawnListener(SpawnJoin p){plugin=p;}
    private EventPriority priority(){return plugin.settings().priority();}

    public void join(PlayerJoinEvent e) {
        Player p=e.getPlayer(); plugin.loginMonitor().onJoin(p);
        boolean first=!p.hasPlayedBefore(); Settings s=plugin.settings();
        if(!s.teleportJoin||(first?!s.firstJoin:!s.everyJoin)||p.hasPermission(s.joinBypass))return;
        Bukkit.getScheduler().runTaskLater(plugin,()->{if(p.isOnline())plugin.teleporter().toLobby(p);},s.joinDelay);
        if(first) {
            String m=plugin.getConfig().getString("join.first-join-message","");
            if(!m.isEmpty())p.sendMessage(MsgColor.color(m.replace("{player}",p.getName())));
            for(String cmd:plugin.getConfig().getStringList("join.first-join-commands"))Bukkit.dispatchCommand(Bukkit.getConsoleSender(),cmd.replace("{player}",p.getName()));
        }
    }
    public void quit(PlayerQuitEvent e) {
        Player p=e.getPlayer();
        if(plugin.settings().backQuit&&plugin.settings().saveQuitLocation&&plugin.loginMonitor().isAuthenticated(p)
                &&!plugin.settings().lobbyWorld.equalsIgnoreCase(p.getWorld().getName()))plugin.store().setQuit(p,p.getLocation());
        plugin.loginMonitor().onQuit(p); plugin.store().save(); BackCommand.cancel(p.getUniqueId());
    }
    public void death(PlayerDeathEvent e){if(plugin.settings().backDeath)plugin.store().setDeath(e.getEntity(),e.getEntity().getLocation());}

    public void respawn(PlayerRespawnEvent e) {
        Settings s=plugin.settings(); if(!s.respawnEnabled||e.getPlayer().hasPermission(s.respawnBypass))return;
        if(e.getRespawnReason()==PlayerRespawnEvent.RespawnReason.END_PORTAL&&!s.endPortal)return;
        boolean personal=e.isBedSpawn()||e.isAnchorSpawn()||e.getPlayer().getRespawnLocation()!=null;
        if(s.keepSpawn&&personal&&!e.isMissingRespawnBlock())return;
        if((s.missingToLobby&&e.isMissingRespawnBlock())||!personal||!s.keepSpawn) {
            Location l=plugin.teleporter().lobby(); if(l!=null)e.setRespawnLocation(s.safe?Loc.safe(l):l);
            if(l!=null)lobbyRespawns.add(e.getPlayer().getUniqueId());
        }
    }
    public void postRespawn(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent e) {
        if(lobbyRespawns.remove(e.getPlayer().getUniqueId()))e.getPlayer().sendMessage(MsgColor.color(plugin.getConfig().getString("respawn.message","")));
    }
    private static final class MsgColor { static String color(String s){return org.bukkit.ChatColor.translateAlternateColorCodes('&',s==null?"":s);} }
}
