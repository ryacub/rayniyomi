Looking to report an issue/bug or make a feature request? Please refer to the [README file](https://github.com/ryacub/rayniyomi#readme).

---

Thanks for your interest in contributing to Rayniyomi!

**Note:** Rayniyomi is a fork of [Aniyomi](https://github.com/aniyomiorg/aniyomi). For contributing to the upstream project, see [Aniyomi's contributing guide](https://github.com/aniyomiorg/aniyomi/blob/main/CONTRIBUTING.md).


# Code contributions

Pull requests are welcome!

If you're interested in taking on [an open issue](https://github.com/ryacub/rayniyomi/issues), please comment on it so others are aware.
You do not need to ask for permission nor an assignment.

## Pull Request policy

Fill out [the PR template](.github/pull_request_template.md). CI enforces the title, the required
sections, and the code gates; each failing check prints how to fix it.
Check the title and description locally with `python3 scripts/check_pr_text.py --title "..." --body-file body.md`.

## Prerequisites

Before you start, please note that the ability to use following technologies is **required** and that existing contributors will not actively teach them to you.

- Basic [Android development](https://developer.android.com/)
- [Kotlin](https://kotlinlang.org/)

### Tools

- [Android Studio](https://developer.android.com/studio)
- Emulator or phone with developer options enabled to test changes.
- **JDK 21** is required to build and run tests.
  - Recommended: [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21) (matches CI environment)

## Getting help

- For Rayniyomi-specific questions, open an issue in this repository.
- For general development questions, you may also reference [Aniyomi's Discord server](https://discord.gg/F32UjdJZrR).

# Translations

Translations are inherited from upstream Aniyomi. For translation contributions, see [Aniyomi's translation guide](https://aniyomi.org/docs/contribute#translation).


# Forks

Forks are allowed so long as they abide by [the project's LICENSE](https://github.com/aniyomiorg/aniyomi/blob/main/LICENSE).

When creating a fork, remember to:

- To avoid confusion with the main app:
    - Change the app name
    - Change the app icon
    - Change or disable the [app update checker](https://github.com/aniyomiorg/aniyomi/blob/main/app/src/main/java/eu/kanade/tachiyomi/data/updater/AppUpdateChecker.kt)
- To avoid installation conflicts:
    - Change the `applicationId` in [`build.gradle.kts`](https://github.com/aniyomiorg/aniyomi/blob/main/app/build.gradle.kts)
- Set up your own Firebase project or remove Crashlytics (this fork's crash reports go to its own project)
