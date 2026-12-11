import java.nio.file.Files;
import java.sql.SQLException;

public class DiskFullCheck {
    public static void main(String[] args) throws Exception {
        var file = Files.createTempFile("telemetry-full", ".sqlite");
        try (var journal = new Journal(file.toString()); var statement = journal.db.createStatement()) {
            journal.capture("fixed-device", 10);
            statement.execute("CREATE TABLE padding(payload BLOB)");
            int pages;
            try (var size = statement.executeQuery("PRAGMA page_count")) {
                size.next();
                pages = size.getInt(1);
            }
            statement.execute("PRAGMA max_page_count=" + pages);
            statement.execute("""
                CREATE TRIGGER exhaust_disk AFTER INSERT ON queue
                BEGIN
                  INSERT INTO padding VALUES (zeroblob(1048576));
                END
                """);
            try {
                journal.capture("fixed-device", 20);
                throw new AssertionError("expected configured SQLite disk-full error");
            } catch (SQLException error) {
                if (error.getErrorCode() != 13) throw error;
            }
            statement.execute("DROP TRIGGER exhaust_disk");
            journal.capture("fixed-device", 30);
            try (var rows = statement.executeQuery("SELECT sequence,value FROM queue ORDER BY sequence")) {
                if (!rows.next() || rows.getLong(1) != 1 || rows.getLong(2) != 10
                        || !rows.next() || rows.getLong(1) != 2 || rows.getLong(2) != 30 || rows.next())
                    throw new AssertionError("disk-full write changed the queue or cursor");
            }
        } finally {
            Files.deleteIfExists(file);
        }
        System.out.println("SQLite page-limit fixture preserved the journal and sequence cursor");
    }
}
