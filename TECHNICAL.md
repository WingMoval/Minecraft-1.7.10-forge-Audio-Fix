# Technical notes

Minecraft starts SoundSystem initialization on a loader thread. The original loaded flag is published after asynchronous work; a reload during that interval can start another initialization before the first finishes. OpenAL permits only one LWJGL 2 context at a time.

Audio Fix transforms SoundManager and its initialization Runnable. It tracks initialization and pending reloads, uses a generation to reject stale work, and submits deferred work to the Minecraft client scheduler. A lifecycle operation claim spans unload/load while external calls occur outside the caller's manager monitor. Initialization completion publishes readiness only after the required original operations succeed. Failures block automatic recreation when cleanup is unconfirmed. The original Forge sound event remains in the reload path.

The transformer checks known method shapes and access before rewriting. Unknown shapes are returned unchanged with a diagnostic. This is a version-specific coremod and other transformers may change the input.

The AUDIO-02.8U baseline passed 35 offline tests, including ASM CheckClassAdapter and BasicVerifier checks. Earlier controlled Forge tests observed the target race, approximately 63 minutes of operation, seven context creations and destructions, world transitions and normal shutdown. Manual sound checks were reported by the user. The release smoke test reached the menu and exited normally. It did not independently establish a race or native resource leak freedom. Forge is not established as the sole cause. GTNH remains untested; the prior Windows blue screen remains unexplained.
