# Laws of Reality

A Fabric mod about bending gravity and friction with configurable physics fields.

Status: Milestone 2 (basic content). The machines and the Physics Analyzer can be crafted and placed, but do nothing yet.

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
| `./gradlew build` | Compiles the mod, runs the server game tests and puts the jar in `build/libs/` |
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

## License

CC0-1.0. See `LICENSE`.
