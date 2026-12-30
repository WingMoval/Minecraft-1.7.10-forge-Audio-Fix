# Evidence index

## E01 · ORIGINAL_ERROR

- EVIDENCE_TYPE = ORIGINAL_ERROR
- SOURCE_TASK = AUDIO-02.2
- SOURCE_FILENAME = audio-0000.jsonl
- SOURCE_SHA256 = 6e7544065b8f66db7ff9ba2a5d5c92f6cf31cee636b3461f0afe5eb03355bdfe
- PUBLIC_FILENAME = 01-original-error/error.txt
- PUBLIC_SHA256 = 9bdd8226c5f69289136e8a894d5a4d95ea36d2f9f8bde4d0864675a94dc345e6
- EXTRACTION_METHOD = Exception type, message and stack from event 130; no paths retained.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = LWJGL AL.create rejected a second attempt.
- LIMITATIONS = This is a Java exception, not a JVM crash.

## E02 · RUNTIME_OBSERVATION

- EVIDENCE_TYPE = RUNTIME_OBSERVATION
- SOURCE_TASK = AUDIO-02.2
- SOURCE_FILENAME = audio-0000.jsonl
- SOURCE_SHA256 = 6e7544065b8f66db7ff9ba2a5d5c92f6cf31cee636b3461f0afe5eb03355bdfe
- PUBLIC_FILENAME = 03-race-observation/pre-fix.jsonl
- PUBLIC_SHA256 = 0c2d7947fe7648d69d7141844bb828ed9581ad8dfe9889f94f63ac53e902d583
- EXTRACTION_METHOD = Selected event IDs; relative monotonic time from first event; allowlisted fields.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Two Runnable/SoundSystem attempts overlap; second AL.create fails.
- LIMITATIONS = No direct load/reload/loaded snapshots in this run; no full upstream stack.

## E03 · BYTECODE_ANALYSIS

- EVIDENCE_TYPE = BYTECODE_ANALYSIS
- SOURCE_TASK = AUDIO-02.3R
- SOURCE_FILENAME = btj.javap.txt
- SOURCE_SHA256 = af0cf3136193f313614096b1aecc1e676b173755b6bb8896d7ebffc04a99ebc7
- PUBLIC_FILENAME = 02-static-analysis/method-map.md
- PUBLIC_SHA256 = decd3e23d73ae98c7339e62b46435e8ea9100f262d6ddd1a99dbf404aa0da441
- EXTRACTION_METHOD = Independent method and offset summary of the historical Forge-patched btj/btk javap files; see supplemental-sources.json.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Async launch, loaded publication and unload guard.
- LIMITATIONS = Historical patched input; no original class or full decompilation distributed.

## E04 · RUNTIME_OBSERVATION

- EVIDENCE_TYPE = RUNTIME_OBSERVATION
- SOURCE_TASK = AUDIO-02.5
- SOURCE_FILENAME = AUDIO-02.5-RAW-EVENTS.jsonl
- SOURCE_SHA256 = ed2927572eae495486000bae9089bb6e2469c463eed3e094a209f4d45b80d5b2
- PUBLIC_FILENAME = 03-race-observation/upstream.jsonl
- PUBLIC_SHA256 = 43dd2b7e0531158af1590077fb448c4055071d73457507739a9bb92b1ca771e2
- EXTRACTION_METHOD = Selected historical events, allowlisted fields; relative monotonic clock.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Registration callback and later resource notification paths observed.
- LIMITATIONS = Different run from E02; do not backfill missing events in E02.

## E05 · RUNTIME_OBSERVATION

