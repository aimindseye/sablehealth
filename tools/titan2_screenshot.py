#!/usr/bin/env python3
"""Capture an explicitly identified physical display, with stdout/stderr separation.
No device settings are modified. CLI verifies in memory and does not save health data.
"""
import argparse
import re
import struct
import subprocess
import sys
import zlib

SIZE = (1436, 1440)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def adb(serial, *args):
    require(re.fullmatch(r'[A-Za-z0-9._-]+', serial) and not serial.startswith('emulator-'), 'invalid physical serial')
    result = subprocess.run(['adb', '-s', serial, 'shell', '-T', *args], capture_output=True, check=True, timeout=30)
    return result.stdout


def physical_display(sf, display, explicit=None):
    """Cross-check default logical display identity against SurfaceFlinger physical IDs.
    If the OS does not expose an unambiguous mapping, require owner selection.
    """
    ids = set(re.findall(r'^[ \t]*Display[ \t]+(\d+)[ \t]+\(', sf, re.MULTILINE | re.ASCII))
    require(ids, 'no physical display IDs reported by SurfaceFlinger')
    defaults = set()
    for line in display.splitlines():
        is_default = ('DisplayDeviceInfo{' in line and 'FLAG_DEFAULT_DISPLAY' in line) or (
            'DisplayInfo{' in line and re.search(r'\bdisplayId\b(?:[ \t]*[=:])?[ \t]*0\b', line))
        if is_default:
            defaults.update(re.findall(r'\blocal:(\d+)\b', line, re.ASCII))
    require(len(defaults) <= 1, 'conflicting default display mappings')
    if explicit is not None:
        require(explicit in ids, 'selected display not reported by SurfaceFlinger')
        require(not defaults or explicit in defaults, 'selected display conflicts with default display mapping')
        return explicit
    require(len(defaults) == 1 and defaults <= ids,
            'default physical display unresolved; inspect dumpsys display and SurfaceFlinger --display-id, then specify --display-id')
    return next(iter(defaults))


def png_size(data):
    require(data[:8] == b'\x89PNG\r\n\x1a\n', 'invalid PNG signature')
    offset = 8
    size = None
    idat = False
    while offset + 12 <= len(data):
        length, kind = struct.unpack_from('>I4s', data, offset)
        end = offset + 12 + length
        require(end <= len(data), 'truncated PNG')
        body = data[offset + 8:end - 4]
        require(zlib.crc32(kind + body) & 0xffffffff == struct.unpack_from('>I', data, end - 4)[0],
                'PNG chunk checksum mismatch')
        if kind == b'IHDR':
            require(offset == 8 and length == 13, 'invalid IHDR')
            size = struct.unpack_from('>II', body)
            require(all(0 < n <= 4096 for n in size), 'invalid PNG dimensions')
        elif kind == b'IDAT':
            idat = idat or bool(body)
        elif kind == b'IEND':
            require(length == 0 and end == len(data) and size and idat, 'invalid PNG end')
            return size
        offset = end
    raise ValueError('missing PNG end')


def capture_png(serial, display_id=None, *, transport=adb):
    """Return validated PNG bytes and physical display ID; never write a file."""
    sf = transport(serial, 'dumpsys', 'SurfaceFlinger', '--display-id').decode('utf-8', 'replace')
    info = transport(serial, 'dumpsys', 'display').decode('utf-8', 'replace')
    selected = physical_display(sf, info, display_id)
    data = transport(serial, 'screencap', '-p', '-d', selected)
    require(png_size(data) == SIZE, 'unexpected physical screenshot geometry')
    return data, selected


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--display-id', help='owner-confirmed main display if automatic mapping is unavailable')
    args = parser.parse_args()
    try:
        data, display = capture_png(args.serial, args.display_id)
        print(f'PASS_TITAN2_PNG display={display} size={SIZE[0]}x{SIZE[1]} bytes={len(data)}; no image saved')
        return 0
    except (OSError, ValueError, subprocess.SubprocessError) as exc:
        print('HOLD_TITAN2_PNG: ' + str(exc), file=sys.stderr)
        return 2


if __name__ == '__main__':
    sys.exit(main())
