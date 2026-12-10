# VOIDFRONT – Game Engine

**VOIDFRONT**: _One galaxy. Endless war._ A sci-fi RTS set in the future. Gameplay works like a classic Warcraft III-style RTS.

This repo builds its own game engine in Java with LWJGL. The engine module is simply called `engine`.

Build order: **Engine → World Editor → Game.** This file only covers the **engine** for now.
Story, factions and unit visuals are out of scope. Use placeholder assets (primitives, CC0 models).

## Tech stack

| Area                 | Choice                                                                                                                                                                             |
| -------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Language             | **Java 27**: Eclipse Temurin JDK 27.0.1 (`C:\Program Files\Eclipse Adoptium\jdk-27.0.1.10004-hotspot`). Floating-point math is strict IEEE on modern Java, which helps determinism |
| Build                | **Maven 3.9.16** via the wrapper (`mvnw.cmd`), multi-module. Versions and plugin versions are pinned in the root `pom.xml`                                                         |
| LWJGL                | 3.4.3 (BOM). Modules in use are listed in `engine/pom.xml`                                                                                                                         |
| Windowing / input    | LWJGL 3 – GLFW                                                                                                                                                                     |
| Graphics             | LWJGL 3 – OpenGL **4.1 core profile** baseline                                                                                                                                     |
| Math                 | JOML                                                                                                                                                                               |
| Images / fonts / OGG | LWJGL 3 – STB (stb_image, stb_truetype, stb_vorbis)                                                                                                                                |
| Audio                | LWJGL 3 – OpenAL                                                                                                                                                                   |
| Model import         | LWJGL 3 – Assimp, **glTF 2.0** as the asset format                                                                                                                                 |
| Debug/tool UI        | Dear ImGui via imgui-java (debug overlays now, World Editor later)                                                                                                                 |
| Logging              | SLF4J + Logback                                                                                                                                                                    |
| JSON                 | Jackson                                                                                                                                                                            |
| Tests                | JUnit 6 (Jupiter API)                                                                                                                                                              |

## Module layout

Create modules only when they are first needed. Existing: `engine`, `sandbox`.

- `pom.xml` (root, `voidfront:voidfront`): shared setup inherited by every module.
  - `maven.compiler.release=27`, `-Xlint:all`, JUnit for tests.
  - An enforcer rule that requires JDK 27+.
  - BOM imports and pinned plugin versions.
  - OS profiles that set `lwjgl.natives`, and the `lwjgl.jvmArgs` property.
- `engine/`: platform (window, input, time), rendering, audio, resources, terrain rendering, camera. **No game rules.**
- `sim/`: deterministic simulation (entities, components, commands, events, pathing grid data). **Must not import LWJGL/GLFW/OpenGL.** It must run headless in tests.
- `sandbox/`: a runnable test app that shows off each engine feature as it lands.
- `assets/`: shaders, textures, models, sounds (placeholders).
- Later: `editor/`, `game/`.

Maven groupId is `voidfront`. The package root is `voidfront.*` (`voidfront.engine`, `voidfront.sim`, `voidfront.sandbox`). Module display names are plain: Engine, Sandbox.

## Architecture rules

1. **Simulation and rendering are separate.** The sim runs at a fixed tick rate. Rendering runs as fast as it can and interpolates between the previous and current sim state. The sim never reads render state or the frame delta.
2. **The sim is deterministic from day one.** Lockstep multiplayer and replays depend on it later. If the initial state and the command stream are the same, the result must be identical.
   - Every change to sim state comes from a command scheduled for a tick, or from the sim's own logic.
   - No wall-clock time, `Math.random()` or shared `java.util.Random` in the sim. Use the sim's own seeded RNG.
   - Use `StrictMath` instead of `Math` for transcendental functions (sin, cos, atan2, pow...) in the sim.
   - Never iterate over a `HashMap`/`HashSet` whose order depends on identity hash codes. Use arrays, `LinkedHashMap`, or collections sorted by entity id.
   - The sim is single-threaded. Rendering, asset loading and audio may use other threads.
3. **The main thread owns GLFW and the GL context.** All GLFW and OpenGL calls happen on the main thread. `Window` owns the GLFW lifetime: it inits GLFW, terminates it on `close()`, and only one can exist. Render with the _framebuffer_ size (pixels), never the window size. Don't change window mode from inside a GLFW callback: set a flag and apply it after `pollEvents()`.
4. **Explicit native/GPU resource lifetime.** Anything that owns GL objects or native memory implements `AutoCloseable` and is released through the resource manager. Use `MemoryStack` for short-lived buffers. Every `MemoryUtil` allocation needs a matching free.
5. **Data-driven content.** Definitions such as doodads and unit types live in JSON, not in hardcoded classes.
6. **No per-frame allocations in hot paths** (render loop, sim tick), to avoid GC stutter.
7. **Coordinates:** Y-up. The ground plane is XZ (JOML/OpenGL convention).
8. Log through SLF4J, never `System.out`. Simulation logic gets unit tests.

