# Audio Fix — Bug Investigation

[中文](BUG-INVESTIGATION.zh-CN.md)

[Evidence index](evidence/EVIDENCE-INDEX.md)

## 1. Abstract

Audio Fix addresses a particular race in Minecraft 1.7.10 Forge audio startup. A second initialization can reach LWJGL while the first OpenAL context is still active. LWJGL rejects the second creation. The fix guards initialization, defers overlapping reloads and serializes cleanup and restart. Historical traces show the failure and a later instrumented run shows a deferred reload completing. The evidence applies to Forge 1614 and the tested environment. [E01](evidence/01-original-error/error.txt), [E02](evidence/03-race-observation/pre-fix.jsonl), [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl), [E05](evidence/04-fix-validation/lifecycle.jsonl), [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml), [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md)

## 2. Bug discovery

The investigation focused on intermittent startup audio failures. The earliest retained direct failure used here is the controlled AUDIO-02.2 startup run, before world or playback testing. A second AL.create entered with created=true and raised the exact exception in [E01](evidence/01-original-error/error.txt). The first creation had returned successfully. The original user encounter and its precise reproduction steps are unavailable in the retained evidence. A failure is not guaranteed on every launch. Separate JVM and Windows crashes are discussed in [E14](evidence/01-original-error/other-crashes.md) and [E16](evidence/05-endurance-test/acceptance.md); their causes remain unknown.

## 3. Investigation timeline

AUDIO-01 established collection and observed audio lifecycle events in some runs; it also retained unrelated test failures. AUDIO-02.2 traced the rejected call from Paulscode through LWJGL and found overlapping loader work. Static inspection in 02.3R mapped the manager, handler and resource manager. 02.4 and 02.5 added upstream observations, showing registration and later resource notification paths. These runs establish a plausible trigger, with direct confirmation only for the instrumented runs. 02.7/02.7R checked the coremod entry and target classes. 02.8 through 02.8U corrected publication, stale work and lock scope before runtime validation. 02.9 was inconclusive; 02.9R observed the target interleaving. 02.10 and release work added endurance and distribution checks. [E02](evidence/03-race-observation/pre-fix.jsonl), [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl), [E05](evidence/04-fix-validation/lifecycle.jsonl), [E06](evidence/05-endurance-test/process-samples.csv), [E07](evidence/05-endurance-test/al-events.csv), [E08](evidence/05-endurance-test/stages.jsonl), [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml), [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md), [E13](evidence/04-fix-validation/inconclusive.md), [E14](evidence/01-original-error/other-crashes.md), [E15](evidence/02-static-analysis/fix-review.md), [E16](evidence/05-endurance-test/acceptance.md)

## 4. Audio architecture

Minecraft's SoundHandler receives resource notifications and asks SoundManager to reload. SoundManager starts a loader thread that constructs the SoundSystem starter. Paulscode uses its command thread to initialize the LWJGL OpenAL library. LWJGL's AL/ALC wrappers manage the Java-side context and device interface to native OpenAL. The named Sound Library Loader and Paulscode command thread are distinct. Forge contributes resource loading callbacks in the tested environment. [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl)

**Figure 1** · [Mermaid](figures/01-audio-architecture.mmd)

```mermaid
flowchart TD
  MC[Minecraft client] --> SH[SoundHandler]
  FR[Forge resource reload] --> RM[Resource manager]
  RM --> SH
  SH --> SM[SoundManager]
  SM --> TL[Sound Library Loader]
  TL --> PS[Paulscode SoundSystem]
  PS --> CT[CommandThread / LWJGL library]
  CT --> LW[LWJGL 2 AL / ALC]
  LW --> AL[Native OpenAL]
```

## 5. Root cause

The original private synchronized load method checks loaded and starts a Thread. Its monitor is released when the method returns; the new Runnable continues independently. In the audited input, loaded is written only after the starter constructor returns, before volume setup and logging. The original unload returns immediately when loaded is false. A reload can therefore request another load while the first worker is still initializing. LWJGL 2's created guard rejects a second AL.create while the first context is active. The original field is not volatile in the audited input. Synchronization of the launch method does not cover the worker's whole lifetime. [E03](evidence/02-static-analysis/method-map.md), [E01](evidence/01-original-error/error.txt), [E02](evidence/03-race-observation/pre-fix.jsonl)

