# Method map

Based on the historical Forge-patched 1.7.10 disassembly. Offsets are bytecode offsets in the historical input, not offsets in the transformed output.

| Owner / method | MCP / SRG | Historical obfuscated name | Descriptor / access |
|---|---|---|---|
| SoundManager load | loadSoundSystem / func_148608_i | btj.i | ()V private synchronized |
| SoundManager reload | reloadSoundSystem / func_148596_a | btj.a | ()V public |
| SoundManager unload | unloadSoundSystem / func_148613_b | btj.b | ()V public |
| SoundManager$1 run | run | btk.run | ()V public |

The load method reads f (loaded) at offset 1 and starts a thread at 24. The Runnable constructs btn at 18, calls the manager setter at 21 and publishes f=true via access$102 at 30. Volume and logging follow at 54 and 65. Unload checks f at 1, invokes cleanup at 15 and clears f at 20. Reload calls unload at 1, load at 5, then posts the Forge sound event at 19. These offsets describe the audited historical patched classes; other transformers can change them.