## Environment notes

- The laptop has Intel UHD plus an **NVIDIA RTX 3050**. Set `java.exe`/`javaw.exe` to "High performance" in Windows Graphics settings (or the NVIDIA Control Panel). Log `GL_RENDERER` at startup to confirm which GPU is in use.
- Maven runs on `JAVA_HOME`, which must be JDK 27; the enforcer fails the build otherwise. In IntelliJ, open the root `pom.xml` as a Maven project and set the Project SDK to Temurin 27.
- **LWJGL natives** come from OS-activated profiles in the root POM (`lwjgl-natives-<os>-<arch>`). To override: `-Dlwjgl.natives=natives-linux`. Valid classifiers are `natives-windows`, `natives-windows-arm64`, `natives-linux`, `natives-linux-arm64`, `natives-macos` and `natives-macos-arm64`. Bundling several platforms into one distribution is a packaging task for later.
- **Adding an LWJGL module** (for example OpenAL in Stage 3): add two dependencies to `engine/pom.xml`, the plain jar and the same artifact with `<classifier>${lwjgl.natives}</classifier>` and `runtime` scope.
- Every LWJGL process (sandbox, tests, later editor/game) needs the JVM flags in `lwjgl.jvmArgs`: `--enable-native-access=ALL-UNNAMED`, `--sun-misc-unsafe-memory-access=allow`, and `-XstartOnFirstThread` on macOS.
  - Surefire and `exec:exec` already apply them.
  - The shared IntelliJ run configuration `.run/Sandbox.run.xml` has them too. New run configurations need them.
- Runnable modules set `<skip>false</skip>` and `commandlineArgs` for `exec-maven-plugin`. Every other module skips it.

### Commands

```powershell
.\mvnw.cmd verify                                # compile + run all tests
.\mvnw.cmd -pl sandbox -am compile exec:exec     # run the sandbox app
.\mvnw.cmd -pl engine test                       # engine tests only
```

## Working agreement

- Work one stage at a time, in order. Every item should end with something you can see or test in `sandbox`.
- When an item is done, tick it here and update **Current status**.

## Current status

Stage 1 is in progress. Done so far: the Maven build, LWJGL natives, the window, the game loop and timing.

- The sandbox opens a 1280x720 window with an OpenGL 4.1 core context and logs the GL version and GPU.
- It runs `GameLoop` at 20 ticks/s. A box moves in `update()`, and `render(alpha)` interpolates its position.
- The title shows FPS, average/max frame time and measured TPS.
- Sandbox-only dev keys: F11 fullscreen, V vsync, I interpolation on/off, Esc quit. They use a temporary key callback in `SandboxApp` until the Input item, and are never game controls.

GL error checking (debug) was postponed on purpose and will be done later. Next item: keyboard input.

**Game loop contract** (`GameLoopHandler`):

- Per frame: `frame(Time)` once, then `update(stepSeconds)` 0..n times, then `render(alpha)` once.
- `update` gets a constant step and must never read real time.
- Frames longer than 0.25 s are clamped, so the sim slows down instead of spiralling.
- While minimized, updates continue but rendering stops and the loop sleeps until the next tick.

---

## Engine roadmap

### Stage 1 – Engine fundamentals

- [x] Maven multi-module build with wrapper, Java 27
- [x] LWJGL dependencies plus natives (Windows first, keep Linux/macOS classifiers possible)
- [x] GLFW window and OpenGL 4.1 core context: resize via framebuffer size, vsync toggle, windowed/fullscreen (`voidfront.engine.platform.Window`)
- [ ] GL error checking in debug builds (`KHR_debug` callback when available, otherwise a `glGetError` wrapper)
- [x] Game loop: fixed-timestep update (accumulator) plus variable-rate render with an interpolation alpha (`voidfront.engine.core.GameLoop`, `FixedTimestep`)
- [x] Time: delta time, FPS and frame-time counter (`voidfront.engine.core.Time`)
- [ ] Keyboard input: down / pressed-this-frame / released-this-frame, text input via char callback
- [ ] Mouse input: position, delta, buttons, scroll, cursor modes
- [ ] Logging (SLF4J + Logback), uncaught-exception handler, crash log file
- [ ] Engine config file (resolution, fullscreen, vsync)
- [ ] Clean shutdown: free callbacks, destroy window, terminate GLFW, release all resources

