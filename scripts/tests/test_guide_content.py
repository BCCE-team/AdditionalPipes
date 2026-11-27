"""Check AP guide coverage, native registration and resource delivery on all targets.

The Java harness exercises the actual AP registrar against public-API-shaped data
models with both Minecraft identifier types. It does not start a Minecraft client.
"""
import importlib.util
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / 'source-shared/src/main/java/buildcraft/additionalpipes'
GUIDE = JAVA / 'guide/APGuide.java'
LANGUAGE = ROOT / 'source-shared/src/main/resources/assets/additionalpipes/lang/en_us.json'
SPEC = importlib.util.spec_from_file_location('guide_materializer', ROOT / 'scripts/materialize_sources.py')
MATERIALIZER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MATERIALIZER)


def catalog():
    source = GUIDE.read_text(encoding='utf-8')
    pipes = re.findall(r'pipe\(content, "([^"]+)", "([^"]+)", (\d+)\)', source)
    articles = re.findall(r'article\(content, "([^"]+)", "([^"]+)", (\d+)\)', source)
    sections = re.findall(r'section\(content, "([^"]+)", (\d+)\)', source)
    entries = [("pipe/" + name.removeprefix('pipe_'), section, int(order), name)
               for name, section, order in pipes]
    entries.extend((name, section, int(order), None) for name, section, order in articles)
    return sections, entries


