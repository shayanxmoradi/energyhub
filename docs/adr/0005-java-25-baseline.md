# ADR-005: Java 25 LTS and the pinned JVM toolchain

Status: Accepted (owner approved the Java 25 baseline in chat on 2026-12-09) | Date: 2026-12-09 | Related task: EH-001

## Context and actual problem

`TECH_STACK.md` preferred Java 21 LTS "if supported". The owner decided on Java 25 LTS with Eclipse Temurin. EH-001 had to confirm that a supported, non-preview Kotlin/Spring Boot/Gradle/Modulith set exists for it, and pin the toolchain so builds do not depend on whichever `java` is first on the machine's `PATH`.

## Decision and scope

- Runtime and compiler: Eclipse Temurin 25.0.5.1+2 (Java 25 LTS), Kotlin compiled to JVM 25 bytecode (class major version 69, verified with `javap`).
- Gradle daemon JVM criteria (`gradle/gradle-daemon-jvm.properties`, `toolchainVersion=25`) and `kotlin { jvmToolchain(25) }` pin the JDK for every build. No `JAVA_HOME` or shell-profile change is needed; a Java 17 launcher was shown to start a Java 25 daemon.
- The version set, selected from official compatibility sources, is recorded in [TECH_STACK](../architecture/TECH_STACK.md). Key choice: **Spring Boot 4.1.3**, not 4.2.0. Boot 4.2.0 was released on 2026-11-30, nine days before selection; 4.1.x is in OSS support until 2027-07-31 and manages Kotlin 2.3.21. Gradle is **9.3.0**, the upper bound of the range the Kotlin Gradle plugin 2.3.21 documents as fully supported (7.6.3–9.3.0). Gradle 9.3.1 (a bug-fix release without security fixes) and later 9.x releases are outside that documented range, so they were not used even though 9.3.1 also passed every check during selection. Known 9.3.0 regressions (JUnit result file naming, `Test.setScanForTestClasses`) do not affect this build: it uses the JUnit Platform with default class scanning.

No compatibility blocker was found. Java 25 is within Boot 4.1.3's documented range (Java 17 up to and including 27), and Gradle 9.3.0 was verified to run on it here.

## Alternatives considered

- Java 21 LTS (previous preference): fully supported, but not the owner's decision. Kept as the fallback if a Java 25 blocker appears.
- Spring Boot 4.2.0 / Kotlin 2.4 / Gradle 9.9: newest, but brand new and beyond the Kotlin plugin's documented Gradle range.
- Spring Boot 4.0.x: its OSS support ends 2026-12-31.
- Homebrew cask install of the JDK: preferred, but the cask's `.pkg` needs `sudo`, which an unattended session cannot provide.

## Consequences, failure modes, cost and trade-offs

- The JDK was installed from the checksum-verified Adoptium tarball into `~/Library/Java/JavaVirtualMachines/temurin-25.0.5.1.jdk` (user scope, no admin rights). Equivalent Homebrew-managed install: `brew install --cask temurin@25`.
- The daemon properties file deliberately has no download URLs: a machine without JDK 25 fails loudly instead of fetching a JDK silently.
- The wrapper JAR checksum (`b3a875dd…ec13`) matches the one Gradle publishes for 9.3.0. Moving to Gradle 9.4+ requires Kotlin 2.4.20+, which Spring Boot 4.2 manages; plan both upgrades together.
- Every Gradle version bump must re-check the Kotlin plugin's compatibility table; Boot's managed Kotlin version must not be overridden to chase a newer Gradle.
- detekt is deferred: its latest stable release (1.23.8) targets Kotlin 2.0, and Kotlin 2.3 support exists only in non-stable releases. Formatting and linting use Spotless with ktlint; Kotlin warnings are errors.

## Verification and migration / reversal plan

Verified locally: `./gradlew --version` shows Gradle 9.3.0 and a daemon compatible with Java 25; compiled classes have major version 69; `./gradlew check` passes. Reversal: change `toolchainVersion` and `jvmToolchain`, then rerun `check`; Java 21 is within every selected component's supported range.

## Owner decision and supersedes

Owner approved the Java 25 baseline. This record narrows the "prefer Java 21" sentence in `TECH_STACK.md`; it supersedes no ADR.
