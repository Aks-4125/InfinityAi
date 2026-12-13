# Contributing

Thanks for your interest in improving InfinityAI. Bug reports, focused fixes, and documentation improvements are welcome.

## Before opening a pull request

1. Check existing issues and pull requests for related work.
2. Keep the change focused and explain the user-visible behavior or problem it addresses.
3. Update documentation when setup instructions or behavior changes.
4. Do not include credentials, personal data, local project indexes, build output, or machine-specific configuration.
5. Run the checks relevant to your change and include their results in the pull request.

## Build and validation

Requirements: JDK 17 or newer. From the repository root, compile the desktop target in both modules:

```powershell
.\gradlew.bat :composeApp:compileKotlinDesktop :reasoning-core:compileKotlinDesktop
```

On macOS or Linux, use `./gradlew :composeApp:compileKotlinDesktop :reasoning-core:compileKotlinDesktop`. Check patch whitespace with:

```shell
git diff --check
```

The repository currently has no checked-in automated test suite. If you add tests, include the appropriate Gradle test task and describe the coverage in your pull request.

## Where to make changes

- Shared application and UI code: `composeApp/src/commonMain/kotlin`
- Desktop-specific implementations: `composeApp/src/desktopMain/kotlin`
- Shared Compose resources: `composeApp/src/commonMain/composeResources`
- Dependency versions: `gradle/libs.versions.toml`
- Reasoning, prompt, retrieval, and configuration core: `reasoning-core/src/commonMain/kotlin`

Keep platform-specific APIs behind the existing Kotlin Multiplatform `expect`/`actual` boundaries. Verify application wiring before describing a core component as an active feature; see `AGENTS.md` and `ARCHITECTURE.md` for current integration caveats.

## Pull request checklist

- [ ] The change is scoped and its behavior is described.
- [ ] Documentation is updated if needed.
- [ ] Relevant build or test checks pass, or any failure is explained.
- [ ] No secrets, generated files, or unrelated local changes are included.

There is no `LICENSE` file in the repository at present. Please do not assume a license for contributions or redistribute the project under one without maintainer guidance.
