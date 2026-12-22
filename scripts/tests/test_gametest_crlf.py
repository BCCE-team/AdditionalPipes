"""Git for Windows may check out the canonical GameTests with CRLF."""
from pathlib import Path
import sys
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'scripts'))
from apce_gametest_sources import adapt_gametest_java

PACKAGE = Path('src/gametest/java/buildcraft/additionalpipes/gametest')
INCOMPATIBLE = (
    b'import net.minecraft.world.level.storage.TagValueInput;',
    b'import net.minecraft.util.ProblemReporter;',
    b'import net.minecraft.core.component.DataComponents;',
    b'import net.minecraft.core.registries.Registries;',
    b'import net.minecraft.resources.ResourceKey;',
)


class GameTestLineEndingTests(unittest.TestCase):
    def test_windows_sources_match_linux_sources_on_legacy_minecraft(self):
        for path in sorted((ROOT / 'source-shared' / PACKAGE).glob('*GameTests.java')):
            original = path.read_bytes().replace(b'\r\n', b'\n')
            for version in ((1, 19, 2), (1, 20, 1), (1, 21, 1)):
                with self.subTest(file=path.name, version=version):
                    relative_path = (PACKAGE / path.name).as_posix()
                    lf = adapt_gametest_java(original, relative_path, version)
                    crlf = adapt_gametest_java(original.replace(b'\n', b'\r\n'), relative_path, version)
                    self.assertEqual(crlf, lf)
                    for java_import in INCOMPATIBLE:
                        if version >= (1, 21) and b'DataComponents' in java_import:
                            continue
                        self.assertNotIn(java_import, crlf)
