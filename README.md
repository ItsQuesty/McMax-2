# McMax 2 · Continental Wilderness (`v0.7.0-alpha.1`)

McMax 2 builds a Minecraft Java 1.21.1 Overworld on Terrain Diffusion with **80+ custom biomes**, **50 custom wildlife species** and **2 abyssal bosses**, **42+ native plants & wild foods**, **custom player-built sailing ships**, **next-gen volumetric weather & tornadoes**, **unified farming hydrology**, and **McMax Watershed** (finite water, rivers, lakes, glaciers, salinity, dams, aqueducts, and hydraulic sluice gates).

## Quick Launch (Alpha)

- **Windows Desktop Launcher**: Double-click **McMax 2** on your Desktop (or press Windows Key → type **McMax 2**) to open `McMax2Launcher.exe` from `C:\Games\McMax2` — configure username, RAM, resolution, Iris shader profile, and Distant Horizons LOD distance in one click.
- **Modrinth / Prism Export**: Import `build/distributions/McMax-2-0.7.0-alpha.1-windows.mrpack` in Prism Launcher or Modrinth App (Java 21, 10 GiB RAM, `-XX:+UseZGC -XX:+ZGenerational`).
- See [CHANGELOG.md](CHANGELOG.md) for full `v0.7.0-alpha.1` notes.

## Working with Water (McMax Watershed)

- **Rivers, Lakes & Oceans vs. Finite Basins**: Scooping buckets or bottles from active rivers, lakes, oceans, reservoirs, or live canals draws cleanly from the watershed without scarring the water surface. On land, isolated tanks and basins conserve exact `8/8` finite water volume (preventing vanilla `2×2` infinite-water exploits) and fill horizontally to full `8/8` blocks first before rising vertically.
- **Scooping & Cleaning Puddles**: An Empty Bucket gathers `8/8` units from connected shallow puddles within 5 blocks so a spilled bucket picks back up in one click. **Sneak + Right-Click** with an Empty Bucket (or use a Sponge) to cleanly mop up leftover `< 8/8` spills.
- **Canals, Bridges & Multi-Wide Aqueducts**: Dig inland from a river or lake bank at or below the waterline to fill a canal (footbridges and lintels overhead leave flow intact), or build floored aqueduct troughs `1` to `4` blocks wide (including 90° bends and T-junctions) to carry full hydraulic head across deep valleys.
- **Dams, Sluice Gates & Salinity**: Build a dam across a river into both banks to raise upstream head. **Hydraulic Sluice Gates** (`mcmax2:sluice_gate`) auto-align to channel walls when placed, toggle by hand or Redstone, and report head on the action bar. Freshwater within 4 blocks hydrates farmland while ocean saltwater (`≤ Y 62`) does not — right-click farmland with any **Hoe** or run **`/watershed`** / **`/watershed help`** to inspect.

![Fell Bothy placed on an alpine terrace in the release playtest](previews/fell-bothy.png)

## Cave rendering 0.6.2

Watershed Light uses the skylight at the camera and on the cave surface to decide where detailed blocks can fade into Distant Horizons terrain. Shaded cave walls and underground water retain their detail, and outdoor haze tapers off as skylight fades inside an entrance. The shader update applies to existing worlds.

## Cave landscapes 0.6.1

On a glacier, look beneath the ice for sinuous melt passages with gravel banks, floors of blue ice and thinner windows in the roof. The underground biome ID is `mcmax2:glacier_blueways`. These shallow passages follow the icefield above them.

In the deep galleries, some calcite chambers have two shelves of rimstone pools. Pale mineral rims divide their water and patches of glow lichen grow beneath the surface. Basalt halls can split into deep clefts with narrow stone bridges. Lava can collect at the bottom of the deepest cuts. A 3D dual-ridge fracture network shapes the underground passages while maintaining solid rock overburden beneath surface terrain, rivers, lakes and seafloors (with rare natural cave mouths opening only on steep hillsides). Explore newly generated Continents chunks for this geography.

