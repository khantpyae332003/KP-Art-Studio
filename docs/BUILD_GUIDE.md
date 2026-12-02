# Build guide

Install JDK 17 and Android SDK Platform 35, Build Tools 35.0.0 and Platform Tools. Set ANDROID_HOME to the SDK path. The official Gradle 8.9 wrapper pins the distribution SHA-256.

    ./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
    ./gradlew --no-daemon :app:connectedDebugAndroidTest

Run the second command with a test device or emulator connected. The debug APK is at app/build/outputs/apk/debug/app-debug.apk. GitHub Actions distributes a ZIP containing the installable APK, SHA-256, signature output and manifest. Extract the APK before installation. A debug key can differ between build runners. Keep project backups before attempting an update across builds.
