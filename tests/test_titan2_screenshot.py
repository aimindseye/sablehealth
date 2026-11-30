import importlib.util
from pathlib import Path
import struct
import subprocess
import unittest
from unittest.mock import patch
import zlib

# Run both in the handoff payload and the repository tests directory.
location = Path(__file__).resolve().parent / 'titan2_screenshot.py'
if not location.is_file():
    location = Path(__file__).resolve().parents[1] / 'tools/titan2_screenshot.py'
spec = importlib.util.spec_from_file_location('titan2_screenshot', location)
capture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(capture)
SF = 'Display 123456789 (HWC display 0): port=0\nDisplay 987654321 (HWC display 1): port=1\n'
INFO = '  DisplayDeviceInfo{"Built-in Screen": uniqueId="local:123456789", FLAG_DEFAULT_DISPLAY}\n'


def png(width=1436, height=1440):
    def chunk(kind, content):
        return struct.pack('>I', len(content)) + kind + content + struct.pack('>I', zlib.crc32(kind + content) & 0xffffffff)
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 0, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress((b'\0' * (width + 1)) * height)) + chunk(b'IEND', b''))


class CaptureTest(unittest.TestCase):
    def test_default_physical_mapping_not_first_id(self):
        sf = SF.splitlines()[1] + '\n' + SF.splitlines()[0]
        self.assertEqual(capture.physical_display(sf, INFO), '123456789')
        self.assertEqual(capture.physical_display(SF, 'DisplayInfo{"Built-in", displayId 0, uniqueId "local:123456789"}'), '123456789')

    def test_default_logical_id_formats_and_nonmatching_fields(self):
        for field in ('displayId 0', 'displayId=0', 'displayId : 0', 'displayId\t=\t0'):
            with self.subTest(field=field):
                info = f'DisplayInfo{{{field}, uniqueId "local:123456789"}}'
                self.assertEqual(capture.physical_display(SF, info), '123456789')
        for field in ('displayId 1', 'displayId 01', 'otherdisplayId 0', 'displayIdOther 0',
                      'displayId' + ' ' * 50000 + '1'):
            with self.subTest(field=field[:40]), self.assertRaises(ValueError):
                capture.physical_display(SF, f'DisplayInfo{{{field}, uniqueId "local:123456789"}}')
        with self.assertRaises(ValueError):
            capture.physical_display('Display ١٢٣ (HWC display 0)', '', '١٢٣')
        with self.assertRaises(ValueError):
            capture.physical_display(SF, INFO.replace('123456789', '١٢٣٤٥٦٧٨٩'))

    def test_explicit_mapping_and_wrong_display(self):
        self.assertEqual(capture.physical_display(SF, '', '123456789'), '123456789')
        for sf, info, explicit in [(SF, INFO, '987654321'), (SF, '', '1'), (SF, '', None), ('', INFO, None),
                                   (SF, INFO + INFO.replace('123456789', '987654321'), None)]:
            with self.subTest(info=info, explicit=explicit), self.assertRaises(ValueError):
                capture.physical_display(sf, info, explicit)

    def test_no_pty_and_warning_is_separate(self):
        data = png()
        with patch.object(capture.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0, data, b'[Warning] Multiple displays')) as runner:
            self.assertEqual(capture.adb('TITAN2', 'screencap', '-p', '-d', '123456789'), data)
            runner.assert_called_once_with(['adb', '-s', 'TITAN2', 'shell', '-T', 'screencap', '-p', '-d', '123456789'],
                                           capture_output=True, check=True, timeout=30)
        with self.assertRaises(ValueError):
            capture.adb('emulator-5554', 'screencap')

    def test_full_capture_explicit_id_and_integrity(self):
        calls = []
        data = png()
        def transport(serial, *args):
            calls.append((serial, args))
            return {('dumpsys', 'SurfaceFlinger', '--display-id'): SF.encode(), ('dumpsys', 'display'): INFO.encode(),
                    ('screencap', '-p', '-d', '123456789'): data}[args]
        self.assertEqual(capture.capture_png('TITAN2', transport=transport), (data, '123456789'))
        self.assertEqual(calls[-1], ('TITAN2', ('screencap', '-p', '-d', '123456789')))
        with self.assertRaises(ValueError):
            capture.capture_png('TITAN2', '987654321', transport=transport)

    def test_png_rejects_warning_trailing_truncation_crc_wrong_geometry(self):
        data = png()
        self.assertEqual(capture.png_size(data), (1436, 1440))
        for bad in [b'[Warning] ' + data, data + b'x', data[:-3], data[:20] + bytes([data[20] ^ 1]) + data[21:], data[:33]]:
            with self.subTest(length=len(bad)), self.assertRaises(ValueError):
                capture.png_size(bad)
        def transport(_serial, *args):
            return {('dumpsys', 'SurfaceFlinger', '--display-id'): SF.encode(), ('dumpsys', 'display'): INFO.encode(),
                    ('screencap', '-p', '-d', '123456789'): png(720,720)}[args]
        with self.assertRaises(ValueError):
            capture.capture_png('TITAN2', transport=transport)

    def test_cli_pass_and_hold(self):
        with patch.object(capture, 'capture_png', return_value=(png(), '123456789')), patch('sys.argv', ['tool', '--serial', 'TITAN2']):
            self.assertEqual(capture.main(), 0)
        with patch.object(capture, 'capture_png', side_effect=ValueError('unresolved')), patch('sys.argv', ['tool', '--serial', 'TITAN2']):
            self.assertEqual(capture.main(), 2)


if __name__ == '__main__':
    unittest.main()