## Caverns 0.6.0

In newly generated Continents chunks, curved passages widen where underground fractures meet. Terrain Diffusion supplies the surface elevation. A deterministic procedural generator shapes the rock below and keeps cover beneath riverbeds. Existing cave systems can intersect the new passages. The three biomes also appear in Minecraft's biome lookup.

| Underground biome | What to look for |
| --- | --- |
| Calcite Galleries | Pale calcite bands cross darker dripstone. Low terraces step down into vaulted intersections. |
| Fern Grottoes | Patches of moss, ferns and flowering azalea cover the floor. Glow berries hang overhead and occasional spore blossoms shed particles. |
| Basalt Organ Halls | Taller ceilings open over stepped ranks of basalt pillars. Glow lichen picks out parts of the ceiling. |

With commands enabled, use `/locate biome mcmax2:fern_grottoes`, `mcmax2:calcite_galleries` or `mcmax2:basalt_organ_halls`. These biomes occur underground. Carry torches or night vision to explore them.

## Automatic water updates in 0.5.2

When a Continents chunk loads, Watershed checks for water with room beneath or beside it and schedules it to flow. Nearby chunks take priority. Existing saves receive the same check on load. The player’s current chunk is also revisited. Water placed or withdrawn by canals and dams wakes the affected flow immediately. Simulation runs in ticking chunks.

## Lakes 0.5.1

Some enclosed depressions now hold small lakes even when their local drainage is too weak to carve a stream. Rare broad basins can hold inland lakes with a nominal long axis of 360–512 blocks. The surrounding terrain determines how much of that footprint becomes open water. Raised ground breaks the shore into headlands and deeper neighboring valleys stay outside the basin. Explore newly generated Continents chunks to find them.

## Water update 0.5.0

Headwater streams are shallow and generally two to five blocks across. As tributaries join, main rivers develop deeper channels that can reach roughly 64 blocks across. When a broad river crosses a rock spur it can cut a gorge. Large basins grow with inflow, while the terrain around the lake sets the shoreline. On gentle approaches the river can run level with the lake, leaving a passage for boats. Steep tributaries still descend in steps.

Player-cut surface canals now fill from a single intake. After water drops over lower ground, the next stretch can only fill to the available downstream level. Dam and canal changes are applied in small batches in loaded chunks. Existing worlds keep their generated terrain. Explore fresh Continents chunks for the new river widths, gorges and lake mouths.

On Continents seed `731947`, a tested canal starts on the bank at X −950, Z −622, waterline Y 73. Follow Z −622 east toward X −873, keeping the trench below the intake. The first three excavated columns filled at the blind end. The completed 76-column trench carried water and registered a diversion.

On the same seed, the river at **X 6439, Y 92, Z 5914** opens into the lake at **X 6487, Z 5870**. The generated blocks contain a 92-block level passage with three blocks of width, two of water depth and two of overhead clearance. A straight line across open lake water measured 103 blocks. To see the mouth from above, teleport to **X 6425, Y 102, Z 5927**, facing northeast. [See the river mouth at 1080p](previews/water-update-river-mouth-050.jpg).

## Overworld release 0.4.1

On a warm coast, sheltered water up to six blocks deep can host a Seagrass Lagoon. Exposed shallows carry Barrier Reef, and the deeper gravel and sand beds belong to the new **Outer Reef Slope**. Lichen Fieldstone gives forest boulders and fjord shingle a natural rock face. Silver Birch Lakeside follows freshwater basins. Tamarack fens and spruce bogs follow gentle wet margins. Knife Edge Arêtes require high ground and opposing slopes.

A photographed Seagrass Lagoon on seed `-6200935564492771190` is six blocks deep at X −7328, Z −4036. [View the underwater field photograph](previews/seagrass-lagoon-041.jpg).

These landmarks generated naturally in the two release worlds. Y is the base of the structure.

