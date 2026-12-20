# Haligtree chamber R6 and natural descent R7

The arena is authored offline and exported as eighteen fixed structure pieces and
one metadata root for each supported Minecraft version. Runtime Java loads the NBT;
it does not regenerate roots, terrain or material noise. See the
[Chinese build and command guide](../../../docs/arenas/malenia-arena.md).

`build_arena.py` owns the layout, custom block models and three flower-clump variants.
Each clump has 7, 9 or 11 plants, with four block rotations and varied plant heights,
widths and angles. The four 16x16 tiles use [native pixel grids](../../blocks/shrines.json).
The [archived prompts](textures/PROMPTS.md) document an earlier version.
`manifest.json`
records dimensions, anchors, block counts and exact output hashes. Rerunning the
exporter is deterministic and overwrites only this arena's resources.

R7 (2026-12-11) changes the natural descent only. Four three-wide stair
loops descend seven blocks each and return to the next main landing.
The chapel connects Y=48 to 41, the archive 34 to 27, the double bridge
27 to 20 and the drain 20 to 13. Follow the bridge undercroft to the
western stairs and turn through the flower gallery for the final two steps.
The dry channels use oxidized copper. The flower grotto is decorative.
The main route and all four detours use 246 stair blocks in total.

R6 (2026-12-11) frames the northern seat with forked roots and a recessed
golden motif. Growth rings follow the solid ceiling. The banks have moss,
flower drifts and winding paths around the original 273 pool slabs. Inlaid
stonework marks the prayer tile. The natural variant adds a covered root
entrance and inset lights on the eight stair flights. All 162 stair blocks,
the standing anchors and the combat clearances retain their previous layout.

R5 (2026-10-18) removes the two overhead strands crossing the combat hall below
the ceiling. Wall-root buttresses remain, and overlapping shell/wall-root blocks
are restored by the exporter. The change is confined to Y=25..33; the floor,
pool, anchors and minimum 19-block clearance are preserved. A six-face geometry
connectivity check found no detached solid blocks after removal. Both manual
and natural-generation templates include the change; saved buildings are not rebuilt.

R4 (2026-10-17) fills the central depression up to the outer shore and vestibule.
All combat floor blocks sit at Y=3: dry standing height is Y=4, and only the
273 waterlogged bottom slabs have a lower surface at Y=3.5. The foundation is
solid, and roots yield to the raised flight envelope. The minimum clearance
across the radius-26 combat floor is 19 blocks in both variants. Flowers, lights,
center/spawn anchors and the aerial reference move up with the floor; the entry
anchor is `(0,4,23)`. Fog gate `(0,4,31)`, exit `(0,4,-25)`, and surface entry
`(3,58,46)` retain their positions. Two three-wide approach steps connect the
vestibule to the return staircase, with a total rise of 54 blocks. Existing saved
buildings are not rebuilt. The structure origin remains `(0,0,0)`, below the floor.

```powershell
python tools/malenia/arena/build_arena.py
python -B tools/blocks/build_blocks.py haligtree_root haligtree_silt haligtree_white_petals haligtree_altar
$runtime = (Get-Content versions/1.20.1-forge/build/checks/runtime-classpath.txt -Raw).Trim()
$output = 'build/checks/malenia-arena-flat'
New-Item -ItemType Directory -Path $output -Force | Out-Null
$checkPath = "$output;src/main/resources;versions/1.20.1-forge/build/classes/java/main;$runtime"
javac -encoding UTF-8 -cp $checkPath -d $output tools/malenia/tests/ArenaAssetCheck.java
java -cp $checkPath ArenaAssetCheck
.\gradlew.bat -PmaleniaSurfaceCheck -I tools/malenia/arena/gametest.init.gradle :1.20.1-forge:runMaleniaArenaTest --offline
.\gradlew.bat :1.20.1-forge:build :1.21.1-neoforge:build --offline
```

Java 25 is used to launch Gradle and the standalone checks. The asset check
uses the existing exported Forge runtime classpath and compiled main classes. GameTest adds test sources and
a one-block fixture only for that invocation, under `build/malenia-arena-gametest`;
normal release builds must run afterwards without the init script. Pass
`-PmaleniaWorldgenCheck` for the separate `build/malenia-worldgen-gametest` world.
R2 uses `-PmaleniaSurfaceCheck` and `build/malenia-surface-gametest` so older saved
template snapshots do not mask the new pool. Do not reuse the R1 test world for R2.
The fixture includes noise-generated dimensions with fixed dark-forest and plains
biomes to test natural structure placement and biome rejection.

The four preview frames use the exported voxel composition and shipped textures
with illustrative lighting. A fifth close-up reads the actual three flower model
JSON files. They show entrance, water/flowers, reverse view and cutaway. They are
not screenshots from a client world. Only preview
lighting and cutaway clipping are synthesized; they are not exported into NBT.

The natural-generation variant uses `worldgen_root` and nineteen fixed pieces.
It reuses thirteen original pieces and replaces five. The extra 31×27×17
upper piece contains the 15×27×17 entrance and two underground vaults.
Only those three volumes are written, leaving the terrain above the vaults
intact. The surface anchor remains `surface_entry=(3,58,46)`.
`worldgen_manifest.json` records the volumes, landings, routes and hashes.
All geometry is authored offline.

Worldgen defaults to dark forest, random spread spacing 48 / separation 16,
frequency 0.5, with dry supported terrain, roof cover and entrance slope checks.
See the Chinese guide for datapack paths and `/locate`. Natural pieces preserve
their template snapshots in chunk saves. Operator undo applies only to manual
placements; it is separate from natural structure saves.

Sneak-use the prayer tile below `fog_gate` with a main-hand rune fragment to summon
and bind Malenia. `malenia_offerings` is the overridable item tag. Existing R1
structures accept the original polished-andesite tile at that exact anchor.
Copied altar blocks cannot summon. The tile is a full-height block using the new
prayer-stone top; it does not alter the walkway collision surface.

The pool contains 273 bottom `haligtree_silt_slab` blocks with `waterlogged=true`.
The collision floor is half a block below the shore, backed by a full foundation
and full-block banks. The water is a real vanilla fluid with biome tint. Ground
navigation recognizes solid slab support; landing projection uses its actual
0.5-block collision height. The template loader allows only contained, bottom,
waterlogged silt slabs and rejects arbitrary physical fluids. Manual placement
continues to reject existing fluids in the destination before overwriting it.

`haligtree_shallow_water` remains registered for old world saves but is absent
from new templates and the creative tab. Existing chambers keep their saved
geometry; their shared flower models and textures update immediately. Build a
new chamber or explore new chunks to obtain the current geometry.

Dimension-local saved data records one boss UUID per origin. Chunk unload keeps
ownership; destructive removal releases it. The bound entity persists anchors
and reads arena settings from current configuration, rejects duplicate owners, constrains movement/targeting,
projects aerial attack landings onto the chamber floor, and resets to its spawn
after the configured empty-arena grace period. Unload resets the fight by default.
The logical combat volume has a 31-block radius and extends 48 blocks above the saved arena origin. Boss
leashing, participant and target scans, opening clearing and local landing searches
share that height; this does not change the authored chamber blocks.
Manual undo rejects occupied chambers. Battle doors, encounter damage logging,
block restoration and a custom sky are not implemented.
