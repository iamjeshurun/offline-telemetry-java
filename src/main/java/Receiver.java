import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.sql.*;
import java.time.Instant;

final class Receiver {
    static void serve(String file, int port, boolean dropFirst) throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + file); var s = db.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS readings(
                  device TEXT NOT NULL, event TEXT NOT NULL, sequence INTEGER NOT NULL,
                  captured TEXT NOT NULL, value INTEGER NOT NULL, ingested TEXT NOT NULL,
                  PRIMARY KEY(device,event), UNIQUE(device,sequence))
                """);
        }
        var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        var drop = new java.util.concurrent.atomic.AtomicBoolean(dropFirst);
        server.createContext("/reading", request -> {
            try (request; var data = new DataInputStream(request.getRequestBody())) {
                if (!request.getRequestMethod().equals("POST")) {
                    request.sendResponseHeaders(405,-1);
                    return;
                }
                Reading reading = Reading.read(data);
                int status = store(file, reading);
                if (status == 201 && drop.getAndSet(false)) return;
                request.sendResponseHeaders(status,-1);
            }
        });
        server.start();
        System.out.println(server.getAddress().getPort());
    }

    // THROUGH is a sender-provided watermark. Before sync completes, gaps can be in flight.
    static void gaps(String file, String device, long through) throws SQLException {
        if (through < 0 || through == Long.MAX_VALUE) throw new IllegalArgumentException("invalid watermark");
        var ranges = new java.util.StringJoiner(",", "[", "]");
        long next = 1;
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + file);
             var query = db.prepareStatement("SELECT sequence FROM readings WHERE device=? AND sequence<=? ORDER BY sequence")) {
            query.setString(1, device);
            query.setLong(2, through);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    long seen = rows.getLong(1);
                    if (seen > next) ranges.add("[" + next + "," + (seen-1) + "]");
                    next = seen+1;
                }
            }
        }
        if (next <= through) ranges.add("[" + next + "," + through + "]");
        System.out.println(ranges);
    }

    private static int store(String file, Reading r) {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + file);
             var insert = db.prepareStatement("""
                 INSERT INTO readings VALUES (?,?,?,?,?,?) ON CONFLICT DO NOTHING
                 """)) {
            insert.setString(1,r.device());
            insert.setString(2,r.event());
            insert.setLong(3,r.sequence());
            insert.setString(4,r.captured());
            insert.setLong(5,r.value());
            insert.setString(6,Instant.now().toString());
            if (insert.executeUpdate() == 1) return 201;
            try (var lookup = db.prepareStatement("SELECT sequence,captured,value FROM readings WHERE device=? AND event=?")) {
                lookup.setString(1,r.device());
                lookup.setString(2,r.event());
                try (var row = lookup.executeQuery()) {
                    return row.next() && row.getLong(1)==r.sequence() && row.getString(2).equals(r.captured())
                            && row.getLong(3)==r.value() ? 200 : 409;
                }
            }
        } catch (SQLException error) {
            return 503;
        }
    }
}
