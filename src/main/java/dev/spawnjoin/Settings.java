package dev.spawnjoin;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventPriority;
import java.util.ArrayList;
import java.util.Locale;
import java.util.List;

public final class Settings {
    enum Level { LOW, MEDIUM, MAX }
    enum Method { AUTO, VANILLA, ASYNC, COMMAND }
    enum Priority { DEATH_FIRST, QUIT_FIRST }
    enum Proxy { NONE, VELOCITY, BUNGEECORD }
    enum MonitorLocation { AUTO, BACKEND, PROXY, NONE }
    Level level; Method method; Priority priority; Proxy proxy; MonitorLocation monitorLocation;
    String lobbyWorld, command, joinBypass, respawnBypass, backPermission;
    String storageType, sqliteFile, mysqlHost, mysqlDatabase, mysqlUsername, mysqlPassword;
    String language;
    List<String> authOtherPluginNames, authOtherApiClasses, authCheckMethods;
    double x,y,z,tolerance; float yaw,pitch;
    boolean safe, teleportJoin, monitorEnabled, debug, firstJoin, everyJoin, quitBackNoticeEnabled,
            deathBackNoticeEnabled, respawnEnabled, keepSpawn,
            missingToLobby, endPortal, backEnabled, backDeath, backQuit, requireAuth, countdownChat,
            cancelMove, cancelDamage, saveQuitLocation, proxyMonitorEnabled, authPluginChecksEnabled,
            authNLogin, authNLoginPremium, authAuthMe, authLibreLogin, authLoginSecurity, authOpenLogin;
    int grace, joinDelay, cooldown, warmup;
    int mysqlPort;
    boolean mysqlSsl;

    void load(FileConfiguration c) {
        level = parse(Level.class,c.getString("intervention.level"),Level.MEDIUM);
        debug=c.getBoolean("debug",false);
        method=parse(Method.class,c.getString("lobby.teleport-method"),Method.AUTO);
        priority=parse(Priority.class,c.getString("back.priority"),Priority.DEATH_FIRST);
        proxy=parse(Proxy.class,c.getString("network.proxy"),Proxy.NONE);
        monitorLocation=parse(MonitorLocation.class,c.getString("login-monitor.location"),MonitorLocation.AUTO);
        proxyMonitorEnabled=c.getBoolean("network.proxy-monitor.enabled",false);
        language=c.getString("language","vi").toLowerCase(Locale.ROOT);
        lobbyWorld=c.getString("lobby.world","lobby"); x=c.getDouble("lobby.x",.5); y=c.getDouble("lobby.y",65); z=c.getDouble("lobby.z",.5);
        yaw=(float)c.getDouble("lobby.yaw"); pitch=(float)c.getDouble("lobby.pitch"); safe=c.getBoolean("lobby.safe-location",true);
        command=c.getString("lobby.command","mvtp {player} {world}"); teleportJoin=c.getBoolean("network.join-teleport-on-this-server",true);
        grace=Math.max(0,c.getInt("network.server-switch-grace-seconds",30)); monitorEnabled=c.getBoolean("login-monitor.enabled",true);
        firstJoin=c.getBoolean("join.first-join",true); everyJoin=c.getBoolean("join.every-join",true);
        quitBackNoticeEnabled=c.getBoolean("join.quit-back-notice.enabled",true);
        joinDelay=Math.max(0,c.getInt("join.delay-ticks",1));
        joinBypass=c.getString("join.bypass-permission","spawnjoin.bypass.join"); respawnBypass=c.getString("respawn.bypass-permission","spawnjoin.bypass.respawn");
        respawnEnabled=c.getBoolean("respawn.enabled",true); keepSpawn=c.getBoolean("respawn.keep-personal-spawn",true);
        deathBackNoticeEnabled=c.getBoolean("respawn.back-notice.enabled",true);
        missingToLobby=c.getBoolean("respawn.missing-block-to-lobby",true); endPortal=c.getBoolean("respawn.apply-on-end-portal",false);
        backEnabled=c.getBoolean("back.enabled",true); backDeath=c.getBoolean("back.death",true); backQuit=c.getBoolean("back.quit",true);
        saveQuitLocation=c.getBoolean("back.save-quit-location",true); backPermission=c.getString("back.permission","spawnjoin.back");
        requireAuth=c.getBoolean("back.require-auth",true); cooldown=Math.max(0,c.getInt("back.cooldown-seconds",0)); warmup=Math.max(0,c.getInt("back.warmup-seconds",3));
        countdownChat=c.getBoolean("back.countdown-chat",true); cancelMove=c.getBoolean("back.cancel-on-move",true);
        tolerance=Math.max(0,c.getDouble("back.move-tolerance",.5)); cancelDamage=c.getBoolean("back.cancel-on-damage",true);
        storageType=c.getString("storage.type","SQLITE").toUpperCase(Locale.ROOT);
        if(storageType.equals("FILE"))storageType="SQLITE";
        sqliteFile=c.getString("storage.sqlite.file","database.db");
        mysqlHost=c.getString("storage.mysql.host","localhost"); mysqlPort=c.getInt("storage.mysql.port",3306);
        mysqlDatabase=c.getString("storage.mysql.database","spawnjoin"); mysqlUsername=c.getString("storage.mysql.username","spawnjoin");
        mysqlPassword=c.getString("storage.mysql.password",""); mysqlSsl=c.getBoolean("storage.mysql.use-ssl",false);
        authPluginChecksEnabled=c.getBoolean("login-monitor.auth-plugins.enabled",true);
        authNLogin=c.getBoolean("login-monitor.auth-plugins.nlogin",true);
        authNLoginPremium=c.getBoolean("login-monitor.auth-plugins.nlogin-premium",true);
        authAuthMe=c.getBoolean("login-monitor.auth-plugins.authme",true);
        authLibreLogin=c.getBoolean("login-monitor.auth-plugins.librelogin",true);
        authLoginSecurity=c.getBoolean("login-monitor.auth-plugins.loginsecurity",true);
        authOpenLogin=c.getBoolean("login-monitor.auth-plugins.openlogin",true);
        authOtherPluginNames=new ArrayList<>(c.getStringList("login-monitor.auth-plugins.other.plugin-names"));
        authOtherApiClasses=c.getStringList("login-monitor.auth-plugins.other.api-classes");
        authCheckMethods=c.getStringList("login-monitor.auth-plugins.other.check-methods");
        if(authCheckMethods.isEmpty())authCheckMethods=List.of("isAuthenticated","isLoggedIn","isLogged","isPlayerAuthenticated");
    }
    EventPriority priority() { return level==Level.LOW?EventPriority.LOWEST:level==Level.MAX?EventPriority.HIGHEST:EventPriority.NORMAL; }
    boolean ignoreCancelled() { return level!=Level.MAX; }
    private static <E extends Enum<E>> E parse(Class<E> cl,String s,E d) { try{return Enum.valueOf(cl,s.toUpperCase(Locale.ROOT));}catch(Exception e){return d;} }
}
