#!/usr/bin/env python3
"""Read Jupiter IQ ride data on this laptop, as an MCP server or a localhost HTTP API.

The app keeps everything in its own SQLite database on the phone. This server copies that database
over adb (USB or wireless debugging) into outputs/phone/ and answers questions from the copy, so it
works while the phone is away and never writes to the phone's data. It can also load the JSON export the
app shares (Settings > Export), for when adb is not available.

    python3 tools/ride_data_server.py              MCP server on stdin/stdout (Claude Code, Claude Desktop)
    python3 tools/ride_data_server.py --http 8765  JSON API on http://127.0.0.1:8765
    python3 tools/ride_data_server.py sync         copy the phone's database now and exit
    python3 tools/ride_data_server.py import [f]   load an app export (default: newest in ~/Downloads) and exit

Standard library only. JIQ_DB points at a different database file; JIQ_ADB_SERIAL picks a phone.
"""
import glob
import hashlib
import json
import math
import os
import shutil
import sqlite3
import subprocess
import sys
import tempfile
import time
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE_DB = os.path.join(ROOT, "outputs", "phone", "jupiter-iq-latest.db")
CACHE_SOURCE = CACHE_DB + ".source"
EXPORT_GLOB = os.path.expanduser("~/Downloads/jupiter-iq-export-*.json")
BACKUP_GLOB = os.path.join(ROOT, "outputs", "backups", "jupiter-iq-*.db")
PACKAGE = "com.jupiteriq.app"
PHONE_TMP = "/data/local/tmp/jupiter-iq-mcp"
VERSION = "1.0.0"
MAX_SQL_ROWS = 2000


# ---------------------------------------------------------------- database access

def database_path():
    """The database answers come from: JIQ_DB, else the last phone copy, else the newest install backup."""
    if os.environ.get("JIQ_DB"):
        return os.environ["JIQ_DB"]
    if os.path.exists(CACHE_DB):
        return CACHE_DB
    backups = sorted(glob.glob(BACKUP_GLOB), key=os.path.getmtime)
    if backups:
        return backups[-1]
    raise LookupError("No ride database on this laptop yet. Connect the phone and run sync_from_phone.")


def connect():
    db = sqlite3.connect(f"file:{database_path()}?mode=ro", uri=True)
    db.row_factory = sqlite3.Row
    db.execute("PRAGMA query_only = ON")
    return db


def local_time(ms):
    return datetime.fromtimestamp(ms / 1000).isoformat(timespec="seconds") if ms else None


def kmh(mps):
    return round(mps * 3.6, 1) if mps is not None else None


def minutes(ms):
    return round(ms / 60000, 1) if ms is not None else None


