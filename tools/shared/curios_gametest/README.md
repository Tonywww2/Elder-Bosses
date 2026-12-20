# Curios runtime checks

`CuriosDataPackCheck.java` is a quick resource check without a game world. Compile
and run it with the project's existing Gson dependency. It verifies that all
shipped Curios data appends `head`/`charm` equipment tags and `great_rune` arc tags
for Forge and NeoForge. Both versions agree and retain `replace: false`.
The only slot defined and assigned by this mod is the new `great_rune` slot:
one functional position, no cosmetic position, assigned to players.
Output classes belong under `build/`; this source is not packaged in the mod.

Existing equipment uses the instance's `head`/`charm` slots without creating or
expanding those slots. The new Great Rune Arc uses its own dedicated slot and
registers a Curios body renderer. See `docs/great-runes.md` for attunement,
NBT capacity and combat behavior.

These opt-in Forge GameTests load the real Curios mod, mixins and data packs in a
temporary world under `build/curios-<case>-gametest-run`. No existing game saves are used.
They require two existing `charm` slots and one existing `head` slot supplied by
the test instance's Curios settings; the fixture does not add them. A fresh
instance without those slots fails with an explicit prerequisite message.
They check existing slot access, material rejection, current functional attribute modifiers,
duplicate rejection, cosmetic slots, non-scaling stack counts, equip/unequip,
inventory save/load, weapon attributes and the three remembrance recipes. Equipment
values are loaded from real TOML fixtures, including fractional weapon damage,
modified durability/enchantability and zero bonuses. The Putrescence Cleaver
checks cover its charm slot, duplicate rejection, and absence of durability
and held weapon attributes. The TOML fixtures exercise its per-slash damage
ratio, radius, interval and cooldown under `equipment.curios.putrescence_cleaver`.
The checks also cover packet
serialization, logical-side isolation and disconnect cleanup of client settings.

With Java 25 selected for Gradle:

```powershell
.\gradlew.bat -I tools/shared/curios_gametest.init.gradle :1.20.1-forge:runCuriosTest
.\gradlew.bat -I tools/shared/curios_gametest.init.gradle -PequipmentConfigCase=custom :1.20.1-forge:runCuriosTest
.\gradlew.bat -I tools/shared/curios_gametest.init.gradle -PequipmentConfigCase=zero :1.20.1-forge:runCuriosTest
.\gradlew.bat -I tools/shared/curios_gametest.init.gradle -PwithoutCurios -PequipmentConfigCase=custom :1.20.1-forge:runCuriosTest
```

The final run excludes Curios from the runtime, verifies that its API classes
are absent, and checks successful loading, weapons and crafting. Its world is
stored separately in `build/curios-absent-custom-gametest-run`. The init script
copies the selected fixture over this test world's common config before each run.

Only these test invocations include the fixture sources and empty template.
Run the normal build without the init script afterwards to remove test classes
and resources from the output. Never build a release JAR with this init script.

```powershell
.\gradlew.bat :1.20.1-forge:build :1.21.1-neoforge:build
```

NeoForge compilation and packaged resources are checked separately. These tests
do not constitute a visual review of the Curios inventory or worn models.
