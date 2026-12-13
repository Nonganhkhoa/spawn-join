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
    private final java.util.Set<java.util.UUID> deathNotices=new java.util.HashSet<>();
    SpawnListener(SpawnJoin p){plugin=p;}
    private EventPriority priority(){return plugin.settings().priority();}

    public void join(PlayerJoinEvent e) {
        Player p=e.getPlayer(); plugin.loginMonitor().onJoin(p);
        boolean first=!p.hasPlayedBefore(); Settings s=plugin.settings();
        if(s.backEnabled&&s.backQuit&&s.saveQuitLocation&&s.quitBackNoticeEnabled&&plugin.store().hasQuit(p.getUniqueId()))
            plugin.msg().send(p,"join.quit-back-notice.message");
        if(!s.teleportJoin||(first?!s.firstJoin:!s.everyJoin)||p.hasPermission(s.joinBypass))return;
        Bukkit.getScheduler().runTaskLater(plugin,()->{if(p.isOnline())plugin.teleporter().toLobby(p);},s.joinDelay);
        if(first) {
            String m=plugin.msg().text("join.first-join-message");
            if(!m.isEmpty())p.sendMessage(m.replace("{player}",p.getName()));
            for(String cmd:plugin.getConfig().getStringList("join.first-join-commands"))Bukkit.dispatchCommand(Bukkit.getConsoleSender(),cmd.replace("{player}",p.getName()));
        }
    }
    public void quit(PlayerQuitEvent e) {
        Player p=e.getPlayer();
        boolean preserveForProxy=plugin.loginMonitor().isProxyTransfer(p)||plugin.loginMonitor().preserveLobbyQuitLocation(p);
        if(plugin.settings().backQuit&&plugin.settings().saveQuitLocation&&plugin.loginMonitor().isAuthenticated(p)&&!preserveForProxy)
            plugin.store().setQuit(p,p.getLocation());
        java.util.UUID id=p.getUniqueId();
        plugin.loginMonitor().onQuit(p); plugin.store().save(); BackCommand.cancel(id);
        lobbyRespawns.remove(id); deathNotices.remove(id);
    }
    public void death(PlayerDeathEvent e){
        Settings s=plugin.settings();
        if(s.backDeath){
            plugin.store().setDeath(e.getEntity(),e.getEntity().getLocation());
            if(s.backEnabled&&s.deathBackNoticeEnabled)deathNotices.add(e.getEntity().getUniqueId());
        }
    }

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
        java.util.UUID id=e.getPlayer().getUniqueId();
        boolean showDeathNotice=deathNotices.remove(id);
        if(showDeathNotice)e.getPlayer().sendMessage(plugin.msg().text("respawn.back-notice.message"));
        boolean wasLobbyRespawn=lobbyRespawns.remove(id);
        if(wasLobbyRespawn&&!showDeathNotice&&!plugin.settings().backDeath)
            e.getPlayer().sendMessage(plugin.msg().text("respawn.message"));
    }
}