def haversine_km(lat1, lon1, lat2, lon2):
    p1, p2 = math.radians(lat1), math.radians(lat2)
    a = math.sin((p2 - p1) / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(math.radians(lon2 - lon1) / 2) ** 2
    return 2 * 6371.0088 * math.asin(math.sqrt(a))


def ride_summary(r):
    return {
        "id": r["id"],
        "start": local_time(r["start_ms"]),
        "end": local_time(r["end_ms"]),
        "status": r["status"],
        "gps_distance_km": round(r["distance_m"] / 1000, 2),
        "scooter_distance_km": r["native_distance_km"],
        "scooter_distance_status": r["native_distance_status"],
        "odometer_start_km": r["native_start_odometer_km"],
        "odometer_end_km": r["native_end_odometer_km"],
        "duration_min": minutes(r["duration_ms"]),
        "moving_min": minutes(r["moving_duration_ms"]),
        "stationary_min": minutes(r["stationary_duration_ms"]),
        "gps_unavailable_min": minutes(r["gps_unavailable_duration_ms"]),
        "max_speed_kmh": kmh(r["max_speed_mps"]),
        "avg_speed_kmh": kmh(r["avg_speed_mps"]),
        "end_reason": r["termination_reason"],
        "end_confidence": r["termination_confidence"],
        "gps_coverage_pct": round(r["gps_coverage_percentage"], 1) if r["gps_coverage_percentage"] is not None else None,
        "data_quality": r["data_quality_status"],
        "rejected_gps_points": r["rejected_points"],
        "marked_walk": bool(r["walk"]) if "walk" in r.keys() else False,
    }


def get_ride_row(db, ride_id):
    r = db.execute("SELECT * FROM rides WHERE id = ?", (ride_id,)).fetchone()
    if r is None:
        raise LookupError(f"There is no ride {ride_id}.")
    return r


def ride_window(r):
    return r["start_ms"], r["end_ms"] or int(time.time() * 1000)


# Scooter frames as decoded by NativeTelemetry.java.
def odometer_km(hex_frame):
    return int(hex_frame[8:12], 16) / 10 if len(hex_frame) >= 12 else None


def frame_byte(hex_frame, i):
    return int(hex_frame[2 * i:2 * i + 2], 16) if len(hex_frame) >= 2 * i + 2 else None


# ---------------------------------------------------------------- tools

def data_status():
    path = database_path()
    with connect() as db:
        counts = {t: db.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0]
                  for t in ("rides", "location_points", "telemetry", "diagnostic_events", "fuel_records")}
        latest = db.execute("SELECT * FROM rides ORDER BY id DESC LIMIT 1").fetchone()
        schema = db.execute("PRAGMA user_version").fetchone()[0]
    return {
        "database": os.path.relpath(path, ROOT),
        "source": cache_source() if path == CACHE_DB else ("JIQ_DB" if os.environ.get("JIQ_DB") else "install backup"),
        "copied_at": local_time(os.path.getmtime(path) * 1000),
        "schema_version": schema,
        "row_counts": counts,
        "latest_ride": ride_summary(latest) if latest else None,
        "note": "Answers come from this copy. Run sync_from_phone (or import_export) for rides recorded since.",
    }


def cache_source():
    try:
        with open(CACHE_SOURCE) as f:
            return f.read().strip()
    except OSError:
        return "phone copy"


def replace_cache(new_db, source):
    os.makedirs(os.path.dirname(CACHE_DB), exist_ok=True)
    shutil.copyfile(new_db, CACHE_DB + ".tmp")
    os.replace(CACHE_DB + ".tmp", CACHE_DB)
    with open(CACHE_SOURCE, "w") as f:
        f.write(source + "\n")


def list_rides(limit=20, since=None):
    sql, args = "SELECT * FROM rides", []
    if since:
        sql += " WHERE start_ms >= ?"
        args.append(int(datetime.fromisoformat(since).timestamp() * 1000))
    sql += " ORDER BY start_ms DESC LIMIT ?"
    args.append(int(limit))
    with connect() as db:
        return [ride_summary(r) for r in db.execute(sql, args)]


