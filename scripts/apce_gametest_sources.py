"""Translate API spellings for the same APCE scenarios on annotation-based Minecraft."""
from __future__ import annotations

import re


def adapt_gametest_java(contents: bytes, path: str, minecraft: tuple[int, ...]) -> bytes:
    if minecraft >= (1, 21, 11) or not path.startswith('src/gametest/java/') or not path.endswith(('GameTests.java', '/TestCompat.java')):
        return contents
    # Git on Windows can check out CRLF, but the import rewrites use LF.
    source = contents.decode('utf-8').replace('\r\n', '\n')
    if path.endswith('/TestCompat.java'):
        if minecraft == (1, 19, 2):
            source = source.replace('net.minecraft.core.registries.BuiltInRegistries.', 'net.minecraft.core.Registry.')
        return source.encode('utf-8')
    # Only scenario classes import these newer Minecraft APIs; leave loader-native
    # discovery/adapters alone and do not materialize any Java changes into main.
    if 'import net.minecraft.resources.Identifier;' not in source:
        return contents
    source = re.sub(r'\bIdentifier\b', 'ResourceLocation', source)
    source = re.sub(
        r'helper\.getBlockEntity\(([^,\n]+), (\w+)\.class\)',
        r'TestCompat.blockEntity(helper, \1, \2.class)', source,
    )
    source = source.replace('helper.absoluteAABB(', 'TestCompat.absoluteAabb(helper, ')
    source = source.replace('BuiltInRegistries.ITEM.getOptional(', 'TestCompat.item(')
    source = source.replace('BuiltInRegistries.MENU.getOptional(', 'TestCompat.menu(')
    source = source.replace('recipes.byKey(ResourceKey.create(Registries.RECIPE, id(recipe)))', 'recipes.byKey(id(recipe))')
    source = source.replace('restoredHolder.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), data));',
                            'TestCompat.restore(restoredHolder, world, data);')
    source = re.sub(r'(?m)^import net\.minecraft\.(?:core\.registries\.Registries|resources\.ResourceKey|world\.level\.storage\.TagValueInput|util\.ProblemReporter);\n', '', source)

    if minecraft < (1, 21):
        source = source.replace('ResourceLocation.fromNamespaceAndPath(', 'new ResourceLocation(')
        source = source.replace('ResourceLocation.parse(', 'new ResourceLocation(')
        source = source.replace('helper.getTestRotation().rotate(', 'TestCompat.rotate(helper, ')
        source = source.replace('helper.assertTrue(', 'TestCompat.assertTrue(helper, ')
        source = source.replace('helper.assertValueEqual(', 'TestCompat.assertValueEqual(helper, ')
        source = source.replace('helper.assertItemEntityNotPresent(Items.COPPER_INGOT);',
                                'TestCompat.assertItemEntityNotPresent(helper, Items.COPPER_INGOT);')
        source = re.sub(r'(?m)^import net\.minecraft\.core\.component\.DataComponents;\n', '', source)
        source = source.replace('.set(DataComponents.CUSTOM_NAME, ', '.setHoverName(')
        source = source.replace('isSameItemSameComponents(', 'isSameItemSameTags(')
        source = source.replace('original.saveWithoutMetadata(world.registryAccess())', 'original.saveWithoutMetadata()')
        source = source.replace('named.copyWithCount(1)', 'TestCompat.copyWithCount(named, 1)')
        if minecraft == (1, 19, 2):
            source = re.sub(r'(?m)^import net\.minecraft\.core\.registries\.BuiltInRegistries;\n', '', source)
        # Methods called through the helper need Minecraft's GameTest failure
        # type, so succeedWhen keeps retrying rather than failing on the first tick.
    return source.encode('utf-8')
