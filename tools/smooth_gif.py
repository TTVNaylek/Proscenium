"""Writes a GIF from pictures taken at an even pace, small enough for a store gallery without lowering its frame rate.

A pixel is drawn again only when its change shows, and a colour may be swapped for a very close one when that lets the
compression go on. `hold` and `swap` are those two tolerances, in steps of a colour channel; 0 keeps every pixel.
"""
import struct

import numpy as np
from PIL import Image


def load(files, size, blend):
    """The pictures at their final size, the last `blend` ones melting into the first so that the film loops without a jump."""
    out = []
    for i, file in enumerate(files):
        with Image.open(file) as image:
            pixels = np.asarray(image.convert("RGB").resize(size, Image.BOX)).astype(np.float32)
        if i == 0:
            first = pixels
        part = max(0.0, 1 - (len(files) - i) / (blend + 1))
        out.append((pixels * (1 - part) + first * part + 0.5).astype(np.uint8))
    return out


def compress(pixels, free, near):
    """LZW codes of a picture. `free` marks the pixels that may stay as they are (index 0). Returns the bytes and what was drawn."""
    clear, end = 256, 257
    table, width, following = {}, 9, 258
    held, bits = clear, 9
    data = bytearray()
    drawn = bytearray(len(pixels))
    node = -1
    for at, colour in enumerate(pixels):
        if node < 0:
            node = drawn[at] = 0 if free[at] else colour
            continue
        if free[at]:
            choices = (0, colour)
        else:
            choices = (colour,)
        for wanted in choices:
            found = table.get(node << 8 | wanted)
            if found is not None:
                break
        else:
            for wanted in near[colour]:
                found = table.get(node << 8 | wanted)
                if found is not None:
                    break
        if found is not None:
            node = found
            drawn[at] = wanted
            continue
        held |= node << bits
        bits += width
        wanted = choices[0]
        if following < 4096:
            table[node << 8 | wanted] = following
            if following == 1 << width and width < 12:
                width += 1
            following += 1
        else:
            held |= clear << bits
            bits += width
            table, width, following = {}, 9, 258
        while bits >= 8:
            data.append(held & 255)
            held >>= 8
            bits -= 8
        node = drawn[at] = wanted
    held |= node << bits
    bits += width
    if following == 1 << width and width < 12:
        width += 1
    held |= end << bits
    bits += width
    while bits > 0:
        data.append(held & 255)
        held >>= 8
        bits -= 8
    return bytes(data), drawn


def write(path, frames, delay, colours=128, hold=8, swap=0):
    """Writes `frames` (arrays from `load`), each shown for `delay` hundredths of a second, looping for ever."""
    height, width = frames[0].shape[:2]
    # one palette for the whole film: colours that change from a picture to the next would flicker
    sample = Image.fromarray(np.concatenate([frame[::2, ::2] for frame in frames[::6]]))
    reference = sample.quantize(colours, method=Image.Quantize.MEDIANCUT, kmeans=2)
    listed = np.array(reference.getpalette()[:colours * 3], dtype=np.int16).reshape(-1, 3)
    # index 0 is "leave the pixel as it is"
    palette = np.zeros((256, 3), np.int16)
    palette[1:len(listed) + 1] = listed
    near = [()] * 256
    for i in range(1, len(listed) + 1):
        gap = np.abs(palette[1:len(listed) + 1] - palette[i]).max(axis=1)
        order = np.argsort(gap, kind="stable") + 1
        near[i] = tuple(int(k) for k in order if k != i and gap[k - 1] <= swap)
    out = bytearray(b"GIF89a" + struct.pack("<HHBBB", width, height, 0xF7, 0, 0) + palette.astype(np.uint8).tobytes())
    out += b"\x21\xff\x0bNETSCAPE2.0\x03\x01\x00\x00\x00"
    shown = np.zeros((height, width), np.uint8)
    for number, frame in enumerate(frames):
        exact = np.asarray(Image.fromarray(frame).quantize(palette=reference, dither=Image.Dither.NONE)) + 1
        free = np.zeros((height, width), bool)
        if number:
            free = (np.abs(palette[shown] - frame.astype(np.int16)).max(axis=2) <= hold) | (exact == shown)
        rows, columns = np.flatnonzero(~free.all(axis=1)), np.flatnonzero(~free.all(axis=0))
        top, bottom = (rows[0], rows[-1] + 1) if len(rows) else (0, 1)
        left, right = (columns[0], columns[-1] + 1) if len(columns) else (0, 1)
        box = (slice(top, bottom), slice(left, right))
        data, drawn = compress(exact[box].tobytes(), free[box].tobytes(), near)
        drawn = np.frombuffer(bytes(drawn), np.uint8).reshape(bottom - top, right - left)
        shown[box] = np.where(drawn == 0, shown[box], drawn)
        out += b"\x21\xf9\x04\x05" + struct.pack("<H", delay) + b"\x00\x00"
        out += b"\x2c" + struct.pack("<HHHHB", left, top, right - left, bottom - top, 0) + b"\x08"
        for at in range(0, len(data), 255):
            part = data[at:at + 255]
            out += bytes([len(part)]) + part
        out += b"\x00"
    path.write_bytes(out + b"\x3b")
