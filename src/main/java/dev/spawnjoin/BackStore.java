package dev.spawnjoin;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.sql.*;
import java.util.*;

/** Persistent back-point repository. SQLite is self-contained; MySQL is selectable in config. */
public final class BackStore {
    private final SpawnJoin plugin;
    private final File legacyFile;
    private final Map<UUID,Loc.Point> deaths=new HashMap<>(), quits=new HashMap<>();
    private Connection connection;
    private String upsertSql;

    public BackStore(SpawnJoin p) {
        plugin=p;
        legacyFile=new File(p.getDataFolder(),"data.yml");
    }

    public synchronized void load() {
        try {
            deaths.clear(); quits.clear();
            plugin.getDataFolder().mkdirs();
            openConnection();
            createSchema();
            readDatabase();
            if(deaths.isEmpty()&&quits.isEmpty())importLegacyYaml();
            plugin.getLogger().info("Back storage ready: "+plugin.settings().storageType+
                    (plugin.settings().storageType.equals("SQLITE")?" ("+new File(plugin.getDataFolder(),plugin.settings().sqliteFile).getName()+")":" (MySQL)"));
        } catch(Exception ex) {
            closeQuietly();
            throw new IllegalStateException("Could not initialize SpawnJoin storage ("+plugin.settings().storageType+"): "+ex.getMessage(),ex);
        }
    }

    private void openConnection() throws Exception {
        Settings s=plugin.settings();
        if(s.storageType.equals("MYSQL")) {
            Class.forName("com.mysql.cj.jdbc.Driver",true,getClass().getClassLoader());
            String ssl=s.mysqlSsl?"true":"false";
            String url="jdbc:mysql://"+s.mysqlHost+":"+s.mysqlPort+"/"+s.mysqlDatabase+"?useSSL="+ssl+"&serverTimezone=UTC";
            connection=DriverManager.getConnection(url,s.mysqlUsername,s.mysqlPassword);
            upsertSql="INSERT INTO spawnjoin_back (uuid,kind,world,x,y,z,yaw,pitch,saved_at) VALUES (?,?,?,?,?,?,?,?,?) "+
                    "ON DUPLICATE KEY UPDATE world=VALUES(world),x=VALUES(x),y=VALUES(y),z=VALUES(z),yaw=VALUES(yaw),pitch=VALUES(pitch),saved_at=VALUES(saved_at)";
            try(Statement st=connection.createStatement()) { st.executeUpdate("CREATE TABLE IF NOT EXISTS spawnjoin_back ("+
                    "uuid VARCHAR(36) NOT NULL,kind VARCHAR(8) NOT NULL,world VARCHAR(255) NOT NULL,"+
                    "x DOUBLE NOT NULL,y DOUBLE NOT NULL,z DOUBLE NOT NULL,yaw FLOAT NOT NULL,pitch FLOAT NOT NULL,"+
                    "saved_at BIGINT NOT NULL,PRIMARY KEY (uuid,kind))"); }
        } else if(s.storageType.equals("SQLITE")) {
            Class.forName("org.sqlite.JDBC",true,getClass().getClassLoader());
            File db=new File(plugin.getDataFolder(),s.sqliteFile);
            File parent=db.getAbsoluteFile().getParentFile(); if(parent!=null)parent.mkdirs();
            connection=DriverManager.getConnection("jdbc:sqlite:"+db.getAbsolutePath());
            try(Statement st=connection.createStatement()) {
                st.execute("PRAGMA busy_timeout=5000");
                st.execute("PRAGMA journal_mode=WAL");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS spawnjoin_back ("+
                        "uuid TEXT NOT NULL,kind TEXT NOT NULL,world TEXT NOT NULL,"+
                        "x REAL NOT NULL,y REAL NOT NULL,z REAL NOT NULL,yaw REAL NOT NULL,pitch REAL NOT NULL,"+
                        "saved_at INTEGER NOT NULL,PRIMARY KEY (uuid,kind))");
            }
            upsertSql="INSERT INTO spawnjoin_back (uuid,kind,world,x,y,z,yaw,pitch,saved_at) VALUES (?,?,?,?,?,?,?,?,?) "+
                    "ON CONFLICT(uuid,kind) DO UPDATE SET world=excluded.world,x=excluded.x,y=excluded.y,z=excluded.z,"+
                    "yaw=excluded.yaw,pitch=excluded.pitch,saved_at=excluded.saved_at";
        } else throw new IllegalArgumentException("storage.type must be SQLITE or MYSQL, not "+s.storageType);
    }

    private void createSchema() throws SQLException {
        if(connection==null||connection.isClosed())throw new SQLException("database connection is closed");
    }

