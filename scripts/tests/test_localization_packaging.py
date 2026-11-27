"""Offline regression tests for BCCE-compatible localization import and packaging."""
from pathlib import Path
import sys
import tempfile
import unittest
import warnings
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'scripts'))
import embed_localizations as loc
from materialize_sources import config, materialize


class LocalizationPackagingTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.work = Path(self.temp.name)
        self.root = self.work / 'AdditionalPipes'
        self.english = self.root / 'source-shared/src/main/resources' / loc.ENGLISH_RESOURCE
        self.source = self.work / 'translations'
        self.output = self.root / 'build/generated-resources/external-localizations'
        self.cache = self.root / 'build/external-localizations/checkout'
        self.jar = self.work / 'test.jar'
        self.write(self.english, '{"item.test":"Original English"}\n')
        self.write(self.source / 'additionalpipes/lang/en_us.json', '{"item.test":"External English"}')
        self.write(self.source / 'additionalpipes/lang/ru_ru.json', '{"item.test":"Русский", "guide.additionalpipes.entry.pipe.test.body":"Гайд"}\n')
        self.write(self.source / 'additionalpipes/lang/de_de.json', '{"item.test":"Deutsch"}\n')
        self.write(self.source / 'buildcraft/lang/ru_ru.json', '{"item.test":"BuildCraft"}')
        self.write(self.source / 'irontanks/lang/ru_ru.json', '{"item.test":"Iron Tanks"}')

    @staticmethod
    def write(path, text):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding='utf-8')

    def stage(self, *args):
        return loc.main(['stage', '--root', str(self.root), '--english', str(self.english),
                         '--output', str(self.output), '--cache', str(self.cache), *args])

    def verify(self):
        return loc.main(['verify-jar', '--source', str(self.source), '--english', str(self.english),
                         '--jar', str(self.jar)])

    def pack(self, *, english=None, extra=None, omit=None):
        with ZipFile(self.jar, 'w') as archive:
            archive.writestr(loc.ENGLISH_RESOURCE, english if english is not None else self.english.read_bytes())
            for path in self.output.rglob('*.json'):
                name = path.relative_to(self.output).as_posix()
                if name != omit:
                    archive.write(path, name)
            if extra:
                with warnings.catch_warnings():
                    warnings.simplefilter('ignore', UserWarning)
                    archive.writestr(*extra)

    def test_isolation_and_english_unchanged(self):
        before = self.english.read_bytes()
        self.assertEqual(self.stage('--source', str(self.source)), 0)
        actual = {p.relative_to(self.output).as_posix() for p in self.output.rglob('*.json')}
        self.assertEqual(actual, {loc.LANG_TARGET + 'ru_ru.json', loc.LANG_TARGET + 'de_de.json'})
        self.assertEqual(self.english.read_bytes(), before)
        for name in actual:
            self.assertEqual((self.output / name).read_bytes(), (self.source / loc.LANG_SOURCE / Path(name).name).read_bytes())
        self.pack()
        self.assertEqual(self.verify(), 0)

    def test_removed_locale_does_not_survive_next_build(self):
        self.assertEqual(self.stage('--source', str(self.source)), 0)
        (self.source / loc.LANG_SOURCE / 'de_de.json').unlink()
        self.assertEqual(self.stage('--source', str(self.source)), 0)
        self.assertFalse((self.output / loc.LANG_TARGET / 'de_de.json').exists())
        self.pack()
        self.assertEqual(self.verify(), 0)

    def test_invalid_languages_fail(self):
        invalid = self.source / loc.LANG_SOURCE / 'ru_ru.json'
        for text in ('{"x":"a","x":"b"}', '{"x":42}', '[]', '{}', '{'):
            with self.subTest(text=text):
                self.write(invalid, text)
                self.assertEqual(self.stage('--source', str(self.source)), 1)

    def test_jar_verification_rejects_missing_stale_duplicate_or_foreign_content(self):
        self.assertEqual(self.stage('--source', str(self.source)), 0)
        cases = [
            {'english': b'{}'},
            {'omit': loc.LANG_TARGET + 'ru_ru.json'},
            {'extra': (loc.LANG_TARGET + 'fr_fr.json', '{}')},
            {'extra': (loc.LANG_TARGET + 'ru_ru.json', '{}')},
            {'extra': ('assets/irontanks/lang/ru_ru.json', '{}')},
            {'extra': ('assets/buildcraft/lang/ru_ru.json', '{}')},
        ]
        for kwargs in cases:
            with self.subTest(kwargs=kwargs):
                self.pack(**kwargs)
                self.assertEqual(self.verify(), 1)

    def test_local_checkout_priority_and_offline(self):
        sibling = self.work / 'Localizations'
        self.source.rename(sibling)
        self.assertEqual(self.stage('--offline'), 0)
        self.assertFalse(self.cache.exists())
        pinned = self.root / 'build/external/localizations'
        self.write(pinned / loc.LANG_SOURCE / 'ru_ru.json', '{"item.test":"Pinned"}')
        self.assertEqual(self.stage('--offline'), 0)
        self.assertEqual((self.output / loc.LANG_TARGET / 'ru_ru.json').read_text(), '{"item.test":"Pinned"}')
        self.assertFalse((self.output / loc.LANG_TARGET / 'de_de.json').exists())
        self.assertEqual(self.stage('--source', '../Localizations', '--offline'), 0)
        self.assertTrue((self.output / loc.LANG_TARGET / 'de_de.json').exists())

    def test_auto_fetch_refresh_and_offline_cache(self):
        self.assertEqual(self.stage('--offline'), 1)
        git = lambda *args: loc.run_git(*args, cwd=self.source)
        git('init', '-q', '-b', 'main')
        git('config', 'user.email', 'test@example.invalid')
        git('config', 'user.name', 'Test')
        git('add', '.')
        git('commit', '-qm', 'Initial translations')
        first = git('rev-parse', 'HEAD')
        opts = ['--remote', self.source.as_uri()]
        self.assertEqual(self.stage(*opts), 0)
        self.assertEqual(loc.run_git('rev-parse', 'HEAD', cwd=self.cache), first)
        self.write(self.source / loc.LANG_SOURCE / 'ru_ru.json', '{"item.test":"Updated"}')
        git('add', '.')
        git('commit', '-qm', 'Update translation')
        self.assertEqual(self.stage(*opts, '--offline'), 0)
        self.assertEqual(loc.run_git('rev-parse', 'HEAD', cwd=self.cache), first)
        self.assertEqual(self.stage(*opts), 0)
        self.assertEqual((self.output / loc.LANG_TARGET / 'ru_ru.json').read_text(), '{"item.test":"Updated"}')
        self.assertEqual(self.stage(*opts, '--ref', first), 0)
        self.assertEqual(loc.run_git('rev-parse', 'HEAD', cwd=self.cache), first)

    def test_all_targets_keep_canonical_english_and_use_shared_stage(self):
        canonical = ROOT / 'source-shared/src/main/resources' / loc.ENGLISH_RESOURCE
        for target in config()['targets'].split(','):
            with self.subTest(target=target):
                destination = self.work / 'effective' / target
                materialize(target, destination)
                self.assertEqual((destination / 'src/main/resources' / loc.ENGLISH_RESOURCE).read_bytes(), canonical.read_bytes())
        gradle = (ROOT / 'build-logic/common-target.gradle').read_text()
        self.assertIn("tasks.register('stageAdditionalPipesLocalizations', Exec)", gradle)
        self.assertIn('dependsOn stageAdditionalPipesLocalizations', gradle)
        self.assertIn('from(externalLocalizationsOutput)', gradle)
        self.assertIn('outputs.upToDateWhen { false }', gradle)
        for loader in ('forge', 'neoforge', 'fabric'):
            self.assertIn('build-logic/common-target.gradle', (ROOT / f'build-logic/loaders/{loader}-target.gradle').read_text())
        for workflow, job in [('ci.yml', 'validate'), ('publish.yml', 'metadata')]:
            text = (ROOT / '.github/workflows' / workflow).read_text()
            self.assertIn('repository: BCCE-team/Localizations', text)
            self.assertIn('needs.' + job + '.outputs.localizations_sha', text)
            self.assertIn('python scripts/embed_localizations.py verify-jar', text)


if __name__ == '__main__':
    unittest.main()