| Landmark | Continents seed | X | Y | Z |
| --- | ---: | ---: | ---: | ---: |
| Fell Bothy | 1730180199633112754 | 2518 | 155 | -1701 |
| Reed Landing | 1730180199633112754 | 15395 | 157 | 7307 |
| Sunworn Aqueduct | 1730180199633112754 | 1880 | 92 | 3182 |
| Headland Beacon | -6200935564492771190 | -307 | 61 | 1299 |
| Woodcutters’ Kiln | -6200935564492771190 | -4228 | 138 | 1958 |

## Play on Windows

For the installation in this workspace, close the earlier Minecraft session and open [Play McMax](Play%20McMax.bat). This uses the project’s existing saves and model cache. For a separate instance, import the [Windows pack](build/distributions/McMax-2-0.6.2-windows.mrpack) in Prism Launcher. The pack downloads Fabric API, Terrain Diffusion, Distant Horizons, Iris, Sodium, Lithium, FerriteCore and C2ME. Use Java 21. Terrain Diffusion downloads about 2.3 GB of model files on first use. The models and optimized copies occupied about 3.4 GB on the test machine.

Select **Create New World → World → World Type → McMax 2 • Continents**. New terrain and landmark placement appear in newly generated chunks. A fresh world shows the new biome transitions consistently. The Windows release uses DirectML. For a manual setup, use the two release JARs in build/mods with the Fabric API and platform-specific Terrain Diffusion dependencies listed in pack/modrinth.index.json.

The local launcher runs Java 21 with a 10 GiB maximum heap and generational ZGC. On a 32 GB system this leaves room for Terrain Diffusion’s native model, graphics resources and Windows. In a separate Prism instance, set maximum memory to **10240 MiB** and set the collector arguments to **`-XX:+UseZGC -XX:+ZGenerational`**. Launcher memory and JVM arguments are instance settings.

## Watershed 32 resource pack

McMax ships with [Watershed 32](pack/overrides/resourcepacks/McMax-Watershed-32.zip). Both new imports and the local launcher select it on first use. Change its priority or switch it off under Options → Resource Packs. Texture changes also appear in existing saves.

