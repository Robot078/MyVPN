# Third-party notices — YCR VPN

## mihomo

- Project: MetaCubeX/mihomo
- Version bundled: v1.19.34
- License: GNU General Public License v3.0
- Source: https://github.com/MetaCubeX/mihomo
- Bundled artifacts:
  - desktop `mihomo-darwin-arm64`, `mihomo-windows-amd64-compatible`: official release binaries (byte-identical to the GitHub release assets of v1.19.34).
  - Android `arm64-v8a/libmihomo.so`: built locally from the official v1.19.34 source with the CMFA build tags, so the core can attach to the VpnService TUN fd itself (no tun2socks):
    ```
    CGO_ENABLED=0 GOOS=android GOARCH=arm64 go build -tags "with_gvisor cmfa" \
        -trimpath -ldflags "-s -w -X github.com/metacubex/mihomo/constant.Version=v1.19.34" .
    ```

## GeoIP data

- `geoip.metadb` is generated from MaxMind GeoLite2 data (via mihomo's geoip tooling).
- GeoLite2 data is subject to the MaxMind GeoLite2 End User License Agreement and requires attribution:
  https://www.maxmind.com/en/geolite2/eula

## Material Symbols

- Google Material Symbols (Private Connectivity icon, UI icons)
- License: Apache License 2.0
- Source: https://github.com/google/material-design-icons

## JNA

- Coordinate: `net.java.dev.jna:jna:5.19.1`
- License: Apache License 2.0 / LGPL 2.1 (dual)
- Source: https://github.com/java-native-access/jna
- Used for the Windows WinINet system-proxy implementation.

## Implementation reference

- Windows system-proxy behavior mirrors clash-verge-rev/sysproxy-rs (`src/windows.rs`):
  https://github.com/clash-verge-rev/sysproxy-rs
