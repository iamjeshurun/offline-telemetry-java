import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.ArrayList;

final class Delivery {
    static void sync(Journal journal, URI receiver) throws Exception {
        var pending = new ArrayList<Reading>();
        try (var stmt = journal.db.createStatement();
             var rows = stmt.executeQuery("SELECT device,event,sequence,captured,value FROM queue WHERE acknowledged=0 ORDER BY device,sequence")) {
            while (rows.next()) pending.add(new Reading(rows.getString(1),rows.getString(2),rows.getLong(3),rows.getString(4),rows.getLong(5)));
        }
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        for (Reading reading : pending) {
            var request = HttpRequest.newBuilder(receiver.resolve("/reading")).timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.ofByteArray(reading.encode())).build();
            int status = client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status!=200 && status!=201) throw new IllegalStateException("receiver rejected reading: " + status);
            try (var update = journal.db.prepareStatement("UPDATE queue SET acknowledged=1 WHERE event=?")) {
                update.setString(1,reading.event());
                update.executeUpdate();
            }
        }
    }
}
