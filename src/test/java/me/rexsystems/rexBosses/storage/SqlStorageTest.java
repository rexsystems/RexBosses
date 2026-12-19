package me.rexsystems.rexBosses.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlStorageTest {

    @TempDir
    Path folder;

    private SqlStorage storage;
    private final UUID alex = UUID.randomUUID();
    private final UUID sam = UUID.randomUUID();

    @BeforeEach
    void open() throws Exception {
        storage = SqlStorage.sqlite(folder.resolve("data.db").toString(), Logger.getLogger("test"));
        storage.init();
    }

    @AfterEach
    void close() {
        storage.close();
    }

    @Test
    void fightsAddUp() throws Exception {
        storage.recordFight(alex, "Alex", "frost_king", 120.5, true, true, 1000L);
        storage.recordFight(alex, "Alex", "frost_king", 80, true, false, 2000L);
        storage.recordFight(alex, "Alex", "golem", 10, true, false, 3000L);

        Map<String, SqlStorage.BossStats> stats = storage.loadStats(alex);
        SqlStorage.BossStats frost = stats.get("frost_king");
        assertEquals(2, frost.kills());
        assertEquals(200.5, frost.damage(), 1e-9);
        assertEquals(1, frost.topDamage());
        assertEquals(2000L, frost.lastKill());
        assertEquals(2, stats.size());
    }

    @Test
    void leaderboards() throws Exception {
        storage.recordFight(alex, "Alex", "frost_king", 100, true, true, 1L);
        storage.recordFight(sam, "Sam", "frost_king", 50, true, false, 1L);
        storage.recordFight(sam, "Sam", "golem", 500, true, true, 1L);
        storage.recordFight(sam, "Sam", "golem", 500, true, true, 2L);

        List<SqlStorage.TopEntry> frost = storage.top("frost_king", SqlStorage.Metric.DAMAGE, 10);
        assertEquals(2, frost.size());
        assertEquals("Alex", frost.get(0).name());
        assertEquals(1, frost.get(0).position());

        List<SqlStorage.TopEntry> kills = storage.top(null, SqlStorage.Metric.KILLS, 10);
        assertEquals("Sam", kills.get(0).name());
        assertEquals(3, kills.get(0).value(), 1e-9);

        List<SqlStorage.TopEntry> limited = storage.top(null, SqlStorage.Metric.KILLS, 1);
        assertEquals(1, limited.size());
    }

    @Test
    void pendingItemsCanOnlyBeTakenOnce() throws Exception {
        byte[] item = {1, 2, 3};
        long id = storage.addPending(alex, "frost_king", item, 5L);
        assertEquals(1, storage.pendingCount(alex));
        List<SqlStorage.PendingItem> pending = storage.pending(alex);
        assertArrayEquals(item, pending.get(0).item());
        assertFalse(storage.takePending(sam, id), "someone else cannot take it");
        assertTrue(storage.takePending(alex, id));
        assertFalse(storage.takePending(alex, id), "second take fails");
        assertEquals(0, storage.pendingCount(alex));
    }

    @Test
    void lastKillIsReplaced() throws Exception {
        storage.saveLastKill("golem", new SqlStorage.LastKill(1L, "Alex", "Alex", 50, 1000));
        storage.saveLastKill("golem", new SqlStorage.LastKill(2L, "Sam", "Sam", 70, 2000));
        SqlStorage.LastKill kill = storage.lastKills().get("golem");
        assertEquals("Sam", kill.killer());
        assertEquals(2L, kill.time());
    }

    @Test
    void resetStats() throws Exception {
        storage.recordFight(alex, "Alex", "golem", 1, true, false, 1L);
        storage.recordFight(sam, "Sam", "golem", 1, true, false, 1L);
        storage.recordFight(sam, "Sam", "frost_king", 1, true, false, 1L);
        assertEquals(1, storage.resetStats(sam, "golem"));
        assertEquals(1, storage.loadStats(sam).size());
        assertEquals(2, storage.resetStats(null, null));
        assertTrue(storage.loadStats(alex).isEmpty());
    }

    @Test
    void metricNames() {
        assertEquals(SqlStorage.Metric.DAMAGE, SqlStorage.Metric.parse("dmg", SqlStorage.Metric.KILLS));
        assertEquals(SqlStorage.Metric.TOP, SqlStorage.Metric.parse("mvp", SqlStorage.Metric.KILLS));
        assertEquals(SqlStorage.Metric.KILLS, SqlStorage.Metric.parse("weird", SqlStorage.Metric.KILLS));
    }
}
