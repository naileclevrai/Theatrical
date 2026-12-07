"""Verify circle-truss rings stay 4-connected (NDI hoist BFS)."""
from __future__ import annotations

import math
import sys
from collections import OrderedDict


def segment_from_radians(radians: float) -> int:
    return int(round(radians / (math.pi / 4))) % 8


def segment_from_offset(dx: int, dz: int) -> int:
    return segment_from_radians(math.atan2(dz, dx) + math.pi / 2)


def walk4(fx: int, fz: int, tx: int, tz: int, radius: int) -> list[tuple[int, int]]:
    extra: list[tuple[int, int]] = []
    x, z = fx, fz
    while x != tx or z != tz:
        dx = (tx > x) - (tx < x)
        dz = (tz > z) - (tz < z)
        if dx and dz:
            rx = math.hypot(x + dx, z)
            rz = math.hypot(x, z + dz)
            if abs(rx - radius) <= abs(rz - radius):
                x += dx
            else:
                z += dz
        elif dx:
            x += dx
        else:
            z += dz
        extra.append((x, z))
    return extra


def ring(radius: int) -> OrderedDict[tuple[int, int], int]:
    steps = max(32, radius * 16)
    samples: list[tuple[int, int]] = []
    for i in range(steps):
        a = 2 * math.pi * i / steps
        p = (int(round(radius * math.cos(a))), int(round(radius * math.sin(a))))
        if not samples or samples[-1] != p:
            samples.append(p)
    if samples and samples[0] != samples[-1]:
        samples.append(samples[0])
    path = [samples[0]]
    for i in range(len(samples) - 1):
        a, b = samples[i], samples[i + 1]
        path.extend(walk4(a[0], a[1], b[0], b[1], radius))
    seen: OrderedDict[tuple[int, int], int] = OrderedDict()
    for x, z in path:
        seen[(x, z)] = segment_from_offset(x, z)
    return seen


def neighbours(cells: set[tuple[int, int]], cell: tuple[int, int]) -> list[tuple[int, int]]:
    x, z = cell
    out = []
    for n in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
        if n in cells:
            out.append(n)
    return out


def assert_ring(radius: int) -> None:
    cells = ring(radius)
    keys = set(cells)
    if len(keys) < 8:
        raise AssertionError(f"r={radius}: too few cells {len(keys)}")
    xs = [c[0] for c in keys]
    zs = [c[1] for c in keys]
    span = max(max(xs) - min(xs), max(zs) - min(zs)) + 1
    if span > 32:
        raise AssertionError(f"r={radius}: span {span} exceeds hoist 32")
    odd = [c for c in keys if len(neighbours(keys, c)) != 2]
    if odd:
        raise AssertionError(f"r={radius}: not a single 4-cycle: {odd[:8]}")
    start = next(iter(keys))
    seen = {start}
    cur = start
    prev = None
    for _ in range(len(keys)):
        opts = [n for n in neighbours(keys, cur) if n != prev]
        if not opts:
            raise AssertionError(f"r={radius}: walk broke at {cur}")
        nxt = opts[0]
        prev, cur = cur, nxt
        seen.add(cur)
        if cur == start:
            break
    if seen != keys:
        raise AssertionError(f"r={radius}: walk saw {len(seen)} / {len(keys)}")


def main() -> int:
    for radius in range(2, 13):
        cells = ring(radius)
        assert_ring(radius)
        print(f"r={radius:2d}  pieces={len(cells):3d}  ok")
    print("circle truss rings are 4-connected")
    return 0


if __name__ == "__main__":
    sys.exit(main())
