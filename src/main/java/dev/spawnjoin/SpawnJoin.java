package dev.spawnjoin;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpawnJoin extends JavaPlugin {
    private Settings settings;
    private BackStore store;
    private Teleporter teleporter;
    private LoginMonitor loginMonitor;
    private Msg msg;

    @Override public void onEnable() {
        saveDefaultConfig();
        new ConfigMigrator(this).run();
        reloadServices();
        registerLifecycleEvents();
        getServer().getPluginManager().registerEvents(new BackWarmupListener(this), this);
        PluginCommand admin = getCommand("spawnjoin");
        if (admin != null) { AdminCommand executor=new AdminCommand(this); admin.setExecutor(executor); admin.setTabCompleter(executor); }
        PluginCommand back = getCommand("back");
        if (back != null) { BackCommand executor=new BackCommand(this); back.setExecutor(executor); back.setTabCompleter(executor); }
        getLogger().info("Enabled v" + getDescription().getVersion() + " | lobby " + settings.lobbyWorld
                + " | " + settings.level + " | proxy " + settings.proxy + " (monitor "
                + (settings.proxyMonitorEnabled&&settings.proxy!=Settings.Proxy.NONE) + ") | auth checks " + settings.authPluginChecksEnabled);
    }

    @Override public void onDisable() {
        if (store != null) store.close();
    }

    public void reloadServices() {
        reloadConfig();
        settings = new Settings();
        settings.load(getConfig());
        msg = new Msg(getConfig());
        if (store == null) store = new BackStore(this);
        else store.close();
        store.load();
        teleporter = new Teleporter(this);
        if (loginMonitor != null) loginMonitor.shutdown();
        loginMonitor = new LoginMonitor(this);
        loginMonitor.init();
    }

    public Settings settings() { return settings; }
    public BackStore store() { return store; }
    public Teleporter teleporter() { return teleporter; }
    public LoginMonitor loginMonitor() { return loginMonitor; }
    public Msg msg() { return msg; }

    public void debug(String text) { if (settings.debug) getLogger().info("[debug] " + text); }

    private void registerLifecycleEvents() {
        SpawnListener listener=new SpawnListener(this);
        EventPriority priority=settings.priority();
        register(PlayerJoinEvent.class,listener,priority,(e)->listener.join((PlayerJoinEvent)e));
        register(PlayerQuitEvent.class,listener,priority,(e)->listener.quit((PlayerQuitEvent)e));
        register(PlayerDeathEvent.class,listener,priority,(e)->listener.death((PlayerDeathEvent)e));
        register(PlayerRespawnEvent.class,listener,priority,(e)->listener.respawn((PlayerRespawnEvent)e));
        register(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent.class,listener,EventPriority.MONITOR,(e)->listener.postRespawn((com.destroystokyo.paper.event.player.PlayerPostRespawnEvent)e));
    }

    private <T extends Event> void register(Class<T> type,Listener listener,EventPriority priority,java.util.function.Consumer<T> handler) {
        getServer().getPluginManager().registerEvent(type,listener,priority,(l,e)->handler.accept(type.cast(e)),this,settings.ignoreCancelled());
    }

    public void setLobby(org.bukkit.Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        getConfig().set("lobby.world", loc.getWorld().getName());
        getConfig().set("lobby.x", loc.getX()); getConfig().set("lobby.y", loc.getY());
        getConfig().set("lobby.z", loc.getZ()); getConfig().set("lobby.yaw", loc.getYaw());
        getConfig().set("lobby.pitch", loc.getPitch());
        saveConfig(); reloadServices();
    }
}
