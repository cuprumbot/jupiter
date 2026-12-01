# AGENTS.md

Guidance for coding agents and contributors working in this repository.

## Project Overview

**Jupiter** is an educational RV32IMF RISC-V assembler, linker, and runtime simulator written in modular Java (JPMS module `jupiter`) with both CLI and JavaFX GUI modes (`jupiter.Jupiter`).

### Repository Layout

- `src/main/java/jupiter/` — Core simulator, assembler, linker, exceptions, utilities, and JavaFX GUI (`jupiter.gui.*`).
- `src/main/java/module-info.java` — JPMS module descriptor for `jupiter`.
- `src/main/resources/jupiter/` — FXML layouts, CSS themes, fonts, icons, and `pseudos.txt`.
- `src/syntax/` — JFlex (`lexer.flex`, `highlighter.flex`) and Java CUP (`parser.cup`) specifications.
- `src/scripts/generate` — Shell script that regenerates `Lexer.java`, `Parser.java`, `Token.java`, and `gui/highlighting/Lexer.java` using the jars in `lib/`.
- `lib/` — Vendored parser/lexer tools (`jflex-full-1.7.0.jar`, `java-cup-11b.jar`) and `java-cup-11b-runtime.jar` (already packaged with `module-info.class` as `java.cup.runtime`).
- `src/test/java/` — JUnit 5 unit tests and `RISCVTests.java` (runs RV32IMF assembly suites in `src/test/riscv-tests/` and `src/test/others/`).
- `examples/` — Sample RISC-V assembly programs (e.g., `examples/fibonacci.s`).

## Toolchain & Build Stack

- **JDK**: Java 17 LTS (enforced via Gradle toolchain in `build.gradle` with Foojay resolver in `settings.gradle`).
- **Gradle**: `8.14.8` via `./gradlew` (Unix/macOS) or `gradlew.bat` (Windows).
- **JavaFX**: `17.0.21` via `org.openjfx.javafxplugin` (`0.1.0`).
- **Packaging**: `org.beryx.jlink` (`4.2.0`) generates self-contained runtime images under `build/image/` and zipped distributions under `build/distributions/`.
- **Formatting**: `com.diffplug.spotless` (`8.12.0`).

> **Note (`gradle.properties`)**: `org.gradle.configuration-cache=false` is set because `org.openjfx.javafxplugin:0.1.0` does not support Gradle's configuration cache.

## Common Commands

Always use the Gradle wrapper (`./gradlew` or `gradlew.bat`):

```sh
# Run unit tests and RISC-V assembly integration tests
./gradlew test

# Run full build (compile, test, spotlessCheck) and generate JaCoCo XML report
./gradlew codecov

# Check / apply Spotless code formatting
./gradlew spotlessCheck
./gradlew spotlessApply

# Launch Jupiter GUI directly from Gradle
./gradlew launch

# Build fat jar for development (build/libs/Jupiter-dev-3.1.jar)
./gradlew devJar

# Build self-contained jlink runtime image & distribution zip
./gradlew jlinkZip
```

If you modify `src/syntax/*.flex` or `src/syntax/parser.cup`, regenerate the parser/lexer sources with:

```sh
./src/scripts/generate
```

## Multi-Platform Packaging (`jlinkZip`)

`jlinkZip` builds natively for the host OS/architecture and maps `javafx.platform.classifier` to `build/distributions/Jupiter-<version>-<platform>.zip`:

| Host Platform | JavaFX Classifier | Distribution Artifact |
| --- | --- | --- |
| macOS Apple Silicon (`arm64`) | `mac-aarch64` | `Jupiter-3.1-mac-aarch64.zip` |
| macOS Intel (`x86_64`) | `mac` | `Jupiter-3.1-mac-x64.zip` |
| Linux ARM64 (`aarch64`) | `linux-aarch64` | `Jupiter-3.1-linux-aarch64.zip` |
| Linux AMD64 (`x86_64`) | `linux` | `Jupiter-3.1-linux-x64.zip` |
| Windows AMD64 (`x64`) | `win` | `Jupiter-3.1-win-x64.zip` |

### Running Packaged Distributions

- **macOS / Linux**:
  ```sh
  ./image/bin/jupiter                  # GUI mode
  ./image/bin/jupiter --version        # CLI version
  ./image/bin/jupiter examples/fibonacci.s
  ```
- **Windows**:
  ```bat
  image\bin\jupiter.bat                # GUI mode
  image\bin\jupiter.bat --version      # CLI version
  ```

### Linux VM GUI Notes

Running the JavaFX GUI inside Linux VMs (both `linux-aarch64` and `linux-x64`) requires system GTK3 and OpenGL/X11 libraries (e.g., on Debian/Ubuntu: `libgtk-3-0`, `libgl1`, `libxtst6`, `libxxf86vm1`). If the VM lacks 3D hardware acceleration, force software rendering when launching:

```sh
JAVA_TOOL_OPTIONS="-Dprism.order=sw" ./image/bin/jupiter
```

## JPMS & Dependency Invariants

- **JFoenix (`us.ihmc:jfoenix:17-0.1.1`)**:
  - `org.openjfx` transitive dependencies are excluded in `build.gradle` because the upstream POM hardcodes `win` JavaFX classifiers.
  - Because `jfoenix-17-0.1.1.jar` lacks `Automatic-Module-Name` and has a numeric leading version segment (`17`), `org.gradlex.extra-java-module-info` patches it into a real JPMS module named `com.jfoenix`.
  - Required `--add-exports` and `--add-opens` flags targeting `com.jfoenix` are shared via `jupiterJvmArgs` in `build.gradle` across `application`, `jlink.launcher`, and `launch`.
- **Generated & Excluded Files**:
  - `Lexer.java`, `Parser.java`, `Token.java`, and `gui/highlighting/Lexer.java` are excluded from both Spotless checks and JaCoCo coverage reports.
- **License Header**:
  - Hand-written Java files under `src/main/java` and `src/test/java` must preserve the GPL-3.0 header from `gradle/spotless/HEADER`, 2-space indentation, and Spotless import order (`java`, `javafx`, `com`, `org`, `jupiter`).
