# Environment capabilities (probed 2026-12-21)

Host: Windows (repo at `E:\SteamLibrary\steamapps\common\Aoh2 Actually Definitive Edition`).

| Tool | Status | Notes |
|---|---|---|
| Python | 3.12.6 on PATH | all harnesses use stdlib only |
| JDK (PATH) | OpenJDK 17.0.11 | required for `game.jar` (class file v61) |
| Bundled `jre/` | Java 8 (`52.0`) | **cannot run `game.jar`** — `pick_java()` prefers PATH java |
| Gradle | `gradlew.bat` 9.5.0, works `--offline` | `:desktop:gameJar` ~45 s; `:mobile-core:compileJava` works on desktop JVM |
| Android SDK | `C:\Users\Krystian\AppData\Local\Android\Sdk` (via `local.properties`) | `adb.exe` exists |
| adb devices | **none attached** | mobile lane returns `SKIP:TERMUX` (exit 3); use `--emulator` (`-PemulatorAbis`, x86_64, GLES3) or a real device |
| APK build | `:app:assembleDebug` previously successful (`emu_apk_build.log`, 1m31s) | not rebuilt in this session |
| Source root | `output/` is canonical (`settings.gradle` redirects modules) | PC `:core` and mobile share `output/age/**`; 6 overrides in `output/mobile-core/src/.../lukasz/`; `ProvinceMesh` fork in `output/mobile-port/` (shipped APK) |
| Game settings | `settings/settingsAoH2DE.txt` | **mutable by playing**; affects AI/world trajectory. Never delete/move (boots into language chooser). Backups in `logs/settings_backup/` |

## Verification commands

```
python scripts/test_bench_turns.py                       # bench gate/parser unit tests (no game launch)
python scripts/test_verify_alliance_call.py              # alliance selftest parser tests (no game launch)
python scripts/test_verify_ai_fixes.py                   # AI fixes selftest parser + source tests (no game launch)
python scripts/verify_alliance_call.py --no-build        # in-game diplomacy + grid parity selftest (8 checks)
python scripts/verify_ai_fixes.py --no-build             # in-game AI war/peace/sea selftest (8 checks + source)
python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --capture-baseline --force --no-build
python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build
python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build   # SKIP:TERMUX without device
gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline
```
