# Tailscale Android module

This directory is based on the open-source Tailscale Android client:

- Upstream: https://github.com/tailscale/tailscale-android
- Version string: `1.107.0-md3e` (see `build.gradle`, `TS_VERSION_NAME`)
- License: BSD-3-Clause, full text in `LICENSE`

## Modifications

The module has been modified for integration into WarmLight, including build
configuration, dependency/Compose versions, and WarmLight-specific UI and
integration changes. The complete modified source is this directory.

The prebuilt `libs/libtailscale.aar` is a binary artifact from the Tailscale
Android project for the version above. Corresponding upstream source is
available at https://github.com/tailscale/tailscale-android and
https://github.com/tailscale/tailscale.

## Trademark

"Tailscale" is a trademark of Tailscale Inc. This project only integrates the
open-source Tailscale client. It is not affiliated with, endorsed by, or
sponsored by Tailscale Inc. Do not present WarmLight as an official Tailscale
product.
