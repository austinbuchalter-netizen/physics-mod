# Laws of Reality

A Fabric mod about bending gravity and friction with configurable physics fields.

Status: Milestone 6 (menu and energy). Gravity and friction fields work, are set in a menu and use fuel.

## Requirements

- JDK 25, used both to run Gradle and to compile
- Internet access on the first build, to download Gradle, Minecraft and Fabric

| Component | Version |
| --- | --- |
| Minecraft | 26.4.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.1+26.4.1 |
| Fabric Loom | 1.20-SNAPSHOT |
| Gradle (wrapper) | 9.9.4 |

Versions are set in `gradle.properties` and `gradle/wrapper/gradle-wrapper.properties`.

## Commands

On Windows, use `.\gradlew.bat` in place of `./gradlew`.

| Command | Result |
| --- | --- |
| `./gradlew build` | Compiles the mod, runs the unit tests and server game tests and puts the jar in `build/libs/` |
| `./gradlew runClientGameTest` | Opens a client, runs the client tests and takes screenshots |
| `./gradlew runClient` | Starts a development client with the mod loaded |
| `./gradlew runServer` | Starts a development server (accept the EULA in `run/eula.txt` first) |

When the client starts, the log should contain both of these lines:

    Laws of Reality: common setup complete
    Laws of Reality: client setup complete

## Content

| Item | Recipe (rows, top to bottom) |
| --- | --- |
| Law Engine | iron ingot, amethyst shard, iron ingot / amethyst shard, diamond, amethyst shard / iron ingot, redstone block, iron ingot |
| Gravity Field Generator | iron ingot, phantom membrane, iron ingot / phantom membrane, amethyst block, phantom membrane / iron ingot, redstone block, iron ingot |
| Friction Field Generator | iron ingot, packed ice, iron ingot / slimeball, amethyst block, slimeball / iron ingot, redstone block, iron ingot |
| Physics Analyzer | empty, amethyst shard, empty / copper ingot, glass pane, copper ingot / copper ingot, redstone dust, copper ingot |
| Black Hole | crying obsidian, ender eye, crying obsidian / ender eye, nether star, ender eye / crying obsidian, ender eye, crying obsidian |

The three machines need an iron pickaxe or better to drop, and the Black Hole needs a diamond one.

## Using machines

| Action | Result |
| --- | --- |
| Use a machine | Opens its menu: law, radius (1 to 32), intensity (1 to 100), fuel and on/off |
| Sneak and use a machine with empty hands | Switches it on or off |
| Use the Physics Analyzer on a machine | Shows its field in chat |

New machines have a radius of 16 blocks and full intensity.

### Fuel

| Fuel | Runs a 16-block field at 100% for |
| --- | --- |
| Redstone dust | 30 seconds |
| Coal or charcoal | 1 minute |
| Blaze rod | 1.5 minutes |
| Block of redstone | 4.5 minutes |
| Block of coal | 9 minutes |

- The cost grows with the area and the intensity: twice the radius costs four times as much, and half the intensity costs half.
- Machines only burn fuel while they are on. A machine that runs out stays switched on and starts again when it gets fuel.
- Hoppers can add fuel. Breaking a machine drops the fuel in its slot, but the energy of the item it is burning is lost.

## What fields affect

Fields act on players, mobs and dropped items. Arrows, boats, minecarts, falling blocks and other entities are not affected.

**Overlap rule:** every field pulls a value (gravity or friction) toward its own target, weighted by its strength at that spot. If the strengths add up to less than 100%, the vanilla value fills the rest; otherwise the result is the weighted average of the targets. Stacking fields makes an effect more complete, never stronger than one field at 100%. Gravity and friction are calculated separately, so they combine freely: a weightless player in a low-friction field drifts, and in a high-friction field stops.

## Gravity

| Law | Effect at 100% intensity |
| --- | --- |
| Gravity Nullification | No gravity. At 50%, half gravity. |
| Gravity Inversion | Gravity pulls up. At 50%, it cancels out; below that, it only weakens gravity. |
| Normal Gravity | Vanilla gravity. Weakens other gravity fields that overlap it. |

- A field fades out over its last 2 blocks. In an inverted field, things rise until gravity balances, about 1 block below the top. They sway around that point and come to rest within about 30 seconds.
- The targets for the overlap rule are 0 (nullified), -1 (inverted) and 1 (normal).
- Rising by inverted gravity stops accelerating at 0.8 blocks per tick, and air drag holds it to about 13 blocks per second.
- Fall distance only builds up in proportion to the remaining gravity, and being lifted resets it. Distance fallen before entering a field still counts.

Limitations that come from Minecraft's engine:

