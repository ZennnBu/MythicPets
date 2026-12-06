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
                st.executeUpdate(mysql
                    ? "CREATE TABLE IF NOT EXISTS mythic_coins (owner_uuid VARCHAR(36) PRIMARY KEY, balance BIGINT NOT NULL)"
                    : "CREATE TABLE IF NOT EXISTS mythic_coins (owner_uuid TEXT PRIMARY KEY, balance INTEGER NOT NULL)");
                st.executeUpdate(mysql
                    ? "CREATE TABLE IF NOT EXISTS mythic_transactions (id BIGINT AUTO_INCREMENT PRIMARY KEY, owner_uuid VARCHAR(36) NOT NULL, action VARCHAR(24) NOT NULL, amount BIGINT NOT NULL, details VARCHAR(255) NOT NULL, created_at BIGINT NOT NULL, INDEX idx_mythic_tx_owner(owner_uuid))"
                    : "CREATE TABLE IF NOT EXISTS mythic_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT, owner_uuid TEXT NOT NULL, action TEXT NOT NULL, amount INTEGER NOT NULL, details TEXT NOT NULL, created_at INTEGER NOT NULL)");
                st.executeUpdate(mysql
                    ? "CREATE TABLE IF NOT EXISTS pet_cosmetics (pet_id VARCHAR(36) PRIMARY KEY, owner_uuid VARCHAR(36) NOT NULL, name_color VARCHAR(16) NOT NULL)"
                    : "CREATE TABLE IF NOT EXISTS pet_cosmetics (pet_id TEXT PRIMARY KEY, owner_uuid TEXT NOT NULL, name_color TEXT NOT NULL)");
                st.executeUpdate(mysql
                    ? "CREATE TABLE IF NOT EXISTS pet_teams (owner_uuid VARCHAR(36) NOT NULL, team_slot INT NOT NULL, pet_id VARCHAR(36) NOT NULL, PRIMARY KEY(owner_uuid,team_slot), UNIQUE KEY uq_pet_team_pet(pet_id))"
                    : "CREATE TABLE IF NOT EXISTS pet_teams (owner_uuid TEXT NOT NULL, team_slot INTEGER NOT NULL, pet_id TEXT NOT NULL UNIQUE, PRIMARY KEY(owner_uuid,team_slot))");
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

    public CompletableFuture<Long> getCoins(UUID owner) {
        return CompletableFuture.supplyAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT balance FROM mythic_coins WHERE owner_uuid=?")) {
                ps.setString(1, owner.toString());
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getLong(1) : 0L; }
            } catch (SQLException ex) { throw new CompletionException(ex); }
        }, executor);
    }

    public CompletableFuture<Boolean> setCoins(UUID owner, long amount) {
        if (amount < 0) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                upsertCoinsInside(owner, amount);
                logTransaction(owner, "ADMIN_SET", amount, "Administrative balance set");
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Boolean> adjustCoins(UUID owner, long delta, String action, String details) {
        if (delta == 0 || delta == Long.MIN_VALUE || details == null || details.length() > 255) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);
                long balance = 0;
                try (PreparedStatement ps = connection.prepareStatement("SELECT balance FROM mythic_coins WHERE owner_uuid=?")) {
                    ps.setString(1, owner.toString());
                    try (ResultSet rs = ps.executeQuery()) { if (rs.next()) balance = rs.getLong(1); }
                }
                if ((delta < 0 && balance < -delta) || (delta > 0 && Long.MAX_VALUE - balance < delta)) {
                    connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false;
                }
                long updated = balance + delta;
                String upsert = mysql
                    ? "INSERT INTO mythic_coins(owner_uuid,balance) VALUES(?,?) ON DUPLICATE KEY UPDATE balance=VALUES(balance)"
                    : "INSERT INTO mythic_coins(owner_uuid,balance) VALUES(?,?) ON CONFLICT(owner_uuid) DO UPDATE SET balance=excluded.balance";
                try (PreparedStatement ps = connection.prepareStatement(upsert)) {
                    ps.setString(1, owner.toString()); ps.setLong(2, updated); ps.executeUpdate();
                }
                logTransaction(owner, action, Math.abs(delta), details);
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Boolean> sellPet(UUID owner, UUID petId, long price) {
        if (price <= 0) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                String petName = null;
                try (PreparedStatement ps = connection.prepareStatement("SELECT pet_name FROM pets WHERE id=? AND owner_uuid=?")) {
                    ps.setString(1, petId.toString()); ps.setString(2, owner.toString());
                    try (ResultSet rs = ps.executeQuery()) { if (rs.next()) petName = rs.getString(1); }
                }
                if (petName == null) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                long balance = coinBalanceInside(owner);
                if (Long.MAX_VALUE - balance < price) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pets WHERE id=? AND owner_uuid=?")) {
                    ps.setString(1, petId.toString()); ps.setString(2, owner.toString());
                    if (ps.executeUpdate() != 1) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                }
                upsertCoinsInside(owner, balance + price);
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pet_cosmetics WHERE pet_id=?")) {
                    ps.setString(1, petId.toString()); ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pet_teams WHERE pet_id=?")) {
                    ps.setString(1, petId.toString()); ps.executeUpdate();
                }
                logTransaction(owner, "SELL", price, petName);
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Boolean> buyPet(UUID owner, PetType type, long price) {
        if (price <= 0) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                try (PreparedStatement ps = connection.prepareStatement("SELECT 1 FROM pets WHERE owner_uuid=? AND pet_type=?")) {
                    ps.setString(1, owner.toString()); ps.setString(2, type.name());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    }
                }
                long balance = coinBalanceInside(owner);
                if (balance < price) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                upsertCoinsInside(owner, balance - price);
                PetData pet = new PetData(UUID.randomUUID(), owner, type, type.displayName(), 1, 0);
                insertPet(pet);
                logTransaction(owner, "BUY", price, type.name());
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Boolean> transferPet(UUID petId, UUID from, UUID to) {
        if (from.equals(to)) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                String petType;
                try (PreparedStatement find = connection.prepareStatement("SELECT pet_type FROM pets WHERE id=? AND owner_uuid=?")) {
                    find.setString(1, petId.toString()); find.setString(2, from.toString());
                    try (ResultSet rs = find.executeQuery()) {
                        if (!rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                        petType = rs.getString(1);
                    }
                }
                try (PreparedStatement duplicate = connection.prepareStatement("SELECT 1 FROM pets WHERE owner_uuid=? AND pet_type=?")) {
                    duplicate.setString(1, to.toString()); duplicate.setString(2, petType);
                    try (ResultSet rs = duplicate.executeQuery()) {
                        if (rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement("UPDATE pets SET owner_uuid=? WHERE id=? AND owner_uuid=?")) {
                    ps.setString(1, to.toString()); ps.setString(2, petId.toString()); ps.setString(3, from.toString());
                    if (ps.executeUpdate() != 1) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pet_cosmetics WHERE pet_id=?")) {
                    ps.setString(1, petId.toString()); ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pet_teams WHERE pet_id=?")) {
                    ps.setString(1, petId.toString()); ps.executeUpdate();
                }
                logTransaction(from, "TRANSFER_OUT", 0, petId.toString());
                logTransaction(to, "TRANSFER_IN", 0, petId.toString());
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Boolean> fusePets(UUID owner, UUID firstId, UUID secondId, PetType resultType) {
        if (firstId.equals(secondId)) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                List<PetData> selected = new ArrayList<>();
                try (PreparedStatement ps = connection.prepareStatement("SELECT id,pet_type,pet_name,level,xp FROM pets WHERE owner_uuid=? AND (id=? OR id=?)")) {
                    ps.setString(1, owner.toString()); ps.setString(2, firstId.toString()); ps.setString(3, secondId.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) selected.add(new PetData(UUID.fromString(rs.getString(1)), owner,
                                PetType.valueOf(rs.getString(2)), rs.getString(3), rs.getInt(4), rs.getLong(5)));
                    }
                }
                if (selected.size() != 2) {
                    connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false;
                }
                try (PreparedStatement check = connection.prepareStatement("SELECT 1 FROM pets WHERE owner_uuid=? AND pet_type=?")) {
                    check.setString(1, owner.toString()); check.setString(2, resultType.name());
                    try (ResultSet rs = check.executeQuery()) {
                        if (rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    }
                }
                int level = Math.max(1, Math.min(100, (selected.get(0).level() + selected.get(1).level()) / 2));
                long xp = Math.min(selected.get(0).xp(), selected.get(1).xp());
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pets WHERE owner_uuid=? AND (id=? OR id=?)")) {
                    ps.setString(1, owner.toString()); ps.setString(2, firstId.toString()); ps.setString(3, secondId.toString());
                    if (ps.executeUpdate() != 2) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pet_cosmetics WHERE pet_id=? OR pet_id=?")) {
                    ps.setString(1, firstId.toString()); ps.setString(2, secondId.toString()); ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pet_teams WHERE pet_id=? OR pet_id=?")) {
                    ps.setString(1, firstId.toString()); ps.setString(2, secondId.toString()); ps.executeUpdate();
                }
                PetData fused = new PetData(UUID.randomUUID(), owner, resultType, resultType.displayName(), level, xp);
                insertPet(fused);
                logTransaction(owner, "FUSION", 0, selected.get(0).type().name() + " + " + selected.get(1).type().name() + " -> " + resultType.name());
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Boolean> swapPets(UUID firstOwner, UUID firstPet, UUID secondOwner, UUID secondPet) {
        if (firstOwner.equals(secondOwner) || firstPet.equals(secondPet)) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                try (PreparedStatement check = connection.prepareStatement("SELECT COUNT(*) FROM pets WHERE (id=? AND owner_uuid=?) OR (id=? AND owner_uuid=?)")) {
                    check.setString(1, firstPet.toString()); check.setString(2, firstOwner.toString());
                    check.setString(3, secondPet.toString()); check.setString(4, secondOwner.toString());
                    try (ResultSet rs = check.executeQuery()) {
                        if (!rs.next() || rs.getInt(1) != 2) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    }
                }
                String firstType;
                String secondType;
                try (PreparedStatement types = connection.prepareStatement("SELECT id,pet_type FROM pets WHERE (id=? AND owner_uuid=?) OR (id=? AND owner_uuid=?)")) {
                    types.setString(1, firstPet.toString()); types.setString(2, firstOwner.toString());
                    types.setString(3, secondPet.toString()); types.setString(4, secondOwner.toString());
                    String a = null, b = null;
                    try (ResultSet rs = types.executeQuery()) {
                        while (rs.next()) {
                            if (rs.getString(1).equals(firstPet.toString())) a = rs.getString(2);
                            if (rs.getString(1).equals(secondPet.toString())) b = rs.getString(2);
                        }
                    }
                    if (a == null || b == null) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    firstType = a; secondType = b;
                }
                try (PreparedStatement duplicate = connection.prepareStatement("SELECT 1 FROM pets WHERE owner_uuid=? AND pet_type=? AND id<>?")) {
                    duplicate.setString(1, firstOwner.toString()); duplicate.setString(2, secondType); duplicate.setString(3, firstPet.toString());
                    try (ResultSet rs = duplicate.executeQuery()) {
                        if (rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    }
                }
                try (PreparedStatement duplicate = connection.prepareStatement("SELECT 1 FROM pets WHERE owner_uuid=? AND pet_type=? AND id<>?")) {
                    duplicate.setString(1, secondOwner.toString()); duplicate.setString(2, firstType); duplicate.setString(3, secondPet.toString());
                    try (ResultSet rs = duplicate.executeQuery()) {
                        if (rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                    }
                }
                try (PreparedStatement update = connection.prepareStatement("UPDATE pets SET owner_uuid=? WHERE id=? AND owner_uuid=?")) {
                    update.setString(1, secondOwner.toString()); update.setString(2, firstPet.toString()); update.setString(3, firstOwner.toString());
                    if (update.executeUpdate() != 1) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                }
                try (PreparedStatement update = connection.prepareStatement("UPDATE pets SET owner_uuid=? WHERE id=? AND owner_uuid=?")) {
                    update.setString(1, firstOwner.toString()); update.setString(2, secondPet.toString()); update.setString(3, secondOwner.toString());
                    if (update.executeUpdate() != 1) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; }
                }
                try (PreparedStatement clear = connection.prepareStatement("DELETE FROM pet_cosmetics WHERE pet_id=? OR pet_id=?")) {
                    clear.setString(1, firstPet.toString()); clear.setString(2, secondPet.toString()); clear.executeUpdate();
                }
                try (PreparedStatement clear = connection.prepareStatement("DELETE FROM pet_teams WHERE pet_id=? OR pet_id=?")) {
                    clear.setString(1, firstPet.toString()); clear.setString(2, secondPet.toString()); clear.executeUpdate();
                }
                logTransaction(firstOwner, "TRADE_OUT", 0, firstPet.toString());
                logTransaction(secondOwner, "TRADE_OUT", 0, secondPet.toString());
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<PetData> getTeamPet(UUID owner, int slot) {
        return CompletableFuture.supplyAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT p.id,p.pet_type,p.pet_name,p.level,p.xp FROM pet_teams t JOIN pets p ON p.id=t.pet_id WHERE t.owner_uuid=? AND t.team_slot=? AND p.owner_uuid=?")) {
                ps.setString(1, owner.toString()); ps.setInt(2, slot); ps.setString(3, owner.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    return new PetData(UUID.fromString(rs.getString(1)), owner, PetType.valueOf(rs.getString(2)),
                            rs.getString(3), rs.getInt(4), rs.getLong(5));
                }
            } catch (SQLException ex) { throw new CompletionException(ex); }
        }, executor);
    }

    public CompletableFuture<Boolean> setPetColor(UUID owner, UUID petId, String color) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                try (PreparedStatement check = connection.prepareStatement("SELECT 1 FROM pets WHERE id=? AND owner_uuid=?")) {
                    check.setString(1, petId.toString()); check.setString(2, owner.toString());
                    try (ResultSet rs = check.executeQuery()) { if (!rs.next()) return false; }
                }
                String sql = mysql
                    ? "INSERT INTO pet_cosmetics(pet_id,owner_uuid,name_color) VALUES(?,?,?) ON DUPLICATE KEY UPDATE name_color=VALUES(name_color)"
                    : "INSERT INTO pet_cosmetics(pet_id,owner_uuid,name_color) VALUES(?,?,?) ON CONFLICT(pet_id) DO UPDATE SET owner_uuid=excluded.owner_uuid,name_color=excluded.name_color";
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, petId.toString()); ps.setString(2, owner.toString()); ps.setString(3, color); ps.executeUpdate();
                }
                return true;
            } catch (SQLException ex) { throw new CompletionException(ex); }
        }, executor);
    }

    public CompletableFuture<String> getPetColor(UUID owner, UUID petId) {
        return CompletableFuture.supplyAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT name_color FROM pet_cosmetics WHERE pet_id=? AND owner_uuid=?")) {
                ps.setString(1, petId.toString()); ps.setString(2, owner.toString());
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : "GOLD"; }
            } catch (SQLException ex) { throw new CompletionException(ex); }
        }, executor);
    }

    public CompletableFuture<Boolean> setTeamSlot(UUID owner, int slot, UUID petId) {
        if (slot < 1 || slot > 3) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean oldAutoCommit = true;
            try {
                oldAutoCommit = connection.getAutoCommit(); connection.setAutoCommit(false);
                try (PreparedStatement check = connection.prepareStatement("SELECT 1 FROM pets WHERE id=? AND owner_uuid=?")) {
                    check.setString(1, petId.toString()); check.setString(2, owner.toString());
                    try (ResultSet rs = check.executeQuery()) { if (!rs.next()) { connection.rollback(); connection.setAutoCommit(oldAutoCommit); return false; } }
                }
                try (PreparedStatement clear = connection.prepareStatement("DELETE FROM pet_teams WHERE owner_uuid=? AND (team_slot=? OR pet_id=?)")) {
                    clear.setString(1, owner.toString()); clear.setInt(2, slot); clear.setString(3, petId.toString()); clear.executeUpdate();
                }
                try (PreparedStatement insert = connection.prepareStatement("INSERT INTO pet_teams(owner_uuid,team_slot,pet_id) VALUES(?,?,?)")) {
                    insert.setString(1, owner.toString()); insert.setInt(2, slot); insert.setString(3, petId.toString()); insert.executeUpdate();
                }
                connection.commit(); connection.setAutoCommit(oldAutoCommit); return true;
            } catch (SQLException ex) {
                try { connection.rollback(); connection.setAutoCommit(oldAutoCommit); } catch (SQLException ignored) {}
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<List<String>> transactionHistory(UUID owner, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> rows = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement("SELECT action,amount,details,created_at FROM mythic_transactions WHERE owner_uuid=? ORDER BY id DESC LIMIT ?")) {
                ps.setString(1, owner.toString()); ps.setInt(2, Math.max(1, Math.min(20, limit)));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) rows.add(rs.getString(1) + " | " + rs.getLong(2) + " | " + rs.getString(3) + " | " + rs.getLong(4));
                }
            } catch (SQLException ex) { throw new CompletionException(ex); }
            return rows;
        }, executor);
    }

    private long coinBalanceInside(UUID owner) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT balance FROM mythic_coins WHERE owner_uuid=?")) {
            ps.setString(1, owner.toString());
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getLong(1) : 0L; }
        }
    }

    private void upsertCoinsInside(UUID owner, long balance) throws SQLException {
        String sql = mysql
            ? "INSERT INTO mythic_coins(owner_uuid,balance) VALUES(?,?) ON DUPLICATE KEY UPDATE balance=VALUES(balance)"
            : "INSERT INTO mythic_coins(owner_uuid,balance) VALUES(?,?) ON CONFLICT(owner_uuid) DO UPDATE SET balance=excluded.balance";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, owner.toString()); ps.setLong(2, balance); ps.executeUpdate();
        }
    }

    private void logTransaction(UUID owner, String action, long amount, String details) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("INSERT INTO mythic_transactions(owner_uuid,action,amount,details,created_at) VALUES(?,?,?,?,?)")) {
            ps.setString(1, owner.toString()); ps.setString(2, action); ps.setLong(3, amount);
            ps.setString(4, details == null ? "" : details.substring(0, Math.min(255, details.length())));
            ps.setLong(5, System.currentTimeMillis()); ps.executeUpdate();
        }
    }

    public void close() {
        executor.shutdown();
        try {
            if(!executor.awaitTermination(5,TimeUnit.SECONDS))executor.shutdownNow();
            if(connection!=null&&!connection.isClosed())connection.close();
        } catch(Exception ex){plugin.getLogger().log(Level.WARNING,"Database shutdown issue",ex);}
    }
}
