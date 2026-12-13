package dev.spawnjoin;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.*;

/** Independent proxy-transfer monitoring, auth-plugin checks and login audit. */
public final class LoginMonitor {
    private final SpawnJoin plugin;
    private final AuthProvider authProvider;
    private final Map<UUID,BukkitTask> authPolls=new HashMap<>();

    LoginMonitor(SpawnJoin p){plugin=p;authProvider=new AuthProvider(p);}

    public void init(){
        Settings s=plugin.settings();
        if(s.proxyMonitorEnabled&&s.proxy!=Settings.Proxy.NONE)
            plugin.getLogger().info("Proxy transfer monitoring enabled ("+s.proxy+").");
        else plugin.getLogger().info("Proxy transfer monitoring disabled; quit points are saved on this backend.");
        if(!s.authPluginChecksEnabled)plugin.getLogger().info("Authentication-plugin checks disabled.");
        else {
            List<String> providers=authProvider.detectedProviders();
            if(providers.isEmpty())plugin.getLogger().info("No supported authentication plugin detected; authentication checks fail open.");
            else plugin.getLogger().info("Authentication plugins found by name: "+String.join(", ",providers)+"; compatible boolean API methods are checked when available.");
        }
        if(!s.monitorEnabled||s.monitorLocation==Settings.MonitorLocation.NONE)
            plugin.getLogger().info("Login audit logging disabled.");
    }

    public void onJoin(Player p){
        Boolean state=authProvider.isAuthenticated(p);
        boolean ok=state==null||state;
        if(ok)log(p,"LOGIN",source());
        else pollForAuthentication(p);
    }

    public void onQuit(Player p){
        BukkitTask task=authPolls.remove(p.getUniqueId());if(task!=null)task.cancel();
    }

    public void shutdown(){
        for(BukkitTask task:authPolls.values())task.cancel();
        authPolls.clear();
    }

    public boolean isAuthenticated(Player p){
        Boolean state=authProvider.isAuthenticated(p);
        return state==null||state;
    }

    /** Does not treat an ordinary quit as a transfer; only Paper's transfer flag suppresses this save. */
    public boolean isProxyTransfer(Player p){
        Settings s=plugin.settings();
        return s.proxyMonitorEnabled&&s.proxy!=Settings.Proxy.NONE&&p.isTransferred();
    }

    /** Preserve the last game-world point when a proxy-side player leaves from the lobby. */
    public boolean preserveLobbyQuitLocation(Player p){
        Settings s=plugin.settings();
        return s.proxyMonitorEnabled&&s.proxy!=Settings.Proxy.NONE&&
                plugin.getConfig().getBoolean("network.proxy-monitor.preserve-lobby-quit-location",true)&&
                s.lobbyWorld.equalsIgnoreCase(p.getWorld().getName());
    }

    private String source(){
        Settings s=plugin.settings();
        if(s.proxyMonitorEnabled&&s.proxy!=Settings.Proxy.NONE)return "proxy";
        if(!authProvider.detectedProviders().isEmpty())return "auth-plugin";
        return "backend";
    }

    private void pollForAuthentication(Player p){
        UUID id=p.getUniqueId();
        if(authPolls.containsKey(id))return;
        int[] tries={0};
        BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            if(!p.isOnline()||++tries[0]>600){onQuit(p);return;}
            Boolean state=authProvider.isAuthenticated(p);
            if(state==null||state){BukkitTask current=authPolls.remove(id);if(current!=null)current.cancel();log(p,"LOGIN",source());}
        },20L,20L);
        authPolls.put(id,task);
    }

    private void log(Player p,String action,String source) {
        if(!plugin.settings().monitorEnabled||plugin.settings().monitorLocation==Settings.MonitorLocation.NONE||
                !plugin.getConfig().getBoolean("login-monitor.log-to-file",true))return;
        String ip="unknown";
        try{if(p.getAddress()!=null&&p.getAddress().getAddress()!=null)ip=p.getAddress().getAddress().getHostAddress();}catch(Exception ignored){}
        String line=LocalDateTime.now()+" | "+action+" | "+p.getName()+" | "+p.getUniqueId()+" | "+source+" | "+ip+System.lineSeparator();
        Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
            try{File f=new File(plugin.getDataFolder(),"logins.log");Files.writeString(f.toPath(),line,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
            catch(Exception e){plugin.getLogger().warning("Cannot write logins.log: "+e.getMessage());}
        });
    }
}
