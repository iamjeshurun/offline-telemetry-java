import sqlite3
import subprocess
import tempfile
from pathlib import Path


def cli(*args):
    subprocess.run(["java", "-cp", "target/classes:target/dependency/*", "Telemetry", *map(str,args)], check=True)


with tempfile.TemporaryDirectory() as temp:
    path = Path(temp) / "device.db"
    cli("capture", path, "device-a", 42)
    cli("capture", path, "device-a", 43)
    with sqlite3.connect(path) as db:
        assert db.execute("SELECT sequence,value,acknowledged FROM queue ORDER BY sequence").fetchall() == [(1,42,0),(2,43,0)]
        assert db.execute("SELECT count(DISTINCT event) FROM queue").fetchone() == (2,)
print("M1 passed: two process restarts preserved distinct queued readings and sequence order")
