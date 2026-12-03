<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="Bluetooth LE Spam icon" />
</p>

# Bluetooth LE Spam

An Android app for Bluetooth Low Energy (BLE) advertisement spam, spam detection, and nearby BLE device discovery.

> [!WARNING]
> For educational and research purposes only. Use responsibly and comply with applicable laws and regulations.

## Features

- **Advertisement spam**: Send BLE advertisement payloads for Apple Continuity (device popups/action modals), Microsoft Swift Pair, Samsung Easy Setup, Google Fast Pair, Lovespouse, Yandex, and Xiaomi Quick Connect.
- **Custom sets & Quick Start**: Create and manage custom advertisement groups and configure Quick Start for fast access.
- **Spam detector**: Detects nearby BLE spam sources (Flipper Zero, spam apps/scripts) and shows notifications.
- **Nearby scanner**: Passive BLE discovery for nearby devices, showing advertised name, address, RSSI, manufacturer IDs, service UUIDs, and Apple Continuity details when present.
- **Filters and sorting**: Nearby view supports `All`, `Named`, `Apple`, and `Paired` filters, signal/discovery sort, and optional removal of lost devices.
- **Glasmio UI**: Glass-style Compose UI with light/dark appearance, scrolling top-level titles, and glass navigation/components.

## Screenshots

| Info | Advertise | Nearby |
|:---:|:---:|:---:|
| <img src="docs/screenshots/start.png" width="240" alt="Info screen" /> | <img src="docs/screenshots/advertise.png" width="240" alt="Advertise screen" /> | <img src="docs/screenshots/nearby.png" width="240" alt="Nearby devices screen" /> |

| Advertisement collection | Spam detector | Settings |
|:---:|:---:|:---:|
| <img src="docs/screenshots/easy-setup.png" width="240" alt="Easy Setup advertisement collection" /> | <img src="docs/screenshots/detect.png" width="240" alt="Spam detector screen" /> | <img src="docs/screenshots/settings.png" width="240" alt="Settings screen" /> |

## Requirements

- Android device with BLE support.
- Android 12+ (API 31+).
- Bluetooth/location permissions as required by Android for scanning/advertising.

## Build

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug
```

Install debug build:

```bash
./gradlew :app:installDebug
```

## Credits

- [simondankelmann/Bluetooth-LE-Spam](https://github.com/simondankelmann/Bluetooth-LE-Spam) and contributors.
- [mh from mobile-hacker.com](https://www.mobile-hacker.com/author/boni11/) for the iOS BLE spoofing guideline.
- [Willy-JL](https://github.com/Willy-JL), [ECTO-1A](https://github.com/ECTO-1A), [Spooks4576](https://github.com/Spooks4576), [Mrproxy](https://github.com/Mr-Proxy-source) for Flipper Zero BLE spam work.
- [FuriousMAC](https://github.com/furiousMAC) and [Hexway](https://github.com/hexway) for prior research.
- [mandomat](https://mandomat.github.io/aboutme/) for Denial of Pleasure research.
- [tutozz](https://github.com/tutozz) for Easy Setup Buds research.
- [K3YOMI](https://github.com/K3YOMI) for spam detector idea.
- [Glasmio](https://github.com/NEORUAA/Glasmio) by NEORUAA for Compose glass UI components.
- [CAPod](https://github.com/d4rken-org/capod) by d4rken-org for Apple Continuity Proximity Pairing model parsing reference (GPL-3.0); attribution included in source where applicable.

## Disclaimer

This repository is for educational and research purposes. It is provided "as is", without warranty. You are responsible for complying with all applicable laws, regulations, and platform policies when using or modifying this software.
