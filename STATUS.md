# Milestone verification

- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m1` — passed. Two process invocations preserved two distinct queued readings and sequence order.
- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m2` — passed. Three events from two devices retained their first ingestion records across replay.
- `docker run --rm -v "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m1 m2 m3` — all passed. After a committed ingestion lost its acknowledgment, the CLI reported 3 pending and 0 acknowledged. A subsequent sync reported 0 pending and 3 acknowledged. Receiver rows and first ingestion timestamps stayed identical after replay. M4 deferred.

## Functional CI

GitHub Actions runs `make m1 m2 m3` in the repository's Docker test image for pull requests and pushes to main. Local verification in this session passed using `docker build --tag codex-telemetry-functional .` followed by `docker run --rm --volume "$PWD:/work" -v codex-telemetry-maven:/root/.m2 codex-telemetry-functional make m1 m2 m3`. All three milestones passed, including lost-acknowledgment recovery.

## M4 functional retention

`make m4` compares keep-oldest and keep-newest with a two-reading on-disk row budget, synthetic skewed capture timestamps, and two simultaneous reconnects. Acknowledged entries are eligible for eviction before pending entries. Sequence watermarks let the receiver report leading and trailing holes. A gap may be temporary until synchronization completes. The cap bounds retained rows per device. Physical SQLite file size and disk-full handling remain separate.
