<div align="center">
  <a href="https://github.com/raslenabb12/Memoria">
    <img src="https://github.com/raslenabb12/Memoria/blob/master/app/src/main/res/mipmap-hdpi/ic_launcher_foreground.webp" alt="Memoria" width="200">
  </a>

# Memoria
<table>
  <tr>
    <td align="center" valign="middle">
      <a href="https://github.com/raslenabb12/Memoria/releases">
        <img src="https://img.shields.io/badge/Download-APK-3DDC84?style=for-the-badge&logo=android&logoColor=white">
      </a>
    </td>
    <td align="center" valign="middle">
      <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/raslenabb12/Memoria">
        <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="55">
      </a>
    </td>
  </tr>
</table>

**Search your photos with words — or with a photo. No cloud. No account. No data leaving your phone.**

[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-9.0%2B-green.svg)](https://android.com)
[![TFLite](https://img.shields.io/badge/TFLite-MobileCLIP--S0-orange.svg)](https://github.com/apple/ml-mobileclip)
[![Release](https://img.shields.io/github/v/release/raslenabb12/Memoria?include_prereleases)](https://github.com/raslenabb12/Memoria/releases)
[![Stars](https://img.shields.io/github/stars/raslenabb12/Memoria?style=social)](https://github.com/raslenabb12/Memoria/stargazers)

[Screenshots](#screenshots) · [Features](#features) · [How it works](#how-it-works) · [Getting started](#getting-started)

</div>

> [!WARNING]
> **Not on Google Play.** "Memoria - Search Your Photos" by Anas Ouh is a separate, unaffiliated app. Get Memoria only from [GitHub Releases](https://github.com/raslenabb12/Memoria/releases) or through Obtainium pointed at this repo.

Memoria is an open-source Android app that finds photos from a description like *"dog at the beach"*, or from another photo. Everything runs on your device.

## Screenshots

| <img src="images/pic7.jpg" alt="Search results grid" width="250"/> | <img src="images/pic8.jpg" alt="Photo viewer" width="250"/> | <img src="images/pic_6.jpg" alt="Indexing progress" width="250"/> |
|:---:|:---:|:---:|
| Non-blocking indexing progress | Search results | Full-screen photo viewer |

| <img src="images/pic9.jpg" alt="Search results grid" width="250"/> | <img src="images/search_by_photo.gif" alt="Photo viewer" width="250"/> | <img src="images/pic_5.jpg" alt="Indexing progress" width="250"/> |
|:---:|:---:|:---:|
| Settings | Search by Image | Filters |

## Features

- **Text search** in English, Arabic, French, Russian and Spanish
- **Photo search** with crop-to-search, Find Similar and sharing from other apps
- **Filters** by date, folder, camera and confidence
- **Smart Albums** (experimental) that suggest similar photos
- **Background indexing** of the folders you choose, with pause and resume
- **Private**: no `INTERNET` permission, account, analytics or ads

[See all features →](docs/FEATURES.md)

`⭐ If you like Memoria, consider giving it a star!`

## How it works

Images are encoded with Apple's MobileCLIP-S0 and text with a custom multilingual encoder, both on TFLite. Results are ranked by cosine similarity.

```mermaid
flowchart TB
    T["Text query"] --> TE["Text Encoder"]
    P["Photo query"] --> IE["Image Encoder"]
    TE --> V(["512-dim vector"])
    IE --> V
    G["Gallery photos"] --> IE2["Image Encoder"] --> DB[("Room DB")]
    V --> S{{"Cosine similarity"}}
    DB --> S
    S --> R["Ranked results"]
```

## Getting started

Requires Android 9.0+ (API 28); 3 GB+ RAM recommended. Download the APK from [Releases](https://github.com/raslenabb12/Memoria/releases).

To build from source (models included), clone and open in Android Studio:

```bash
git clone https://github.com/raslenabb12/Memoria.git
```

## Roadmap

- [ ] Duplicate photo detection
- [ ] Move, copy and delete from the app
- [ ] F-Droid distribution

## Contributing

Issues and PRs are welcome. Ask questions in [Discussions](https://github.com/raslenabb12/Memoria/discussions).

## License

[Apache 2.0](LICENSE). The bundled MobileCLIP-S0 model is subject to [Apple's model terms](https://github.com/apple/ml-mobileclip/blob/main/LICENSE_MODELS).
