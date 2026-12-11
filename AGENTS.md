# Aura Reader — Assistant & Maintainer Guidelines

## Branching & Release Workflow

- **Default working branch: `beta`.** All new features, bugfixes, and iterative testing happen on `beta`.
  - Pushing to `beta` with a `-beta.N` `versionName` in `app/build.gradle.kts` triggers `.github/workflows/build-apk.yml`, which runs `./gradlew testDebugUnitTest lintDebug`, builds a signed release APK, submits it to VirusTotal, and publishes a GitHub **Pre-release** using the latest commit message as release notes.
- **Stable release branch: `main`.** Only update `main` when the user explicitly asks to cut a stable release or hotfix.
  - Before pushing a stable release to `main`: merge/cherry-pick from `beta`, remove `-beta.N` from `versionName`, bump `versionCode` in `app/build.gradle.kts`, and update the hardcoded release notes body inside `.github/workflows/build-apk.yml`.
- **Feature/experimental branches** (such as `server-beta` or `refactor/split-large-files`) are isolated experiments — do not switch to or merge them unless requested.

## Mandatory Documentation Updates

Every time a version is bumped (beta or stable) or a notable change/dependency update is made, **always update both files in the same commit**:

1. **`docs/upgrades.md`** — Prepend a new entry at the **top** (newest first) with the date, `versionName`, `versionCode`, any dependency/toolchain changes (or explicitly note `changed no dependencies`), and a concise summary of changes.
2. **`docs/verification.md`** — Append a new entry at the **bottom** (chronological order) summarizing the changed files, key behaviors, and verification checks run.

## Verification

Before pushing changes to `beta` or `main`, run:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```
