"""python3 -m unittest discover tools"""
import os
import struct
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import btsnoop_nav as nav  # noqa: E402

TS = nav.EPOCH_DELTA_US + 1796449200 * 1_000_000  # 5 Dec 2026


def record(payload, sent=True, ts=TS):
    return struct.pack(">IIIIq", len(payload), len(payload), 0 if sent else 1, 0, ts) + payload


def acl(conn, att, boundary=0x2):
    l2 = struct.pack("<HH", len(att), nav.ATT_CID) + att
    return bytes([nav.H4_ACL]) + struct.pack("<HH", conn | (boundary << 12), len(l2)) + l2


def log(*recs):
    return nav.HEADER + struct.pack(">II", 1, 1002) + b"".join(recs)


# What byteArrayForIceBikeNavigation builds for: 350 m to the turn, 12 min and 4,200 m left, pictogram 8, running.
NAV_N = bytes.fromhex("5A4E 015E 000C 001068 08 01 00 00 00 00 00000000 FF".replace(" ", ""))
NAV_O = b"\x5b\x4f" + b"Turn left".ljust(17, b"\0") + b"\xff"


class BtsnoopNavTest(unittest.TestCase):
    def test_navigation_frames_are_decoded(self):
        self.assertEqual(len(NAV_N), 20)
        self.assertEqual(nav.decode(NAV_N), "NAV turn in 350 m, 12 min and 4200 m left, pictogram 8, 1 text line(s), flag 0x00")
        self.assertEqual(nav.decode(NAV_O), "NAV text 'Turn left'")
        self.assertIsNone(nav.decode(b"\x5a\x10" + bytes(18)))

    def test_writes_and_notifications_come_out_in_order(self):
        data = log(record(acl(0x40, b"\x52\x12\x00" + NAV_N)),
                   record(acl(0x40, b"\x12\x12\x00" + NAV_O)),
                   record(acl(0x40, b"\x1b\x0f\x00" + b"\x5a\x10" + bytes(18)), sent=False),
                   record(acl(0x40, b"\x0a\x03\x00")))  # a read request: not listed
        got = list(nav.att_packets(data))
        self.assertEqual([(s, op, h) for _, s, _, op, h, _ in got], [(True, 0x52, 0x12), (True, 0x12, 0x12), (False, 0x1B, 0x0F)])
        self.assertEqual(got[0][5], NAV_N)

    def test_fragments_are_joined(self):
        whole = acl(0x40, b"\x52\x12\x00" + NAV_N)
        first, rest = whole[:5 + 10], whole[5 + 10:]
        first = first[:3] + struct.pack("<H", 10) + first[5:]
        cont = bytes([nav.H4_ACL]) + struct.pack("<HH", 0x40 | (0x1 << 12), len(rest)) + rest
        got = list(nav.att_packets(log(record(first), record(cont))))
        self.assertEqual(len(got), 1)
        self.assertEqual(got[0][5], NAV_N)

    def test_both_logs_are_read_from_a_bug_report_oldest_first(self):
        with tempfile.TemporaryDirectory() as d:
            z = os.path.join(d, "bugreport.zip")
            with zipfile.ZipFile(z, "w") as f:
                f.writestr("FS/data/log/bt/btsnoop_hci.log", log(record(acl(0x40, b"\x52\x12\x00" + NAV_O))))
                f.writestr("FS/data/log/bt/btsnoop_hci.log.last", log(record(acl(0x40, b"\x52\x12\x00" + NAV_N))))
                f.writestr("FS/vendor/etc/vintf/manifest/bluetooth_hci.xml", b"<manifest/>")
            got = [p[5] for raw in nav.read_logs(z) for p in nav.att_packets(raw)]
            self.assertEqual(got, [NAV_N, NAV_O])

    def test_arrival_status_is_decoded(self):
        reached = b"\x5b\x63" + b"REACHED".ljust(17, b"\0") + b"\xff"
        self.assertEqual(nav.decode(reached), "NAV status 'REACHED'")


if __name__ == "__main__":
    unittest.main()
