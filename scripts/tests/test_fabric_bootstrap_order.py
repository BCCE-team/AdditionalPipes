"""Exercise the actual AP Fabric readiness adapter using idempotent BCCE bootstrap stubs.
The stubs model the ordering contract; this is not a Minecraft startup test.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
ADAPTER = ROOT / 'source-family-platforms/26.X/fabric/src/main/java/buildcraft/additionalpipes/platform/FabricBCCERegistration.java'


class FabricBootstrapOrderTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required')
    def test_both_entrypoint_orders_and_missing_builtin(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            def write(path, code):
                file = root / path
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_text(code)
            write('net/minecraft/resources/Identifier.java', '''package net.minecraft.resources;
                public record Identifier(String path) { public String toString(){return "buildcrafttransport:"+path;} }''')
            write('buildcraft/api/v2/BuildCraftRegistries.java', '''package buildcraft.api.v2;
                public class BuildCraftRegistries {public static final Object PIPE_TYPES=new Object();}''')
            write('buildcraft/api/v2/BuildCraftApi.java', '''package buildcraft.api.v2;
                import net.minecraft.resources.Identifier;
                public class BuildCraftApi {
                    public static int phase; public static boolean omitGold;
                    public static BuildCraftApi registry(Object key){return new BuildCraftApi();}
                    public Object get(Identifier id){return phase==5 && !(omitGold && id.path().equals("gold_fluid"))?id:null;}
                    public static void advance(int from){if(phase!=from)throw new AssertionError("Invalid bootstrap order: "+phase+" expected "+from);phase++;}
                }''')
            write('buildcraft/api/v2/content/BuildCraftContentIds.java', '''package buildcraft.api.v2.content;
                import net.minecraft.resources.Identifier;
                public class BuildCraftContentIds {public static class Pipes {
                    public static final Identifier GOLD_FLUID=new Identifier("gold_fluid"),IRON_POWER=new Identifier("iron_power"),
                        GOLD_POWER=new Identifier("gold_power"),IRON_FE=new Identifier("iron_fe"),GOLD_FE=new Identifier("gold_fe");
                }}''')
            modules = [('buildcraft.lib.net','MessageManager','registerPayloads'),('buildcraft.lib','BCLib','bootstrap'),
                       ('buildcraft.core','BCCore','bootstrap'),('buildcraft.energy','BCEnergy','bootstrap'),('buildcraft.transport','BCTransport','bootstrap')]
            for i, (package, cls, method) in enumerate(modules):
                write(f'{package.replace(".", "/")}/{cls}.java', f'''package {package};
                    public class {cls} {{ public static int registrations;
                    public static void {method}() {{if(registrations!=0)return; buildcraft.api.v2.BuildCraftApi.advance({i}); registrations++;}}
                    }}''')
            write('buildcraft/additionalpipes/platform/Harness.java', '''package buildcraft.additionalpipes.platform;
                import buildcraft.api.v2.BuildCraftApi;
                import buildcraft.api.v2.BuildCraftRegistries;
                import buildcraft.api.v2.content.BuildCraftContentIds;
                import buildcraft.lib.net.MessageManager;
                import buildcraft.lib.BCLib;
                import buildcraft.core.BCCore;
                import buildcraft.energy.BCEnergy;
                import buildcraft.transport.BCTransport;
                public class Harness {
                    static void bcceMain(){MessageManager.registerPayloads();BCLib.bootstrap();BCCore.bootstrap();BCEnergy.bootstrap();BCTransport.bootstrap();}
                    static void apMain(){FabricBCCERegistration.ensureTransportReady();
                        if(BuildCraftApi.registry(BuildCraftRegistries.PIPE_TYPES).get(BuildCraftContentIds.Pipes.GOLD_FLUID)==null)
                            throw new AssertionError("Missing base type at AP registration");}
                    public static void main(String[] args){
                        if(args[0].equals("missing")) {BuildCraftApi.omitGold=true;try {apMain();throw new AssertionError("Missing dependency accepted");}
                            catch(IllegalStateException ex){if(!ex.getMessage().contains("buildcrafttransport:gold_fluid"))throw ex;}return;}
                        if(args[0].equals("ap-first")) {apMain();bcceMain();} else {bcceMain();apMain();}
                        apMain();
                        if(BuildCraftApi.phase!=5||MessageManager.registrations!=1||BCLib.registrations!=1||BCCore.registrations!=1||BCEnergy.registrations!=1||BCTransport.registrations!=1)
                            throw new AssertionError("Duplicate bootstrap side effects");
                    }
                }''')
            subprocess.run(['javac','-d',str(root/'classes'),str(ADAPTER),*[str(p) for p in root.rglob('*.java')]],check=True,capture_output=True)
            for order in ['ap-first','bcce-first','missing']:
                with self.subTest(order=order):
                    subprocess.run(['java','-cp',str(root/'classes'),'buildcraft.additionalpipes.platform.Harness',order],check=True,capture_output=True)
