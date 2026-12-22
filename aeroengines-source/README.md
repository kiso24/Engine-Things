# Aero Engines (NeoForge 1.21.1, needs Create 6.0.10+)

Not yet compiled or tested in game.

## Build
* Local: install JDK 21 and Gradle 8.14, run `gradle build`. The jar lands in `build/libs/`.
* GitHub: upload this folder (including `.github`) to a repository, open the Actions tab,
  and download the `aeroengines-jar` artifact.

## Play
* Put fuel in with a bucket, pipe or hose. Any fluid except water.
* Redstone signal = start and throttle. The front face is the output shaft.
* Inline, Boxer, V-Bank, A-Bank: line up to 3 behind each other, same direction.
* Radial, Large Radial, Rotary: right-click with Engine Pistons; crouch + empty hand removes one.
* Hose Connector: place on a tank. Empty-hand click switches orange (pulls out) and cyan (pushes in).
* Fluid Hose: click one connector, any hooks, then a connector of the other colour.
  Crouch-click a connector to remove the hose.
* To ban more fuels, add them to the fluid tag `aeroengines:not_engine_fuel`.

## Changing balance or looks
Numbers: `EngineType.java`. Models and textures: `python3 gen.py` (needs numpy and Pillow).