def get_ride(ride_id, diagnostics_limit=60):
    with connect() as db:
        r = get_ride_row(db, ride_id)
        start, end = ride_window(r)
        result = ride_summary(r)
        result["gps_points"] = db.execute("SELECT COUNT(*) FROM location_points WHERE ride_id = ?", (ride_id,)).fetchone()[0]

        frames = db.execute("SELECT timestamp_ms, hex, candidate_speed_kmh FROM telemetry "
                            "WHERE frame_type = '5A10' AND timestamp_ms BETWEEN ? AND ? ORDER BY timestamp_ms",
                            (start, end)).fetchall()
        speeds = [f["candidate_speed_kmh"] for f in frames if f["candidate_speed_kmh"] is not None]
        result["scooter"] = {
            "speed_frames": len(frames),
            "first_frame": local_time(frames[0]["timestamp_ms"]) if frames else None,
            "last_frame": local_time(frames[-1]["timestamp_ms"]) if frames else None,
            "max_speedometer_kmh": max(speeds) if speeds else None,
            "moving_share_pct": round(100 * sum(s > 0 for s in speeds) / len(speeds), 1) if speeds else None,
            "odometer_first_km": odometer_km(frames[0]["hex"]) if frames else None,
            "odometer_last_km": odometer_km(frames[-1]["hex"]) if frames else None,
        }
        status = db.execute("SELECT hex FROM telemetry WHERE frame_type = '5A19' AND timestamp_ms BETWEEN ? AND ? "
                            "ORDER BY timestamp_ms DESC LIMIT 1", (start, end)).fetchone()
        if status:
            result["scooter"]["fuel_economy_kmpl"] = frame_byte(status["hex"], 8)
            result["scooter"]["range_km"] = frame_byte(status["hex"], 12)

        events = db.execute("SELECT timestamp_ms, event_type, detail FROM diagnostic_events WHERE ride_id = ? "
                            "AND event_type NOT IN ('BLE_PACKET_MILESTONE', 'HEALTH') ORDER BY timestamp_ms LIMIT ?",
                            (ride_id, int(diagnostics_limit))).fetchall()
        result["events"] = [{"time": local_time(e["timestamp_ms"]), "type": e["event_type"], "detail": e["detail"]}
                            for e in events]
    return result


def get_ride_track(ride_id, max_points=500, format="json"):
    with connect() as db:
        r = get_ride_row(db, ride_id)
        pts = db.execute("SELECT timestamp_ms, latitude, longitude, accuracy_m, speed_mps, altitude_m "
                         "FROM location_points WHERE ride_id = ? ORDER BY timestamp_ms", (ride_id,)).fetchall()
    step = max(1, math.ceil(len(pts) / max(2, int(max_points))))
    kept = pts[::step]
    if pts and kept[-1] is not pts[-1]:
        kept.append(pts[-1])

    if format == "gpx":
        body = "".join(
            f'<trkpt lat="{p["latitude"]:.6f}" lon="{p["longitude"]:.6f}">'
            + (f'<ele>{p["altitude_m"]:.1f}</ele>' if p["altitude_m"] is not None else "")
            + f'<time>{datetime.fromtimestamp(p["timestamp_ms"] / 1000, timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")}</time></trkpt>'
            for p in kept)
        return ('<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1" creator="Jupiter IQ" '
                f'xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Ride {ride_id} {local_time(r["start_ms"])}</name>'
                f'<trkseg>{body}</trkseg></trk></gpx>')
    if format == "geojson":
        return {"type": "Feature", "properties": {"ride_id": ride_id, "start": local_time(r["start_ms"])},
                "geometry": {"type": "LineString", "coordinates": [[p["longitude"], p["latitude"]] for p in kept]}}
    return {
        "ride_id": ride_id,
        "points_recorded": len(pts),
        "points_returned": len(kept),
        "points": [{"time": local_time(p["timestamp_ms"]), "lat": round(p["latitude"], 6), "lon": round(p["longitude"], 6),
                    "accuracy_m": p["accuracy_m"], "gps_speed_kmh": kmh(p["speed_mps"])} for p in kept],
    }


