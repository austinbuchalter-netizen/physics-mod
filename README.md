# Laws of Reality

A Fabric mod about bending gravity and friction with configurable physics fields.

Status: Milestone 3 (field system). Machines create real, saved fields, but fields do not affect movement yet.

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

## How fields work

- A field is a sphere centered on its machine. An entity is inside when its position (its feet) is inside.
- `FieldMachineBlockEntity` holds the only saved copy of the settings and publishes a `PhysicsField` snapshot when it loads or changes.
- `FieldManager` tracks the loaded fields of one dimension. It is attached to the level, so it goes away with the world.
- `FieldIndex` finds the fields at a position by reading one 16-block cell. Nothing scans blocks, and nothing runs per tick.
- A field exists only while its machine's chunk is loaded. The radius limit of 32 guarantees that this chunk is loaded for any entity that can move.

## License

CC0-1.0. See `LICENSE`.
