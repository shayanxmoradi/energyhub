# Dependency artifact verification follow-up

Status: PLANNED | Non-blocking follow-up to EH-001 remediation

Gradle dependency locking fixes selected versions; it does not authenticate artifact bytes. Wrapper distribution verification covers the Gradle ZIP, not all plugins and dependencies. No concrete compromise is known.

## Scope and acceptance

- Inventory resolved plugin and dependency artifacts for build, test, integration and packaged runtime configurations; identify repositories and signing support.
- Establish reviewed Gradle dependency verification metadata using independently trusted publisher checksums and/or verified signing keys and an explicit trust policy. Generated hashes alone are not proof of authenticity.
- Document onboarding, key rotation, checksum changes, dependency upgrades, exceptions and review ownership; include CI enforcement and a recovery path for unavailable signatures.
- Demonstrate verification on a clean cache and a deliberately altered disposable artifact; fail closed on mismatch. Record commands and evidence without weakening locks or bypassing checks.
- Review the metadata and operational cost before adoption. See [Gradle dependency verification](https://docs.gradle.org/current/userguide/dependency_verification.html).