    private void readDatabase() throws SQLException {
        try(PreparedStatement ps=connection.prepareStatement("SELECT uuid,kind,world,x,y,z,yaw,pitch,saved_at FROM spawnjoin_back");
            ResultSet rs=ps.executeQuery()) {
            while(rs.next()) {
                try {
                    UUID id=UUID.fromString(rs.getString("uuid"));
                    Loc.Point point=new Loc.Point(rs.getString("world"),rs.getDouble("x"),rs.getDouble("y"),rs.getDouble("z"),
                            rs.getFloat("yaw"),rs.getFloat("pitch"),rs.getLong("saved_at"));
                    if("death".equalsIgnoreCase(rs.getString("kind")))deaths.put(id,point);
                    else if("quit".equalsIgnoreCase(rs.getString("kind")))quits.put(id,point);
                } catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid player UUID in storage: "+rs.getString("uuid")); }
            }
        }
    }

    private void importLegacyYaml() throws SQLException {
        if(!legacyFile.isFile())return;
        YamlConfiguration c=YamlConfiguration.loadConfiguration(legacyFile);
        importSection(c,"death",deaths); importSection(c,"quit",quits);
        if(!deaths.isEmpty()||!quits.isEmpty())plugin.getLogger().info("Imported "+(deaths.size()+quits.size())+" legacy back locations from data.yml.");
    }

    private void importSection(YamlConfiguration c,String section,Map<UUID,Loc.Point> target) throws SQLException {
        if(c.getConfigurationSection(section)==null)return;
        for(String key:c.getConfigurationSection(section).getKeys(false)) {
            try {
                UUID id=UUID.fromString(key); Loc.Point point=Loc.read(c,section+"."+key);
                if(point!=null){target.put(id,point);writePoint(id,section,point);}
            } catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid legacy UUID in data.yml: "+key); }
        }
    }

    public synchronized void setDeath(Player p,Location l) { if(l!=null&&l.getWorld()!=null)put(p.getUniqueId(),"death",Loc.of(l),deaths); }
    public synchronized void setQuit(Player p,Location l) { if(l!=null&&l.getWorld()!=null)put(p.getUniqueId(),"quit",Loc.of(l),quits); }
    public synchronized void clearQuit(UUID id) { remove(id,"quit",quits); }
    public synchronized boolean hasQuit(UUID id) { return quits.containsKey(id); }

    private void put(UUID id,String kind,Loc.Point point,Map<UUID,Loc.Point> map) {
        try { writePoint(id,kind,point); map.put(id,point); }
        catch(SQLException e) { plugin.getLogger().severe("Could not persist "+kind+" location for "+id+": "+e.getMessage()); }
    }
    private void remove(UUID id,String kind,Map<UUID,Loc.Point> map) {
        try(PreparedStatement ps=connection.prepareStatement("DELETE FROM spawnjoin_back WHERE uuid=? AND kind=?")) {
            ps.setString(1,id.toString());ps.setString(2,kind);ps.executeUpdate();map.remove(id);
        } catch(SQLException e) { plugin.getLogger().severe("Could not remove "+kind+" location for "+id+": "+e.getMessage()); }
    }
    private void writePoint(UUID id,String kind,Loc.Point p) throws SQLException {
        try(PreparedStatement ps=connection.prepareStatement(upsertSql)) {
            ps.setString(1,id.toString());ps.setString(2,kind);ps.setString(3,p.world());ps.setDouble(4,p.x());ps.setDouble(5,p.y());
            ps.setDouble(6,p.z());ps.setFloat(7,p.yaw());ps.setFloat(8,p.pitch());ps.setLong(9,p.time());ps.executeUpdate();
        }
    }

    public synchronized Loc.Point resolve(UUID id,Settings s) {
        Loc.Point d=s.backDeath?deaths.get(id):null,q=s.backQuit?quits.get(id):null;
        if(d==null)return q;if(q==null)return d;
        return s.priority==Settings.Priority.DEATH_FIRST?d:q;
    }
    public synchronized int size(){return deaths.size()+quits.size();}

    /** SQLite/MySQL use auto-commit, so every death/quit is already durable. */
    public synchronized void save() {
        if(connection==null)return;
        try { if(!connection.getAutoCommit())connection.commit(); }
        catch(SQLException e) { plugin.getLogger().severe("Could not commit SpawnJoin storage: "+e.getMessage()); }
    }
    public synchronized void close() {
        save();
        if(connection!=null)try{connection.close();}catch(SQLException e){plugin.getLogger().warning("Could not close database: "+e.getMessage());}
        connection=null;
    }
    private void closeQuietly(){if(connection!=null)try{connection.close();}catch(SQLException ignored){}connection=null;}
}
