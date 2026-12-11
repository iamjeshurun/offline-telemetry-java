# Milestone verification

- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m1` — passed. Two process invocations preserved two distinct queued readings and sequence order.
- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m2` — passed. Three events from two devices retained their first ingestion records across replay.
- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m1 m2 m3` — all passed. After a committed ingestion lost its acknowledgment, the CLI reported 3 pending and 0 acknowledged. A subsequent sync reported 0 pending and 3 acknowledged. Receiver rows and first ingestion timestamps stayed identical after replay. M4 deferred.
