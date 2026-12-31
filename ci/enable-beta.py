#!/usr/bin/env python3
"""Switches on "Beta APIs" in a test world's level.dat (needed for simulated players, not for the add-on)."""
import struct, sys
path = sys.argv[1]
data = open(path, "rb").read()
version, body = data[:4], data[8:]
def byte(name): return b"\x01" + struct.pack("<H", len(name)) + name.encode() + b"\x01"
flags = byte("gametest")
head = b"\x0a" + struct.pack("<H", 11) + b"experiments"
if head in body:
    i = body.index(head) + len(head)
    body = body[:i] + flags + body[i:]
else:
    assert body.endswith(b"\x00")
    body = body[:-1] + head + flags + byte("experiments_ever_used") + byte("saved_with_toggled_experiments") + b"\x00\x00"
open(path, "wb").write(version + struct.pack("<I", len(body)) + body)
print("beta APIs on")
