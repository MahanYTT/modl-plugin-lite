# modl-plugin-lite (Modl v3.0.0-rc.1)

Lightweight Minecraft plugin build of [modl](https://github.com/modl-gg/modl) `v3.0.0-rc.1` (AGPL-3.0) stripped of the embedded backend server (`:backend`), engineered for remote self-hosted deployments such as [modl-go](https://github.com/MahanYTT/modl-go).

## What's Included on Top of Upstream Modl v3.0.0-rc.1

- **Zero Embedded Backend Bloat:** Remote/proxy Minecraft plugin modules only (`Paper`, `Spigot`, `Folia`, `Velocity`, `BungeeCord`) with all upstream verification gates intact (`ErrorProne`, `NullAway`, `verifyLocaleParity`, `verifyDistribution`, `verifyPluginJarSize`, `verifyPlatformLinkage`).
- **2-Part `/report` GUI:** Clean 3-row dark-bordered landing menu separating **Chat Report** and **Game Report**, auto-centered localized category screens, replay capture integration, and full compatibility with custom `report_gui.yml` layouts.
- **Improved Tab Completion:** Typed-prefix filtering with `.Bedrock` (Floodgate/Geyser) prefix stripping, substring fallback, and full v3 vanish hiding.
- **Seamless Self-Hosted Migration:** Legacy `boot.yml` files with an explicit `api-url` automatically migrate to `connection.yml` (`mode: remote`, `remote.url`, `remote.api-key`) without losing remote credentials.
- **Hot-Path Server & HTTP Optimizations:**
  - HTTP `Accept-Encoding: gzip`, response decompression, pre-sized buffers, `System.nanoTime()` timing, and Keep-Alive socket reuse (preserving v3's strict redirect refusal so `X-API-Key` is never leaked).
  - Bounded `ArrayDeque` chat & command log buffers (`10,000` cap) preserving v3 credential redaction and log policy.
  - Lock-free fast-path guards in `FreezeCore` / `FreezeHandler` and `StaffModeCore` / `StaffModeHandler` while keeping v3's crash-safe disk-backed staff inventory custody intact.

## Building & Testing

Requires JDK 21:

```bash
./gradlew :minecraft:api:test :minecraft:core:test :minecraft:server-features:test \
          :minecraft:platforms:spigot:test :minecraft:platforms:spigot-sv:test \
          :minecraft:platforms:velocity:test :minecraft:core:verifyLocaleParity \
          :minecraft:distribution:shadowJar
```

The shaded universal plugin JAR is written to `minecraft/distribution/build/libs/modl-3.0.0-rc.1.jar`.

## License

Licensed under the GNU Affero General Public License v3.0 (`AGPL-3.0`). See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Based on [modl.gg](https://modl.gg) (`modl-gg/modl`).
