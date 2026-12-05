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
        Thread t = new Thread(r, "MythicPets-Database");
        t.setDaemon(true);
        return t;
    });
    private Connection connection;

    public PetRepository(MythicPets plugin) { this.plugin = plugin; }

    public void open() {
        try {
            File folder = plugin.getDataFolder();
            if (!folder.exists() && !folder.mkdirs()) throw new SQLException("Could not create plugin data folder");
            File db = new File(folder, plugin.getConfig().getString("database.sqlite-file", "pets.db"));
            connection = DriverManager.getConnection("jdbc:sqlite:" + db.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS pets (id TEXT PRIMARY KEY, owner_uuid TEXT NOT NULL, pet_type TEXT NOT NULL, pet_name TEXT NOT NULL, level INTEGER NOT NULL, xp INTEGER NOT NULL, created_at INTEGER NOT NULL)");
                st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_pets_owner ON pets(owner_uuid)");
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not open MythicPets database", ex);
            throw new IllegalStateException(ex);
        }
    }

    public CompletableFuture<List<PetData>> load(UUID owner) {
        return CompletableFuture.supplyAsync(() -> {
            List<PetData> pets = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement("SELECT id, pet_type, pet_name, level, xp FROM pets WHERE owner_uuid=? ORDER BY created_at")) {
                ps.setString(1, owner.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) pets.add(new PetData(UUID.fromString(rs.getString(1)), owner,
                            PetType.valueOf(rs.getString(2)), rs.getString(3), rs.getInt(4), rs.getLong(5)));
                }
            } catch (SQLException ex) {
                throw new CompletionException(ex);
            }
            return pets;
        }, executor);
    }

    public CompletableFuture<Void> save(PetData pet) {
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO pets(id,owner_uuid,pet_type,pet_name,level,xp,created_at) VALUES(?,?,?,?,?,?,?) " +
                    "ON CONFLICT(id) DO UPDATE SET pet_name=excluded.pet_name, level=excluded.level, xp=excluded.xp";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, pet.id().toString());
                ps.setString(2, pet.owner().toString());
                ps.setString(3, pet.type().name());
                ps.setString(4, pet.name());
                ps.setInt(5, pet.level());
                ps.setLong(6, pet.xp());
                ps.setLong(7, System.currentTimeMillis());
                ps.executeUpdate();
            } catch (SQLException ex) {
                throw new CompletionException(ex);
            }
        }, executor);
    }

    public CompletableFuture<PetData> create(UUID owner, PetType type) {
        PetData pet = new PetData(UUID.randomUUID(), owner, type, type.displayName(), 1, 0);
        return save(pet).thenApply(v -> pet);
    }

    public CompletableFuture<Boolean> owns(UUID owner, PetType type) {
        return load(owner).thenApply(list -> list.stream().anyMatch(p -> p.type() == type));
    }

    public CompletableFuture<Void> delete(UUID petId, UUID owner) {
        return CompletableFuture.runAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pets WHERE id=? AND owner_uuid=?")) {
                ps.setString(1, petId.toString());
                ps.setString(2, owner.toString());
                ps.executeUpdate();
            } catch (SQLException ex) { throw new CompletionException(ex); }
        }, executor);
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Database shutdown issue", ex);
        }
    }
}
