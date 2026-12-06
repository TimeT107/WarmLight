# Third-party notices

WarmLight is a fork of Moonlight Android and includes or bundles the following
third-party software. Copyright and license notices are retained below and in
the referenced files.

## Application and streaming stack

| Component | Version / source | License | Notes |
| --- | --- | --- | --- |
| Moonlight Android | https://github.com/moonlight-stream/moonlight-android | GPL-3.0 | Upstream project this app is based on. Full text: `LICENSE.txt`. |
| moonlight-common-c | https://github.com/moonlight-stream/moonlight-common-c | GPL-3.0 | Vendored under `app/src/main/jni/moonlight-core/moonlight-common-c`. |
| Sunshine (Windows installer) | v2026.914.233613, https://github.com/LizardByte/Sunshine | GPL-3.0 | Unmodified official installer bundled at `app/src/main/assets/pc/Sunshine-Windows-AMD64-installer.msi`. Corresponding source is available at the upstream repository/tag. |
| Tailscale Android | v1.107.0-md3e, https://github.com/tailscale/tailscale-android | BSD-3-Clause | Modified for WarmLight integration; full modified source is in `tailscale/`. Includes the prebuilt `tailscale/libs/libtailscale.aar`. Full text: `tailscale/LICENSE`; modification notice: `tailscale/NOTICE.md`. |
| Tailscale for Windows (installer) | v1.106.3 (file name `tailscale-setup-latest.exe`), https://tailscale.com/download/windows | BSD-3-Clause | Unmodified official installer bundled at `app/src/main/assets/pc/tailscale-setup-latest.exe`. Source: https://github.com/tailscale/tailscale. |
| OpenSSL | https://www.openssl.org/ | Apache-2.0 | Prebuilt static libraries under `app/src/main/jni/moonlight-core/openssl`. Full text: `licenses/Apache-2.0.txt`. |
| Opus | https://opus-codec.org/ | BSD-3-Clause | Audio codec used by moonlight-common-c. Full text: `licenses/Opus-BSD-3-Clause.txt`. |

## Android libraries

| Component | License |
| --- | --- |
| AndroidX / Jetpack Compose / Material 3 | Apache-2.0 |
| Kotlin standard library and coroutines | Apache-2.0 |
| OkHttp | Apache-2.0 |
| jmdns | Apache-2.0 |
| Bouncy Castle (bcprov, bcpkix) | MIT-style Bouncy Castle License |
| jcifs-ng | LGPL-2.1 |
| JCodec | BSD-2-Clause |
| SLF4J | MIT |
| ShieldControllerExtensions | See upstream: https://github.com/cgutman/ShieldControllerExtensions |
| DotGothic16 font | SIL Open Font License 1.1 |

## Trademark assets in the Tailscale module

The Tailscale module includes an upstream Mullvad logo drawable used to identify
Mullvad exit nodes. "Mullvad" and its logo are trademarks of Mullvad VPN AB;
the asset is used descriptively and does not imply endorsement.

Apache-2.0 full text: `licenses/Apache-2.0.txt`.
GPL-3.0 full text: `LICENSE.txt`.

## Notes on redistribution

- WarmLight is licensed under GPL-3.0. If you distribute APKs built from this
  repository, you must also make the corresponding source code available.
- The Sunshine and Tailscale installers are redistributed unmodified. Their
  licenses and source locations are listed above. They are provided without
  warranty; check the upstream projects for security updates.
- Moonlight and Sunshine are trademarks of their respective owners. This
  project is not affiliated with or endorsed by the Moonlight or Sunshine
  teams. Tailscale is a trademark of Tailscale Inc.; this project only
  integrates their open-source client and is not endorsed by Tailscale.