- Entities do not turn upside down and cannot walk on ceilings. The game only knows ground below the feet, so on a ceiling they move as if in the air and cannot jump.
- Creative flight ignores gravity, so it ignores these fields too.
- The game calculates a player's own movement on their client. The server decides which fields exist and sends them to clients, and vanilla's movement checks still apply.

## Friction

"Retention" is the share of horizontal speed left after each tick. Vanilla has about 0.55 on normal ground, 0.89 on ice and 0.91 in the air.

| Law | Retention at 100% intensity | Feels like |
| --- | --- | --- |
| Low Friction | 0.96 | Slipperier than ice: slow to start, faster than walking once moving, long slides |
| High Friction | 0.1 | Walking at about half speed, stopping almost at once |

- Friction works on the ground and in the air, but not while swimming, gliding or flying in creative mode.
- Low friction also gives less grip, as vanilla ice does. That keeps the top speed limited.
- Low friction never slows something that is already more slippery, and high friction never loosens something that already sticks.

## Black hole

**This destroys everything around it and cannot be undone. Back up a world before trying it.**

Placing the block is safe. Light it with flint and steel, a fire charge or redstone, like TNT. The whole event takes about 21 seconds:

| Time | What happens |
| --- | --- |
| 0 to 2 s | It forms and starts to pull entities within 36 blocks |
| 2 to 14 s | It swallows every block within about 18 blocks, from the inside out |
| 14 to 16 s | It collapses to a point |
| 16 to 21 s | It explodes and tears out a crater with a radius of about 60 blocks. Entities up to 80 blocks away can be hurt |

- Swallowed blocks and the contents of chests are gone. Nothing drops.
- Bedrock and other blocks that cannot be broken in survival mode stay. Data packs can protect more blocks with the tag `laws-of-reality:black_hole_immune`.
- Mobs and players who reach the center are crushed. Creative players who are flying are not pulled.
- It cannot be lit when the game rule that lets TNT explode is off.
- It stops while its chunk is unloaded and continues when the chunk loads again.
- Removing the blocks takes at most 25 ms of each 50 ms tick. On a slow computer the crater takes longer to finish instead of freezing the game.
- The area stays loaded until the crater is finished.
- Radii, times and pull strength are constants in `BlackHoleTimeline`.

### The Blender animations

The black hole and the explosion are rendered in Blender by `tools/blender/effects.py` (tested with Blender 5.3.1). Both are sheets of pictures in `src/main/resources/assets/laws-of-reality/textures/entity/`, and the game always turns them toward the player.

Run these in the project folder. If `blender` is not found, use the full path of the Blender program, for example `"C:\Program Files\Blender Foundation\Blender 5.3\blender.exe"`.

| Command | Result |
| --- | --- |
| `blender --python tools/blender/effects.py -- black_hole --open` | Opens the black hole scene in Blender |
| `blender --python tools/blender/effects.py -- explosion --open` | Opens the explosion scene in Blender |
| `blender --background --python tools/blender/effects.py -- explosion --frames 3 11 27 --out preview` | Quickly renders three frames into the folder `preview` |
| `blender --background --python tools/blender/effects.py -- explosion` | Renders every frame and replaces the texture in the mod |

- Colors, brightness, speed and shape are settings at the top of the script.
- A supported graphics card is used automatically. On a processor alone the black hole takes hours, because its gravity is made of 96 nested glass shells that bend the light like the real thing.
- `black_hole.png` has 8 x 4 frames, loops, and shows the black sphere centered at 27.7% of the frame's width. `explosion.png` has 8 x 6 frames and plays once in 5 seconds. Frames are 384 pixels wide, but any size works. The frame counts are also in `BlackHoleRenderer`.
- To use your own render, replace the picture and keep its layout, with a transparent background.
- The ring of the explosion is `shockwave.png`, which is not made in Blender.

## How fields work

- A field is a sphere centered on its machine. An entity is inside when its position (its feet) is inside.
- `FieldMachineBlockEntity` holds the only saved copy of the settings, uses energy each tick and publishes a `PhysicsField` snapshot when it loads or changes.
- `FieldManager` tracks the loaded fields of one dimension. It is attached to the level, so it goes away with the world.
- `EntityMixin`, `LivingEntityMixin` and `ItemEntityMixin` change the gravity and friction values that vanilla already uses, on both the server and the client. `GravityPhysics`, `FrictionPhysics` and `LawBlending` hold the math.
- `FieldMachineMenu` sends the values to the player who has the menu open. Changes go through vanilla menu buttons, and the server checks each one.
- `FieldIndex` finds the fields at a position by reading one 16-block cell. Nothing scans blocks.
- A field exists only while its machine's chunk is loaded. The radius limit of 32 guarantees that this chunk is loaded for any entity that can move.

## License

CC0-1.0. See `LICENSE`.
