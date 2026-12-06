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
                String pvpSchema = mysql
                    ? "CREATE TABLE IF NOT EXISTS pvp_kill_progress (killer_uuid VARCHAR(36) NOT NULL, victim_uuid VARCHAR(36) NOT NULL, kills INT NOT NULL, last_kill BIGINT NOT NULL, PRIMARY KEY(killer_uuid,victim_uuid))"
                    : "CREATE TABLE IF NOT EXISTS pvp_kill_progress (killer_uuid TEXT NOT NULL, victim_uuid TEXT NOT NULL, kills INTEGER NOT NULL, last_kill INTEGER NOT NULL, PRIMARY KEY(killer_uuid,victim_uuid))";
                st.executeUpdate(pvpSchema);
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

    public CompletableFuture<Boolean> ensureBasicPet(UUID owner) {
        return load(owner).thenCompose(existing -> existing.isEmpty()
                ? create(owner, PetType.BASIC).thenApply(p -> Boolean.TRUE)
                : CompletableFuture.completedFuture(Boolean.FALSE));
    }

    public CompletableFuture<Integer> resetAllToBasic(Collection<UUID> owners) {
        Set<UUID> uniqueOwners = new HashSet<>(owners);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("DELETE FROM pets");
                    statement.executeUpdate("DELETE FROM pvp_kill_progress");
                }
                for (UUID owner : uniqueOwners) {
                    insertPet(new PetData(UUID.randomUUID(), owner, PetType.BASIC, PetType.BASIC.displayName(), 1, 0));
                }
                connection.commit();
                connection.setAutoCommit(oldAutoCommit);
                return uniqueOwners.size();
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Void> addXpToBestPet(UUID owner, long amount) {
        if (amount <= 0) return CompletableFuture.completedFuture(null);
        return load(owner).thenCompose(pets -> {
            PetData best = pets.stream().max(Comparator.comparingInt(PetData::level).thenComparingLong(PetData::xp)).orElse(null);
            if (best == null) return create(owner, PetType.BASIC).thenCompose(p -> { p.addXp(amount); return save(p); });
            best.addXp(amount);
            return save(best);
        });
    }

    public CompletableFuture<Boolean> owns(UUID owner,PetType type) {
        return load(owner).thenApply(list->list.stream().anyMatch(p->p.type()==type));
    }

    public CompletableFuture<PvpKillResult> recordPvpKill(UUID killer, UUID victim, int requiredKills, long cooldownMillis) {
        return CompletableFuture.supplyAsync(() -> {
            long now = System.currentTimeMillis();
            boolean oldAutoCommit;
            try {
                oldAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);
                int kills = 0;
                long lastKill = 0;
                try (PreparedStatement ps = connection.prepareStatement(
                        "SELECT kills,last_kill FROM pvp_kill_progress WHERE killer_uuid=? AND victim_uuid=?")) {
                    ps.setString(1, killer.toString()); ps.setString(2, victim.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) { kills = rs.getInt(1); lastKill = rs.getLong(2); }
                    }
                }
                if (lastKill > 0 && now - lastKill < cooldownMillis) {
                    connection.rollback();
                    connection.setAutoCommit(oldAutoCommit);
                    return new PvpKillResult(kills, false, 0, true);
                }
                kills++;
                if (kills < requiredKills) {
                    upsertKillProgress(killer, victim, kills, now);
                    connection.commit();
                    connection.setAutoCommit(oldAutoCommit);
                    return new PvpKillResult(kills, false, 0, false);
                }
                long transferredXp = 0;
                try (PreparedStatement ps = connection.prepareStatement(
                        "SELECT id,pet_type,pet_name,level,xp FROM pets WHERE owner_uuid=? ORDER BY level DESC,xp DESC")) {
                    ps.setString(1, victim.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            PetData lost = new PetData(UUID.fromString(rs.getString(1)), victim,
                                    PetType.valueOf(rs.getString(2)), rs.getString(3), rs.getInt(4), rs.getLong(5));
                            transferredXp = lost.totalXp();
                        }
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pets WHERE owner_uuid=?")) {
                    ps.setString(1, victim.toString()); ps.executeUpdate();
                }
                insertPet(new PetData(UUID.randomUUID(), victim, PetType.BASIC, PetType.BASIC.displayName(), 1, 0));
                if (transferredXp > 0) addXpToBestPetInsideTransaction(killer, transferredXp);
                upsertKillProgress(killer, victim, 0, now);
                connection.commit();
                connection.setAutoCommit(oldAutoCommit);
                return new PvpKillResult(requiredKills, true, transferredXp, false);
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(true); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    private void upsertKillProgress(UUID killer, UUID victim, int kills, long now) throws SQLException {
        String sql = mysql
                ? "INSERT INTO pvp_kill_progress(killer_uuid,victim_uuid,kills,last_kill) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE kills=VALUES(kills),last_kill=VALUES(last_kill)"
                : "INSERT INTO pvp_kill_progress(killer_uuid,victim_uuid,kills,last_kill) VALUES(?,?,?,?) ON CONFLICT(killer_uuid,victim_uuid) DO UPDATE SET kills=excluded.kills,last_kill=excluded.last_kill";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, killer.toString()); ps.setString(2, victim.toString());
            ps.setInt(3, kills); ps.setLong(4, now); ps.executeUpdate();
        }
    }

    private void addXpToBestPetInsideTransaction(UUID owner, long amount) throws SQLException {
        PetData best = null;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id,pet_type,pet_name,level,xp FROM pets WHERE owner_uuid=? ORDER BY level DESC,xp DESC")) {
            ps.setString(1, owner.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) best = new PetData(UUID.fromString(rs.getString(1)), owner,
                        PetType.valueOf(rs.getString(2)), rs.getString(3), rs.getInt(4), rs.getLong(5));
            }
        }
        if (best == null) {
            best = new PetData(UUID.randomUUID(), owner, PetType.BASIC, PetType.BASIC.displayName(), 1, 0);
            best.addXp(amount);
            insertPet(best);
        } else {
            best.addXp(amount);
            try (PreparedStatement update = connection.prepareStatement("UPDATE pets SET level=?,xp=? WHERE id=?")) {
                update.setInt(1, best.level()); update.setLong(2, best.xp()); update.setString(3, best.id().toString());
                update.executeUpdate();
            }
        }
    }

    private void insertPet(PetData pet) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO pets(id,owner_uuid,pet_type,pet_name,level,xp,created_at) VALUES(?,?,?,?,?,?,?)")) {
            ps.setString(1, pet.id().toString()); ps.setString(2, pet.owner().toString());
            ps.setString(3, pet.type().name()); ps.setString(4, pet.name());
            ps.setInt(5, pet.level()); ps.setLong(6, pet.xp()); ps.setLong(7, System.currentTimeMillis());
            ps.executeUpdate();
        }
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
