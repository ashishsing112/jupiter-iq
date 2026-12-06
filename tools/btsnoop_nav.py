#!/usr/bin/env python3
"""Pull TVS Connect's navigation messages out of an Android Bluetooth HCI snoop log.

Android records every Bluetooth packet when Developer options > "Enable Bluetooth HCI snoop log" is on.
A bug report carries that log; this tool finds it, follows the scooter's ATT traffic, and lists each
write to the scooter and notification from it. Navigation frames are decoded with the layout read from
TVS Connect's BleNavigationSendData.byteArrayForIceBikeNavigation:

    5A 4E  dist-to-turn(2) minutes-left(2) dist-left(3) pictogram text-lines nav-flag 00 00 00 00000000 FF
    5B 4F  instruction text, 17 bytes UTF-8, zero-padded, FF

    python3 tools/btsnoop_nav.py bugreport.zip         every ATT packet, navigation decoded
    python3 tools/btsnoop_nav.py btsnoop_hci.log --nav  navigation frames only
    python3 tools/btsnoop_nav.py --pull                 take a bug report from the phone over adb first

Standard library only. It reads the log; it never writes to the phone or the scooter.
"""
import argparse
import datetime
import io
import os
import struct
import subprocess
import sys
import zipfile

HEADER = b"btsnoop\0"
H4_ACL = 0x02
ATT_CID = 0x0004
ATT_OPS = {0x12: "write-req", 0x52: "write-cmd", 0x1B: "notify", 0x1D: "indicate"}
# btsnoop timestamps count microseconds from 0 AD; this is 1970-01-01 on that scale.
EPOCH_DELTA_US = 0x00DCDDB30F2F8000


def read_logs(path):
    """Raw btsnoop logs, oldest first: one .log file, or every btsnoop log inside a bug report .zip.

    Android starts a new log each time Bluetooth restarts and keeps the previous one as btsnoop_hci.log.last,
    so a ride that ended with Bluetooth being turned off is in the .last file."""
    if zipfile.is_zipfile(path):
        with zipfile.ZipFile(path) as z:
            names = sorted((n for n in z.namelist() if os.path.basename(n).startswith("btsnoop_hci.log")),
                           key=lambda n: (not n.endswith(".last"), n))
            if not names:
                raise SystemExit(f"{path}: no btsnoop log inside. Was the HCI snoop log on, and Bluetooth restarted after?")
            return [z.read(n) for n in names]
    with open(path, "rb") as f:
        return [f.read()]


def records(data):
    """(time, sent_by_phone, H4 packet bytes) for each record."""
    if data[:8] != HEADER:
        raise SystemExit("not a btsnoop log (bad header)")
    _, datalink = struct.unpack(">II", data[8:16])
    if datalink not in (1002, 2001):
        raise SystemExit(f"unsupported btsnoop datalink {datalink}; expected 1002 (Android, HCI UART) or 2001 (Linux btmon)")
    off = 16
    while off + 24 <= len(data):
        _, incl, flags, _, ts = struct.unpack(">IIIIq", data[off:off + 24])
        off += 24
        pkt = data[off:off + incl]
        off += incl
        when = datetime.datetime.fromtimestamp((ts - EPOCH_DELTA_US) / 1e6)
        if datalink == 1002:
            yield when, (flags & 1) == 0, pkt
        elif flags & 0xFFFF in (4, 5):  # btmon: opcode 4 is ACL sent, 5 ACL received, with no H4 type byte
            yield when, (flags & 0xFFFF) == 4, bytes([H4_ACL]) + pkt


def att_packets(data):
    """(time, sent_by_phone, connection, opcode, attribute handle, value), with L2CAP fragments joined."""
    pending = {}
    for when, sent, pkt in records(data):
        if len(pkt) < 5 or pkt[0] != H4_ACL:
            continue
        hf, length = struct.unpack("<HH", pkt[1:5])
        conn, boundary = hf & 0x0FFF, (hf >> 12) & 0x3
        body = pkt[5:5 + length]
        key = (conn, sent)
        if boundary == 0x1:  # continuation of the previous fragment
            if key not in pending:
                continue
            pending[key][1].extend(body)
        else:
            pending[key] = [when, bytearray(body)]
        start, buf = pending[key]
        if len(buf) < 4:
            continue
        l2_len, cid = struct.unpack("<HH", buf[:4])
        if len(buf) < 4 + l2_len:
            continue
        del pending[key]
        if cid != ATT_CID:
            continue
        att = bytes(buf[4:4 + l2_len])
        if att and att[0] in ATT_OPS and len(att) >= 3:
            yield start, sent, conn, att[0], struct.unpack("<H", att[1:3])[0], att[3:]


def decode(value):
    """Plain-words reading of a frame the project knows, or None."""
    if len(value) == 20 and value[:2] == b"\x5a\x4e":
        to_turn = struct.unpack(">H", value[2:4])[0]
        minutes = struct.unpack(">H", value[4:6])[0]
        left = int.from_bytes(value[6:9], "big")
        turn = "65535+ m" if to_turn == 0xFFFF else f"{to_turn} m"
        return (f"NAV turn in {turn}, {minutes} min and {left} m left, pictogram {value[9]}, "
                f"{value[10]} text line(s), flag 0x{value[11]:02X}")
    if len(value) == 20 and value[:2] == b"\x5b\x4f":
        return "NAV text " + repr(value[2:19].rstrip(b"\0").decode("utf-8", "replace"))
    if len(value) == 20 and value[:2] == b"\x5b\x63":
        return "NAV status " + repr(value[2:19].rstrip(b"\0").decode("utf-8", "replace"))
    if len(value) == 20 and value[:2] == b"\x5b\x4a":
        return "phone status (heartbeat)"
    return None


def pull(serial=None):
    """Take a bug report from the phone (it contains the snoop log) and return its path."""
    out = os.path.join("outputs", "bugreports")
    os.makedirs(out, exist_ok=True)
    cmd = ["adb"] + (["-s", serial] if serial else []) + ["bugreport", out]
    print("Taking a bug report from the phone; this takes a few minutes…", file=sys.stderr)
    subprocess.run(cmd, check=True)
    zips = sorted((os.path.join(out, f) for f in os.listdir(out) if f.endswith(".zip")), key=os.path.getmtime)
    if not zips:
        raise SystemExit("adb bugreport produced no zip")
    return zips[-1]


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    p.add_argument("log", nargs="?", help="btsnoop_hci.log or a bug report .zip")
    p.add_argument("--nav", action="store_true", help="navigation frames only")
    p.add_argument("--pull", action="store_true", help="take a bug report from the phone first")
    p.add_argument("--serial", help="adb serial of the phone")
    a = p.parse_args(argv)
    path = pull(a.serial) if a.pull else a.log
    if not path:
        p.error("give a log file, or --pull")
    out = io.StringIO()
    count = 0
    packets = (p for log in read_logs(path) for p in att_packets(log))
    for when, sent, conn, op, handle, value in packets:
        meaning = decode(value)
        if a.nav and not (meaning or "").startswith("NAV"):
            continue
        count += 1
        out.write(f"{when:%H:%M:%S.%f}"[:-3] + f"  {'phone>' if sent else '<scoot'}  {ATT_OPS[op]:9}  0x{handle:04X}  "
                  f"{value.hex(' ').upper()}" + (f"   {meaning}" if meaning else "") + "\n")
    sys.stdout.write(out.getvalue())
    print(f"{count} packet(s) from {path}", file=sys.stderr)


if __name__ == "__main__":
    main()
