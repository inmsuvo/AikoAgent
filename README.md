# Aiko — Android AI Agent OS (Phase 1 Base)

Full Android multi-module AI Agent foundation (`com.suvo.aiko`) built on the open-source Zafiro engine, preserving full capabilities:
- **Phone-Use & Virtual Display**: Shizuku Virtual Display, floating PiP Virtual Display card, 4-column App Picker, Accessibility node tree driver, Pointer Overlay, and Floating Ball (`:accessibility`, `:libs:shizuku`, `:business:screen`, `:remote-view`).
- **Animations & UI Kit**: Full Material 3 Expressive + Liquid Glass + Aurora background + spring animations (`:ui-kit`).
- **Agent Runtime & Tooling**: CodeMode, Skills, MCP, on-device Python 3 runtime, Shell/SSH (`:agent-runtime`, `:libs:codemode`, `:libs:libterm`, `:store`).
- **GitHub Actions CI**: Push to `main`/`master` or trigger **Build Aiko Debug APK** (`.github/workflows/build.yml`) to build `Aiko-debug-apk`.
