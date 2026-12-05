package me.mythicpets.data;

import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetType;
import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;

public final class PetRepository {
    private final MythicPets plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MythicPets-Database"); t.setDaemon(true); return t;
    });
    private Connection connection;
    private boolean mysql;

    public PetRepository(MythicPets plugin) { this.plugin = plugin; }

    public void open() {
        try {
            mysql = "mysql".equalsIgnoreCase(plugin.getConfig().getString("database.type", "sqlite"));
            if (mysql) {
                String host=plugin.getConfig().getString("database.mysql.host","localhost");
                int port=plugin.getConfig().getInt("database.mysql.port",3306);
                String name=plugin.getConfig().getString("database.mysql.database","mythicpets");
                String user=plugin.getConfig().getString("database.mysql.username","root");
                String pass=plugin.getConfig().getString("database.mysql.password","");
                connection=DriverManager.getConnection("jdbc:mysql://"+host+":"+port+"/"+name+"?useSSL=false&serverTimezone=UTC",user,pass);
            } else {
                File folder=plugin.getDataFolder();
                if(!folder.exists()&&!folder.mkdirs())throw new SQLException("Could not create plugin data folder");
                File db=new File(folder,plugin.getConfig().getString("database.sqlite-file","pets.db"));
                connection=DriverManager.getConnection("jdbc:sqlite:"+db.getAbsolutePath());
            }
            try(Statement st=connection.createStatement()) {
                String schema=mysql
                    ? "CREATE TABLE IF NOT EXISTS pets (id VARCHAR(36) PRIMARY KEY, owner_uuid VARCHAR(36) NOT NULL, pet_type VARCHAR(32) NOT NULL, pet_name VARCHAR(64) NOT NULL, level INT NOT NULL, xp BIGINT NOT NULL, created_at BIGINT NOT NULL, INDEX idx_pets_owner(owner_uuid))"
                    : "CREATE TABLE IF NOT EXISTS pets (id TEXT PRIMARY KEY, owner_uuid TEXT NOT NULL, pet_type TEXT NOT NULL, pet_name TEXT NOT NULL, level INTEGER NOT NULL, xp INTEGER NOT NULL, created_at INTEGER NOT NULL)";
                st.executeUpdate(schema);
                if(!mysql) st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_pets_owner ON pets(owner_uuid)");
            }
        } catch(SQLException ex) {
            plugin.getLogger().log(Level.SEVERE,"Could not open MythicPets database",ex);
            throw new IllegalStateException("MythicPets database could not be opened",ex);
        }
    }

    public CompletableFuture<List<PetData>> load(UUID owner) {
        return CompletableFuture.supplyAsync(()->{
            List<PetData> pets=new ArrayList<>();
            try(PreparedStatement ps=connection.prepareStatement("SELECT id,pet_type,pet_name,level,xp FROM pets WHERE owner_uuid=? ORDER BY created_at")) {
                ps.setString(1,owner.toString());
                try(ResultSet rs=ps.executeQuery()) {
                    while(rs.next()) pets.add(new PetData(UUID.fromString(rs.getString(1)),owner,PetType.valueOf(rs.getString(2)),rs.getString(3),rs.getInt(4),rs.getLong(5)));
                }
            } catch(SQLException ex){throw new CompletionException(ex);}
            return pets;
        },executor);
    }

    public CompletableFuture<Void> save(PetData pet) {
        final String id=pet.id().toString(), owner=pet.owner().toString(), type=pet.type().name(), name=pet.name();
        final int level=pet.level(); final long xp=pet.xp(), created=System.currentTimeMillis();
        return CompletableFuture.runAsync(()->{
            String sql=mysql
                ? "INSERT INTO pets(id,owner_uuid,pet_type,pet_name,level,xp,created_at) VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE pet_name=VALUES(pet_name),level=VALUES(level),xp=VALUES(xp)"
                : "INSERT INTO pets(id,owner_uuid,pet_type,pet_name,level,xp,created_at) VALUES(?,?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET pet_name=excluded.pet_name,level=excluded.level,xp=excluded.xp";
            try(PreparedStatement ps=connection.prepareStatement(sql)) {
                ps.setString(1,id);ps.setString(2,owner);ps.setString(3,type);ps.setString(4,name);
                ps.setInt(5,level);ps.setLong(6,xp);ps.setLong(7,created);ps.executeUpdate();
            } catch(SQLException ex){throw new CompletionException(ex);}
        },executor);
    }

    public CompletableFuture<PetData> create(UUID owner,PetType type) {
        PetData pet=new PetData(UUID.randomUUID(),owner,type,type.displayName(),1,0);
        return save(pet).thenApply(v->pet);
    }
    public CompletableFuture<Boolean> owns(UUID owner,PetType type) {
        return load(owner).thenApply(list->list.stream().anyMatch(p->p.type()==type));
    }
    public CompletableFuture<Void> delete(UUID petId,UUID owner) {
        return CompletableFuture.runAsync(()->{
            try(PreparedStatement ps=connection.prepareStatement("DELETE FROM pets WHERE id=? AND owner_uuid=?")) {
                ps.setString(1,petId.toString());ps.setString(2,owner.toString());ps.executeUpdate();
            } catch(SQLException ex){throw new CompletionException(ex);}
        },executor);
    }
    public void close() {
        executor.shutdown();
        try {
            if(!executor.awaitTermination(5,TimeUnit.SECONDS))executor.shutdownNow();
            if(connection!=null&&!connection.isClosed())connection.close();
        } catch(Exception ex){plugin.getLogger().log(Level.WARNING,"Database shutdown issue",ex);}
    }
}
