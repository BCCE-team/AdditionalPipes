**This mod is not developed or maintained by MultipleMonomials or the original Additional Pipes developers.**

**Please do not contact them or use any original Additional Pipes support channels regarding this fork.**

**For support, use [GitHub Issues](https://github.com/BCCE-team/AdditionalPipes/issues), project comments, or contact shipovskijkorp directly.**

# Additional Pipes Community Edition

Additional Pipes Community Edition expands BuildCraft Community Edition with additional pipes and advanced transportation mechanics, bringing back the functionality of the classic Additional Pipes addon.

The addon introduces specialized pipes for item distribution, advanced sorting, teleportation, fluid transportation, and automation, allowing players to build more complex and efficient transport networks.

An unofficial community-maintained port of Additional Pipes for BuildCraft Community Edition, developed by the BCCE team.

## Changes

This fork does not intentionally change the original gameplay or introduce unrelated gameplay features. Its main purpose is to port Additional Pipes to newer Minecraft versions and integrate it with BuildCraft Community Edition.

The project aims to preserve the original pipe mechanics, recipes, and behavior while adapting them to modern Minecraft systems and BCCE API v2.

Some original features are still being ported and may not yet be available.

## Supported versions

The source tree targets 15 version/loader pairs from the BCCE 8.0.35 build matrix:

| Minecraft | Loaders | BuildCraft dependency |
| --- | --- | --- |
| 1.19.2 | Forge | 8.0.35 or later |
| 1.20.1 | Forge, Fabric | 8.0.35 or later |
| 1.21.1, 1.21.11 | NeoForge, Fabric | 8.0.35 or later |
| 26.1.2, 26.2, 26.3 | NeoForge, Fabric | 8.0.35 or later |
| 26.4.1 | NeoForge, Fabric | 8.0.35 or later |

Minecraft 26.4 is no longer a target; 26.4.1 stays supported. Install only the matching APCE and BCCE JARs for your Minecraft version and loader.

### Building

Use JDK 17 for the old generation, JDK 25 for the 1.21.X and 26.X Gradle daemons,
and a JDK 21 toolchain for the 1.21.X Minecraft targets. From the repository
root, `bash build-all.sh` (or `.\build-all.ps1` on Windows) builds the
configured targets into `build/<minecraft>/`. Pre-26.X Fabric builds are remapped
to the production namespace; 26.X builds use unobfuscated Minecraft.

Gradle resolves published BCCE 8.0.35 artifacts from Modrinth Maven.
For local NeoForge/Fabric development, set `BCCE_JARS_DIR` or pass
`-PbcceJar=/absolute/path/to/BuildCraft.jar` for one target. The addon
does not bundle BCCE.

### Native pipe GameTests

CI derives one `runGameTestServer` job per build target from the canonical
registry. It runs the same 20 required scenarios (one per pipe plus three
infrastructure checks), and uploads the server log and JUnit XML even if a run
fails. Tests use actual worlds, inventories, fluid containers, redstone and
energy endpoints. The report verifier rejects missing, duplicate, skipped or
failed cases. Test mods and structures stay out of production JARs.

Use the wrapper for the target's build generation, for example:

```bash
cd builds/26.X
./gradlew :26.4.1-neoforge:runGameTestServer
```

With the published BCCE 8.0.35 Fabric JAR, Minecraft 1.20.1 currently fails the
four tank-based fluid scenarios: the BCCE Tank does not publish its native fluid
handler to Fabric's sided fluid storage lookup. The CI job reports this failure
rather than skipping those scenarios.

## License

Additional Pipes Community Edition is distributed under the Minecraft Mod Public License (MMPL), preserving the licensing of the original Additional Pipes project.

## Credits

**Community Edition:**
- Shipovskijkorp
- BCCE Team

**Original Additional Pipes:**
- Originally developed by Zeldo
- Further developed and maintained by DaStormBringer, Kyprus, tcooc, MultipleMonomials, and other contributors
- https://www.curseforge.com/minecraft/mc-mods/additional-pipes-for-buildcraft
- https://github.com/tcooc/AdditionalPipesBC

**Community Edition source code:**
- https://github.com/BCCE-team/AdditionalPipes