- EVIDENCE_TYPE = RUNTIME_OBSERVATION
- SOURCE_TASK = AUDIO-02.9R
- SOURCE_FILENAME = audio-0000.jsonl
- SOURCE_SHA256 = 11b4cd51942c3936186e7755fc58deaaf237efe7b7a6700d03c8e665a67f1046
- PUBLIC_FILENAME = 04-fix-validation/lifecycle.jsonl
- PUBLIC_SHA256 = dc1770f816728776a3e0a77307bf352af7c023da4d66f4cd21845bec429a9161
- EXTRACTION_METHOD = Selected lifecycle and outer AL calls; relative monotonic clock and allowlisted fields.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Deferred reload, sequential initialization and Java AL cleanup.
- LIMITATIONS = No native driver state; instrumentation may alter timing. First event is clock origin.

## E06 · ENDURANCE_TEST

- EVIDENCE_TYPE = ENDURANCE_TEST
- SOURCE_TASK = AUDIO-02.10
- SOURCE_FILENAME = AUDIO-02.10-RESOURCE-MONITORING.csv
- SOURCE_SHA256 = 50cdaa40a4a4ee8df5727d96674eea436dde12f3e6d5b558b8b9391eaad3358d
- PUBLIC_FILENAME = 05-endurance-test/process-samples.csv
- PUBLIC_SHA256 = 336f99dd9119c4c77232bf5e4a92e68e6f2f5e42eae9b7f118b25349888cb1c4
- EXTRACTION_METHOD = Copied numeric process samples and non-identifying labels, omitted PID.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Sampled process memory and OS thread trends.
- LIMITATIONS = Process memory is not native allocation accounting; sampled points only.

## E07 · ENDURANCE_TEST

- EVIDENCE_TYPE = ENDURANCE_TEST
- SOURCE_TASK = AUDIO-02.10
- SOURCE_FILENAME = audio-0000.jsonl
- SOURCE_SHA256 = d6c80f43b7cb11d2c09fbf2dacd384847794f69311b6cf26cd753a385b5c2d26
- PUBLIC_FILENAME = 05-endurance-test/al-events.csv
- PUBLIC_SHA256 = f5fab29282162f7d4f2d100bfccef9c52bd7d0791fb055d32c57a8e5fc516a83
- EXTRACTION_METHOD = Aggregate all audio-0000 through audio-0003 JSONL; select outer AL.create()V and destroy()V phases, omit identifiers. See source-set.json.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Seven outer create and seven destroy calls observed.
- LIMITATIONS = Counts are Java calls, not independent native resource accounting.

## E08 · ENDURANCE_TEST

- EVIDENCE_TYPE = ENDURANCE_TEST
- SOURCE_TASK = AUDIO-02.10
- SOURCE_FILENAME = stages.jsonl
- SOURCE_SHA256 = 45608b373d266a66e284220ed015682a8b0041023d99fc4cf60096857b3f98b8
- PUBLIC_FILENAME = 05-endurance-test/stages.jsonl
- PUBLIC_SHA256 = 58b3a4027d26d4fa6dca1950615d43d1f748e3d891d5fa2cf20919dcdbe7819d
- EXTRACTION_METHOD = Allowlisted stage names and timestamps; excludes command results.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Reload attempts and world transitions in wall-clock timeline.
- LIMITATIONS = Stage completion does not prove the intended audio was active.

## E09 · UNIT_TEST

- EVIDENCE_TYPE = UNIT_TEST
- SOURCE_TASK = AUDIO-REL-02
- SOURCE_FILENAME = TEST-audiofix.LifecycleTest.xml
- SOURCE_SHA256 = 3bf0eb3b2d522514ea57ecd3c961b3fd1b497f4a035f3381ec9998a8f47e8af9
- PUBLIC_FILENAME = 04-fix-validation/fullRegression.xml
- PUBLIC_SHA256 = af029244dc618fd396d0c9ba62eed55842a3d8d6e31c0d7ba3e5ee3f69cb97b8
- EXTRACTION_METHOD = Combined suite counts and test case names from both XML files; removed host, timestamp and output.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = 35 full or 27 public tests passed.
- LIMITATIONS = Offline tests do not establish native behavior.

