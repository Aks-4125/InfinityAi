# InfinityAi

**InfinityAi** is an offline AI Code Assistant built with Kotlin Multiplatform (KMP) over JetBrains Compose. It allows you to run a powerful AI assistant directly on your desktop (Windows/macOS) and Android device, ensuring data privacy and offline capability. It is now powered by **Qwen 2.5 Coder** for exceptional coding performance.

## Requirements

-   **JDK**: Version 17 or higher (Eclipse Temurin recommended).
    -   Ensure `JAVA_HOME` is set correctly.
-   **Android Studio** (optional, for Android development).
-   **IntelliJ IDEA** (recommended for Desktop development).

## Getting Started

### 1. Clone the Repository
```bash
git clone https://github.com/Aks-4125/InfinityAi.git
cd InfinityAi
```

### 2. Run the Application

#### Windows (PowerShell / CMD)
To run the Desktop application:
```powershell
./gradlew.bat :composeApp:run
```

To run the Android application (requires connected device or emulator):
```powershell
./gradlew.bat :composeApp:installDebug
```

#### macOS (Terminal)
To run the Desktop application:
```bash
./gradlew :composeApp:run
```

To run the Android application:
```bash
./gradlew :composeApp:installDebug
```

---

## Building Installers

This project includes custom Gradle tasks to generate native installers and portable builds.

### Windows
**Note:** These commands must be run on a Windows machine.

-   **MSI Installer**:
    ```powershell
    ./gradlew.bat buildWindowsInstaller
    ```
    Output location: `composeApp/build/distributions/` or `composeApp/build/compose/binaries/main-release/msi/`

-   **Portable Zip**:
    ```powershell
    ./gradlew.bat buildWindowsPortable
    ```
    Output location: `composeApp/build/distributions/InfinityAi-Windows-Portable.zip`

### macOS
**Note:** These commands must be run on a macOS machine.

-   **DMG Installer**:
    ```bash
    ./gradlew buildMacInstaller
    ```
    Output location: `composeApp/build/distributions/` or `composeApp/build/compose/binaries/main-release/dmg/`

-   **Portable App (Zip)**:
    ```bash
    ./gradlew buildMacPortable
    ```
    Output location: `composeApp/build/distributions/InfinityAi-Mac-Portable.zip`

## Troubleshooting

-   **JAVA_HOME error**: Ensure you have JDK 17 installed and the environment variable `JAVA_HOME` points to it.
-   **Permission denied (macOS)**: Run `chmod +x gradlew` to make the wrapper executable.
