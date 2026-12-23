from pathlib import Path
import struct, zlib

ROOT = Path(__file__).parents[1] / "src/main/resources/assets/buildcraft/textures/block"
ITEM_ROOT = ROOT.parent / "item"

def png(path, rgb):
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\x00" + bytes(rgb) * 16 for _ in range(16))
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

png(ROOT / "oil_still.png", (23, 18, 13))
png(ROOT / "oil_flow.png", (37, 28, 18))
png(ROOT / "fuel_still.png", (184, 59, 18))
png(ROOT / "fuel_flow.png", (221, 86, 22))
png(ITEM_ROOT / "oil_bucket.png", (23, 18, 13))
png(ITEM_ROOT / "fuel_bucket.png", (184, 59, 18))