The historical Forge input names are btj for SoundManager and btk for its anonymous Runnable. The methods are loadSoundSystem / func_148608_i / btj.i, reloadSoundSystem / func_148596_a / btj.a, and unloadSoundSystem / func_148613_b / btj.b, all ()V. The loader's run is ()V. The loaded field is btj.f (boolean), sndSystem is btj.e. In the historical disassembly, load reads f at offset 1 and starts the thread at 24. run invokes the starter constructor at 18, publishes through access$102 at 30 and sets volume at 54. unload checks f at 1, calls cleanup at 15 and clears f at 20. reload calls unload at 1, load at 5 and posts the Forge event at 19. Offsets refer to the historical patched input. [E03](evidence/02-static-analysis/method-map.md)

The resource manager invokes a listener immediately after registration. In a separate trace, FMLClientHandler.finishMinecraftLoading led through resource refresh and SoundHandler to reload and load. [E04](evidence/03-race-observation/upstream.jsonl) confirms that path for its instrumented run.

The asynchronous publication window exists in the inspected Minecraft design. Forge's startup resource notifications can trigger it in the tested setup. The evidence does not establish Forge, Paulscode, LWJGL or the driver as the sole cause. [E04](evidence/03-race-observation/upstream.jsonl)

**Figure 2** · [Mermaid](figures/02-original-race.mmd)

```mermaid
sequenceDiagram
  participant C as Client thread
  participant L as Loader 1
  participant L2 as Loader 2
  participant A as LWJGL / OpenAL
  C->>C: load checks loaded=false
  C->>L: start Runnable 1
  L->>A: create context
  Note over L,C: loaded not yet published
  C->>C: reload, unload sees false (inferred)
  C->>L2: start Runnable 2 (possible)
  L2->>A: create while created=true
  A-->>L2: IllegalStateException
  Note over L,L2: E02 shows overlap, E04 shows a separate upstream trace
```

## 6. Race condition evidence

[E02](evidence/03-race-observation/pre-fix.jsonl) records two Runnable identities (3 and 46) and SoundSystem identities (4 and 47). Both constructor arguments identify manager 1 within that run. Loader threads 35 and 38 overlap in the trace. The first AL creation returned before the second attempt failed on Thread-9. The first constructor had not yet returned when the second loader entered. The historical run did not record the load/reload entry, loaded snapshots or the full upstream stack. The unload guard in Figure 2 is a static inference for that run. [E04](evidence/03-race-observation/upstream.jsonl) separately records the listener registration callback and later notification through SoundHandler to reload and load. It cannot fill missing events in [E02](evidence/03-race-observation/pre-fix.jsonl). Event order across threads reflects probe ordering, not a complete happens-before proof.

## 7. Fix design

The client coremod transforms SoundManager and SoundManager$1. It checks expected method shapes and returns the original bytes on an unrecognized input. The injected initializing guard prevents duplicate starts. reloadPending records overlap, and a generation number rejects superseded tasks. A successful Runnable publishes loaded only after its original tail completes. On failure, finish(false) clears readiness and blocks automatic recreation. The helper checks AL.isCreated before starting and after cleanup. This is a Java-side observation of LWJGL state.

A deferred task is submitted to the Minecraft client scheduler through func_152344_a(Runnable), with a Future return type check. It claims ownership across unload and load. The manager monitor protects state and ownership decisions, and is released before the external pair. The original load method remains synchronized. Requests arriving during an operation update pending/generation and are handled after completion. The original Forge sound event remains in the reload path. Cleanup that cannot be confirmed blocks a new load. [Final source](../src/main/java/audiofix/Lifecycle.java), [transformer](../src/main/java/audiofix/SoundManagerTransformer.java), [E15](evidence/02-static-analysis/fix-review.md).

The narrow coremod approach leaves the installed game and audio libraries intact. It avoids replacing the audio engine and permits a normal Forge mods installation. Unknown class shapes can prevent the fix from applying; inspect the AudioFix log for refusal messages.

**Figure 3** · [Mermaid](figures/03-fixed-lifecycle.mmd)

```mermaid
sequenceDiagram
  participant C as Client thread
  participant L as Loader
  participant A as LWJGL / OpenAL
  C->>C: begin, initializing=true
  C->>L: start original Runnable
  L->>A: create
  C->>C: reload, defer=true, pending=true
  L->>L: publish loaded after success
  L->>C: submit deferred task
  C->>C: check generation and claim ownership
  C->>A: unload / destroy
  C->>L: start next initialization
  L->>A: create
  Note over C,A: E05 observed this path under instrumentation
```

