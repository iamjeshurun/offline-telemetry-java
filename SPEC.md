# Offline clinical telemetry

## Pitch

Persist synthetic device readings offline, replay them on reconnect and prove that replay has one ingestion effect per device and event identity.

## Fixed stack

Java 21 on Linux, SQLite through JDBC, Java HTTP client/server and a scriptable CLI. Use AWS only for later deployment.

## Data model

Device journal stores device ID, event UUID, per-device sequence, captured time, payload and acknowledgment state. Server stores immutable readings keyed by device and event, plus their first ingestion timestamp. New captures allocate sequence and persist the event in one transaction. A server acknowledgment follows the database commit.

## M1

Persist device state across process restarts. Done when `make m1` passes.

## M2

Send retained readings to the receiver. Deduplicate repeated delivery and reject conflicting identities. Done when `make m2` passes.

## M3

Expose a JSON status command and demonstrate shutdown, offline capture, reconnect, and retry after a lost acknowledgment. Done when `make m3` passes.

## M4

Exercise disk limits, clock drift and simultaneous reconnects. Compare retention policies and flag delivery holes. Done when `make m4` passes. Deferred beyond the current request.

## Out of scope

Real patient data, device certification and production deployment.

## Interview story

Use stable event identity for retries, durable per-device sequences to expose gaps, and server ingestion time to distinguish arrival order from a drifting clock.
