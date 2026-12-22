"""Check the language keys used by each APCE target before packaging."""
from pathlib import Path
import os
import re
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'scripts'))
from embed_localizations import LANG_SOURCE, load_language
from materialize_sources import config, materialize

LANG = Path('src/main/resources/assets/additionalpipes/lang/en_us.json')
PACKAGE = Path('src/main/java/buildcraft/additionalpipes')
PIPE_ID = re.compile(r'new Definition\("([^"]+)"')
DIRECT_KEY = re.compile(
    r'"((?:(?:gui|tip|tooltip|key|itemGroup|pipe|block|item|jade|jei)\.additionalpipes)'
    r'(?:\.[\w-]+)*)"'
)
SIDES = ('down', 'up', 'north', 'south', 'west', 'east')


def required_keys(source: Path) -> set[str]:
    catalog = (source / PACKAGE / 'content/APContent.java').read_text(encoding='utf-8')
    ids = PIPE_ID.findall(catalog)
    if not ids or len(ids) != len(set(ids)):
        raise ValueError('APCE pipe catalog is empty or contains duplicate IDs')
    # BCCE ItemPipeHolder and its Jade provider both use identifier.toLanguageKey("pipe").
    # Vanilla/recipe viewers can also use item and block keys.
    keys = {f'{kind}.additionalpipes.{pipe}' for pipe in ids for kind in ('pipe', 'item', 'block')}
    keys.update(f'gui.additionalpipes.jeweled.side.{side}' for side in SIDES)
    for java in (source / PACKAGE).rglob('*.java'):
        keys.update(DIRECT_KEY.findall(java.read_text(encoding='utf-8')))
    return keys


def invalid_names(language: dict[str, str], keys: set[str]) -> list[str]:
    return sorted(key for key in keys if not language.get(key, '').strip()
                  or language[key].strip() == key)


class EffectiveTranslationKeysTests(unittest.TestCase):
    def test_all_targets_contain_names_requested_by_pipes_and_gui(self):
        with tempfile.TemporaryDirectory() as work:
            for target in config()['targets'].split(','):
                with self.subTest(target=target):
                    source = Path(work) / target
                    materialize(target, source)
                    english = load_language(source / LANG)
                    self.assertEqual(invalid_names(english, required_keys(source)), [])

    def test_localization_checkout_has_valid_runtime_name_overrides(self):
        # CI checks out and pins this same source before building every target.
        source_setting = os.environ.get('BCCE_LOCALIZATIONS_DIR')
        base = Path(source_setting) if source_setting else ROOT / 'build/external/localizations'
        source = base / LANG_SOURCE
        if not source.is_dir() and not source_setting:
            self.skipTest('no external localization checkout; set BCCE_LOCALIZATIONS_DIR')
        self.assertTrue(source.is_dir(), str(source))
        english = load_language(ROOT / 'source-shared' / LANG)
        names = {key for key in english if not key.startswith('guide.')}
        locales = sorted(p for p in source.glob('*.json') if p.name != 'en_us.json')
        self.assertTrue(locales, str(source))
        for path in locales:
            with self.subTest(locale=path.stem):
                translations = load_language(path)
                # Omitted keys fall back to en_us. A blank/raw-key override would mask it.
                self.assertEqual(invalid_names(english | translations, names), [])
