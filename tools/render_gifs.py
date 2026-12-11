"""Render My Glyphs animations from the app database as animated GIFs.

Uses only the Python standard library (no Pillow, no ffmpeg). Draws exactly the frames and
durations stored in the app: 13x13 brightness values 0-255, only the cells inside the circular
LED mask (radius 6.5 -> 137 LEDs). It is a rendering of the animation data, not a recording
of the physical matrix.

Get the database from a debug build (no root needed), e.g. for the `nothing` flavor:

    adb exec-out run-as io.github.kubaidk.myglyphs cat databases/myglyphs.db > myglyphs.db
    adb exec-out run-as io.github.kubaidk.myglyphs cat databases/myglyphs.db-wal > myglyphs.db-wal

Then:

    python tools/render_gifs.py myglyphs.db docs/media Heartbeat Pulse Spinner

Without animation names, every animation in the database is rendered.
"""
import os
import sqlite3
import struct
import sys

SIZE = 13
CELL = 24          # pixels per matrix cell
RADIUS = 10        # LED dot radius in pixels
PAD = 12
IMG = SIZE * CELL + 2 * PAD

BG = 0             # palette index: background
OFF = 1            # palette index: LED that is off


def is_led(x, y):
    c = (SIZE - 1) / 2
    return (x - c) ** 2 + (y - c) ** 2 <= 6.5 ** 2


def palette():
    colors = [(0, 0, 0), (34, 34, 34)]
    # Index 2..255: brightness levels, scaled into 2..255 so they never collide with OFF.
    for i in range(2, 256):
        colors.append((i, i, i))
    return b"".join(bytes(c) for c in colors)


def decode_frames(blob):
    version = blob[0]
    if version != 1:
        raise ValueError(f"unknown blob version {version}")
    count = struct.unpack(">i", blob[1:5])[0]
    frames, pos = [], 5
    for _ in range(count):
        duration = struct.unpack(">i", blob[pos:pos + 4])[0]
        pixels = blob[pos + 4:pos + 4 + SIZE * SIZE]
        frames.append((duration, pixels))
        pos += 4 + SIZE * SIZE
    return frames


# Pre-computed dot shape (which pixels of a cell belong to the LED circle).
DOT = [[(px - CELL / 2 + 0.5) ** 2 + (py - CELL / 2 + 0.5) ** 2 <= RADIUS ** 2
        for px in range(CELL)] for py in range(CELL)]


def render(pixels):
    img = bytearray(IMG * IMG)  # all BG
    for y in range(SIZE):
        for x in range(SIZE):
            if not is_led(x, y):
                continue
            v = pixels[y * SIZE + x]
            index = OFF if v == 0 else max(2, v)
            ox, oy = PAD + x * CELL, PAD + y * CELL
            for py in range(CELL):
                row = DOT[py]
                base = (oy + py) * IMG + ox
                for px in range(CELL):
                    if row[px]:
                        img[base + px] = index
    return bytes(img)


def lzw(data, min_code_size=8):
    """GIF-flavoured LZW, returns the packed byte stream."""
    clear, eoi = 1 << min_code_size, (1 << min_code_size) + 1
    code_size = min_code_size + 1
    table = {bytes([i]): i for i in range(clear)}
    next_code = eoi + 1
    out, bit_buf, bit_len = bytearray(), 0, 0

    def emit(code):
        nonlocal bit_buf, bit_len
        bit_buf |= code << bit_len
        bit_len += code_size
        while bit_len >= 8:
            out.append(bit_buf & 0xFF)
            bit_buf >>= 8
            bit_len -= 8

    emit(clear)
    w = b""
    for b in data:
        wc = w + bytes([b])
        if wc in table:
            w = wc
            continue
        emit(table[w])
        if next_code < 4096:
            table[wc] = next_code
            next_code += 1
            if next_code > (1 << code_size) and code_size < 12:
                code_size += 1
        else:
            emit(clear)
            table = {bytes([i]): i for i in range(clear)}
            next_code = eoi + 1
            code_size = min_code_size + 1
        w = bytes([b])
    if w:
        emit(table[w])
    emit(eoi)
    if bit_len:
        out.append(bit_buf & 0xFF)
    return bytes(out)


def sub_blocks(data):
    out = bytearray()
    for i in range(0, len(data), 255):
        chunk = data[i:i + 255]
        out.append(len(chunk))
        out += chunk
    out.append(0)
    return bytes(out)


def write_gif(path, frames):
    out = bytearray(b"GIF89a")
    out += struct.pack("<HHBBB", IMG, IMG, 0xF7, 0, 0)   # global 256-colour palette
    out += palette()
    out += b"\x21\xFF\x0BNETSCAPE2.0\x03\x01\x00\x00\x00"  # loop forever
    for duration, pixels in frames:
        delay = max(2, round(duration / 10))               # centiseconds
        out += b"\x21\xF9\x04\x04" + struct.pack("<H", delay) + b"\x00\x00"
        out += b"\x2C" + struct.pack("<HHHHB", 0, 0, IMG, IMG, 0)
        out += b"\x08" + sub_blocks(lzw(render(pixels)))
    out += b"\x3B"
    with open(path, "wb") as f:
        f.write(out)


def main():
    db, out_dir, *names = sys.argv[1:]
    os.makedirs(out_dir, exist_ok=True)
    con = sqlite3.connect(db)
    for name, blob in con.execute("SELECT name, frames FROM animations"):
        if names and name not in names:
            continue
        frames = decode_frames(blob)
        path = os.path.join(out_dir, name.lower().replace(" ", "-") + ".gif")
        write_gif(path, frames)
        print(f"{path}: {len(frames)} frames, {os.path.getsize(path)} bytes")


if __name__ == "__main__":
    main()
