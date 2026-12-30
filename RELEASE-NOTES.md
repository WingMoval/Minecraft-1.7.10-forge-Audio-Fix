# Audio Fix v0.1.0-beta

Pre-release for Minecraft 1.7.10, Forge 10.13.4.1614 and Java 8.

Audio Fix defers overlapping audio initialization and resource reloads to prevent duplicate OpenAL contexts in the identified race.

Download `audiofix-1.7.10-0.1.0-beta.jar` and place it in the instance's `mods` folder. Remove older copies. No test Mod or Java Agent is needed.

SHA-256: `3969d5709c2fd2be9d3b1b4c671d141b072330f6d356bec5160c272c7b574289`

On Windows, verify with `Get-FileHash audiofix-1.7.10-0.1.0-beta.jar -Algorithm SHA256`.

Other OpenAL or driver failures may persist. Native leaks have not been fully excluded, a prior Windows blue screen remains unexplained, and GTNH compatibility is untested.

Report issues at https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/issues .

Licensed under the MIT License.