### 02.9R observed events

| ms | Thread | Event / generation |
|---:|---|---|
| 76.609 | Client thread | `begin` RETURN, generation=1 |
| 127.449 | Sound Library Loader | `run` ENTER, generation=1 |
| 367.829 | Thread-7 | `create` ENTER |
| 479.015 | Thread-7 | `create` RETURN |
| 654.273 | Client thread | `defer` RETURN, generation=2, pending=true |
| 746.912 | Sound Library Loader | `finish` ENTER, generation=2, loaded=true |
| 747.065 | Sound Library Loader | `submit` ENTER, generation=2 |
| 754.065 | Sound Library Loader | `submit` RETURN, generation=2 |
| 754.130 | Sound Library Loader | `finish` RETURN, generation=2, loaded=true |
| 754.154 | Sound Library Loader | `run` RETURN, generation=2 |
| 889.363 | Client thread | `run` ENTER |
| 1090.580 | Client thread | `destroy` ENTER |
| 1101.051 | Client thread | `destroy` RETURN |
| 1101.962 | Client thread | `begin` RETURN, generation=2 |
| 1102.226 | Sound Library Loader | `run` ENTER, generation=2 |
| 1303.615 | Thread-9 | `create` ENTER |
| 1325.964 | Thread-9 | `create` RETURN |
| 1704.018 | Sound Library Loader | `finish` ENTER, generation=2, loaded=true |
| 1704.075 | Sound Library Loader | `finish` RETURN, generation=2, loaded=true |
| 1704.090 | Sound Library Loader | `run` RETURN, generation=2 |
| 5443.505 | Client thread | `destroy` ENTER |
| 5458.395 | Client thread | `destroy` RETURN |

Times are relative to the first probe event. ENTER and RETURN are distinct; finish entry is not Runnable completion. Context destruction here means the Java call returned. Manager identity 5 and generation 1→2 are from this run; AL events do not carry manager identity. [E05](evidence/04-fix-validation/lifecycle.jsonl).

**Figure 4** · [Mermaid](figures/04-lifecycle-state.mmd)

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Initializing: begin / guard
  Initializing --> Initializing: reload sets pending, advances generation
  Initializing --> Ready: successful tail, loaded=true
  Initializing --> Failed: exception / quarantine
  Ready --> Reloading: claim operation or valid queued generation
  Reloading --> Initializing: cleanup confirmed, load
  Reloading --> Failed: cleanup or load failure
  Ready --> Ready: pending schedules client task
  Failed --> Failed: automatic retry blocked
  note right of Ready
    Conceptual states, pending and ownership
    are separate from the loaded flag.
  end note
