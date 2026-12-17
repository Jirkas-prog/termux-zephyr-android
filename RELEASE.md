# Zephyr for Termux 1.0.3

This update adds Czech and English throughout the Android companion.

- Choose a language on first launch or change it from the main screen. The choice survives a restart and an upgrade from 1.0.2.
- Setup, help, accessible labels, download progress and updater errors use Android string resources. Terminal commands, protocol values and student data are preserved.
- Add adaptive and themed launcher icons while keeping the original Z mark and the legacy icon.
- Keep the existing package name and signing certificate. versionCode increases to 10003.
- Add regression checks for localization, language persistence, migration and layout.

Download **Zephyr-Termux-Android-1.0.3.apk** for manual installation. **zephyr-termux.apk** is a byte-identical compatibility name used by the companion updater. Compare the APK with **SHA256SUMS.txt**.

Install over 1.0.2 without uninstalling it. Select the interface language when prompted. Existing Termux work remains in place. Android asks for permission before installing applications. No Android root is required.

Requirements: Android 7.0 / API 24+, 64-bit ARM64 or x86_64 userspace, at least 12 GiB free for a new environment; 20 GiB and 6 GiB RAM recommended. Direct USB flashing of physical ESP32 boards is not included.

See **docs/TESTING.md** for the exact validation scope and device limitations. Export exercise backups before uninstalling Termux; uninstalling the companion alone does not remove Termux data.
