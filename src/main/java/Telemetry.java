public class Telemetry {
    public static void main(String[] args) throws Exception {
        try (var journal = new Journal(args[1])) {
            if (!args[0].equals("capture") || args.length != 4)
                throw new IllegalArgumentException("capture DB DEVICE VALUE");
            journal.capture(args[2], Long.parseLong(args[3]));
        }
    }
}