## E10 · UNIT_TEST

- EVIDENCE_TYPE = UNIT_TEST
- SOURCE_TASK = AUDIO-REL-02
- SOURCE_FILENAME = TEST-audiofix.LifecycleTest.xml
- SOURCE_SHA256 = b27fded7d6b218a3b483ff78691c3798f5ccdf4b51e6489fa79a54d3d0558509
- PUBLIC_FILENAME = 04-fix-validation/test.xml
- PUBLIC_SHA256 = 1f14d79427d392cd4ddd0c767101b1fce4dc4262d16163c0185866c59ecbbd7e
- EXTRACTION_METHOD = Combined suite counts and test case names from both XML files; removed host, timestamp and output.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = 35 full or 27 public tests passed.
- LIMITATIONS = Offline tests do not establish native behavior.

## E11 · RELEASE_VALIDATION

- EVIDENCE_TYPE = RELEASE_VALIDATION
- SOURCE_TASK = AUDIO-REL-02
- SOURCE_FILENAME = artifact-comparison.json
- SOURCE_SHA256 = c899b7f37599bc67952c6dcc06bffe7d636e679ed0bc2122e137e433d3551d9f
- PUBLIC_FILENAME = 06-release-validation/artifact-comparison.json
- PUBLIC_SHA256 = a3cb65cab69a13765a7a891f51f8efe542df26c6b63fea1962a0835357705cef
- EXTRACTION_METHOD = Copied per-entry content hashes; no local paths.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = All production entries identical; frozen JAR hash.
- LIMITATIONS = JAR archive metadata differs in rebuilt output.

## E12 · RELEASE_VALIDATION

- EVIDENCE_TYPE = RELEASE_VALIDATION
- SOURCE_TASK = AUDIO-REL-01
- SOURCE_FILENAME = stdout.log
- SOURCE_SHA256 = 4dc106bb06de7cc9537b61981aaa3cf4f9b470b34334bee2e5d7b0b41854ba32
- PUBLIC_FILENAME = 06-release-validation/smoke-summary.md
- PUBLIC_SHA256 = 2fd8c268a231d1309bca72fb7368f396381186af11115f6ab1bf7d53dcb3f7df
- EXTRACTION_METHOD = Summary of selected log messages; exit and visual confirmation from runtime result.json and menu-crop.png.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Minimal standalone startup and clean exit.
- LIMITATIONS = Visual menu and exit status are corroborated by separate local evidence.

## E13 · RUNTIME_OBSERVATION

- EVIDENCE_TYPE = RUNTIME_OBSERVATION
- SOURCE_TASK = AUDIO-02.9
- SOURCE_FILENAME = AUDIO-02.9-SUMMARY.md
- SOURCE_SHA256 = f26fde7bbf976b7877167d405d600c066cd5a3faa9b52cfd65a027191c36b7da
- PUBLIC_FILENAME = 04-fix-validation/inconclusive.md
- PUBLIC_SHA256 = b189d50869d3ca3fa14ab6ee7618ab408c8c66a1debee51e89c251b0349ecd8a
- EXTRACTION_METHOD = Paraphrase of historical summary, not raw events.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = An inconclusive test and forced exit.
- LIMITATIONS = Secondary report; debugger may influence timing.

## E14 · STATIC_ANALYSIS

- EVIDENCE_TYPE = STATIC_ANALYSIS
- SOURCE_TASK = AUDIO-01R.1
- SOURCE_FILENAME = AUDIO-01R.1-CRASH-ANALYSIS.md
- SOURCE_SHA256 = ccd4eb34beb4b5a0c6bade62b9e8b02dc8f6b85b10dc341b2b0de2e0b8d54a91
- PUBLIC_FILENAME = 01-original-error/other-crashes.md
- PUBLIC_SHA256 = b396986e3ec7f02718c4df566d9d561a7977112f9abc78518fae2e853c9ad402
- EXTRACTION_METHOD = Paraphrase of crash analysis; separate Windows incident also described in endurance report.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Separate incident and attribution limits.
- LIMITATIONS = Secondary analysis; no dumps published.

