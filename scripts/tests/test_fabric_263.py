"""Offline Fabric source parity and native-ticket ownership contract tests.
These checks do not replace compilation against Minecraft and Fabric API.
"""
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'scripts'))
from materialize_sources import materialize

PKG = Path('src/main/java/buildcraft/additionalpipes')

class Fabric263Tests(unittest.TestCase):
    def test_source_parity_and_loader_isolation(self):
        with tempfile.TemporaryDirectory() as tmp:
            fabric, neo = Path(tmp)/'fabric', Path(tmp)/'neo'
            materialize('26.3-fabric', fabric)
            materialize('26.3-neoforge', neo)
            def resources(root):
                return {p.relative_to(root): p.read_bytes() for section in ('assets', 'data')
                        for p in (root/'src/main/resources'/section).rglob('*') if p.is_file()}
            self.assertEqual(resources(fabric), resources(neo))
            for path in (fabric/PKG).rglob('*.java'):
                self.assertNotRegex(path.read_text(), r'(?m)^\s*import\s+net\.(?:neoforged|minecraftforge)\.')
            for path in (neo/PKG/'pipes').glob('*Component.java'):
                self.assertEqual(path.read_bytes(), (fabric/PKG/'pipes'/path.name).read_bytes(), path.name)
            registry = (fabric/PKG/'platform/APContentRegistry.java').read_text()
            self.assertIn('BCRegistrationScope.item(', registry)
            self.assertLess(registry.index('FabricBCCERegistration.ensureTransportReady();'),
                            registry.index('AdditionalPipes.ensurePipeTypesRegistered();'))
            self.assertFalse((neo/PKG/'platform/FabricBCCERegistration.java').exists())
            self.assertIn('for (APContent.Definition definition : APContent.BLOCKS)', registry)
            self.assertIn('Registry.register(BuiltInRegistries.ITEM', registry)
            self.assertEqual(registry.count('Registry.register(BuiltInRegistries.MENU'), 3)
            self.assertIn('FabricCreativeModeTab.builder()', registry)
            common = (fabric/PKG/'platform/AdditionalPipesFabric.java').read_text()
            self.assertNotIn('net.minecraft.client', common)
            self.assertIn('SERVER_STARTING.register', common)
            self.assertIn('SERVER_STOPPING.register', common)
            self.assertFalse((fabric/'src/main/resources/META-INF/neoforge.mods.toml').exists())
            metadata = json.loads((fabric/'src/main/resources/fabric.mod.json').read_text())
            self.assertEqual(metadata['id'], 'additionalpipes')
            self.assertIn('buildcraftlib', metadata['depends'])
            self.assertIn('fabric-api', metadata['depends'])
            self.assertEqual(set(metadata['entrypoints']), {'main','client'})
            net = (fabric/PKG/'platform/network/PlatformNetwork.java').read_text()
            self.assertEqual(net.count('readByteArray(APProtocol.MAX_PACKET_BYTES)'), 2)
            self.assertIn('PayloadTypeRegistry.serverboundPlay()', net)
            self.assertIn('PayloadTypeRegistry.clientboundPlay()', net)
            self.assertIn('server.execute(', net)
            self.assertNotIn('net.fabricmc.fabric.api.client', net)
            self.assertIn('Minecraft.getInstance().execute(', (fabric/PKG/'platform/network/FabricClientNetwork.java').read_text())

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required')
    def test_ticket_reference_counting(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            stubs = {
                'buildcraft/additionalpipes/AdditionalPipes.java': 'package buildcraft.additionalpipes; public class AdditionalPipes {public static final String MOD_ID="additionalpipes";}',
                'net/minecraft/core/BlockPos.java': 'package net.minecraft.core; public record BlockPos(int x,int y,int z){public BlockPos immutable(){return this;}}',
                'net/minecraft/core/Registry.java': 'package net.minecraft.core; public class Registry {public static int calls; public static <T> T register(Object r,Object id,T t){calls++;return t;}}',
                'net/minecraft/core/registries/BuiltInRegistries.java': 'package net.minecraft.core.registries; public class BuiltInRegistries {public static final Object TICKET_TYPE=new Object();}',
                'net/minecraft/resources/Identifier.java': 'package net.minecraft.resources; public record Identifier(String ns,String path){public static Identifier fromNamespaceAndPath(String n,String p){return new Identifier(n,p);}}',
                'net/minecraft/world/level/ChunkPos.java': 'package net.minecraft.world.level; public record ChunkPos(int x,int z){}',
                'net/minecraft/server/level/TicketType.java': 'package net.minecraft.server.level; public record TicketType(long timeout,int flags){public static final long NO_TIMEOUT=0;public static final int FLAG_LOADING=1,FLAG_SIMULATION=2,FLAG_KEEP_DIMENSION_ACTIVE=4;}',
                'net/minecraft/server/level/ServerLevel.java': '''package net.minecraft.server.level; import net.minecraft.world.level.ChunkPos;
                    public class ServerLevel { public int adds, removes; public ServerLevel getChunkSource(){return this;}
                    public void addTicketWithRadius(TicketType t,ChunkPos p,int r){if(t.flags()!=7||r!=2)throw new AssertionError();adds++;}
                    public void removeTicketWithRadius(TicketType t,ChunkPos p,int r){removes++;}}''',
                'Harness.java': '''import buildcraft.additionalpipes.platform.chunk.PlatformChunkTickets;
                    import net.minecraft.core.BlockPos; import net.minecraft.core.Registry; import net.minecraft.server.level.ServerLevel; import net.minecraft.world.level.ChunkPos;
                    public class Harness { public static void main(String[] args){
                    PlatformChunkTickets.init(); PlatformChunkTickets.init(); if(Registry.calls!=1)throw new AssertionError();
                    var a=new ServerLevel(); var b=new ServerLevel(); var p=new BlockPos(0,0,0); var q=new BlockPos(1,0,0); var c=new ChunkPos(0,0);
                    PlatformChunkTickets.forceChunk(a,p,c,true); PlatformChunkTickets.forceChunk(a,p,c,true); PlatformChunkTickets.forceChunk(a,q,c,true);
                    PlatformChunkTickets.forceChunk(b,p,c,true); if(a.adds!=1||b.adds!=1)throw new AssertionError();
                    PlatformChunkTickets.forceChunk(a,p,c,false); PlatformChunkTickets.forceChunk(a,p,c,false); if(a.removes!=0)throw new AssertionError();
                    PlatformChunkTickets.forceChunk(a,q,c,false); if(a.removes!=1||b.removes!=0)throw new AssertionError();
                    PlatformChunkTickets.forceChunk(b,p,c,false); if(b.removes!=1)throw new AssertionError();
                    PlatformChunkTickets.forceChunk(a,p,c,true); PlatformChunkTickets.forceChunk(a,p,c,false); if(a.adds!=2||a.removes!=2)throw new AssertionError();
                    }}''',
            }
            for path, code in stubs.items():
                p = root/path; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(code)
            adapter = ROOT/'source-family-platforms/26.X/fabric'/PKG/'platform/chunk/PlatformChunkTickets.java'
            subprocess.run(['javac','-d',str(root/'classes'),str(adapter),*[str(p) for p in root.rglob('*.java')]], check=True, capture_output=True)
            subprocess.run(['java','-cp',str(root/'classes'),'Harness'], check=True, capture_output=True)
