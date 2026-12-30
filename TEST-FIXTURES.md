# Full bytecode regression fixtures

The default `test` task runs 27 public tests. `fullRegression` runs all 35, including eight tests that require the following locally supplied Minecraft-derived bytecode. The files are not distributed with this project.

| Relative path | Provenance | SHA-256 |
| --- | --- | --- |
| AUDIO-02.7R/report/SoundManager-final.class | Minecraft 1.7.10 / Forge 1614 SoundManager after the historical transformer chain, before the Audio Fix patch | 30518095abde8713a45cd2f88a34317d54fb0f8a0441d8823151ac52f07b9b76 |
| AUDIO-02.3R/evidence/forge-patched/btk.class | Minecraft 1.7.10 / Forge 1614 Forge-patched obfuscated SoundManager$1 | faacde948d28f7d56a5a4116354b80049f63395c39900c85b16edb3bcbcade4d |

Obtain Minecraft and Forge through their authorized channels and use only class files you are entitled to inspect locally. If you have the original AUDIO-02.7R and AUDIO-02.3R evidence archives, extract those two entries under a private directory with the relative paths above. The second fixture is remapped in the test to the expected development names. A vanilla class from a different transformation stage is not interchangeable. For a newly captured fixture, reproduce the same Forge 1614 transformation stage and verify both hashes before use. If the hashes differ, investigate the class provenance rather than changing the expected hashes.

Run on Windows

    gradlew.bat fullRegression -PaudioFixFixtureRoot=C:/private/fixtures

Or set AUDIOFIX_FIXTURE_ROOT to the private root and run `gradlew.bat fullRegression`. Missing or mismatched files fail the task. Never commit or redistribute these files.
