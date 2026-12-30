# Audio Fix

[简体中文](README.zh-CN.md)

A lightweight client-side audio fix for Minecraft 1.7.10 Forge. It guards asynchronous SoundManager initialization and defers overlapping reloads to prevent duplicate OpenAL context creation.

## Supported environment
Minecraft 1.7.10, Forge 10.13.4.1614, Java 8. Tested with Zulu 8u514 on Windows. GTNH and other modpacks are untested.

## Installation and use
Download the [Beta release JAR](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/releases/tag/v0.1.0-beta). Place `audiofix-1.7.10-0.1.0-beta.jar` in the `mods` folder of your Minecraft 1.7.10 Forge instance and start the client normally. No test mod, Java Agent or configuration is required. Remove older Audio Fix / Legacy Audio Fix copies first.

## Limits
This targets a particular initialization race. Other OpenAL, driver and native failures may remain. Native resource leaks have not been fully ruled out. A prior Windows blue screen remains unexplained. Compatibility with other audio coremods is unverified.

## Build

Use a Java 8 JDK and the included Gradle 8.7 wrapper. Public dependencies are resolved from Minecraft Forge Maven, Minecraft Libraries and Maven Central.

On Windows run `gradlew.bat clean test jar`. On Unix run `./gradlew clean test jar`. The public suite runs 27 tests. For all 35 tests, prepare the separately authorized fixtures described in [TEST-FIXTURES.md](TEST-FIXTURES.md) and run `gradlew.bat fullRegression -PaudioFixFixtureRoot=<directory>`. Missing or mismatched fixtures fail the full regression task. The published source and JAR contain no Minecraft classes or bundled dependencies.

## Bug Investigation and Evidence

[Technical investigation](docs/BUG-INVESTIGATION.md) · [Public evidence index](docs/evidence/EVIDENCE-INDEX.md) · [Implementation notes](TECHNICAL.md)

## License

Audio Fix is distributed under the [MIT License](LICENSE). Third-party dependencies retain their own licenses.

## Feedback
Report issues at https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/issues with the Minecraft/Forge/Java versions, mod list and relevant logs. Remove personal information before sharing.
