import json
import sqlite3
import subprocess
import tempfile
from pathlib import Path

JAVA = ["java", "-cp", "target/classes:target/dependency/*", "Telemetry"]


def cli(*args, **kwargs):
    return subprocess.run([*JAVA, *map(str, args)], **kwargs)


def main(drop=False):
    with tempfile.TemporaryDirectory() as temp:
        device = Path(temp) / "device.db"
        receiver = Path(temp) / "receiver.db"
        for value in (10, 11):
            cli("capture", device, "a", value, check=True)
        cli("capture", device, "b", 20, check=True)
        server = subprocess.Popen([*JAVA, "serve", str(receiver), "0", *(["--drop-first"] if drop else [])], stdout=subprocess.PIPE, text=True)
        try:
            url = "http://localhost:" + server.stdout.readline().strip()
            if drop:
                assert cli("sync", device, url, capture_output=True).returncode != 0
                with sqlite3.connect(device) as db:
                    assert db.execute("SELECT sum(acknowledged) FROM queue").fetchone() == (0,)
                with sqlite3.connect(receiver) as db:
                    assert db.execute("SELECT count(*) FROM readings").fetchone() == (1,)
            if drop:
                assert json.loads(cli("status", device, capture_output=True, check=True).stdout) == {"pending":3,"acknowledged":0}
            cli("sync", device, url, check=True)
            if drop:
                assert json.loads(cli("status", device, capture_output=True, check=True).stdout) == {"pending":0,"acknowledged":3}
            with sqlite3.connect(receiver) as db:
                receipts = db.execute("SELECT device,sequence,value,ingested FROM readings ORDER BY device,sequence").fetchall()
                assert [r[:3] for r in receipts] == [("a",1,10),("a",2,11),("b",1,20)]
            with sqlite3.connect(device) as db:
                db.execute("UPDATE queue SET acknowledged=0")
            cli("sync", device, url, check=True)
            with sqlite3.connect(receiver) as db:
                assert db.execute("SELECT device,sequence,value,ingested FROM readings ORDER BY device,sequence").fetchall() == receipts
        finally:
            server.terminate()
            server.wait(timeout=10)
    print("M2 passed: independently numbered devices, repeat delivery preserved the first receipt")


if __name__ == "__main__":
    import sys
    main(drop="--drop-first" in sys.argv)
