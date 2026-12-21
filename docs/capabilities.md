# Environment capabilities (probed 2026-12-21)

Host: Windows (repo at `E:\SteamLibrary\steamapps\common\Aoh2 Actually Definitive Edition`).

| Tool | Status | Notes |
|---|---|---|
| Python | 3.12.6 on PATH | `scripts/bench_turns.py`, `scripts/test_bench_turns.py` use stdlib only |
| JDK (PATH) | OpenJDK 17.0.11 | required for `game.jar` (class file v61) |
| Bundled `jre/` | Java 8 (`52.0`) | **cannot run `game.jar`** — harness picks PATH `java` first (`pick_java()`) |
| Gradle | `gradlew.bat` 9.5.0, works `--offline` | `:desktop:gameJar` builds `game.jar` at repo root in ~30–80 s |
| Android SDK | `C:\Users\Krystian\AppData\Local\Android\Sdk` (via `local.properties`) | `adb.exe` exists |
| adb devices | **none attached** | mobile lane returns `SKIP:TERMUX` (exit 3); use `--emulator` with `-PemulatorAbis` (x86_64, GLES3) or a real device |
| APK build | `:app:assembleDebug` previously successful (`emu_apk_build.log`, 1m31s, 378 MB debug APK) | not rebuilt in this task |
| Source root | `output/` is canonical (`settings.gradle` redirects modules) | PC `:core` and mobile share `output/age/**`; overrides in `output/mobile-core/src/main/java` |

## Verification commands

```
python scripts/test_bench_turns.py                                  # gate/parser unit tests (no game launch)
python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build --timeout-sec 600
python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --capture-baseline --no-build
python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build   # SKIP:TERMUX without device
gradlew.bat :desktop:gameJar --offline
```
