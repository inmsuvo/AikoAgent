# AikoAgentOS

All-in-One Android Agent OS combining:
- **Grok Bot**: Simple DM-style multi-bot roster, Teach-by-Demo skill recorder, inline `Allow once / Always / Deny` approvals.
- **Claude Duet**: Proactive `WorkManager` Morning Brief & interval check-ins, Standing Rules, recommendation-backed approval cards, user-only final task completion.
- **Meta Muse**: Sentinel policy engine (hard-blocks payment/OTP/destructive commands), per-app write controls, complete Audit Trail.
- **ChatGPT Dots**: Persistent cross-channel companion memory + shell/dev workflows.
- **Zafiro**: Shizuku privileged Virtual Display (`AikoVirtualDisplayService`), multi-display Accessibility UI tree, `ShellPointerDriver` (`input -d`), live Take Over / Hand Back, and `springSquish` + directional Compose motion.
- **Hermes / Harness Engineering**: Strict role alternation, `IterationBudget`, preflight 50% compaction, parallel tool execution with ordered reinsertion, subagent delegation (`delegate_task`), and self-improving Markdown skills.

## Stack Split
- **UI (`app/src/main/java/com/suvo/aiko/ui/`)**: Kotlin + Jetpack Compose + centralized `AikoDesign.kt` + Zafiro motion (`AikoMotion.kt`).
- **Core Logic (`harness/`, `phoneuse/`, `service/`)**: Java 17.
- **Heavy Native Logic (`app/src/main/cpp/`)**: C++17 (`libaiko_native.so`) for A11y tree pruning & deduplication, BM25 + recency memory ranking, token/compaction cutoff calculation, and RGBA frame diffing.

## Build on GitHub Actions
Push this repository to GitHub; `.github/workflows/build.yml` automatically installs JDK 17, Android SDK 35, NDK 27, CMake 3.22.1, and Gradle 8.9, builds `app-debug.apk`, and uploads it as a workflow artifact.
# AikoAgent