```

## 8. Development and correction

The first prototype published loaded before volume and logging finished. 02.8R identified that failure window and a stale queued reload. 02.8S moved publication to the success tail and added generation checks. 02.8T found a potential lock-order problem when cleanup ran under the manager monitor. 02.8U moved external unload/load outside that monitor while preserving ownership over both calls. The client queue can still lead to the manager lock, and the original cleanup may wait on Paulscode. No actual deadlock was established, and arbitrary third-party lock paths remain unproven. [E15](evidence/02-static-analysis/fix-review.md)



## 9. Validation

Offline tests cover lifecycle transitions, concurrent requests, generation, failure paths and transformed bytecode checks. The public suite passes 27 tests; fullRegression passes 35 with two authorized external class fixtures. Eight tests require those fixtures. ASM CheckClassAdapter and BasicVerifier are used on transformed classes. These tests use substitutes for audio and cannot verify native cleanup. [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml)

02.7R verified coremod discovery and target recognition without a patch. 02.9 transformed both classes and reached the menu, but no target competition was observed; its shutdown was forced after timeout. It is inconclusive. 02.9R used an observer without JDI/JDWP and observed the target defer, cleanup, restart and normal exit. Two outer creates and two destroys were recorded, with maximum observed initialization concurrency one. This is one instrumented execution, not proof of all interleavings. [E05](evidence/04-fix-validation/lifecycle.jsonl), [E13](evidence/04-fix-validation/inconclusive.md)

The 02.10 retry recorded 62.98 minutes from world entry to exit request, including pauses and world transitions. Two close/open cycles succeeded. Seven outer AL.create and seven AL.destroy calls were counted; nested overloads are not separate contexts. The report recorded zero targeted OpenAL errors and exit code 0. Launch intent to exit record spans about 64.20 minutes; actual active play time is unknown. Seven SoundManager reload entries include startup. Four scripted reload stages ended. Process samples and stage markers appear in Figure 5. [E18](evidence/05-endurance-test/runtime-intervals.json) The first attempt ended with Windows 0xA; its relationship to audio or the fix is unknown. [E06](evidence/05-endurance-test/process-samples.csv), [E07](evidence/05-endurance-test/al-events.csv), [E08](evidence/05-endurance-test/stages.jsonl), [E16](evidence/05-endurance-test/acceptance.md)

### Figure 5 · Endurance samples

![Process samples](figures/05-endurance.svg)

[Plot script](figures/render-endurance.py)

Playback calls and system-mix activity were recorded. The user reported basic listening and jukebox interaction acceptance. Full-track listening, complete spatial and volume validation, and all reload conditions were not established. The REL-01 minimal Forge smoke run used no test Mod or Java Agent, reached the menu, initialized audio and exited with code 0. REL-02 passed clean public dependency builds and confirmed every production JAR entry matched the frozen artifact. [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md), [E16](evidence/05-endurance-test/acceptance.md)

## 10. Results and limitations

The structural window and the observed duplicate rejection are supported. The precise upstream cause of the 02.2 failure remains partially supported; 02.5 and 02.9R supply separate observations. The fix succeeded in the observed interleaving and tested startup, with limited endurance evidence. GTNH, other Forge versions and arbitrary Mod combinations remain untested. Other OpenAL faults are outside scope. Java created=false and balanced calls do not prove absence of native leaks. Process memory and thread counts are coarse samples. The Windows bugcheck and separate JVM crash remain unattributed. Probes can change timing. [E01](evidence/01-original-error/error.txt), [E02](evidence/03-race-observation/pre-fix.jsonl), [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl), [E05](evidence/04-fix-validation/lifecycle.jsonl), [E06](evidence/05-endurance-test/process-samples.csv), [E07](evidence/05-endurance-test/al-events.csv), [E08](evidence/05-endurance-test/stages.jsonl), [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml), [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md), [E13](evidence/04-fix-validation/inconclusive.md), [E14](evidence/01-original-error/other-crashes.md), [E15](evidence/02-static-analysis/fix-review.md), [E16](evidence/05-endurance-test/acceptance.md)

## 11. Review and reproduction guide

Download the [beta release](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/releases/tag/v0.1.0-beta) and compare the JAR SHA-256 with 3969d5709c2fd2be9d3b1b4c671d141b072330f6d356bec5160c272c7b574289. Use Java 8 and Gradle 8.7 with the wrapper. Run ./gradlew clean test jar (gradlew.bat on Windows). The 27 public tests need no private fixtures. For the full 35, follow [TEST-FIXTURES](../TEST-FIXTURES.md) and run ./gradlew fullRegression -PaudioFixFixtureRoot=<private-root>. Missing fixtures fail the task.

Inspect the final transformer and Lifecycle sources linked above. Compare the method map [E03](evidence/02-static-analysis/method-map.md), pre-fix [E02](evidence/03-race-observation/pre-fix.jsonl) and post-fix [E05](evidence/04-fix-validation/lifecycle.jsonl). Event times are relative to each run's first probe event. Inspect the original classes only through an authorized local development setup; do not redistribute them. A resource reload during initialization can expose the original window, but timing varies and no deterministic failure procedure is established. This document did not run a new experiment.

## 12. Conclusion

The retained evidence connects a Java asynchronous initialization window to a rejected second OpenAL creation. Audio Fix guards that window and defers reload until cleanup can be coordinated. Instrumented, offline and minimal release checks support this design within the tested scope. See the [project](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix), [release](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/releases/tag/v0.1.0-beta) and [source](../src/main/java/audiofix/).

---

[Evidence index](evidence/EVIDENCE-INDEX.md)

Historical events retain the Legacy Audio Fix class names used at the time. The release renamed those classes. [E17](evidence/06-release-validation/smoke-log.txt) contains selected release smoke log messages.