## E15 · STATIC_ANALYSIS

- EVIDENCE_TYPE = STATIC_ANALYSIS
- SOURCE_TASK = AUDIO-02.8U
- SOURCE_FILENAME = AUDIO-02.8U-LOCK-GRAPH.md
- SOURCE_SHA256 = 526a76b902384e29a9d50696e7f8aa6d0475e63f6822dd678632c204b98b8847
- PUBLIC_FILENAME = 02-static-analysis/fix-review.md
- PUBLIC_SHA256 = 61f05e06d9393d761ecbe86bc97f685c67defe05d77e34956fed9f22a9d9fd6c
- EXTRACTION_METHOD = Original design summary synthesized from 02.8R issues, 02.8S fixes, 02.8T decision and 02.8U lock graph.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Design evolution and lock limitations.
- LIMITATIONS = Secondary summaries; no claim that every possible deadlock is excluded.

## E16 · MANUAL_ACCEPTANCE

- EVIDENCE_TYPE = MANUAL_ACCEPTANCE
- SOURCE_TASK = AUDIO-02.10 / REL-01
- SOURCE_FILENAME = TECHNICAL.md
- SOURCE_SHA256 = 223cb28cdfacf25ee5350614f4503cc256f8ce1e1fa78af651c22aef59bb070c
- PUBLIC_FILENAME = 05-endurance-test/acceptance.md
- PUBLIC_SHA256 = 77a1bda07426d21097368f9a95307630aa9a8daa57ec59c7fac9e80ee186cb13
- EXTRACTION_METHOD = Paraphrase of release technical notes and historical endurance summary; user feedback is relayed in release notes.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Duration and limitations of manual acceptance.
- LIMITATIONS = User feedback is secondary; no independent signed listening record.

## E17 · RELEASE_VALIDATION

- EVIDENCE_TYPE = RELEASE_VALIDATION
- SOURCE_TASK = AUDIO-REL-01
- SOURCE_FILENAME = stdout.log
- SOURCE_SHA256 = 4dc106bb06de7cc9537b61981aaa3cf4f9b470b34334bee2e5d7b0b41854ba32
- PUBLIC_FILENAME = 06-release-validation/smoke-log.txt
- PUBLIC_SHA256 = 29aec9a9eeb2051de346cde6c33b7ab03fd47b4f9b8720f100394f89a6b37feb
- EXTRACTION_METHOD = Selected exact message substrings; removed logging prefixes.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Both target classes patched, OpenAL initialized and client stopped.
- LIMITATIONS = Log messages alone do not prove native cleanup or audible output.

## E18 · ENDURANCE_TEST

- EVIDENCE_TYPE = ENDURANCE_TEST
- SOURCE_TASK = AUDIO-02.10
- SOURCE_FILENAME = shutdown.jsonl
- SOURCE_SHA256 = 05bb6a7d35cb87bf07d7f097f9fa109f9b276dcca92d946bdf62a1d69d5a8ed1
- PUBLIC_FILENAME = 05-endurance-test/runtime-intervals.json
- PUBLIC_SHA256 = 2b320b3bcb2038e37b15b31c3109d494fc9dd16a761d7b7529b7a617966c8a9b
- EXTRACTION_METHOD = Compute intervals using launch intent, world entry and shutdown records; count manager reload entries in rotated event files. See supplemental-sources.json and source-set.json.
- REDACTION_STATUS = ALLOWLIST_EXTRACTION
- SUPPORTED_CLAIMS = Recorded time intervals, seven manager reload entries, sampled process ranges.
- LIMITATIONS = Launch intent to exit record is an approximate outer interval. Reload method entries include startup; not all are manual refreshes.
