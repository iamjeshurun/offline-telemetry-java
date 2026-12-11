import json
import sqlite3
import subprocess
import tempfile
from pathlib import Path
from test_delivery import JAVA, cli


with tempfile.TemporaryDirectory() as temp:
    root = Path(temp)
    receiver = root / "server.sqlite"
    devices = [(root / "older.sqlite", "older", "keep-oldest"),
               (root / "newer.sqlite", "newer", "keep-newest")]
    clocks = ["2099-01-01T00:00:00Z", "1990-01-01T00:00:00Z", "1980-01-01T00:00:00Z"]
    for db, name, policy in devices:
        outcomes = [cli("capture-bounded", db, name, seq, clock, 2, policy,
                        check=True, capture_output=True, text=True).stdout.strip()
                    for seq, clock in enumerate(clocks, 1)]
        assert outcomes == ["retained", "retained", "dropped" if name == "older" else "retained"]
        with sqlite3.connect(db) as conn:
            assert conn.execute("SELECT count(*) FROM queue").fetchone() == (2,)
    with subprocess.Popen([*JAVA, "serve", str(receiver), "0"], stdout=subprocess.PIPE, text=True) as server:
        try:
            url = "http://localhost:" + server.stdout.readline().strip()
            # Exactly two reconnecting devices, a functional concurrency fixture.
            clients = [subprocess.Popen([*JAVA, "sync", str(db), url]) for db, _, _ in devices]
            assert [p.wait(timeout=30) for p in clients] == [0, 0]
            with sqlite3.connect(receiver) as conn:
                rows = conn.execute("SELECT device,sequence,captured,ingested FROM readings ORDER BY device,sequence").fetchall()
            assert [row[:3] for row in rows] == [
                ("newer", 2, clocks[1]), ("newer", 3, clocks[2]),
                ("older", 1, clocks[0]), ("older", 2, clocks[1]),
            ]
            assert all(row[3] not in clocks for row in rows)
            for _, name, _ in devices:
                result = cli("gaps", receiver, name, 3, check=True, capture_output=True)
                assert json.loads(result.stdout) == ([[3, 3]] if name == "older" else [[1, 1]])
        finally:
            server.terminate()
print("M4 passed: bounded retention, clock drift, simultaneous reconnect, and sequence holes")
