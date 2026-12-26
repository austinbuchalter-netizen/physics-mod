# Laws of Reality

A Fabric mod about bending gravity and friction with configurable physics fields.

Status: Milestone 4 (gravity). Gravity fields work. Friction fields can be switched on but do nothing yet.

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

The three machines need an iron pickaxe or better to drop.

## Using machines

| Action | Result |
| --- | --- |
| Use a machine | Switches its field on or off |
| Sneak and use a machine with empty hands | Selects the next law |
| Use the Physics Analyzer on a machine | Shows its field in chat |

Until the settings screen exists, operators can set the radius (1 to 32) and intensity (1 to 100) with a command:

    /data merge block <x> <y> <z> {radius:12,intensity:50}

## Gravity

| Law | Effect at 100% intensity |
| --- | --- |
| Gravity Nullification | No gravity. At 50%, half gravity. |
| Gravity Inversion | Gravity pulls up. At 50%, it cancels out; below that, it only weakens gravity. |
| Normal Gravity | Vanilla gravity. Weakens other gravity fields that overlap it. |

- Fields act on players, mobs and dropped items. Arrows, boats, minecarts, falling blocks and other entities are not affected.
- A field fades out over its last 2 blocks. In an inverted field, things rise until gravity balances, about 1 block below the top. They sway around that point and come to rest within about 30 seconds.
- **Overlap rule:** every field pulls gravity toward its own target (nullified 0, inverted -1, normal 1), weighted by its strength at that spot. If the strengths add up to less than 100%, vanilla gravity fills the rest; otherwise the result is their weighted average. Stacking fields never goes past normal or fully inverted gravity.
- Rising by inverted gravity stops accelerating at 0.8 blocks per tick, and air drag holds it to about 13 blocks per second.
- Fall distance only builds up in proportion to the remaining gravity, and being lifted resets it. Distance fallen before entering a field still counts.

Limitations that come from Minecraft's engine:

- Entities do not turn upside down and cannot walk on ceilings. The game only knows ground below the feet, so on a ceiling they move as if in the air and cannot jump.
- Creative flight ignores gravity, so it ignores these fields too.
- The game calculates a player's own movement on their client. The server decides which fields exist and sends them to clients, and vanilla's movement checks still apply.

## How fields work

- A field is a sphere centered on its machine. An entity is inside when its position (its feet) is inside.
- `FieldMachineBlockEntity` holds the only saved copy of the settings and publishes a `PhysicsField` snapshot when it loads or changes.
- `FieldManager` tracks the loaded fields of one dimension. It is attached to the level, so it goes away with the world.
- `EntityMixin` changes the gravity value that vanilla already uses, on both the server and the client. `GravityPhysics` and `LawBlending` hold the math.
- `FieldIndex` finds the fields at a position by reading one 16-block cell. Nothing scans blocks, and nothing runs per tick.
- A field exists only while its machine's chunk is loaded. The radius limit of 32 guarantees that this chunk is loaded for any entity that can move.

## License

CC0-1.0. See `LICENSE`.
