"""python3 -m unittest discover tools"""
import json
import os
import sqlite3
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ride_data_server as server  # noqa: E402

START = 1796117671000  # ride 14, 1 Dec 2026 15:04:31 IST


def fixture_db(path):
    db = sqlite3.connect(path)
    db.executescript("""
        CREATE TABLE rides(id INTEGER PRIMARY KEY, start_ms INTEGER, end_ms INTEGER, distance_m REAL, duration_ms INTEGER,
          max_speed_mps REAL, avg_speed_mps REAL, status TEXT, moving_duration_ms INTEGER, stationary_duration_ms INTEGER,
          gps_unavailable_duration_ms INTEGER, termination_reason TEXT, termination_confidence TEXT,
          gps_coverage_percentage REAL, data_quality_status TEXT, rejected_points INTEGER, native_start_odometer_km REAL,
          native_end_odometer_km REAL, native_distance_km REAL, native_distance_status TEXT);
        CREATE TABLE location_points(id INTEGER PRIMARY KEY, ride_id INTEGER, timestamp_ms INTEGER, latitude REAL,
          longitude REAL, accuracy_m REAL, speed_mps REAL, altitude_m REAL);
        CREATE TABLE telemetry(id INTEGER PRIMARY KEY, ride_id INTEGER, timestamp_ms INTEGER, characteristic TEXT, hex TEXT,
          frame_type TEXT, candidate_speed_kmh INTEGER, gps_speed_kmh REAL);
        CREATE TABLE diagnostic_events(id INTEGER PRIMARY KEY, ride_id INTEGER, timestamp_ms INTEGER, event_type TEXT, detail TEXT);
        CREATE TABLE fuel_records(id INTEGER PRIMARY KEY, timestamp_ms INTEGER, litres REAL, cost REAL, odometer_km REAL, notes TEXT);
        PRAGMA user_version = 7;
    """)
    db.execute("INSERT INTO rides VALUES (14, ?, ?, 22195, 3632365, 19.35, 7.97, 'complete', 2785365, 847000, 0, "
               "'monitoring_stopped', 'manual', 100, 'good', 89, 1270.4, 1292.7, 22.3, 'complete')",
               (START, START + 3632365))
    for i in range(10):
        db.execute("INSERT INTO location_points (ride_id, timestamp_ms, latitude, longitude, accuracy_m, speed_mps) "
                   "VALUES (14, ?, ?, 77.19, 5, 10)", (START + i * 2000, 28.65 + i * 0.0002))
    # 5A10 frames: speed 36 km/h (0x24), odometer 1270.4 then 1292.7 km (0x31A0, 0x327F).
    db.execute("INSERT INTO telemetry (timestamp_ms, hex, frame_type, candidate_speed_kmh) "
               "VALUES (?, '5A10240031A000000000', '5A10', 36)", (START + 1000,))
    db.execute("INSERT INTO telemetry (timestamp_ms, hex, frame_type, candidate_speed_kmh) "
               "VALUES (?, '5A100000327F00000000', '5A10', 0)", (START + 3000000,))
    db.execute("INSERT INTO telemetry (timestamp_ms, hex, frame_type) "
               "VALUES (?, '5A19000000020000260000005B000000000000FF', '5A19')", (START + 5000,))
    db.execute("INSERT INTO diagnostic_events (ride_id, timestamp_ms, event_type, detail) VALUES (14, ?, 'RIDE_START', 'x')",
               (START,))
    db.execute("INSERT INTO diagnostic_events (ride_id, timestamp_ms, event_type, detail) VALUES (14, ?, 'HEALTH', 'noise')",
               (START + 1,))
    db.commit()
    db.close()


class RideDataServerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.dir = tempfile.TemporaryDirectory()
        cls.db = os.path.join(cls.dir.name, "fixture.db")
        fixture_db(cls.db)
        os.environ["JIQ_DB"] = cls.db

    @classmethod
    def tearDownClass(cls):
        cls.dir.cleanup()

    def test_ride_summary_converts_units(self):
        ride = server.list_rides()[0]
        self.assertEqual(22.2, ride["gps_distance_km"])
        self.assertEqual(69.7, ride["max_speed_kmh"])
        self.assertEqual(46.4, ride["moving_min"])

    def test_ride_decodes_scooter_frames_like_the_app(self):
        scooter = server.get_ride(14)["scooter"]
        self.assertEqual(36, scooter["max_speedometer_kmh"])
        self.assertEqual(1270.4, scooter["odometer_first_km"])
        self.assertEqual(1292.7, scooter["odometer_last_km"])
        self.assertEqual(38, scooter["fuel_economy_kmpl"])
        self.assertEqual(91, scooter["range_km"])

    def test_ride_events_leave_out_routine_noise(self):
        self.assertEqual(["RIDE_START"], [e["type"] for e in server.get_ride(14)["events"]])

    def test_track_is_thinned_but_keeps_both_ends(self):
        track = server.get_ride_track(14, max_points=4)
        self.assertLessEqual(track["points_returned"], 5)
        self.assertEqual(28.65, track["points"][0]["lat"])
        self.assertEqual(28.6518, track["points"][-1]["lat"])
        self.assertIn("<trkpt", server.get_ride_track(14, format="gpx"))

    def test_sql_is_read_only(self):
        self.assertEqual([[1]], server.query_sql("SELECT COUNT(*) FROM rides")["rows"])
        with self.assertRaises(sqlite3.OperationalError):
            server.query_sql("DELETE FROM rides")

    def test_missing_ride_is_reported(self):
        with self.assertRaises(LookupError):
            server.get_ride(999)

    def test_app_export_loads_as_database(self):
        db = sqlite3.connect(self.db)
        db.row_factory = sqlite3.Row
        export = {"format": "jupiter-iq-export", "version": "test", "database_schema": 7}
        for table in ("rides", "location_points", "telemetry", "diagnostic_events", "fuel_records"):
            export[table] = [dict(r) for r in db.execute(f"SELECT * FROM {table}")]
        db.close()
        path = os.path.join(self.dir.name, "jupiter-iq-export-1.json")
        with open(path, "w") as f:
            json.dump(export, f)
        cache = os.path.join(self.dir.name, "cache.db")
        saved = server.CACHE_DB, server.CACHE_SOURCE, os.environ.pop("JIQ_DB")
        server.CACHE_DB, server.CACHE_SOURCE = cache, cache + ".source"
        try:
            status = server.import_export(path)
            self.assertEqual("export jupiter-iq-export-1.json (app test)", status["source"])
            self.assertEqual(7, status["schema_version"])
            self.assertEqual(1292.7, server.get_ride(14)["scooter"]["odometer_last_km"])
        finally:
            server.CACHE_DB, server.CACHE_SOURCE, os.environ["JIQ_DB"] = saved

    def test_mcp_handshake_and_tool_call(self):
        requests = [
            {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-06-18"}},
            {"jsonrpc": "2.0", "method": "notifications/initialized"},
            {"jsonrpc": "2.0", "id": 2, "method": "tools/list"},
            {"jsonrpc": "2.0", "id": 3, "method": "tools/call", "params": {"name": "get_ride", "arguments": {"ride_id": 999}}},
        ]
        out = subprocess.run([sys.executable, server.__file__], input="\n".join(map(json.dumps, requests)) + "\n",
                             capture_output=True, text=True, timeout=30, env=dict(os.environ, JIQ_DB=self.db))
        replies = [json.loads(line) for line in out.stdout.splitlines()]
        self.assertEqual([1, 2, 3], [r["id"] for r in replies])
        self.assertEqual("2025-06-18", replies[0]["result"]["protocolVersion"])
        self.assertIn("sync_from_phone", [t["name"] for t in replies[1]["result"]["tools"]])
        self.assertTrue(replies[2]["result"]["isError"])


if __name__ == "__main__":
    unittest.main()
