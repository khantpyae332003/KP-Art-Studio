import struct
import unittest
from apk_native_alignment import verify_elf


def fixture(align=16384, vaddr=0, machine=183, kind=1):
    data = bytearray(120)
    data[:6] = b"\x7fELF\x02\x01"
    struct.pack_into("<H", data, 18, machine)
    struct.pack_into("<Q", data, 32, 64)
    struct.pack_into("<HH", data, 54, 56, 1)
    struct.pack_into("<IIQQQQQQ", data, 64, kind, 5, 0, vaddr, 0, 120, 120, align)
    return data


class ElfAlignmentTest(unittest.TestCase):
    def test_valid_arm64(self):
        self.assertEqual(verify_elf(fixture(), "arm64-v8a"), 1)

    def test_4k_rejected(self):
        with self.assertRaises(ValueError):
            verify_elf(fixture(align=4096), "arm64-v8a")

    def test_incongruent_rejected(self):
        with self.assertRaises(ValueError):
            verify_elf(fixture(vaddr=4096), "arm64-v8a")

    def test_machine_rejected(self):
        with self.assertRaises(ValueError):
            verify_elf(fixture(machine=62), "arm64-v8a")

    def test_no_load_rejected(self):
        with self.assertRaises(ValueError):
            verify_elf(fixture(kind=2), "arm64-v8a")

    def test_truncated_rejected(self):
        with self.assertRaises(ValueError):
            verify_elf(fixture()[:100], "arm64-v8a")
