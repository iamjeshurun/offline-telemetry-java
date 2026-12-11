import java.io.*;
import java.time.Instant;
import java.util.UUID;

record Reading(String device, String event, long sequence, String captured, long value) {
    static Reading read(DataInputStream in) throws IOException {
        Reading reading = new Reading(in.readUTF(),in.readUTF(),in.readLong(),in.readUTF(),in.readLong());
        if (reading.device().isBlank() || reading.sequence()<1) throw new IOException("invalid reading");
        try {
            UUID.fromString(reading.event());
            Instant.parse(reading.captured());
        } catch (RuntimeException error) {
            throw new IOException("invalid reading",error);
        }
        if (in.read()!=-1) throw new IOException("trailing bytes");
        return reading;
    }

    byte[] encode() throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buffer)) {
            out.writeUTF(device);
            out.writeUTF(event);
            out.writeLong(sequence);
            out.writeUTF(captured);
            out.writeLong(value);
        }
        return buffer.toByteArray();
    }
}
