import java.sql.*;
import java.time.Instant;
import java.util.UUID;

final class Journal implements AutoCloseable {
    final Connection db;
    Journal(String file) throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (var s = db.createStatement()) {
            s.execute("PRAGMA busy_timeout=5000");
            s.execute("""
                CREATE TABLE IF NOT EXISTS queue(
                  sequence INTEGER NOT NULL, device TEXT NOT NULL,
                  event TEXT NOT NULL UNIQUE, captured TEXT NOT NULL, value INTEGER NOT NULL,
                  acknowledged INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(device,sequence))
                """);
        }
    }

    void capture(String device, long value) throws SQLException {
        if (device.isBlank()) throw new IllegalArgumentException("device required");
        try (var s = db.prepareStatement("INSERT INTO queue(device,event,captured,value,sequence) SELECT ?,?,?,?,coalesce(max(sequence),0)+1 FROM queue WHERE device=?")) {
            s.setString(1, device);
            s.setString(2, UUID.randomUUID().toString());
            s.setString(3, Instant.now().toString());
            s.setLong(4, value);
            s.setString(5, device);
            s.executeUpdate();
        }
    }

    public void close() throws SQLException { db.close(); }
}
