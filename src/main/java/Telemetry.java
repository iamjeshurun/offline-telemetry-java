import java.net.URI;

public class Telemetry {
    public static void main(String[] args) throws Exception {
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
        throw new IllegalArgumentException("capture DB DEVICE VALUE | sync DB URL | serve DB PORT [--drop-first]");
    }
}
