package dev.spawnjoin;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;

public final class Loc {
    private Loc() {}
    public record Point(String world,double x,double y,double z,float yaw,float pitch,long time) {
        public Location location() { World w=Bukkit.getWorld(world); return w==null?null:new Location(w,x,y,z,yaw,pitch); }
    }
    public static Point of(Location l) { return new Point(l.getWorld().getName(),l.getX(),l.getY(),l.getZ(),l.getYaw(),l.getPitch(),System.currentTimeMillis()); }
    public static Location safe(Location in) {
        if(in==null||in.getWorld()==null)return null;
        World w=in.getWorld(); int x=in.getBlockX(),z=in.getBlockZ(),baseY=in.getBlockY();
        // Respect the configured Y when it is already clear; only nudge upward out of a solid block.
        if(clear(w,x,baseY,z))return in.clone();
        for(int n=1;n<=8;n++) { int y=baseY+n; if(y+1<w.getMaxHeight()&&clear(w,x,y,z)) { Location out=in.clone(); out.setY(y); return out; } }
        return in;
    }
    private static boolean clear(World w,int x,int y,int z) { return w.getBlockAt(x,y,z).isPassable()&&w.getBlockAt(x,y+1,z).isPassable(); }
    public static void write(ConfigurationSection c,String path,Point p) { c.set(path+".world",p.world);c.set(path+".x",p.x);c.set(path+".y",p.y);c.set(path+".z",p.z);c.set(path+".yaw",p.yaw);c.set(path+".pitch",p.pitch);c.set(path+".time",p.time); }
    public static Point read(ConfigurationSection c,String path) { if(c==null)return null; String w=c.getString(path+".world"); if(w==null)return null; return new Point(w,c.getDouble(path+".x"),c.getDouble(path+".y"),c.getDouble(path+".z"),(float)c.getDouble(path+".yaw"),(float)c.getDouble(path+".pitch"),c.getLong(path+".time")); }
}
