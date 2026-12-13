package dev.spawnjoin;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Adds new defaults without replacing configured values and snapshots older configs first. */
public final class ConfigMigrator {
    private final SpawnJoin plugin;
    ConfigMigrator(SpawnJoin p){plugin=p;}
    public void run(){
        File f=new File(plugin.getDataFolder(),"config.yml");if(!f.exists())return;
        YamlConfiguration user=YamlConfiguration.loadConfiguration(f),defaults;
        try(InputStream in=plugin.getResource("config.yml")){if(in==null)return;defaults=YamlConfiguration.loadConfiguration(new InputStreamReader(in));}catch(Exception e){plugin.getLogger().warning("Could not load defaults: "+e.getMessage());return;}
        int old=user.getInt("config-version",0);if(old>4){plugin.getLogger().warning("Config version is newer than this plugin; leaving it unchanged.");return;}
        boolean changed=merge(defaults,user)||old!=4;
        if(old<2&&"FILE".equalsIgnoreCase(user.getString("storage.type","FILE"))){user.set("storage.type","SQLITE");changed=true;}
        if(!changed)return;
        try{String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));Files.copy(f.toPath(),new File(plugin.getDataFolder(),"config.v"+old+".bak-"+stamp+".yml").toPath(),StandardCopyOption.REPLACE_EXISTING);}
        catch(Exception e){plugin.getLogger().warning("Could not back up config: "+e.getMessage());}
        user.set("config-version",4);try{user.save(f);}catch(IOException e){plugin.getLogger().warning("Could not save migrated config: "+e.getMessage());}
    }
    private boolean merge(ConfigurationSection from,ConfigurationSection to){boolean changed=false;
        for(String key:from.getKeys(false)){ConfigurationSection nested=from.getConfigurationSection(key);
            if(nested!=null){ConfigurationSection dest=to.getConfigurationSection(key);if(dest==null){dest=to.createSection(key);changed=true;}changed|=merge(nested,dest);}
            else if(!to.isSet(key)){to.set(key,from.get(key));changed=true;}}
        return changed;
    }
}
