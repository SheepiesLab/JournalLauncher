# Journal Launcher

A calm, distraction-free Android home launcher that puts your daily, monthly, and future journal right on your home screen.

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/daily-log.png" alt="Daily Log" width="240" /><br />
      <strong>Daily Log</strong>
    </td>
    <td align="center">
      <img src="docs/monthly-log.png" alt="Monthly Log" width="240" /><br />
      <strong>Monthly Log</strong>
    </td>
    <td align="center">
      <img src="docs/future-log.png" alt="Future Log" width="240" /><br />
      <strong>Future Log</strong>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/markdown-editor.png" alt="Markdown & Checklists" width="240" /><br />
      <strong>Markdown &amp; Checklists</strong>
    </td>
    <td align="center">
      <img src="docs/app-drawer.png" alt="App Drawer" width="240" /><br />
      <strong>App Drawer</strong>
    </td>
    <td align="center">
      <img src="docs/eink-mode.png" alt="Color E-ink Mode" width="240" /><br />
      <strong>Color E-ink Mode</strong>
    </td>
  </tr>
</table>

## Features

- **Your journal on the home screen**: Rapid-log tasks (`•`), events (`○`), and notes (`–`) across Daily, Monthly, and Future logs with priority (`*`) and idea (`!`) markers, quick swipe gestures, and instant search.
- **App-linked entries & clean launcher**: Attach app shortcuts directly to tasks and events to launch tools in context, alongside a customizable 4-slot home dock and drag-and-drop app drawer with folders and work-profile support.
- **Markdown notes & interactive checklists**: Expand any entry with formatted Markdown notes and checklists you can check off inline, with autosave and one-tap Undo.
- **Automatic task carry-over & history**: Unfinished daily tasks automatically migrate forward each day (with Undo) so nothing slips through the cracks, while moved entries keep a linked history across logs.
- **Dedicated E-ink mode**: High-contrast, crisp-border, low-motion mode tailored for monochrome and color E-ink phones.
- **AI assistant integration**: Works with Gemini and compatible on-device agents via Android AppFunctions (Android 16+) to read, add, check off, and migrate entries hands-free.
- **Local-first & portable**: Your journal stays on your device, with JSON backup/restore and human-readable Markdown export.

## Build & Test

Prerequisites: Android Studio / JDK 25 (Gradle daemon toolchain; Java 11 bytecode target) and Android SDK (compileSdk 37 minor 1, minSdk 29).

```bash
# Assemble debug APK
./gradlew :app:assembleDebug

# Run unit tests
./gradlew :app:testDebugUnitTest

# Compile instrumentation tests
./gradlew :app:compileDebugAndroidTestKotlin

# Run Android Lint
./gradlew :app:lintDebug

# Assemble release APK (signed if keystore.properties is present)
./gradlew :app:assembleRelease
```

To sign release builds locally, create a gitignored `keystore.properties` in the project root:

```properties
storeFile=/path/to/your-release-key.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

## Weather API Notice

Optional weather data is fetched from [Open-Meteo](https://open-meteo.com/) (CC BY 4.0). Open-Meteo's free public API is limited to non-commercial use. If you build or redistribute a commercial version of this app, use a paid Open-Meteo plan or swap in another weather provider.

## Credits

Inspired by the Bullet Journal® method by Ryder Carroll. Journal Launcher is an independent open-source project and is not affiliated with, endorsed by, or sponsored by Bullet Journal® or Lightcage LLC.

## License

Copyright 2026 SheepiesLab (benng@sheepieslab.com)

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE) for details.
