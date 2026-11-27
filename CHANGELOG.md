# McMax 2 · Changelog

## v0.7.0-alpha.1 (Early Alpha Milestone)

### Dedicated Windows Launcher & Migration
- Added native Windows **McMax 2 Launcher** (`McMax2Launcher.exe`) with one-click launch, custom username, RAM allocation, resolution/fullscreen, Iris shader profile switcher, Distant Horizons LOD distance selector, live log console, quick worlds/screenshots/export shortcuts, and built-in Alpha quick-reference guide.
- Migrated workspace cleanly out of OneDrive to `C:\Games\McMax2` with Desktop and Start Menu shortcuts, eliminating OneDrive file-locking crashes and Loom sync slowdowns.
- Staged mod JARs cleanly before client launch (`stageLauncherMods`) to prevent mid-session `ZipException` crashes.
- Eliminated 50 startup `[ERROR]: No data fixer registered` log lines by using Minecraft 1.21.1's non-deprecated `EntityType.Builder.build()`.

### Next-Gen Volumetric Weather & Gameplay Effects
- Rebuilt **Tornadoes & Marine Waterspouts** (`TornadoRenderer`) with 5-point ground-locked touchdown (zero hovering over hills/valleys), automatic foaming turquoise waterspout transformation over water, 240+ depth-sorted volumetric upward-boiling cloud puffs, rotating 3-tier mesocyclone wall clouds, 42 tumbling 3D voxel debris chunks, and 3D forked wall-cloud lightning.
- Built **3D Wind-Slanted Volumetric Precipitation** (`WeatherEffectsRenderer`) replacing vanilla's vertical rain with velocity-slanted rain curtains, ground splash rings, driving storm mist, blizzard whiteout curtains, horizontal Haboob sand walls, hail, and 3D world-space forked lightning bolts (strictly clipped against roofs and ship cabins).
- Upgraded **Hurricane** 4-tier 40-pillar Stadium Eyewall, 5 spiral rainbands, bruised teal-green Supercell shelf clouds, and shelter-aware **Weather HUD Overlay** vignettes & severe weather badges.
- Expanded physical gameplay weather effects: tornado entity suction & flung loose debris, gale-force wind on mobs/items/arrows/boats, downpour fire & campfire extinguishing, helmet-blocked hail & Haboob blindness, armor/warmth Blizzard insulation, and sub-zero shallow puddle freezing.

### Unified Farming & Watershed Hydrology
- Connected vanilla crops, Sugar Cane, all 11 farmable custom wild plants, and all 8 wild berry bushes into one hydrological engine (`Irrigation`).
- Live rivers, canals, and overhead elevated aqueducts (up to 2 blocks above terraced plots) deliver **+35% alluvial crop growth** and bonus berry yields.
- Open-sky local Watershed rain refills depleted finite farm basins and rain-barrel Cauldrons.
- Freshwater Water Bottles hand-water `3×3` farmland patches; Seawater Bottles are blocked with a warning.
- Right-clicking farmland, planted crops, or Sugar Cane with any **Hoe** reports live soil moisture, source type, temperature, and climate tips (frost greenhouse/torch shelter, heatwave cooling, salinity).

### Full Graphics Pass & 32×32 Harmony
- Updated **Watershed Light** shaders (`McMax-Watershed-Light.zip`): fixed Iris Aurora Borealis visibility (`R = 76` shell), added sunlit shallow-water caustics & shoreline lap foam, wired all Wave-6 flora + floating plants + emissive abyssal vents + nautical PBR materials.
- Upgraded 3-tier parallax distant mountains with alpine snowcap radiance and golden-hour alpenglow, directional sun-lit cloud silver linings, and 4-curtain ray-striated Aurora Borealis.
- Added lightweight living-world biome ambient atmosphere (`BiomeAtmosphereClient`: dusk fireflies, sunlit pollen, wind-blown leaves, alpine spindrift, desert sand wisps, surf spray).
- Added authentic world-rotated 3D directional face shading & live 2D Compass/Wind-Vane Rose HUD for player-built sailing vessels, bioluminescent pulsing & dynamic turn banking for wildlife, and 100% harmonized 32×32 dolomite/pack textures.

### Living World Expansion & Nautical Bugfixes
- **50 Custom Wildlife Species** across all biomes (including Wave-6 Bison, Moose, Red Squirrel, Blue Heron, Arctic Fox, Wolverine, Roadrunner, Coyote, Jungle Tapir, Toucan, Emperor Penguin, Shore Crab) + 2 Abyssal Bosses, ecological behaviors, natural size variation, and predator-prey webs.
- **42+ Custom Plants & 16+ Wilderness Foods/Drinks** with strict 32×32 pixel art.
- **Custom Sailing Vessels**: Fixed bed/chest rendering orientation, mid-air jump deck carry, false unmanned force-anchoring, door duplication on dock/launch, and authentic submerged keel draft with dry below-waterline cabins.
