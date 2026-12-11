import java.net.URI;

public class Telemetry {
    public static void main(String[] args) throws Exception {
        if (args.length == 7 && args[0].equals("capture-bounded")) {
            try (var journal = new Journal(args[1])) {
                boolean stored = journal.record(args[2], Long.parseLong(args[3]),
                    java.time.Instant.parse(args[4]), Integer.parseInt(args[5]), args[6]);
                System.out.println(stored ? "retained" : "dropped");
            }
            return;
        }
        if (args.length == 4 && args[0].equals("gaps")) {
            Receiver.gaps(args[1], args[2], Long.parseLong(args[3]));
            return;
        }
        if (args.length == 2 && args[0].equals("status")) {
            try (var journal = new Journal(args[1]); var statement = journal.db.createStatement();
                 var rows = statement.executeQuery("SELECT count(*), coalesce(sum(acknowledged),0) FROM queue")) {
                rows.next();
                long total = rows.getLong(1);
                long sent = rows.getLong(2);
                System.out.printf("{\"pending\":%d,\"acknowledged\":%d}%n", total - sent, sent);
            }
            return;
        }
        if (args.length == 3 || args.length == 4) {
            if (args[0].equals("serve")) {
                Receiver.serve(args[1], Integer.parseInt(args[2]), args.length == 4 && args[3].equals("--drop-first"));
                return;
            }
            try (var journal = new Journal(args[1])) {
                switch (args[0]) {
                    case "capture" -> journal.capture(args[2], Long.parseLong(args[3]));
                    case "sync" -> Delivery.sync(journal, URI.create(args[2]));
                    default -> throw new IllegalArgumentException("unknown command");
                }
            }
            return;
        }
        throw new IllegalArgumentException("status DB | capture DB DEVICE VALUE | capture-bounded DB DEVICE VALUE CAPTURED SLOTS POLICY | gaps RECEIVER_DB DEVICE THROUGH | sync DB URL | serve DB PORT [--drop-first]");
    }
}
