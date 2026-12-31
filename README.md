<div align="center">

<img src="docs/assets/logo.jpg" alt="ReCasaOS Client Logo" width="108" style="border-radius: 22px;" />

# ReCasaOS Client

**An independent, modern native Android client for [ReCasaOS](https://github.com/ReCasaOS/CasaOS) and [CasaOS](https://github.com/IceWhaleTech/CasaOS) servers.**

Monitor live telemetry, inspect S.M.A.R.T. disk health & temperatures, manage Docker containers, stream logs, and edit `docker-compose.yml` stacks directly from your phone — over LAN, Tailscale, WireGuard, or HTTPS.

<p>
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Compose%20%2B%20M3-7F52FF?style=flat-square&logo=kotlin&logoColor=white" />
  <img alt="Languages" src="https://img.shields.io/badge/i18n-EN%20%7C%20PT--BR-3B82F6?style=flat-square" />
  <img alt="Security" src="https://img.shields.io/badge/Security-Android%20Keystore%20AES--256-22C55E?style=flat-square" />
  <img alt="License" src="https://img.shields.io/badge/License-MIT-06B6D4?style=flat-square" />
</p>

<img src="docs/assets/hero-banner.jpg" alt="ReCasaOS Client Hero Banner" width="100%" />

</div>

---

## ✨ Highlights

- **Real-Time Server Telemetry** — Live CPU, RAM, and disk utilization with circular gauges, sparkline history charts, core count, CPU temperature, and lifecycle-aware auto-polling that pauses automatically in the background.
- **Storage Architecture & S.M.A.R.T. Diagnostics** — View physical drives, mounted volumes, partition trees, bus type (`NVMe`, `SSD`, `HDD`, `USB`), S.M.A.R.T. health status, power-on hours, thermal progress bars with alerts (`<45°C` Normal, `45–54°C` Warm, `≥55°C` High), and tap any drive for a full diagnostic bottom sheet.
- **Docker Container Control** — Search and filter containers/apps (`All`, `Running`, `Stopped`), inspect IDs/images/status, and start, stop (with optional safety confirmation), or restart services with one tap.
- **Docker Compose YAML Viewer & Editor** — Fetch live `docker-compose.yml` stacks from CasaOS v2, view them with line numbers and syntax highlighting, edit in monospace mode with live validation (tab indentation, empty check, `x-casaos:` preservation warning), copy/reload/discard, and confirm before redeploying.
- **Container Logs Terminal** — Monospace dark terminal with line coloring (`INFO`, `WARN`, `ERROR`), live filtering, auto-refresh toggle, auto-scroll, and one-tap copy.
- **Two-Step Real-Server Onboarding** — Enter any HTTP/HTTPS address (auto-strips `#/login` SPA fragments and prepends `http://` when omitted), verify reachability and latency first, then sign in with your standard username and password. No manual API keys required.
- **Multi-Server Profiles** — Save and switch between multiple home-lab, Tailscale, or remote HTTPS servers effortlessly.
- **Zero-Trust Local Security** — Credentials and bearer tokens are encrypted at rest with **Android Keystore (AES-256-GCM)**, stored locally with Room, and excluded from cloud backups (`allowBackup="false"`).
- **Adaptive Material 3 Dark UI** — Purpose-built graphite dark theme designed for handheld phones (`NavigationBar`) and tablets/foldables (`NavigationRail`).
- **Bilingual (EN / PT-BR)** — Ships in **English** by default with full **Brazilian Portuguese (`pt-BR`)** translations and Android 13+ per-app language support.

---

## 📱 Interface Previews

> *Visual previews showcasing the app's dark graphite Material 3 interface across onboarding, telemetry/S.M.A.R.T., and Docker Compose editing.*

| Onboarding (2-Step Login) | Dashboard & S.M.A.R.T. | Docker Compose Editor |
| :---: | :---: | :---: |
| <img src="docs/assets/preview-onboarding.jpg" alt="Onboarding 2-Step Login Preview" width="260" /> | <img src="docs/assets/preview-dashboard.jpg" alt="Dashboard and S.M.A.R.T. Preview" width="260" /> | <img src="docs/assets/preview-compose.jpg" alt="Docker Compose YAML Editor Preview" width="260" /> |
| Address reachability check followed by username & password authentication. | Live CPU, RAM, and disk gauges, sparklines, and drive thermal diagnostics. | Syntax-highlighted YAML viewer/editor with `x-casaos:` preservation hints. |

---

## 🔐 Security & Networking Model

- **Local & VPN First**: HTTP cleartext traffic is enabled specifically so you can connect directly to private LAN IPs (`192.168.x.x`, `10.x.x.x`, `172.16–31.x.x`), `.local` hosts, and **Tailscale** (`100.x.x.x` / `.ts.net`) or **WireGuard** peers.
- **Internet Exposure Recommendation**: Never expose CasaOS/Docker ports directly to the public internet over plain HTTP. Use **Tailscale / WireGuard** or a reverse proxy with **HTTPS**.
- **On-Device Encryption**: Passwords and session tokens are encrypted using a hardware-backed AES-256-GCM key managed by `AndroidKeyStore`. Each secret uses a randomized IV.
- **No Analytics / No Telemetry / No Cloud Backend**: Your server data stays strictly between your phone and your ReCasaOS/CasaOS instance.

---

## 🔌 Supported Server Endpoints

ReCasaOS Client automatically detects compatible **CasaOS v2**, **CasaOS v1**, and custom **Ktor** API routes:

| Feature | Endpoints Tried |
| :--- | :--- |
| Reachability | `GET /` |
| Authentication | `POST /v1/users/login`, `POST /api/auth/login` (Bearer token + Basic fallback) |
| System Metrics | `GET /v1/sys/utilization`, `GET /api/metrics` |
| Disks & S.M.A.R.T. | `GET /v1/disks`, `GET /api/disks` |
| Mounted Volumes | `GET /v1/storage?system=show` (volumes are each disk's `children`; `system=show` includes the system disk), `GET /v2/local_storage/mount` |
| Containers / Apps | `GET /v2/app_management/web/appgrid`, `GET /v2/app_management/compose`, `GET /v1/container`, `GET /v1/apps`, `GET /api/containers` |
| Container Actions | `PUT /v2/app_management/compose/{id}/status`, `PUT /v1/container/{id}/state`, `POST /api/containers/{id}/{action}` |
| Compose YAML | `GET / PUT /v2/app_management/compose/{id}` (`application/yaml`), `GET / PUT /api/compose/{id}` |
| Logs | `GET /v2/app_management/compose/{id}/logs?lines=150`, `GET /v1/container/{id}/logs`, `GET /api/containers/{id}/logs` |

> **Tip**: Some servers require `smartmontools` installed on the host OS for full S.M.A.R.T. health and disk temperature reporting.

---

## 🛠️ Tech Stack & Architecture

Built with clean **MVVM** architecture and modern Android libraries:

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 (Edge-to-Edge, adaptive `WindowSizeClass` layouts)
- **Networking**: Retrofit + OkHttp + Moshi
- **Concurrency**: Kotlin Coroutines & `StateFlow` / `collectAsStateWithLifecycle`
- **Persistence**: Room (encrypted server profiles) + Jetpack DataStore (app preferences)
- **Security**: `AndroidKeyStore` (`AES/GCM/NoPadding`)
- **Typography**: Space Grotesk, Inter, and JetBrains Mono (bundled locally)
- **Localization**: Android resource qualifiers (`values/` English default, `values-pt-rBR/` Brazilian Portuguese) + `locales_config.xml`

---

## 🚀 Building Locally

### Prerequisites
- **JDK 17+** (JDK 21 recommended — matches GitHub Actions)
- **Android Studio** (or Android SDK command-line tools)

### Build APK from CLI
```bash
git clone https://github.com/Miranda3000-CPU/reCasaOs.git
cd reCasaOs
./gradlew testDebugUnitTest assembleDebug
```

The debug APK will be generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### GitHub Actions Build
This repository includes a workflow (`.github/workflows/android-apk.yml`) to run unit tests and build an installable debug APK artifact directly on GitHub Actions via **Actions → Android APK → Run workflow**.

---

## 🌍 Localization

Default language is **English (`en`)**. If your Android device is set to **Portuguese (Brazil)**, the app switches automatically to `pt-BR`. On Android 13+, you can also pick a language specifically for this app under **Settings → Apps → ReCasaOS Client → Language**.

Want to contribute another language? Check [CONTRIBUTING.md](CONTRIBUTING.md)!

---

## 🗺️ Roadmap

- [ ] Network throughput charts (`rx/tx` bytes/sec)
- [ ] Push / local notifications for S.M.A.R.T. alerts & high disk temperatures
- [ ] Docker image updates & pull status indicator
- [ ] In-app language switcher override (for Android < 13)
- [ ] Additional translations (Spanish, French, German)

---

## 🙌 Credits

- **Android Client Developer**: [Jeiel Miranda (@Miranda3000-CPU)](https://github.com/Miranda3000-CPU)
- **Official ReCasaOS Project**: [ReCasaOS/CasaOS](https://github.com/ReCasaOS/CasaOS)
- **Original CasaOS Project**: [IceWhaleTech/CasaOS](https://github.com/IceWhaleTech/CasaOS)

### Disclaimer
**ReCasaOS Client** is an independent, unofficial open-source Android client. It is not officially affiliated with, endorsed by, or maintained by the ReCasaOS maintainers or IceWhaleTech. All product names, trademarks, and server APIs belong to their respective owners.

---

## 📄 License

Distributed under the **MIT License**. See [LICENSE](LICENSE) for details.
