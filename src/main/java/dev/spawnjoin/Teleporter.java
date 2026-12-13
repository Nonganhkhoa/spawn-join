package dev.spawnjoin;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import java.util.function.Consumer;

public final class Teleporter {
    private final SpawnJoin plugin;
    public Teleporter(SpawnJoin p){plugin=p;}
    public Location lobby() { World w=Bukkit.getWorld(plugin.settings().lobbyWorld); if(w==null)return null; Settings s=plugin.settings(); return new Location(w,s.x,s.y,s.z,s.yaw,s.pitch); }
    public boolean toLobby(Player p) { Location l=lobby(); if(l==null){plugin.getLogger().warning("Lobby world not loaded: "+plugin.settings().lobbyWorld);return false;} return go(p,l); }
    public boolean go(Player p,Location target) { return go(p,target,ok->{}); }
    public boolean go(Player p,Location target,Consumer<Boolean> completion) {
        if(p==null||!p.isOnline()||target==null||target.getWorld()==null)return false;
        Location dest=plugin.settings().safe?Loc.safe(target):target.clone();
        Settings.Method m=plugin.settings().method;
        if(m==Settings.Method.AUTO)m=Settings.Method.ASYNC;
        switch(m) {
            case COMMAND -> command(p,dest,completion);
            case ASYNC -> p.teleportAsync(dest,PlayerTeleportEvent.TeleportCause.PLUGIN).whenComplete((ok,error)->{
                if(!plugin.isEnabled())return;
                Bukkit.getScheduler().runTask(plugin,()->{
                    boolean success=error==null&&Boolean.TRUE.equals(ok);
                    if(!success&&p.isOnline())success=p.teleport(dest,PlayerTeleportEvent.TeleportCause.PLUGIN);
                    completion.accept(success);
                });
            });
            default -> { boolean success=p.teleport(dest,PlayerTeleportEvent.TeleportCause.PLUGIN);completion.accept(success);return success; }
        }
        return true;
    }
    private void command(Player p,Location l,Consumer<Boolean> completion) {
        String cmd=plugin.settings().command.replace("{player}",p.getName()).replace("{world}",l.getWorld().getName())
                .replace("{x}",String.valueOf(l.getX())).replace("{y}",String.valueOf(l.getY())).replace("{z}",String.valueOf(l.getZ()));
        if(cmd.startsWith("/"))cmd=cmd.substring(1);
        if(!Bukkit.dispatchCommand(Bukkit.getConsoleSender(),cmd)) { completion.accept(p.teleport(l));return; }
        Bukkit.getScheduler().runTaskLater(plugin,()->{
            if(!p.isOnline()){completion.accept(false);return;}
            Location now=p.getLocation();
            boolean success=now.getWorld()!=null&&now.getWorld().equals(l.getWorld())&&now.distanceSquared(l)<=64.0;
            if(!success)success=p.teleport(l);
            completion.accept(success);
        },5L);
    }
}
