# Zephyr for Termux — Android without root

**English** · [Čeština](README.cs.md)

A native Android companion that downloads GitHub Termux, connects to it and sets up Ubuntu in proot for the **zephyr4squirrels** course. Build and run ESP32 exercises in QEMU, edit sources, open a Linux terminal, back up your work and download updates. Android root, Magisk, bootloader unlock and a Docker daemon are not required.

![Zephyr companion on an isolated Android test device](docs/previews/dashboard-en.png)

_Screenshot of the actual app using an empty test profile._

[Profile](https://github.com/Jirkas-prog) · [Full catalog](https://github.com/Jirkas-prog/Jirkas-prog/blob/main/catalog.md)

## Install on a phone or tablet

1. Download [Zephyr-Termux-Android-1.0.3.apk](https://github.com/Jirkas-prog/termux-zephyr-android/releases/download/v1.0.3/Zephyr-Termux-Android-1.0.3.apk) from the [verified 1.0.3 release](https://github.com/Jirkas-prog/termux-zephyr-android/releases/tag/v1.0.3). Open it and allow installation from that source if Android asks.
2. Choose **1 Download Termux**. The APK comes from [official GitHub releases](https://github.com/termux/termux-app/releases). Open Termux once and let it prepare the terminal. Allow notifications and background activity when requested.
3. Return to the companion, choose **2 Connect Termux**, open Termux and paste the copied command: long-press → Paste, then Enter.
4. Return after setup, choose **3 Allow commands** and grant the Android permission.
5. Choose **Install / repair**. Progress appears in the operation log.
6. Select an exercise, then **Build** and **Run**.

The user confirms Android installation and permission prompts; the app does not bypass them. Compilation happens on the Android device, not on a PC or in the cloud.

### Requirements

- Android 7.0 / API 24 or newer with a **64-bit ARM64 or x86_64 userspace**.
- At least 12 GiB free for a new environment; 20 GiB and 6 GiB RAM recommended. Resuming interrupted setup checks a 1 GiB reserve and reuses downloaded data.
- Internet for installation and updates; initial setup may take tens of minutes.
- Connect a charger and allow unrestricted battery use for Termux.
- GitHub Termux cannot replace an installation from F-Droid or Google Play with a different signing certificate. Back up your work before manually changing sources.

## Language

Starting with 1.0.3, select **Čeština** or **English** on first launch, including an upgrade from a version without a language setting. Use **Interface language** near the top of the main screen to change it later. The choice survives a restart. Existing exercises and settings are preserved. Exercise names, commands, protocol values and terminal output are not translated. Android permission dialogs follow the system language.

## Installed environment

[environment.json](environment.json) pins Zephyr **v4.4.2**, Ubuntu **24.04**, the Xtensa ESP32 toolchain, Espressif QEMU and a course revision. ARM64 devices use ARM64 host tools; QEMU emulates ESP32, not an entire x86 computer.

Android uses Espressif QEMU **9.0.0 (20240606)**: 9.2.2 failed GLib initialization under proot during the original tests. Official checksums come from the [ESP-IDF tools manifest](https://github.com/espressif/esp-idf/blob/v5.3.1/tools/tools.json). System libraries are not patched.

Only ESP32 modules and their crypto/boot dependencies are downloaded. Use the following in /work/zephyrproject for additional modules:

    west update MODULE_NAME

Zephyr documentation and its own test suite are excluded from the sparse checkout; samples are included. Restore the full tree or install Zephyr test dependencies as needed:

    git -C /work/zephyrproject/zephyr sparse-checkout disable
    west packages pip --install

PRoot provides a virtual root identity inside Ubuntu. Processes still run with the ordinary Android app UID. The companion requests no su, device administrator, accessibility service or all-files access.

Installation validates the original hello_world for m5stack_fire/esp32/procpu in a separate ~/zephyr-work/validation/ directory and checks its QEMU output. It never uses unfinished student code as the installation test.

## Controls

| Input | Action |
|---|---|
| Touch | Buttons at least 48 dp high, finger scrolling, selectable logs |
| Keyboard | Tab / Shift+Tab, arrows, Enter / Space; visible focus |
| Shortcuts | Ctrl+B build, Ctrl+R run, Ctrl+L refresh, F1 help |
| Mouse / touchpad | Click, wheel / system two-finger scrolling |
| QEMU | Ctrl+A, release, then X to exit |
| nano | Ctrl+O save, Ctrl+X close; mouse support enabled |

Use Termux's extra Ctrl/Alt/Tab keys on a touch keyboard. The layout supports portrait phones, landscape tablets, resizing and system font scaling. Touchpad gestures depend on the Android driver.

## Files and terminal commands

Work is in ~/zephyr-work/zephyr4squirrels, backups in ~/zephyr-backups and the manager in ~/termux-zephyr-android.

    zephyrctl status
    zephyrctl build --app hello_world
    zephyrctl run --app hello_world
    zephyrctl edit --app hello_world
    zephyrctl shell
    zephyrctl backup
    zephyrctl check-updates
    zephyrctl update

The Linux terminal activates the Python venv and Zephyr SDK. Builds use at most two parallel jobs. Exit with exit or Ctrl+D. The manager blocks conflicting operations while an interactive session is open.

## Updates, backup and recovery

- **Download Termux** selects the latest stable GitHub APK for the device architecture and verifies its official SHA-256, package name and known signing certificate.
- **Update companion** verifies the checksum and the same signer as the installed app. Android asks for installation confirmation.
- **Update environment** backs up exercises, then applies versions pinned by the latest released manager tag. It does not follow Zephyr's moving development branch.
- Updates preserve local edits and commits, verify repository origins, stop on conflicts and reject manager downgrades. The course uses fast-forward updates only.
- Backups include exercise sources and .git, excluding builds, Ubuntu and SDK. Copy them off the device to protect against loss of the device.

Restore into a new empty directory:

    mkdir -p ~/restored-exercises
    tar -xzf ~/zephyr-backups/cviceni-DATE-TIME.tar.gz -C ~/restored-exercises

When moving between ARM64 and x86_64, reinstall the tools and transfer exercise sources; Ubuntu and SDK binaries are not interchangeable.

Uninstalling the companion removes its settings and downloaded APKs but leaves Termux data intact. Reconnect using steps 2–3 after reinstalling. Uninstalling Termux removes its private data, including Ubuntu and exercises: export backups first.

Android rejects a lower versionCode over a newer installation. Do not erase your work to downgrade; keep backups and use a corrected release.

## Troubleshooting

- Interrupted setup / low memory: use **Install / repair**, keep Termux open and check battery settings. Existing downloads and student work are preserved.
- Commands denied: repeat connection step 2 and allow the Termux command permission in Android app settings. The bridge uses the official [RUN_COMMAND interface](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent).
- Offline / GitHub HTTP 403 or 429: check connectivity or wait for the public API limit. No GitHub account or token is needed.
- Checksum or certificate mismatch: installation is blocked; verify the official source.
- Local changes conflict: commit or back up your changes. The manager does not reset them.
- Slow Termux mirror: run termux-change-repo and choose an offered official mirror.

Physical ESP32 flashing over USB is outside this setup. QEMU does not emulate all peripherals of the real board.

## Privacy and licensing

No accounts, ads, analytics or uploading exercises. Network traffic goes to GitHub, Termux/Ubuntu repositories, Docker Hub image distribution and Python package sources. Logs stay on the device. Keys, credentials and personal settings do not belong in Git.

The project uses the [MIT license](LICENSE), without warranty. See [NOTICE.md](NOTICE.md) for external components.

## Build and test

Build on Linux or WSL with JDK 21, Python 3.12+ and Android SDK 35:

    export ANDROID_HOME=/path/to/android-sdk
    sdkmanager 'platforms;android-35' 'build-tools;35.0.0'
    python3 -m unittest discover -s tests -v
    python3 tools/build.py

Outputs are in dist/. Without KEYSTORE_PATH and KEYSTORE_PASSWORD, the build uses a development key and cannot upgrade the public release. The optional key alias is KEY_ALIAS=zephyr. Keep release signing material outside the repository.

GitHub Actions uses repository secrets SIGNING_KEY_BASE64 and KEYSTORE_PASSWORD and creates a draft release for a matching vX.Y.Z tag. Increase version and version_code in environment.json together. Verify the draft before publishing.

See [testing instructions and release verification](docs/TESTING.md). An emulator test is not a physical ARM64 tablet test.
