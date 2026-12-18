# Third-party projects

This repository contains an independently developed companion app and installation scripts.
It has no official affiliation with Termux, the Zephyr Project or Espressif.
The installer downloads the following projects from their original sources. Each project has its own license.

- [Termux](https://github.com/termux/termux-app) uses GPL-3.0.
- [proot-distro](https://github.com/termux/proot-distro) uses GPL-3.0.
- [Zephyr RTOS](https://github.com/zephyrproject-rtos/zephyr) primarily uses Apache-2.0. Individual modules have their own licenses.
- [Zephyr SDK](https://github.com/zephyrproject-rtos/sdk-ng) includes components with separate licenses.
- [Espressif QEMU](https://github.com/espressif/qemu) primarily uses GPL-2.0.
- [zephyr4squirrels](https://github.com/lenkakt/zephyr4squirrels) lists its licenses in the upstream project.
- [Ubuntu](https://hub.docker.com/_/ubuntu) distributes packages under their respective licenses.

The installer downloads the Termux APK directly from the official GitHub release
and verifies its checksum and signing certificate. It leaves the original package
and signature intact.
