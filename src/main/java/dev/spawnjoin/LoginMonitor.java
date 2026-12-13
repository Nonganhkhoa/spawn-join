package dev.spawnjoin;

import org.bukkit.entity.Player;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** In proxy-auth mode, a backend join means authentication already succeeded. */
public final class LoginMonitor {
    private final SpawnJoin plugin;
    private final java.util.Set<UUID> authed=ConcurrentHashMap.newKeySet();
    LoginMonitor(SpawnJoin p){plugin=p;}
    public void init(){
        Settings s=plugin.settings();
        if(!s.monitorEnabled||s.monitorLocation==Settings.MonitorLocation.NONE)plugin.getLogger().info("Login monitor disabled.");
        else if(s.monitorLocation==Settings.MonitorLocation.PROXY)plugin.getLogger().info("Login monitor: PROXY mode; successful backend joins are logged.");
        else plugin.getLogger().warning("This build only supports proxy authentication monitoring; non-PROXY mode will not gate /back.");
    }
    public void onJoin(Player p){authed.add(p.getUniqueId());log(p,"LOGIN","proxy");}
    public void onQuit(Player p){authed.remove(p.getUniqueId());}
    public boolean isAuthenticated(Player p){return !plugin.settings().monitorEnabled||plugin.settings().monitorLocation==Settings.MonitorLocation.NONE||plugin.settings().monitorLocation==Settings.MonitorLocation.PROXY||authed.contains(p.getUniqueId());}
    private void log(Player p,String action,String source) {
        if(!plugin.settings().monitorEnabled||!plugin.getConfig().getBoolean("login-monitor.log-to-file",true))return;
        String ip="unknown";
        try{if(p.getAddress()!=null&&p.getAddress().getAddress()!=null)ip=p.getAddress().getAddress().getHostAddress();}catch(Exception ignored){}
        String line=LocalDateTime.now()+" | "+action+" | "+p.getName()+" | "+p.getUniqueId()+" | "+source+" | "+ip+System.lineSeparator();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin,()->{try{File f=new File(plugin.getDataFolder(),"logins.log");Files.writeString(f.toPath(),line,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){plugin.getLogger().warning("Cannot write logins.log: "+e.getMessage());}});
    }
}
