# Milestone verification

- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m1` — passed. Two process invocations preserved two distinct queued readings and sequence order.
- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m2` — passed. Three events from two devices retained their first ingestion records across replay.
