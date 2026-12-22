#!/usr/bin/env python3
"""Post-build validation of an Additional Pipes target jar (no BC classes bundled)."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
import sys
import tomllib
import zipfile

from materialize_sources import config


def verify(target: str, path: Path):
    p = config()
    assert target in p['targets'].split(','), f'unknown target {target}'
    loader=p[f'target.{target}.source.platform']
    with zipfile.ZipFile(path) as z:
        names=set(z.namelist())
        assert not any(n.startswith(('buildcraft/additionalpipes/gametest/', 'data/apce_gametest/'))
                       for n in names), f'{target}: GameTest fixtures were embedded in production JAR'
        for name in names:
            if name.startswith('assets/additionalpipes/'):
                assert re.fullmatch(r'[a-z0-9/._-]+', name), f'{target}: invalid resource path {name}'
        obsolete = ('teleport_tether', 'dog_deaggravator')
        assert not any(any(retired in path for retired in obsolete) for path in names), \
            f'{target}: obsolete content embedded in jar'
        assert 'assets/additionalpipes/textures/block/tether.png' not in names, \
            f'{target}: obsolete tether texture embedded in jar'
        for texture in ('advanced_wood_gui.png', 'priority_gui.png'):
            assert f'assets/additionalpipes/textures/gui/{texture}' in names, f'{target}: missing GUI texture {texture}'
        assert 'buildcraft/additionalpipes/AdditionalPipes.class' in names, 'AP entrypoint missing'
        for required in ('service/APServices.class', 'service/BCCEIntegration.class',
                         'pipes/TeleportManager.class', 'pipes/APAdditionPipes.class',
                         'pipes/AdditionPipeComponent.class', 'pipes/AdditionRouting.class',
                         'network/APProtocol.class',
                         'network/ChunkloadRequestHandler.class', 'chunkloader/ChunkLoadingService.class',
                         'platform/network/PlatformNetwork.class', 'platform/chunk/PlatformChunkTickets.class'):
            assert 'buildcraft/additionalpipes/' + required in names, f'{target}: missing {required}'
        assert not any(n.startswith('buildcraft/api/') for n in names), 'BCCE API was improperly embedded'
        assert not any(n.startswith('buildcraft/transport/') for n in names), 'BCCE implementation was improperly embedded'
        entries = {'forge': 'AdditionalPipesForge', 'neoforge': 'AdditionalPipesNeoForge', 'fabric': 'AdditionalPipesFabric'}
        for target_loader, entry in entries.items():
            assert ('buildcraft/additionalpipes/platform/' + entry + '.class' in names) == (target_loader == loader), (target, entry)
        if loader == 'fabric':
            assert 'buildcraft/additionalpipes/platform/AdditionalPipesFabricClient.class' in names
            assert 'buildcraft/additionalpipes/platform/network/FabricClientNetwork.class' in names
            assert not {'META-INF/mods.toml','META-INF/neoforge.mods.toml'} & names
            metadata = z.read('fabric.mod.json').decode('utf-8')
            assert '${' not in metadata, 'unexpanded metadata template'
            props = json.loads(metadata)
            assert props['id'] == 'additionalpipes'
            assert set(props['depends']) == {'minecraft','java','fabricloader','fabric-api','team_reborn_energy','buildcraftlib','buildcrafttransport','buildcraftcore','buildcraftsilicon'}
            assert props['depends']['minecraft'] == p[f'target.{target}.minecraft.version_range']
            for mod in ('buildcraftlib', 'buildcrafttransport', 'buildcraftcore', 'buildcraftsilicon'):
                assert props['depends'][mod] == '>=' + p[f'target.{target}.bcce.version'], (target, mod)
            assert props['entrypoints']['main'] == ['buildcraft.additionalpipes.platform.AdditionalPipesFabric']
            assert props['entrypoints']['client'] == ['buildcraft.additionalpipes.platform.AdditionalPipesFabricClient']
            for name in names:
                if name.endswith('.class'):
                    assert b'net/neoforged/' not in z.read(name) and b'net/minecraftforge/' not in z.read(name), (target, name)
        else:
            assert 'fabric.mod.json' not in names
            meta='META-INF/mods.toml' if loader=='forge' else 'META-INF/neoforge.mods.toml'
            metadata=z.read(meta).decode('utf-8')
            assert '${' not in metadata, 'unexpanded metadata template'
            props=tomllib.loads(metadata)
            deps={d['modId']:d for d in props['dependencies']['additionalpipes']}
            assert {'minecraft','buildcraftlib','buildcrafttransport','buildcraftcore','buildcraftsilicon',loader}==set(deps), deps
            assert deps['minecraft']['versionRange'] == p[f'target.{target}.minecraft.version_range']
            for mod in ('buildcraftlib', 'buildcrafttransport', 'buildcraftcore', 'buildcraftsilicon'):
                assert deps[mod]['versionRange'] == '[' + p[f'target.{target}.bcce.version'] + ',)', (target, mod)
            assert props['mods'][0]['modId']=='additionalpipes'
        pack=z.read('pack.mcmeta').decode('utf-8')
        assert '${' not in pack
        pack_values = json.loads(pack)['pack']
        modern = target.startswith(('26.', '1.21.11'))
        if target.startswith('1.21.11-'):
            assert pack_values['supported_formats'] == [75, 81], target
            assert 'min_format' not in pack_values and 'max_format' not in pack_values, target
        elif modern:
            assert pack_values['min_format'] == pack_values['pack_format'], 'pack min_format mismatch'
            assert pack_values['max_format'] == pack_values['pack_format'], 'pack max_format mismatch'
        for name in names:
            if not name.startswith('assets/additionalpipes/models/item/pipe_') or not name.endswith('.json'):
                continue
            model = json.loads(z.read(name))
            assert model['elements'][0]['from'] == [4, 0, 4], (target, name)
            assert model['elements'][0]['to'] == [12, 16, 12], (target, name)
            assert len(model['elements']) == 1, (target, name)
            for side, face in model['elements'][0]['faces'].items():
                expected = [4, 4, 12, 12] if side in ('up', 'down') else [4, 0, 12, 16]
                assert face['uv'] == expected, (target, name, side)
        recipe_dir = 'recipes' if target.startswith(('1.19.2', '1.20.1')) else 'recipe'
        recipe_paths = [name for name in names if name.startswith('data/additionalpipes/' + recipe_dir + '/') and name.endswith('.json')]
        assert len(recipe_paths) == 17, (target, len(recipe_paths))
        for name in recipe_paths:
            recipe = json.loads(z.read(name))
            if recipe['type'] == 'minecraft:crafting_shaped':
                ingredients = recipe['key'].values()
            else:
                ingredients = recipe.get('ingredients', ())
            for ingredient in ingredients:
                if modern:
                    assert isinstance(ingredient, str) and ingredient, (name, ingredient)
                else:
                    assert isinstance(ingredient, dict) and 'item' in ingredient, (name, ingredient)
            if recipe['type'] == 'buildcraftsilicon:assembly':
                assert len(recipe['ingredients']) == len(recipe['ingredient_counts']), name
    print(f'OK: {path}: {target}, AP-only mod; loader and BuildCraft dependencies present')


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('target')
    parser.add_argument('jar',type=Path)
    args=parser.parse_args()
    try:
        verify(args.target,args.jar)
    except (OSError, KeyError, ValueError, AssertionError, zipfile.BadZipFile) as error:
        print(f'FAIL: {error}', file=sys.stderr)
        return 1
    return 0

if __name__=='__main__':
    raise SystemExit(main())