The pack uses the block, item and entity artwork from [Ozocraft Remix R14.9](https://modrinth.com/resourcepack/ozocraft-remix/version/7njqjahu) as its base. The adapted pack credits the original contributors in CREDITS.txt and is distributed under CC BY-SA 4.0. All 1,012 base-game block PNGs and six McMax block PNGs have artwork at 32 pixels per side or higher. Existing interface elements, weather effects and other assets outside the pack use their normal artwork.

Raw sandstone shows natural cross-bedding, while cut red sandstone has a smooth, borderless face and carved stone keeps its ornament. Dolomite has separate bedding-plane and exposed-face textures. Packed ice is milky and blue ice has denser teal bands. Oak, birch and jungle foliage use separate leaf silhouettes. Animated water carries a neutral highlight so the biome controls its color. The first four native plants use 32-pixel exports from their original botanical artwork. Poppies and cornflowers have smaller heads and branching stems, and sandstone and dolomite mix three bedding patterns across a cliff.

The built-in image generator supplied the original material studies. The geological atlas paired pale gray dolomite side and top faces, buff sandstone side and top faces, rounded stream gravel, and teal bubble-streaked ice. The canopy study used separate grayscale oak, birch and jungle panels so biome tint could supply the color. The flower study paired scarlet field poppies and muted blue cornflowers on transparent backgrounds. The finished tiles, model variants and animated water are in the resource pack ZIP.

![Field flowers with Watershed 32 enabled](previews/watershed32-poppy-fields.png)

## Watershed Light shaders

The local launcher and the Windows import select Watershed Light on first use. Press **O** in-game to open Iris shader settings. The **Watershed Light** profile pairs with Watershed 32 and works on existing worlds.

**Watershed Exploration** keeps ray-marched water reflections, refraction, wind and material lighting. It draws shadows out to 75 blocks and skips the screen-space ambient occlusion and volumetric light passes to leave more GPU time for terrain generation.

Rivers pick up their biome tint and coastal shallows show the bed through the refracted surface. Screen-space ray marching reflects visible terrain across water. Soft contact shadows and shafts of sunlight give depth to slopes and woods. Rain brings out a highlight on open stone ledges, packed and blue ice catch a broader glint, and native grasses bend while heather stays low. McMax supplies the weather clouds in Continents. Select **Watershed Cumulus** in Iris for an additional layer of volumetric clouds and their reflections, particularly in the Field Atlas.

The shader uses the Java Edition rendering pipeline. Reflections reach the edge of the rendered image, and the sky supplies the fallback for missing scenery. The full editable GLSL, upstream credits and LGPL license are in the [shader ZIP](pack/overrides/shaderpacks/McMax-Watershed-Light.zip). The base is [MakeUp – Ultra Fast 9.6 by Javier Garduño](https://modrinth.com/shader/makeup-ultra-fast-shaders/version/t4YRxQug).

![Sunset reflecting across Seagrass Lagoon with Watershed Light enabled](previews/watershed-light-lagoon.png)

The [mountain lookout](previews/watershed-light-mountains.png) and [approaching hurricane](previews/watershed-light-storm.png) show the same site in a Continents world.

## Touring the biomes

Use **`/mcmax biomes here`** while exploring to read a short field note about the ground, plants or wildlife at your feet. It works without cheats. **`/mcmax biomes transition`** opens the four transition biomes in the guide.

| Transition | What changes as you walk |
| --- | --- |
| Wood Pasture | Birch stands open onto grassland with bluebells and daisies. Tree cover follows the wooded side of the boundary. |
| Fireweed Glades | Gaps between conifers and grassland hold pink fireweed and sweet berry bushes. Foxes and rabbits share the margins. |
| Sedge Carr | Low, dry stream and lake banks support alder, yellow marsh marigolds and cottongrass. Look for frogs in the cover. |
| Alpine Treeline | Low, wind-bent conifers thin toward the high rock. Look for white saxifrage cushions, scattered scree chips and small groups of goats. |

Every original biome has its own ground-cover palette. Mushrooms grow beneath copper beech, angular chips lie below the basalt and rounded pebbles interrupt shingle bars. Shallow reefs carry low coral fans. The new plants have original 32 × 32 pixel artwork and can be collected and replanted. Animal encounters use Minecraft’s spawning rules and mob caps. The Field Atlas now populates its plots with animals during generation.

The field tour shows [bluebells in Wood Pasture](previews/wood-pasture-040.png), [fireweed along a conifer clearing](previews/fireweed-glades-040.png) and [saxifrage at Alpine Treeline](previews/alpine-treeline-040.png). On Continents seed **731947**, a [natural strip of Sedge Carr](previews/sedge-carr-040.png) follows the bank at **X 5884, Y 67, Z 6344**.


Release 0.3.4 adds wind-shaped crests to Red Dune Sea, small gullies to Fernwood Ravines and Bamboo Gorges, and dry washes to Rainshadow Steppe. Bogs and fens have low hummocks, frost terraces and moraines have gravel ridges, and Granite Tors has split, layered granite stacks. These changes appear in newly generated terrain.

For a tour, create a Creative world with commands enabled and select **McMax 2 • Biome Field Atlas**. Open **`/mcmax biomes`**, select a family, then click a biome to travel. **`/mcmax visit poppy_fields`** goes straight to the poppy fields. All 76 surface, coastal, marine, abyssal and volcanic biomes have their own 192 × 192 block plots. The plots use the game's registered biome features and the same authored decorations as Continents. The atlas supplies compact slopes, shores and channels so a tour fits within a compact grid. Use Continents to test the natural geography, caverns, watershed and weather, or **McMax 2 • Waterworks Proving Ground** (`/watershed demo`) to tour six interactive dam, aqueduct, sluice, canal and irrigation stations.

In a **Continents** world, **`/mcmax biomes plains`** lists the five grasslands. Click **Nearest open plain** and press Enter, or enter **`/locate biome #mcmax2:open_plains`**. Individual biomes can be located the same way. Minecraft's locate command and atlas travel require command permissions. With commands disabled, the Field Atlas guide shows the X and Z coordinates for each plot.

| Grassland | What to look for |
| --- | --- |
| Chalk Downs | Short turf, chalk seams, low white outcrops and small white flowers |
| Bluegrass Prairie | Copper-headed little bluestem, blue cornflowers and purple alliums |
| Oxbow Meadows | Dark swales through green turf, blue orchids, ferns and daisies |
| Oatgrass Lea | Pale turf with arched golden wild oats, taller tussocks and scattered yellow flowers |
| Poppy Fields | Patches of red poppies with occasional cornflowers and open walking lanes |

Rolling inland ground can now host plains inside temperate regions and foothills. Steeper ridges, ice and the active watercourses retain their own biomes. Aspen parkland belongs to the woods and windcut palisades to the uplands. Each biome also has a ground pattern and material, including bands of ice, blackstone seams in basalt, gravel bars crossing pale sand, and muddy hollows under larches. Spruce bogs and aspen woods alternate between stands and clearings. Kelp shelves, seagrass lagoons and wind-bent coastal trees have distinct silhouettes.

Little bluestem, wild oats, cottongrass and heather are collectible plant blocks upgraded to crisp 32 × 32 pixel cutout textures matching the full 26-species ornamental flora, 7 wild forages, 6 four-stage berry bushes and aquatic/marine flora. Look for white cottongrass tufts in the mires and tamarack fens, and low mauve heather in upland drifts. Across rivers, reefs, abyssal trenches and land habitats, 38 custom wildlife species (including river trout, northern pike, sturgeon, bluefin tuna, emperor angelfish, reef octopuses, manta rays, giant nautiluses, field mice and raccoons that raid exposed food containers, plus rare Kraken and Abyssal Leviathan encounters in deep abyssal waters) inhabit their native biomes.

![Poppy Fields with open grassland and bands of cornflowers in the Biome Field Atlas](previews/field-atlas-poppies.png)

<details>
<summary>Plant texture source and art direction</summary>

The built-in image generator produced one transparent atlas. Each plant was trimmed, fitted to its in-game silhouette, and saved as a 16 × 16 cutout in [the block textures directory](src/main/resources/assets/mcmax2/textures/block). The files are little_bluestem.png, cottongrass.png, heather.png and wild_oats.png.

> One square 2-by-2 texture atlas for Minecraft naturalist field botany, transparent PNG. Four equal square cells, each with ONE complete tiny front-view plant sprite isolated on genuine transparent alpha. Upper left: little bluestem, three copper-cinnamon fuzzy seed stalks above slender dusty blue-green grass blades. Upper right: cotton grass, three distinct creamy round cotton tufts floating on fine upright olive stems and basal blades. Lower left: common heather, low wide spreading dwarf shrub of many individually readable muted mauve-pink flowering spikes and dark olive foliage. Lower right: wild oat grass, gracefully arching warm ochre oat panicles and slim straw-green blades. Draw original low-resolution pixel artwork, roughly 16 by 16 logical pixels per individual plant, shown scaled up with hard square pixels. Restrained vanilla-compatible earthy colors, blocky grouped highlights and shadows, bold readable silhouette at small in-game size. Each plant visibly rooted at center bottom of its own cell, generous transparent gutter between four cells. No ground, dirt, pots, plinth, horizon, lines, letters, text, labels, border, or shadow.

</details>

## Exploring seed 731947

| Place | Coordinates | What to look for |
| --- | --- | --- |
| [Mountain lookout](previews/mountain-vista.png) | X 5952, Y 108, Z −4040 | Face northeast at Minecraft yaw −130°. The summit around X 7520, Z −5356 is 2,047 blocks away. |
| [Oxbow Meadows](previews/oxbow-meadows.png) | X 5792, Y 68, Z 6304 | Open grassland northwest of Reed Fringe Lake. |
| [Reed Fringe Lake](previews/reed-fringe-lake.png) | X 5888, Z 6400 | Birch woods, wildflowers and wet margins. |
| [Dolomite Spires](previews/alpine-stream.png) | X 7400, Z −4400 | Warm-grey bedded dolomite, groves and mountain streams. |
| [Striated Glacier](previews/striated-glacier.png) | X −16732, Y 356, Z −3936 | The sampled ice column contained thirteen layers of packed and blue ice. |

Woodlands have fallen nurse logs and clearings, wetland cypress have exposed roots, scree fans follow the slope and coral grows in clustered shelves. Most land biome regions are about 12% narrower than the first release. Mountain slopes gain one block of relief per twelve blocks above Y 140, up to 18 extra blocks.

## Landmarks

The Fell Bothy shelters mountain travelers beneath a slate-colored roof. The Reed Landing has timber pontoons and a thatched working deck. The Sunworn Aqueduct crosses dry country in three sandstone arches. The Woodcutters’ Kiln has a domed stone hearth and wood ricks. The Headland Beacon carries a lantern under a weathered copper hood. Use the command /locate structure with the identifiers mcmax2:fell_bothy, mcmax2:reed_landing, mcmax2:sunworn_aqueduct, mcmax2:woodcutters_kiln or mcmax2:headland_beacon.

## Water and weather

Open inland water transfers in eighths of a block and shares flow among the lowest neighboring cells. Oceans act as reservoirs. Springs and melting ice feed channels, and currents push boats and swimmers. On glaciers near players, snow can compact into ice, thick ice can advance downhill, and exposed ice can release meltwater. Edited surface columns receive protection from ice movement.

Inland lake basins vary in orientation, curvature, width and depth. A basin with a spill saddle aligns along the outlet. Glacial tarns expose gravel and stone beneath the water. Reed-fringed lakes have sandy or muddy shallows, clay beds and patches of aquatic plants. Rain can raise an existing inland water surface by up to three blocks. A drained surface must receive water again before this runoff rise can occur. Wind-driven coastal surge and impoundment behind a dam are separate processes. Existing saved chunks retain their generated shorelines.

In 0.3.5 the outside of a bend cuts a deeper bed, while the inside bank has slower water and shallow deposits. Steep streams can descend in short rock steps. At a tributary mouth a submerged fan of sand and gravel carries a weak current into the lake. Shelves vary around the shore, and larger basins can retain small islets. These shapes and sediments appear in new chunks. The current calculation also applies when revisiting existing watercourses.

In the 0.3.5 world on Continents seed **731947**, visit **X 5941, Y 81, Z 6415** and look northwest across the [lake and its inlets](previews/inland-water-035.png). The basin reaches seven blocks deep at X 5909, Z 6383. The [nearby riverbank](previews/river-bend-035.png) is a short walk west at **X 5842, Y 73, Z 6425**.

Build a dam from the riverbed into both banks. Water backs up behind the wall, and downstream flow falls as the reservoir fills. Overtopping or an underwater breach can restore flow. To dig a canal, open a bank at or below the surface and cut inland. A blind cut can fill immediately from the intake. A continuous cut reaching another, lower watercourse can divert part of the flow. A sill above the available waterline stops it. Use the `/watershed` command in the channel to read its waterline, estimated width, local depth and any routed diversions.

Storms span 29 atmospheric conditions — from valley fog, drizzle, heatwaves, volcanic ashfall, and clear-night Aurora Borealis curtains to haboob sandstorms, arctic whiteout blizzards, rotating green-slate supercells, 3D depth-tested Tornadoes (with swirling vortex suction, debris collars, and foliage swaths), and Category 4 Hurricanes featuring towering 360° stadium eyewalls, spiral rainbands, calm sunlit eyes, storm surge, and shelter-muffled procedural OGG Vorbis audio.

| Command | Purpose |
| --- | --- |
| /mcmax weather | Local conditions, temperature, pressure, wind, and nearby tornado/hurricane distance. |
| /mcmax forecast | Conditions now and 3, 10 and 20 minutes ahead. |
| /mcmax storm hurricane | Operator: send a Category 4 hurricane toward the player (eyewall + calm eye). |
| /mcmax storm tornado | Operator: spawn an active EF3 supercell tornado funnel tracking past your position. |
| /mcmax storm supercell / blizzard / sandstorm / heatwave / aurora | Operator: trigger severe storms, heatwaves, or night Aurora Borealis curtains. |
| /mcmax storm clear | Resume natural regional weather. |
| /mcmax-horizon | Inspect Distant Horizons radius and generation mode. |

## Visibility and performance

In a Java 21 terrain-sampler benchmark, a warmed 512 × 512 block sloping valley took 44–46 ms to sample in 0.4.1 and 25–27 ms in 0.5.0. Each run used the median of nine traversals after three warm-ups. This measures river and lake geometry on a single thread. Minecraft rendering, inference and chunk decoration are outside that timing. At the river-mouth viewpoint the RX 6600 recorded 70 FPS median and 38 FPS in the slowest of 38 one-second readings at 1080p with Watershed Light and Distant Horizons.

On the RX 6600 at 1920 × 1080, the 0.4.1 high-cloud walk across 254 blocks of prairie and woodland measured 70.9 FPS median and 52.4 FPS in its slowest one-second interval. The slowest individual frame took 55.7 ms. The earlier 0.4.0 clear-weather walk on the same route measured 63.3 FPS median and 34.9 FPS in its slowest interval. Both used Watershed Light, Watershed 32, C2ME and Distant Horizons. [Compare the prairie arrival](previews/prairie-arrival-041.jpg).

At 1920 × 1080 with Watershed Light and Distant Horizons, release 0.4.0 measured 67 FPS median and 42 low on the natural Sedge Carr bank. The three transition views in the Field Atlas each measured 70 FPS median, with lows of 65–67. These are one-second readings after arrival on the RX 6600.

The pack uses 12 chunks of ordinary terrain, 6 chunks of simulation and a 256-chunk Distant Horizons radius with three generation threads. A coarse elevation map from Terrain Diffusion shows distant ridgelines while Distant Horizons builds detailed terrain. Rain and fog reduce visibility.

The local launcher, fresh pack imports and release playtests default to 1920 × 1080. In the 0.3.5 Continents playtest on the RX 6600, the lake overlook measured 64 FPS median and 36 low. The riverbank measured 65 median and 39 low, and a hurricane at the river measured 66 median and 37 low. All three used Watershed Light and Distant Horizons. These are one-second FPS readings collected after arrival, excluding initial loading and teleport stalls.

On the Radeon RX 6600 at 1280×720, the 0.3 continental route with C2ME and generational ZGC recorded scene medians of 67–72 FPS and a lowest one-second sample of 50 FPS. After adding the four plant blocks, the repeated natural Oxbow Meadows visit measured 56 minimum and 72 median, and the atlas poppy plot measured 71 minimum and 72 median. Sampling starts ten seconds after arrival. Startup, immediate teleport stalls and fast continuous exploration fall outside those figures.

## Build and verification

Run these from the project root with a Java 21 JDK. The dependency preparation script verifies the pinned publisher hashes.

~~~powershell
.\tools\prepare-dependencies.ps1
.\gradlew.bat build
.\gradlew.bat -Pplaytest -PwithDH releaseSmoke
~~~

The build produces both release JARs and the launcher pack. The smoke test creates a disposable world, checks finite water, dams, excavated channels, glacier behavior, structure templates, far terrain and a hurricane passage, and saves actual game screenshots. Test classes are excluded from the player JARs.
