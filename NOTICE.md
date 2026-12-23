# Attribution and licensing

This is an unofficial BuildCraft port by OldModsPort.
Original BuildCraft: SpaceToad and the BuildCraft team.

Upstream: https://github.com/BuildCraft/BuildCraft
Reference release: `7.99.24.7` (Minecraft 1.12.2)
Commit: `74463a28c1784cc28a716dfd5c989df012b34b91`

- The six core PNG files in `assets/buildcraft/textures/item/` are unchanged copies
  of `buildcraft_resources/assets/buildcraftcore/textures/items/gear_wood.png`,
  `gear_stone.png`, `gear_iron.png`, `gear_gold.png`, `gear_diamond.png`, and
  `wrench.png` from that commit. Their upstream license is MMPL 1.0.1
  (`buildcraft_resources/LICENSE.BUILDCRAFT`), reproduced in `LICENSE`.
- Crafting recipes were adapted from that release's
  `buildcraft_resources/assets/buildcraftcore/recipes/` to Minecraft 26.3.
  These adaptations remain under MMPL 1.0.1.
- `WrenchRotation.java` adapts the rotation orders and piston restriction from
  `common/buildcraft/lib/block/VanillaRotationHandlers.java`, which is MPL 2.0.
  Its copyright notice is retained; the full license is in `LICENSES/MPL-2.0.txt`.
- Other original port code and resources are licensed under MMPL 1.0.1 (`LICENSE`).
- Additional pipe, engine, quarry, frame, landmark, tank, pump and sealant textures are unchanged
  upstream resources under MMPL 1.0.1. Exact paths and SHA-256 values are recorded
  in `docs/asset-provenance.json`; models and recipes are adapted by
  `tools/generate_resources.py`.
- `EngineBlockEntity.java` adapts the control equations, heat and piston timing
  from `TileEngineBase_BC8`, `TileEngineRedstone_BC8` and `TileEngineStone_BC8`.
  `PipeKind.java` adapts the transport speed and separation rules. These files
  retain the BuildCraft team's MPL 2.0 notices.
- `TankBlockEntity.java` adapts vertical filling from `TileTank.java`.
  `PumpBlockEntity.java` adapts source traversal, buffer and MJ rules from
  `TilePump.java` / `TileMiner.java`. `FluidPipeBlockEntity.java` adapts rates,
  delays and extraction cost from `BCTransportConfig.java`, `PipeFlowFluids.java`
  and `PipeBehaviourWood.java`. These files retain MPL 2.0 notices.
  Tank/pump/sealant and fluid-pipe recipes and models are adapted from
  `buildcraftfactory` / `buildcrafttransport` resources under MMPL 1.0.1.
- Fabric API 0.165.2+26.3 is bundled unmodified as a nested JAR under
  `META-INF/jars/`. FabricMC's Apache 2.0 licenses and module notices are retained
  inside that JAR. Fabric Loader resolves the bundled dependency normally.
- Gradle wrapper scripts and JAR are unmodified from Fabric's example mod,
  commit `bb432bac6559cf5f57a2d02f300fa6fa4b870d66` (branch `26.3`).
  The wrapper retains Gradle's Apache 2.0 notices. Fabric's template is CC0.

The original project is a reference, not the source repository for this port.
Distributions must include access to the corresponding modified source;
the build produces a companion `-sources.jar`.
