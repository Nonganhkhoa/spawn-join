package dev.spawnjoin;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.File;
import java.util.*;

public final class BackStore {
    private final SpawnJoin plugin;
    private final File file;
    private final Map<UUID,Loc.Point> deaths=new HashMap<>(), quits=new HashMap<>();
    private boolean dirty;
    public BackStore(SpawnJoin p) { plugin=p; file=new File(p.getDataFolder(),"data.yml"); }
    public void load() {
        if(!file.exists())return;
        YamlConfiguration c=YamlConfiguration.loadConfiguration(file);
        read(c,"death",deaths); read(c,"quit",quits);
    }
    private void read(YamlConfiguration c,String section,Map<UUID,Loc.Point> target) {
        if(c.getConfigurationSection(section)==null)return;
        for(String k:c.getConfigurationSection(section).getKeys(false))try { target.put(UUID.fromString(k),Loc.read(c,section+"."+k)); }catch(IllegalArgumentException ignored){}
    }
    public void setDeath(Player p,Location l) { if(l!=null&&l.getWorld()!=null){deaths.put(p.getUniqueId(),Loc.of(l));dirty=true;} }
    public void setQuit(Player p,Location l) { if(l!=null&&l.getWorld()!=null){quits.put(p.getUniqueId(),Loc.of(l));dirty=true;} }
    public void clearQuit(UUID id) { if(quits.remove(id)!=null)dirty=true; }
    public Loc.Point resolve(UUID id,Settings s) {
        Loc.Point d=s.backDeath?deaths.get(id):null,q=s.backQuit?quits.get(id):null;
        if(d==null)return q;if(q==null)return d;
        return s.priority==Settings.Priority.DEATH_FIRST?d:q;
    }
    public int size(){return deaths.size()+quits.size();}
    public void save() {
        if(!dirty&&!file.exists())return;
        YamlConfiguration c=new YamlConfiguration(); c.set("data-version",1);
        deaths.forEach((id,p)->Loc.write(c,"death."+id,p)); quits.forEach((id,p)->Loc.write(c,"quit."+id,p));
        try { plugin.getDataFolder().mkdirs(); c.save(file); dirty=false; } catch(Exception e){plugin.getLogger().warning("Failed to save data.yml: "+e.getMessage());}
    }
    public void startAutoSave() { plugin.getServer().getScheduler().runTaskTimer(plugin,this::save,6000L,6000L); }
}
