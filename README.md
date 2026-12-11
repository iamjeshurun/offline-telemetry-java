# Offline clinical telemetry

A device can capture a reading while disconnected. A receiver can also commit a reading just before its acknowledgement gets lost. This Java 21 and SQLite demo keeps synthetic readings through process restarts and lets a device retry delivery safely.

## Design decision

Each capture assigns a stable event identity and a per-device sequence in the durable journal. The receiver uses device and event identity to deduplicate and preserves the first ingestion timestamp. Acknowledgement follows the receiver's commit. The receiver uses sequence order to report gaps, because a device clock can move backwards.

The rejected alternative is to infer delivery from timestamps and assign a new ID on each retry. Timestamp ordering would be unreliable under clock drift, and a new ID would turn a lost acknowledgement into a second logical reading.

When the journal is full, `keep-oldest` drops the incoming reading and `keep-newest` can evict the oldest pending reading. Both can reuse a slot held by an acknowledged reading. The gap command uses a sender watermark, so a gap may still close if the reading is in flight.

## Verified results

- The restart fixture preserved two distinct readings and their sequence order.
- In the lost-acknowledgement fixture, the CLI moved from three pending and zero acknowledged to zero pending and three acknowledged. Replaying delivery preserved the receiver rows and first ingestion timestamps.
- `make m4` exercised the two-reading retention cap, skewed clocks, two simultaneous reconnects, and gap reporting. A separate SQLite page-limit fixture verified recovery from a disk-full write without a partial journal or cursor update. [Status and CI evidence](STATUS.md)

## Run

Use Docker from the repository root, or use Java 21, Maven, Python 3, and Make on Linux.

```sh
docker build --tag telemetry-functional .
docker run --rm --volume "$PWD:/work" telemetry-functional make m1 m2 m3 m4
```

| Target | Functional check |
|---|---|
| `make m1` | Journal durability and sequence order |
| `make m2` | Idempotent receiver and retained first-ingestion timestamps |
| `make m3` | Lost acknowledgement and reconnect recovery |
| `make m4` | Retention, clock drift, simultaneous reconnects, gap detection, and disk-full recovery |

## Scope and remaining work

The demo uses synthetic readings and a loopback receiver. Production deployment, device certification, authentication, and integration with real devices are outside the current scope. The retention limit counts rows. It does not impose a physical byte quota on the SQLite file.
