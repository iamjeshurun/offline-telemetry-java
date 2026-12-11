import java.sql.*;
import java.time.Instant;
import java.util.UUID;

final class Journal implements AutoCloseable {
    final Connection db;
    Journal(String file) throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (var s = db.createStatement()) {
            s.execute("PRAGMA busy_timeout=5000");
            s.execute("CREATE TABLE IF NOT EXISTS device_sequence(device TEXT PRIMARY KEY, last INTEGER NOT NULL)");
            s.execute("""
                CREATE TABLE IF NOT EXISTS queue(
                  sequence INTEGER NOT NULL, device TEXT NOT NULL,
                  event TEXT NOT NULL UNIQUE, captured TEXT NOT NULL, value INTEGER NOT NULL,
                  acknowledged INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(device,sequence))
                """);
        }
    }

    void capture(String device, long value) throws SQLException {
        record(device, value, Instant.now(), Integer.MAX_VALUE, "keep-oldest");
    }

    boolean record(String device, long value, Instant captured, int slots, String policy) throws SQLException {
        if (device.isBlank() || slots < 1 || !java.util.Set.of("keep-oldest", "keep-newest").contains(policy))
            throw new IllegalArgumentException("invalid device, capacity or policy");
        try (var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            try {
                long sequence;
                try (var next = db.prepareStatement("""
                    INSERT INTO device_sequence(device,last)
                    SELECT ?,coalesce(max(sequence),0)+1 FROM queue WHERE device=?
                    ON CONFLICT(device) DO UPDATE SET last=max(device_sequence.last+1,excluded.last)
                    RETURNING last
                    """)) {
                    next.setString(1, device);
                    next.setString(2, device);
                    try (var row = next.executeQuery()) {
                        row.next();
                        sequence = row.getLong(1);
                    }
                }
                long count;
                try (var size = db.prepareStatement("SELECT count(*) FROM queue WHERE device=?")) {
                    size.setString(1, device);
                    try (var row = size.executeQuery()) { row.next(); count = row.getLong(1); }
                }
                if (count > slots) throw new IllegalArgumentException("capacity below existing journal size");
                boolean retained = true;
                if (count == slots) {
                    try (var remove = db.prepareStatement("""
                        DELETE FROM queue WHERE device=? AND sequence = (
                          SELECT sequence FROM queue WHERE device=? AND (acknowledged=1 OR ?='keep-newest')
                          ORDER BY acknowledged DESC,sequence LIMIT 1)
                        """)) {
                        remove.setString(1, device);
                        remove.setString(2, device);
                        remove.setString(3, policy);
                        retained = remove.executeUpdate() == 1;
                    }
                }
                if (retained) {
                    try (var insert = db.prepareStatement("INSERT INTO queue(device,event,captured,value,sequence) VALUES (?,?,?,?,?)")) {
                        insert.setString(1, device);
                        insert.setString(2, UUID.randomUUID().toString());
                        insert.setString(3, captured.toString());
                        insert.setLong(4, value);
                        insert.setLong(5, sequence);
                        insert.executeUpdate();
                    }
                }
                tx.execute("COMMIT");
                return retained;
            } catch (RuntimeException | SQLException e) {
                try { tx.execute("ROLLBACK"); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        }
    }

    public void close() throws SQLException { db.close(); }
}