def get_ride_speeds(ride_id, interval_s=30):
    """GPS and speedometer speed side by side, averaged over fixed intervals."""
    bucket_ms = max(1, int(interval_s)) * 1000
    with connect() as db:
        start, end = ride_window(get_ride_row(db, ride_id))
        gps = db.execute("SELECT timestamp_ms, speed_mps, latitude, longitude FROM location_points WHERE ride_id = ? "
                         "ORDER BY timestamp_ms", (ride_id,)).fetchall()
        scooter = db.execute("SELECT timestamp_ms, candidate_speed_kmh FROM telemetry WHERE frame_type = '5A10' "
                             "AND candidate_speed_kmh IS NOT NULL AND timestamp_ms BETWEEN ? AND ?", (start, end)).fetchall()
    buckets = {}

    def slot(ms):
        return buckets.setdefault((ms - start) // bucket_ms, {"gps": [], "scooter": [], "km": 0.0})

    prev = None
    for p in gps:
        b = slot(p["timestamp_ms"])
        if p["speed_mps"] is not None:
            b["gps"].append(p["speed_mps"] * 3.6)
        if prev:
            b["km"] += haversine_km(prev["latitude"], prev["longitude"], p["latitude"], p["longitude"])
        prev = p
    for f in scooter:
        slot(f["timestamp_ms"])["scooter"].append(f["candidate_speed_kmh"])

    def avg(v):
        return round(sum(v) / len(v), 1) if v else None

    return {
        "ride_id": ride_id,
        "interval_s": bucket_ms // 1000,
        "rows": [{"time": local_time(start + k * bucket_ms), "gps_avg_kmh": avg(b["gps"]),
                  "speedometer_avg_kmh": avg(b["scooter"]), "speedometer_max_kmh": max(b["scooter"], default=None),
                  "gps_km": round(b["km"], 3)} for k, b in sorted(buckets.items())],
    }


def get_diagnostics(ride_id=None, event_type=None, since=None, until=None, limit=200):
    sql, args = "SELECT ride_id, timestamp_ms, event_type, detail FROM diagnostic_events WHERE 1 = 1", []
    if ride_id is not None:
        sql += " AND ride_id = ?"
        args.append(int(ride_id))
    if event_type:
        sql += " AND event_type = ?"
        args.append(event_type)
    if since:
        sql += " AND timestamp_ms >= ?"
        args.append(int(datetime.fromisoformat(since).timestamp() * 1000))
    if until:
        sql += " AND timestamp_ms <= ?"
        args.append(int(datetime.fromisoformat(until).timestamp() * 1000))
    sql += " ORDER BY timestamp_ms DESC LIMIT ?"
    args.append(int(limit))
    with connect() as db:
        return [{"ride_id": e["ride_id"], "time": local_time(e["timestamp_ms"]), "type": e["event_type"],
                 "detail": e["detail"]} for e in db.execute(sql, args)][::-1]


def query_sql(sql, limit=200):
    """Read-only SQL on the copy; the connection refuses writes."""
    with connect() as db:
        cur = db.execute(sql)
        cols = [d[0] for d in cur.description or []]
        rows = cur.fetchmany(min(int(limit), MAX_SQL_ROWS))
    return {"columns": cols, "rows": [list(r) for r in rows], "row_count": len(rows)}


# ---------------------------------------------------------------- copying from the phone

def adb_path():
    found = shutil.which("adb")
    if found:
        return found
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or os.path.expanduser("~/Android/Sdk")
    path = os.path.join(sdk, "platform-tools", "adb")
    if os.path.exists(path):
        return path
    raise RuntimeError("adb was not found. Install Android Platform Tools or set ANDROID_HOME.")


def adb(serial, *args, timeout=30):
    cmd = [adb_path()] + (["-s", serial] if serial else []) + list(args)
    try:
        out = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        raise RuntimeError(f"The phone stopped answering ({' '.join(args[:2])} took over {timeout}s). "
                           "Wake the phone and check USB or wireless debugging.")
    if out.returncode != 0:
        raise RuntimeError((out.stderr or out.stdout).strip() or f"adb {' '.join(args)} failed")
    return out.stdout


def reachable_phone():
    wanted = os.environ.get("JIQ_ADB_SERIAL")
    listed = [line.split()[0] for line in adb(None, "devices").splitlines()[1:] if line.endswith("\tdevice")]
    if wanted:
        listed = [s for s in listed if s == wanted]
    # One phone can be listed twice (USB and wireless); use the first transport that answers.
    for serial in listed:
        try:
            if adb(serial, "shell", "echo ok", timeout=8).strip() == "ok":
                return serial
        except RuntimeError:
            continue
    raise RuntimeError("No phone answered over adb. Connect it by USB, or wake it and reconnect wireless debugging."
                       + (f" Listed but not answering: {', '.join(listed)}." if listed else ""))


def md5(path):
    with open(path, "rb") as f:
        return hashlib.md5(f.read()).hexdigest()


def sync_from_phone():
    serial = reachable_phone()
    work = tempfile.mkdtemp(prefix="jiq-sync-")
    try:
        files = adb(serial, "shell", f"run-as {PACKAGE} ls databases").split()
        for name in ("jupiter_iq.db", "jupiter_iq.db-wal"):
            if name not in files:
                continue
            # Copy on the phone, then pull: streaming through exec-out stalls on weak wireless links.
            remote = f"{PHONE_TMP}-{name}"
            adb(serial, "shell", f"run-as {PACKAGE} cat databases/{name} > {remote}", timeout=60)
            local = os.path.join(work, name)
            adb(serial, "pull", remote, local, timeout=300)
            remote_md5 = adb(serial, "shell", "md5sum", remote).split()[0]
            adb(serial, "shell", "rm", "-f", remote)
            if remote_md5 != md5(local):
                raise RuntimeError(f"{name} changed in transit; nothing was replaced. Try again.")
        main = os.path.join(work, "jupiter_iq.db")
        if not os.path.exists(main):
            raise RuntimeError("The app has no database on this phone yet.")
        # Fold recent writes from the write-ahead log into one self-contained file.
        with sqlite3.connect(main) as db:
            db.execute("PRAGMA wal_checkpoint(TRUNCATE)")
            check = db.execute("PRAGMA quick_check").fetchone()[0]
        if check != "ok":
            raise RuntimeError(f"The copied database failed its integrity check ({check}); the last copy was kept.")
        replace_cache(main, f"phone {serial}")
    finally:
        shutil.rmtree(work, ignore_errors=True)
    status = data_status()
    status["phone"] = serial
    return status


# ---------------------------------------------------------------- loading an app export

def import_export(path=None):
    """Rebuild the copy from the app's JSON export, which holds every table except raw packet blobs."""
    if not path:
        exports = sorted(glob.glob(EXPORT_GLOB), key=os.path.getmtime)
        if not exports:
            raise LookupError(f"No app export found matching {EXPORT_GLOB}.")
        path = exports[-1]
    path = os.path.expanduser(path)
    with open(path) as f:
        data = json.load(f)
    if data.get("format") != "jupiter-iq-export":
        raise ValueError(f"{path} is not a Jupiter IQ export.")
    work = tempfile.mkdtemp(prefix="jiq-import-")
    try:
        new_db = os.path.join(work, "export.db")
        with sqlite3.connect(new_db) as db:
            for table, rows in data.items():
                if not isinstance(rows, list) or not table.replace("_", "").isalnum():
                    continue
                cols = list(dict.fromkeys(k for row in rows for k in row)) or ["id"]
                db.execute(f"CREATE TABLE {table} ({', '.join(cols)})")
                db.executemany(f"INSERT INTO {table} VALUES ({', '.join('?' * len(cols))})",
                               ([row.get(c) for c in cols] for row in rows))
            db.execute("CREATE INDEX points_ride ON location_points(ride_id)")
            db.execute("CREATE INDEX telemetry_time ON telemetry(timestamp_ms)")
            db.execute("CREATE INDEX events_ride ON diagnostic_events(ride_id)")
            db.execute(f"PRAGMA user_version = {int(data.get('database_schema') or 0)}")
        replace_cache(new_db, f"export {os.path.basename(path)} (app {data.get('version')})")
    finally:
        shutil.rmtree(work, ignore_errors=True)
    return data_status()


# ---------------------------------------------------------------- tool catalogue

def schema(props=None, required=()):
    return {"type": "object", "properties": props or {}, "required": list(required)}


RIDE_ID = {"type": "integer", "description": "Ride id from list_rides"}
TOOLS = {
    "sync_from_phone": (sync_from_phone, "Copy the app's database from the phone over adb (USB or wireless "
                        "debugging) so later answers include the newest rides. Takes up to a minute.", schema()),
    "import_export": (import_export, "Load a JSON export shared from the app instead of using adb. Without a path "
                      "it uses the newest jupiter-iq-export-*.json in ~/Downloads.",
                      schema({"path": {"type": "string", "description": "Export file on this laptop"}})),
    "data_status": (data_status, "Which database copy answers come from, when it was copied, row counts and the "
                    "latest ride.", schema()),
    "list_rides": (list_rides, "Rides newest first: times, GPS and scooter-odometer distance, durations, speeds, "
                   "how each ride ended and data quality.",
                   schema({"limit": {"type": "integer", "default": 20},
                           "since": {"type": "string", "description": "Local date or time, e.g. 2026-12-01"}})),
    "get_ride": (get_ride, "One ride in detail: summary, scooter speedometer/odometer/economy/range from its frames, "
                 "and its diagnostic events (start, stop, link drops, GPS gaps).",
                 schema({"ride_id": RIDE_ID, "diagnostics_limit": {"type": "integer", "default": 60}}, ["ride_id"])),
    "get_ride_track": (get_ride_track, "A ride's GPS route, evenly thinned to max_points, as JSON points, GeoJSON or GPX.",
                       schema({"ride_id": RIDE_ID, "max_points": {"type": "integer", "default": 500},
                               "format": {"type": "string", "enum": ["json", "geojson", "gpx"], "default": "json"}},
                              ["ride_id"])),
    "get_ride_speeds": (get_ride_speeds, "GPS speed beside scooter speedometer speed through a ride, averaged per "
                        "interval, with GPS distance per interval.",
                        schema({"ride_id": RIDE_ID, "interval_s": {"type": "integer", "default": 30}}, ["ride_id"])),
    "get_diagnostics": (get_diagnostics, "Diagnostic events, filtered by ride, type (e.g. RIDE_STOP, BLE_LINK, "
                        "SCOOTER_OFF, GPS_GAP) or local time range.",
                        schema({"ride_id": {"type": "integer"}, "event_type": {"type": "string"},
                                "since": {"type": "string"}, "until": {"type": "string"},
                                "limit": {"type": "integer", "default": 200}})),
    "query_sql": (query_sql, "Read-only SQL on the ride database for anything the other tools miss. Tables: rides, "
                  "location_points, telemetry (scooter frames; frame_type 5A10 has candidate_speed_kmh), "
                  "diagnostic_events, fuel_records, odometer_checks, ble_* capture tables. Times are epoch ms.",
                  schema({"sql": {"type": "string"}, "limit": {"type": "integer", "default": 200}}, ["sql"])),
}


def call_tool(name, args):
    if name not in TOOLS:
        raise LookupError(f"Unknown tool {name}")
    return TOOLS[name][0](**(args or {}))


# ---------------------------------------------------------------- MCP over stdio

def serve_mcp():
    def reply(msg_id, result=None, error=None):
        msg = {"jsonrpc": "2.0", "id": msg_id}
        msg.update({"error": error} if error else {"result": result})
        sys.stdout.write(json.dumps(msg) + "\n")
        sys.stdout.flush()

    for line in sys.stdin:
        if not line.strip():
            continue
        try:
            msg = json.loads(line)
        except json.JSONDecodeError:
            reply(None, error={"code": -32700, "message": "Parse error"})
            continue
        method, msg_id, params = msg.get("method"), msg.get("id"), msg.get("params") or {}
        if msg_id is None:
            continue  # notifications need no answer
        if method == "initialize":
            reply(msg_id, {
                "protocolVersion": params.get("protocolVersion", "2025-06-18"),
                "capabilities": {"tools": {}},
                "serverInfo": {"name": "jupiter-iq", "version": VERSION},
                "instructions": "Ride data recorded by the Jupiter IQ scooter app, read from a copy of its phone "
                                "database. Call sync_from_phone first when the user mentions new rides.",
            })
        elif method == "ping":
            reply(msg_id, {})
        elif method == "tools/list":
            reply(msg_id, {"tools": [{"name": n, "description": d, "inputSchema": s} for n, (_, d, s) in TOOLS.items()]})
        elif method == "tools/call":
            try:
                result = call_tool(params.get("name"), params.get("arguments"))
                text = result if isinstance(result, str) else json.dumps(result, indent=1, default=str)
                reply(msg_id, {"content": [{"type": "text", "text": text}]})
            except Exception as e:  # tool failures go back to the model, not the protocol
                reply(msg_id, {"content": [{"type": "text", "text": f"{type(e).__name__}: {e}"}], "isError": True})
        else:
            reply(msg_id, error={"code": -32601, "message": f"Method not found: {method}"})


# ---------------------------------------------------------------- HTTP API (localhost only)

class Api(BaseHTTPRequestHandler):
    """GET /status /rides /rides/{id} /rides/{id}/track /rides/{id}/speeds /diagnostics; POST /sync /import /sql."""

    def route(self, method):
        url = urlparse(self.path)
        q = {k: v[-1] for k, v in parse_qs(url.query).items()}
        parts = [p for p in url.path.split("/") if p]
        if method == "POST":
            body = json.loads(self.rfile.read(int(self.headers.get("Content-Length") or 0)) or b"{}")
            if parts == ["sync"]:
                return sync_from_phone()
            if parts == ["import"]:
                return import_export(body.get("path"))
            if parts == ["sql"]:
                return query_sql(body["sql"], body.get("limit", 200))
        elif parts in (["status"], []):
            return data_status()
        elif parts == ["rides"]:
            return list_rides(**q)
        elif parts == ["diagnostics"]:
            return get_diagnostics(**q)
        elif len(parts) >= 2 and parts[0] == "rides" and parts[1].isdigit():
            ride = int(parts[1])
            if len(parts) == 2:
                return get_ride(ride, **q)
            if parts[2:] == ["track"]:
                return get_ride_track(ride, **q)
            if parts[2:] == ["speeds"]:
                return get_ride_speeds(ride, **q)
        raise FileNotFoundError(f"No route {method} {url.path}")

    def respond(self, method):
        try:
            result, code = self.route(method), 200
        except FileNotFoundError as e:
            result, code = {"error": str(e)}, 404
        except LookupError as e:
            result, code = {"error": str(e)}, 404
        except Exception as e:
            result, code = {"error": f"{type(e).__name__}: {e}"}, 500
        gpx = isinstance(result, str)
        data = (result if gpx else json.dumps(result, indent=1, default=str)).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/gpx+xml" if gpx else "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        self.respond("GET")

    def do_POST(self):
        self.respond("POST")

    def log_message(self, fmt, *args):
        sys.stderr.write("%s %s\n" % (self.log_date_time_string(), fmt % args))


def main(argv):
    if argv[:1] == ["sync"]:
        try:
            print(json.dumps(sync_from_phone(), indent=1, default=str))
        except (RuntimeError, LookupError) as e:
            sys.exit(f"Sync failed: {e}")
    elif argv[:1] == ["import"]:
        try:
            print(json.dumps(import_export(argv[1] if len(argv) > 1 else None), indent=1, default=str))
        except (OSError, ValueError, LookupError) as e:
            sys.exit(f"Import failed: {e}")
    elif argv[:1] == ["--http"]:
        port = int(argv[1]) if len(argv) > 1 else 8765
        print(f"Jupiter IQ ride API on http://127.0.0.1:{port} (database: {database_path()})", file=sys.stderr)
        ThreadingHTTPServer(("127.0.0.1", port), Api).serve_forever()
    else:
        serve_mcp()


if __name__ == "__main__":
    main(sys.argv[1:])