### Stage 2 – Rendering core

- [ ] Shader program abstraction: compile/link errors logged with the file name, uniform location cache
- [ ] Mesh abstraction (VAO/VBO/EBO), render a 2D triangle
- [ ] Model/view/projection transforms (JOML), rotating 3D cube with depth testing
- [ ] Free-fly debug camera (temporary, until the RTS camera)
- [ ] Textures via stb_image: mipmaps, filtering, sRGB
- [ ] Resource manager: load once, handles/ref-counting, unload, cleanup at shutdown
- [ ] Materials (shader + textures + parameters)
- [ ] Lighting: directional sun + ambient, Blinn-Phong
- [ ] Static glTF 2.0 model loading via Assimp
- [ ] Many objects: render queue sorted by shader/material
- [ ] Debug renderer: lines, boxes, circles, grids
- [ ] Text rendering (stb_truetype) for the debug overlay; ImGui debug panel
- [ ] Transparency: alpha-test pass (foliage) and alpha-blend pass sorted back-to-front
- [ ] Framebuffers / render-to-texture (needed for shadows, minimap, portraits, picking)
- [ ] Shadow mapping for the sun
- [ ] Skeletal animation from glTF: GPU skinning, named clips (Stand/Walk/Attack/Death), clip switching
- [ ] Shader hot-reload (dev convenience)

### Stage 3 – Audio

- [ ] OpenAL device/context init and cleanup
- [ ] Load WAV and OGG (stb_vorbis)
- [ ] 2D (UI) sounds and 3D positional sounds, with the listener following the camera
- [ ] Streamed music
- [ ] Volume channels (master / music / sfx), cap on simultaneous voices

### Stage 4 – RTS camera

- [ ] WC3-style perspective camera: fixed yaw, about 56° downward pitch, about 70° FOV (tune by eye)
- [ ] Keyboard (arrow key) scrolling, framerate-independent
- [ ] Screen-edge scrolling (only while the window is focused)
- [ ] Mouse-wheel zoom with min/max distance and smoothing
- [ ] Clamp to map bounds
- [ ] Screen-to-world ray (unproject)
- [ ] Ray vs ground plane now; ray vs terrain once Stage 5 lands
- [ ] Middle-mouse drag pan

### Stage 5 – Terrain

- [ ] Map data model: W×H tiles with per-corner height, texture id, cliff level and flags (water, ramp)
- [ ] Multiple map sizes (for example 32×32 up to 256×256 tiles)
- [ ] Chunked terrain mesh (for example 16×16 tiles per chunk) for culling and partial rebuilds in the editor
- [ ] Heights with correct normals
- [ ] Multiple terrain textures (texture array) with blending between them
- [ ] Discrete cliff levels with cliff geometry and ramps
- [ ] Water: plane per water level, depth-based transparency, shallow/deep flags
- [ ] Ray vs terrain picking
- [ ] Pathing grid finer than tiles (for example 4×4 cells per tile) with walkable/flyable/buildable flags, plus a debug overlay
- [ ] Versioned map file format (binary terrain + JSON metadata), save/load, round-trip test

### Stage 6 – Entities and simulation core

- [ ] Lightweight ECS: entity ids plus component stores (keep it simple)
- [ ] Stable entity ids (int + generation, never reused within a game)
- [ ] Components: transform (position, facing, scale), model reference, collision radius, owner (player id), definition reference
- [ ] Entity creation and deferred removal (applied at the end of a tick)
- [ ] Sim/render split: render reads previous and current sim snapshots and interpolates
- [ ] Fixed-tick simulation (configurable rate, start at about 20 ticks/s)
- [ ] Deterministic seeded RNG; per-tick state checksum
- [ ] Command system: commands are data (player, tick, type, targets), queued and executed on their tick
- [ ] Event system: the sim emits events, and render/audio subscribe to them
- [ ] JSON object definitions (doodads first), loaded at startup
- [ ] Headless determinism test: run the same command stream twice and get the same checksum

### Stage 7 – Engine performance baseline

- [ ] In-engine profiler: CPU timings per frame section, GPU timer queries, draw-call counter
- [ ] Frustum culling (objects and terrain chunks)
- [ ] Instanced rendering for repeated models (trees, units)
- [ ] Spatial partitioning (uniform grid) for sim queries
- [ ] Stress scene: 1,000 animated placeholder models on a 256×256 map, with recorded frame and tick times
