package dev.spawnjoin;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.List;

public final class AdminCommand implements CommandExecutor,TabCompleter {
    private final SpawnJoin plugin;
    AdminCommand(SpawnJoin p){plugin=p;}
    public boolean onCommand(CommandSender s,Command c,String l,String[] a){
        if(!s.hasPermission("spawnjoin.admin")){plugin.msg().send(s,"messages.no-permission");return true;}
        if(a.length==0){plugin.msg().send(s,"messages.usage");return true;}
        switch(a[0].toLowerCase()){
            case "reload" -> {new ConfigMigrator(plugin).run();plugin.reloadServices();plugin.msg().send(s,"messages.reloaded");}
            case "setlobby" -> {if(!(s instanceof Player p)){plugin.msg().send(s,"messages.player-only");return true;}plugin.setLobby(p.getLocation());plugin.msg().send(s,"messages.lobby-set");}
            case "lobby" -> {if(!(s instanceof Player p)){plugin.msg().send(s,"messages.player-only");return true;}if(!plugin.teleporter().toLobby(p))plugin.msg().send(s,"messages.lobby-missing");}
            case "debug" -> {plugin.getConfig().set("debug",!plugin.settings().debug);plugin.saveConfig();plugin.reloadServices();plugin.msg().send(s,plugin.settings().debug?"messages.debug-on":"messages.debug-off");}
            case "info" -> {Settings x=plugin.settings();plugin.msg().line(s,plugin.msg().text("messages.info-version","version",plugin.getDescription().getVersion()));plugin.msg().line(s,plugin.msg().text("messages.info-lobby","world",x.lobbyWorld,"level",x.level));plugin.msg().line(s,plugin.msg().text("messages.info-monitor","proxy",x.proxy,"proxyMonitor",x.proxyMonitorEnabled&&x.proxy!=Settings.Proxy.NONE,"authChecks",x.authPluginChecksEnabled));plugin.msg().line(s,plugin.msg().text("messages.info-back-points","count",plugin.store().size()));}
            default -> plugin.msg().send(s,"messages.usage");
        }return true;
    }
    public List<String> onTabComplete(CommandSender s,Command c,String l,String[] a){if(a.length==1)return List.of("reload","setlobby","lobby","info","debug").stream().filter(x->x.startsWith(a[0].toLowerCase())).toList();return List.of();}
}