class GuideContentTests(unittest.TestCase):
    def test_every_registered_pipe_has_one_guide_entry(self):
        definitions = set(re.findall(r'new Definition\("([^"]+)"',
                                    (JAVA / 'content/APContent.java').read_text()))
        sections, entries = catalog()
        icons = [icon for _, _, _, icon in entries if icon is not None]
        self.assertEqual(set(icons), definitions)
        self.assertEqual(len(icons), len(set(icons)), 'Item lookup must have one canonical article per pipe')
        self.assertEqual(len(entries), len({path for path, _, _, _ in entries}))
        section_ids = {name for name, _ in sections}
        self.assertEqual(len(sections), len(section_ids))
        for path, section, _, _ in entries:
            self.assertIn(section, section_ids, path)
        self.assertEqual(sections, [('additional_pipes', '0')])
        self.assertEqual(len(entries), 17)
        self.assertTrue(all(icon is not None for _, _, _, icon in entries))
        self.assertEqual(len({order for _, _, order, _ in entries}), 17)

    def test_text_keys_recipes_and_local_links_resolve(self):
        language = json.loads(LANGUAGE.read_text(encoding='utf-8'))
        sections, entries = catalog()
        entry_ids = {'additionalpipes:' + path for path, _, _, _ in entries}
        for section, _ in sections:
            self.assertTrue(language['guide.additionalpipes.section.' + section].strip())
        for path, _, _, icon in entries:
            with self.subTest(path=path):
                key = 'guide.additionalpipes.entry.' + path.replace('/', '.')
                title = language[key + '.title']
                body = language[key + '.body']
                self.assertTrue(isinstance(title, str) and title.strip())
                self.assertTrue(isinstance(body, str) and body.strip())
                self.assertNotRegex(body, r'\{\{bc_text:|\bTODO\b|\bTBD\b')
                # I18n.get formats the translated string without arguments. A literal % must be escaped.
                self.assertNotIn('%', body.replace('%%', ''), 'Use percent in prose or %% in translated text')
                if icon:
                    self.assertIn('<recipes_usages stack="additionalpipes:' + icon + '"/>', body)
                links = re.findall(r'<link\s+to="(additionalpipes:[^"]+)"', body)
                links += re.findall(r'\]\((additionalpipes:[^)]+)\)', body)
                for link in links:
                    self.assertIn(link, entry_ids)

    def test_pipe_articles_contain_relocated_tutorials(self):
        language = json.loads(LANGUAGE.read_text(encoding='utf-8'))
        self.assertEqual({key for key in language if key.startswith('guide.additionalpipes.section.')},
                         {'guide.additionalpipes.section.additional_pipes'})
        self.assertEqual(language['guide.additionalpipes.section.additional_pipes'], 'Additional Pipes')
        self.assertFalse(any(key.startswith('guide.additionalpipes.entry.guide.') for key in language))
        for kind in ('items', 'fluids', 'power', 'fe'):
            teleport = language[f'guide.additionalpipes.entry.pipe.{kind}_teleport.body']
            for topic in ('Frequency and compatible endpoints', 'Screen controls and ownership', 'More than one receiver',
                          'When a link appears to stop', 'Connected Pipes', 'Send Only', 'Receive Only'):
                self.assertIn(topic, teleport)
            switch = language[f'guide.additionalpipes.entry.pipe.{kind}_switch.body']
            for topic in ('Start with a Lever', 'A Gate That Closes a Local Route', 'Carry the Condition Along a Pipe Wire',
                          'Parameters and Multiple Conditions', 'Inventory Full -> Redstone Signal', 'Red Pipe Signal On -> Redstone Signal'):
                self.assertIn(topic, switch)
        self.assertIn('gravityFeedPipeTicksPerPull', language['guide.additionalpipes.entry.pipe.items_gravity_feed.body'])
        self.assertIn('waterPumpWaterPerTick', language['guide.additionalpipes.entry.pipe.fluids_water_pump.body'])

    def test_all_eight_targets_ship_the_guide_and_use_deferred_registration(self):
        targets = MATERIALIZER.config()['targets'].split(',')
        self.assertEqual(len(targets), 8)
        java_path = 'src/main/java/buildcraft/additionalpipes/guide/APGuide.java'
        language_path = 'src/main/resources/assets/additionalpipes/lang/en_us.json'
        with tempfile.TemporaryDirectory(prefix='ap-guide-layers-') as tmp:
            for target in targets:
                with self.subTest(target=target):
                    output = Path(tmp) / target
                    report = MATERIALIZER.materialize(target, output)
                    sources = {file['path']: file['source_layer'] for file in report['files']}
                    self.assertEqual(sources[java_path], 'source-shared')
                    self.assertEqual((output / java_path).read_bytes(), GUIDE.read_bytes())
                    self.assertEqual((output / language_path).read_bytes(), LANGUAGE.read_bytes())
                    common = (output / 'src/main/java/buildcraft/additionalpipes/AdditionalPipes.java').read_text()
                    init = common.split('public static void initialize()', 1)[1].split('\n    }', 1)[0]
                    self.assertNotIn('APGuide.register', init)
                    register = common.split('public static synchronized void ensurePipeTypesRegistered()', 1)[1]
                    self.assertLess(register.index('APJeweledPipes.register();'), register.index('APGuide.register();'))
                    self.assertLess(register.index('APGuide.register();'), register.index('pipeTypesRegistered = true;'))
                    self.assertFalse(any(path.startswith('src/main/resources/assets/buildcraft/guide/') for path in sources),
                                     'An addon must not replace the base book manifest or text pack')

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required for registration harness')
    def test_registration_is_idempotent_and_works_with_both_identifier_types(self):
        expected_sections, expected_entries = catalog()
        for identifier in ('ResourceLocation', 'Identifier'):
            with self.subTest(identifier=identifier), tempfile.TemporaryDirectory(prefix='ap-guide-api-') as tmp:
                root = Path(tmp)
                def write(name, code):
                    path = root / (name.replace('.', '/') + '.java')
                    path.parent.mkdir(parents=True, exist_ok=True)
                    package = name.rsplit('.', 1)[0]
                    path.write_text('package ' + package + ';\n' + code.replace('MC_ID', identifier), encoding='utf-8')

                write('net.minecraft.resources.' + identifier,
                      'public record MC_ID(String value) { public String toString(){return value;} }')
                write('buildcraft.additionalpipes.AdditionalPipes',
                      'public final class AdditionalPipes { public static final String MOD_ID="additionalpipes"; }')
                write('buildcraft.api.v2.guide.GuidePage', '''public interface GuidePage {
                    record Text(String value, boolean translatable) implements GuidePage {}
                }''')
                write('buildcraft.api.v2.guide.GuidePages', '''public final class GuidePages {
                    public static GuidePage.Text textKey(String key){return new GuidePage.Text(key,true);}
                }''')
                write('buildcraft.api.v2.guide.GuideSection', '''import net.minecraft.resources.MC_ID;
                    public record GuideSection(MC_ID id,String titleKey,int order) {
                    public static Builder builder(MC_ID id,String title){return new Builder(id,title);}
                    public static class Builder {final MC_ID id;final String title;int order;
                      public Builder(MC_ID id,String title){this.id=id;this.title=title;}
                      public Builder order(int value){order=value;return this;}
                      public GuideSection build(){return new GuideSection(id,title,order);}
                    }}''')
                write('buildcraft.api.v2.guide.GuideEntry', '''import net.minecraft.resources.MC_ID;
                    import java.util.*;
                    public record GuideEntry(MC_ID id,MC_ID section,String titleKey,Optional<MC_ID> icon,
                                             int order,List<GuidePage> pages) {
                      public static Builder builder(MC_ID id,MC_ID section,String title){return new Builder(id,section,title);}
                      public static class Builder {final MC_ID id,section;final String title;MC_ID icon;int order;
                        final List<GuidePage> pages=new ArrayList<>();
                        public Builder(MC_ID id,MC_ID section,String title){this.id=id;this.section=section;this.title=title;}
                        public Builder icon(MC_ID value){icon=value;return this;}
                        public Builder order(int value){order=value;return this;}
                        public Builder page(GuidePage value){pages.add(value);return this;}
                        public GuideEntry build(){return new GuideEntry(id,section,title,Optional.ofNullable(icon),order,List.copyOf(pages));}
                      }}''')
                write('buildcraft.api.v2.content.BuildCraftContent', '''public final class BuildCraftContent {
                    public static ContentRegistrar addon(String namespace){return new ContentRegistrar(namespace);}
                }''')
                write('buildcraft.api.v2.content.ContentRegistrar', '''import net.minecraft.resources.MC_ID;
                    import java.util.*;import buildcraft.api.v2.guide.*;
                    public final class ContentRegistrar {
                      public static final Map<MC_ID,GuideSection> sections=new LinkedHashMap<>();
                      public static final Map<MC_ID,GuideEntry> entries=new LinkedHashMap<>();
                      private final String namespace;
                      ContentRegistrar(String namespace){if(!namespace.equals("additionalpipes"))throw new AssertionError(namespace);this.namespace=namespace;}
                      public MC_ID id(String path){return new MC_ID(namespace+":"+path);}
                      public GuideSection guideSection(GuideSection section){
                        if(sections.putIfAbsent(section.id(),section)!=null)throw new AssertionError("Duplicate section");return section;}
                      public GuideEntry guideEntry(GuideEntry entry){
                        if(!sections.containsKey(entry.section()))throw new AssertionError("Unregistered section");
                        if(entries.putIfAbsent(entry.id(),entry)!=null)throw new AssertionError("Duplicate entry");return entry;}
                    }''')
                write('test.GuideRegistration', '''import buildcraft.additionalpipes.guide.APGuide;
                    import buildcraft.api.v2.content.ContentRegistrar;import buildcraft.api.v2.guide.*;
                    public final class GuideRegistration {public static void main(String[] args){
                      APGuide.register();APGuide.register();
                      for(var entry:ContentRegistrar.entries.values()){
                        if(entry.pages().size()!=1 || !(entry.pages().get(0) instanceof GuidePage.Text text) || !text.translatable())
                          throw new AssertionError("Expected one translated document");
                        System.out.println(entry.id()+"|"+entry.section()+"|"+entry.titleKey()+"|"+text.value()+"|"+
                                           entry.icon().map(Object::toString).orElse("")+"|"+entry.order());
                      }
                      System.out.println("SECTIONS="+ContentRegistrar.sections.size());
                    }}''')
                sources = [str(path) for path in root.rglob('*.java')]
                subprocess.run(['javac', '-source', '17', '-target', '17', '-encoding', 'UTF-8', '-d', str(root / 'classes'),
                                str(GUIDE), *sources], check=True, capture_output=True, text=True)
                result = subprocess.run(['java', '-cp', str(root / 'classes'), 'test.GuideRegistration'],
                                        check=True, capture_output=True, text=True)
                lines = result.stdout.splitlines()
                self.assertEqual(lines[-1], 'SECTIONS=' + str(len(expected_sections)))
                expected = set()
                for path, section, order, icon in expected_entries:
                    key = 'guide.additionalpipes.entry.' + path.replace('/', '.')
                    expected.add('|'.join(('additionalpipes:' + path, 'additionalpipes:guide/sections/' + section,
                                           key + '.title', key + '.body', 'additionalpipes:' + icon if icon else '', str(order))))
                self.assertEqual(set(lines[:-1]), expected)
                self.assertEqual(len(lines) - 1, len(expected_entries))


if __name__ == '__main__':
    unittest.main()
