# Laws of Reality

A Fabric mod about bending gravity and friction with configurable physics fields.

Status: Milestone 1 (project setup). There is no gameplay content yet.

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
| `./gradlew build` | Compiles the mod and puts the jar in `build/libs/` |
| `./gradlew runClient` | Starts a development client with the mod loaded |
| `./gradlew runServer` | Starts a development server (accept the EULA in `run/eula.txt` first) |

When the client starts, the log should contain both of these lines:

    Laws of Reality: common setup complete
    Laws of Reality: client setup complete

## License

CC0-1.0. See `LICENSE`.
