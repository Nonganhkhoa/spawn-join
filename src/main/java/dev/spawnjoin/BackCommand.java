package dev.spawnjoin;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

public final class BackCommand implements CommandExecutor, TabCompleter {
    private static final Map<UUID,BukkitTask> TASKS=new HashMap<>();
    private static final Map<UUID,Long> COOLDOWNS=new HashMap<>();
    private final SpawnJoin plugin;
    BackCommand(SpawnJoin p){plugin=p;}
    static void cancel(UUID id){BukkitTask t=TASKS.remove(id);if(t!=null)t.cancel();}
    static boolean pending(UUID id){return TASKS.containsKey(id);}
    static void cancelWarmup(SpawnJoin plugin,Player p,String msg){if(!pending(p.getUniqueId()))return;cancel(p.getUniqueId());if(msg!=null&&!msg.isEmpty())plugin.msg().back(p,msg);}

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if(!plugin.settings().backEnabled){plugin.msg().send(sender,"back-disabled");return true;}
        Player target;
        if(args.length>0){if(!sender.hasPermission("spawnjoin.back.others")){plugin.msg().send(sender,"messages.no-permission");return true;}target=Bukkit.getPlayerExact(args[0]);if(target==null){plugin.msg().send(sender,"player-not-found");return true;}}
        else if(sender instanceof Player p)target=p;else{plugin.msg().send(sender,"messages.player-only");return true;}
        if(!sender.hasPermission(plugin.settings().backPermission)&&sender!=target){plugin.msg().send(sender,"messages.no-permission");return true;}
        if(!target.hasPermission(plugin.settings().backPermission)){plugin.msg().send(sender,"messages.no-permission");return true;}
        if(plugin.settings().requireAuth&&!plugin.loginMonitor().isAuthenticated(target)){plugin.msg().back(sender,"not-logged-in");return true;}
        long remaining=COOLDOWNS.getOrDefault(target.getUniqueId(),0L)-System.currentTimeMillis();
        if(remaining>0){plugin.msg().back(sender,"cooldown","seconds",(remaining+999)/1000);return true;}
        Loc.Point point=plugin.store().resolve(target.getUniqueId(),plugin.settings());
        Location dest=point==null?null:point.location();
        if(dest==null){plugin.msg().back(sender,"none");return true;}
        if(pending(target.getUniqueId()))cancel(target.getUniqueId());
        int seconds=plugin.settings().warmup;
        if(seconds<=0){teleport(target,dest,sender);return true;}
        Warmup warmup=new Warmup(target,dest,sender,seconds);
        BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,warmup,0L,20L);TASKS.put(target.getUniqueId(),task);warmup.task=task;
        return true;
    }
    private void teleport(Player p,Location dest,CommandSender actor){
        if(!p.isOnline())return;
        if(!plugin.teleporter().go(p,dest,success->{
            if(!success){plugin.msg().back(actor,"none");return;}
            if(plugin.settings().cooldown>0)COOLDOWNS.put(p.getUniqueId(),System.currentTimeMillis()+plugin.settings().cooldown*1000L);
            plugin.msg().back(actor,"success");
            if(actor!=p)plugin.msg().back(p,"success");
        }))plugin.msg().back(actor,"none");
    }
    private final class Warmup implements Runnable {
        final Player player;final Location origin,dest;final CommandSender sender;int left;BukkitTask task;
        Warmup(Player p,Location d,CommandSender s,int n){player=p;origin=p.getLocation().clone();dest=d;sender=s;left=n;}
        public void run(){
            if(!player.isOnline()){finish();return;}
            if(plugin.settings().cancelMove&&moved()){finish();plugin.msg().back(player,"moved");return;}
            if(left>0&&plugin.settings().countdownChat)plugin.msg().back(player,"warmup","seconds",left);
            if(left--<=0){finish();teleport(player,dest,sender);}
        }
        boolean moved(){Location now=player.getLocation();return now.getWorld()==null||!now.getWorld().equals(origin.getWorld())||now.distanceSquared(origin)>plugin.settings().tolerance*plugin.settings().tolerance;}
        void finish(){cancel(player.getUniqueId());}
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){if(args.length==1&&s.hasPermission("spawnjoin.back.others"))return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n->n.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))).toList();return List.of();}
}
