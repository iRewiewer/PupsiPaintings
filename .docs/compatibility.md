# Loader ports and version coverage

## Source layout

The root Gradle build targets Forge 1.20.1. The `fabric/` and `neoforge/` directories are separate Gradle projects for 1.20.1, each invoked with the root wrapper and `-p`. Loader-neutral code and resources live in `src/main/`. The `forge/` directory holds Forge registration and integration, which legacy NeoForge also uses. Profiles under `ports/<minecraft>/<loader>/` select version and loader overrides for the shared source. Use the root wrapper with `-p ports/1.20.2/<loader>` for 1.20.2.

Keep the `pupsipaintings` registry and saved-data IDs, painting item tags, and project file format stable across loaders. The packet contents are shared, and each loader supplies its own connection and transport. Use the same loader and compatible Minecraft version on the client and server in multiplayer.

## Shared JARs verified on Minecraft 1.20 and 1.20.1

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 46.0.14 on 1.20 and 47.4.20 on 1.20.1 | One production JAR opened the editor on both patches. The native checks exercised the keybind, both checkerboard previews, crop scrolling, and two checkboxes. |
| Fabric | Loader 0.16.14 with API 0.83.0+1.20 and 0.92.13+1.20.1 | One production JAR loaded and reached the title screen on both patches. |

Build either shared JAR with `gradlew.bat -p ports/1.20/<loader> build` on Windows or `sh ./gradlew -p ports/1.20/<loader> build` on Linux or macOS with JDK 17. The artifact is `ports/1.20/<loader>/build/libs/pupsipaintings-<loader>-1.20-1.20.1-1.20.jar`.

## Verified on Minecraft 1.20.1

| Loader | Tested version | Evidence |
| --- | --- | --- |
| Forge | 47.4.20 | Release build and eight dedicated development GameTests covering painting creation, placement, image storage and access, inventory consumption, and glow cleanup. |
| Fabric | Loader 0.16.14 with Fabric API 0.92.13 | The production JAR passed a dedicated GameTest with a client login, multipart image upload, inventory delivery, byte-identical download, and persistence. It rejected a mismatched client before the player joined. A development client rendered a 4×3 import and exercised the keybind and inventory preview. |
| Legacy NeoForge | 47.1.106 | The production loader discovered the JAR. Four dedicated development GameTests passed for placement, frames, plaques, split panels, and held edits. A development client imported and rendered a 4×3 canvas. |

## Verified on Minecraft 1.20.2

| Loader | Tested version | Evidence |
| --- | --- | --- |
| Forge | 48.1.0 | Release build and nine dedicated development GameTests, including migration of the exact 1.20.1 PNG. A development client exercised the shortcut, crop and preview scroll, and rendered both previews. |
| Fabric | Loader 0.16.14 with Fabric API 0.91.6+1.20.2 | The production JAR passed client preview, shortcut, and inventory-tooltip checks, plus dedicated-server upload, byte-identical download, and migration from a Forge 1.20.1 save. A mismatched client was rejected before joining. |
| NeoForge | 20.2.93 | Release build and nine dedicated development GameTests, including migration of the exact 1.20.1 PNG. A development client passed the shortcut, scroll, and pixel rendering checks. |

## Shared JARs verified on Minecraft 1.20.3 and 1.20.4

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 49.0.2 on 1.20.3 and 49.2.13 on 1.20.4 | One production JAR passed client preview, shortcut, settings, and scroll checks on both Minecraft patches. Each dedicated development server passed nine GameTests covering placement, storage, registry IDs, glow cleanup, and migration of the exact 1.20.1 PNG. |
| Fabric | Loader 0.16.14 with API 0.91.1+1.20.3 and 0.97.3+1.20.4 | One JAR passed client preview, shortcut, tooltip, settings, and scroll checks on both Minecraft patches. Both dedicated servers rejected clients with missing or incompatible networking, round-tripped the same imported PNG, and recovered the original bytes from a Forge 1.20.1 save. |

Build either shared JAR with `gradlew.bat -p ports/1.20.3/<loader> build` on Windows or `sh ./gradlew -p ports/1.20.3/<loader> build` on Linux or macOS. Find it under `ports/1.20.3/<loader>/build/libs/` as `pupsipaintings-<loader>-1.20.3-1.20.4-1.20.jar`.

## NeoForge builds verified on Minecraft 1.20.3 and 1.20.4

| Minecraft | Tested NeoForge | Build profile |
| --- | --- | --- |
| 1.20.3 | 20.3.8-beta | `ports/1.20.3/neoforge` |
| 1.20.4 | 20.4.253 | `ports/1.20.4/neoforge` |

NeoForge 20.4.253 uses a different transport API. Each release JAR matches its own row. Both development clients passed preview rendering, shortcuts, settings, and scroll checks. Both dedicated GameTest runs passed all nine tests, including byte-for-byte recovery of a painting saved on Forge 1.20.1. Build with the root wrapper and `-p <build profile> build`.

## Java 21 client coverage

| Loader | Minecraft | Tested versions | Evidence |
| --- | --- | --- | --- |
| Forge | 1.20.6 | 50.2.17 | The production JAR loaded and reached the title screen. Forge has no release for Minecraft 1.20.5. |
| Fabric | 1.20.5 and 1.20.6 | Loader 0.16.14 with API 0.97.8+1.20.5 and 0.100.8+1.20.6 | One production JAR reached the editor on both patches. Both passed import rendering, keybinding, tooltip, settings, and scroll checks. The client also recovered the image ID and author from a legacy NBT-format painting stack. |
| NeoForge | 1.20.5 and 1.20.6 | 20.5.21-beta on 1.20.5 and 20.6.144 on 1.20.6 | Both production clients reached the title screen with the same exact JAR loaded. |

Use JDK 21 and build either shared JAR with `gradlew.bat -p ports/1.20.5/<loader> build` on Windows or `sh ./gradlew -p ports/1.20.5/<loader> build` on Linux or macOS.

Forge 1.20.6 uses the Gradle wrapper in `gradle/forge-wrapper/`. Have JDK 21 and JDK 25 available to Gradle. The mod targets Java 21 and Forge's Mavenizer uses Java 25 to prepare the build dependencies. Run `gradle\forge-wrapper\gradlew.bat -p ports/1.20.6/forge build` on Windows or `sh gradle/forge-wrapper/gradlew -p ports/1.20.6/forge build` on Linux or macOS. Find the JAR in `ports/1.20.6/forge/build/libs/`.

## Shared JARs verified on Minecraft 1.21 and 1.21.1

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 51.0.33 on 1.21 and 52.1.22 on 1.21.1 | One production JAR loaded and reached the title screen on both patches. |
| Fabric | Loader 0.16.14 with API 0.102.0+1.21 and 0.116.19+1.21.1 | One production JAR loaded and reached the title screen on both patches. |
| NeoForge | 21.0.167 on 1.21 and 21.1.268 on 1.21.1 | One production JAR loaded and reached the title screen on both patches. |

Build Fabric and NeoForge with JDK 21 using `gradlew.bat -p ports/1.21/<loader> build` on Windows or `sh ./gradlew -p ports/1.21/<loader> build` on Linux or macOS. Forge uses `gradle\forge-wrapper\gradlew.bat -p ports/1.21/forge build` or `sh gradle/forge-wrapper/gradlew -p ports/1.21/forge build`, with JDK 21 and JDK 25 available to Gradle.

## Shared JARs verified on Minecraft 1.21.2 through 1.21.4

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 53.1.16 on 1.21.3 and 54.1.22 on 1.21.4 | One production JAR loaded and reached the title screen on both patches. Forge has no release for Minecraft 1.21.2. |
| Fabric | Loader 0.16.14 with API 0.106.1+1.21.2, 0.114.1+1.21.3, and 0.119.4+1.21.4 | One production JAR loaded and reached the title screen on all three patches. |
| NeoForge | 21.2.1-beta on 1.21.2, 21.3.100 on 1.21.3, and 21.4.161 on 1.21.4 | One production JAR loaded and reached the title screen on all three patches. |

Build the Fabric and NeoForge JARs with JDK 21 using `gradlew.bat -p ports/1.21.2/<loader> build` on Windows or `sh ./gradlew -p ports/1.21.2/<loader> build` on Linux or macOS.

Build the Forge JAR with `gradle\forge-wrapper\gradlew.bat -p ports/1.21.3/forge build` or `sh gradle/forge-wrapper/gradlew -p ports/1.21.3/forge build`, with JDK 21 and JDK 25 available to Gradle.

## Minecraft 1.21.5

| Loader | Tested version | Evidence |
| --- | --- | --- |
| Forge | 55.1.18 | The production JAR loaded and reached the title screen. |
| Fabric | Loader 0.16.14 with API 0.128.2+1.21.5 | The production JAR loaded and reached the title screen. |
| NeoForge | 21.5.101 | The production JAR loaded and reached the title screen. |

A separate check using Minecraft 1.21.5 save classes recovered the original PNG byte-for-byte, decoded legacy nested painting items, and preserved the stored title, author, offset, and painting ID. The painting editor and dedicated server were outside the startup checks for this release.

Build NeoForge with JDK 21 and the root wrapper using `-p ports/1.21.5/neoforge build`. Use the wrapper under `gradle/fabric-1.10-wrapper/` with JDK 21 and `-p ports/1.21.5/fabric build` for Fabric. Build Forge with the wrapper under `gradle/forge-wrapper/` using `-p ports/1.21.5/forge build`, with JDK 21 and JDK 25 available to Gradle.

## Shared JARs verified on Minecraft 1.21.6 through 1.21.8

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 56.0.9 on 1.21.6, 57.0.3 on 1.21.7, and 58.1.26 on 1.21.8 | One production JAR loaded and reached the title screen on all three patches. |
| Fabric | Loader 0.16.14 with API 0.128.2+1.21.6, 0.129.0+1.21.7, and 0.136.1+1.21.8 | One production JAR loaded and reached the title screen on all three patches. |
| NeoForge | 21.6.20-beta on 1.21.6, 21.7.25-beta on 1.21.7, and 21.8.57 on 1.21.8 | One production JAR loaded and reached the title screen on all three patches. |

Build with `-p ports/1.21.6/<loader> build`. Use JDK 21 with the root wrapper for NeoForge and the wrapper under `gradle/fabric-1.10-wrapper/` for Fabric. For Forge, make JDK 21 and JDK 25 available and use the wrapper under `gradle/forge-wrapper/`.

## Shared JARs verified on Minecraft 1.21.9 and 1.21.10

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 59.0.5 on 1.21.9 and 60.1.18 on 1.21.10 | One production JAR loaded and reached the title screen on both patches. |
| Fabric | Loader 0.17.3 with API 0.134.1+1.21.9 and 0.138.4+1.21.10 | One production JAR loaded and reached the title screen on both patches. |
| NeoForge | 21.9.16-beta on 1.21.9 and 21.10.64 on 1.21.10 | One production JAR loaded and reached the title screen on both patches. |

Build with `-p ports/1.21.9/<loader> build`. Use JDK 21 with the root wrapper for NeoForge. Fabric and Forge use the Gradle 9.3.1 wrapper under `gradle/forge-wrapper/`. Forge also needs JDK 25 available to Gradle.

## Minecraft 1.21.11

| Loader | Tested version | Evidence |
| --- | --- | --- |
| Forge | 61.2.6 | The production JAR loaded and reached the title screen. |
| Fabric | Loader 0.18.6 with API 0.141.7+1.21.11 | The production JAR loaded and reached the title screen. |
| NeoForge | 21.11.48 | The production JAR loaded and reached the title screen. |

Use the Gradle 9.3.1 wrapper under `gradle/forge-wrapper/` with `-p ports/1.21.11/<loader> build`. Use JDK 21, with JDK 25 also available to Gradle for Forge.

## Shared JARs verified on Minecraft 26.1 through 26.1.2

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 62.0.9 on 26.1, 63.0.2 on 26.1.1, and 64.1.8 on 26.1.2 | One production JAR loaded and reached the title screen on all three patches. |
| Fabric | Loader 0.20.1 with API 0.145.1+26.1, 0.145.4+26.1.1, and 0.155.5+26.1.2 | One production JAR loaded and reached the title screen on all three patches. |
| NeoForge | 26.1.0.19-beta on 26.1, 26.1.1.15-beta on 26.1.1, and 26.1.2.130 on 26.1.2 | One production JAR loaded and reached the title screen on all three patches. |

Build with JDK 25 and the Gradle 9.3.1 wrapper under `gradle/forge-wrapper/`, using `-p ports/26.1/<loader> build`. A separate check with Minecraft 26.1 save classes reopened a legacy painting byte-for-byte, preserved the original save file, and reopened the new namespaced file.

## Minecraft 26.2

| Loader | Tested version | Evidence |
| --- | --- | --- |
| Forge | 65.1.10 | The production JAR loaded and reached the title screen. |
| Fabric | Loader 0.20.1 with API 0.161.2+26.2 | The production JAR loaded and reached the title screen. |
| NeoForge | 26.2.0.95 | The production JAR loaded and reached the title screen. |

Build with JDK 25 and `-p ports/26.2/<loader> build`. Use the wrapper under `gradle/gradle-9.5-wrapper/` for Forge, `gradle/gradle-9.8-wrapper/` for Fabric, and `gradle/forge-wrapper/` for NeoForge.

## Minecraft 26.3

| Loader | Tested version | Evidence |
| --- | --- | --- |
| Forge | 66.1.13 | The production JAR loaded and reached the title screen. |
| Fabric | Loader 0.20.1 with API 0.170.0+26.3 | The production JAR loaded and reached the title screen. |
| NeoForge | 26.3.0.119 | The production JAR loaded and reached the title screen. |

Build with JDK 25 and `-p ports/26.3/<loader> build`. Use the wrapper under `gradle/gradle-9.7-wrapper/` for Forge, `gradle/gradle-9.8-wrapper/` for Fabric, and `gradle/forge-wrapper/` for NeoForge.

## Shared JARs verified on Minecraft 26.4 and 26.4.1

| Loader | Tested versions | Evidence |
| --- | --- | --- |
| Forge | 67.0.8 on 26.4 and 68.0.2 on 26.4.1 | One production JAR loaded and reached the title screen on both patches. |
| Fabric | Loader 0.20.1 with API 0.169.4+26.4 and 0.170.1+26.4.1 | One production JAR loaded and reached the title screen on both patches. |
| NeoForge | 26.4.0.34-beta on 26.4 and 26.4.1.5-beta on 26.4.1 | One production JAR loaded and reached the title screen on both patches. |

Build with JDK 25 and `-p ports/26.4/<loader> build`. Use the wrapper under `gradle/gradle-9.7-wrapper/` for Forge, `gradle/gradle-9.8-wrapper/` for Fabric, and `gradle/forge-wrapper/` for NeoForge. All three source profiles rebuilt the startup-verified JARs byte-for-byte.

## Minecraft API boundaries

Work through the groups below from the oldest usable Minecraft version for each loader. Forge artifacts start at 1.20.6 and 1.21.3 in the groups containing 1.20.5 and 1.21.2 respectively. NeoForge support starts at 1.20.1.

| Minecraft | Compatibility boundary |
| --- | --- |
| 1.20–1.20.1 | Legacy loader and API baseline |
| 1.20.2 | Saved data, input, and networking |
| 1.20.3–1.20.4 | Checkbox construction and a NeoForge networking split at 1.20.4 |
| 1.20.5–1.20.6 | Item components, saving, and payloads |
| 1.21–1.21.1 | Vertex rendering |
| 1.21.2–1.21.4 | Entity render states, item models, and texture registration |
| 1.21.5 | NBT getters and baked block models |
| 1.21.6–1.21.8 | GUI rendering and save hooks |
| 1.21.9–1.21.10 | Queued world rendering, input events, and entity data serializers |
| 1.21.11 | Render types, atlas locations, and resource identifiers |
| 26.1–26.1.2 | Java 25, editor rendering, and saved-data locations |
| 26.2 | Screen access |
| 26.3 | SDL input |
| 26.4–26.4.1 | Texture uploads and handles |

For each shared JAR, check that the identical artifact reaches the title screen on every advertised game version and loader. Use an isolated profile for each launch and add focused checks when Minecraft changes the relevant rendering or save API. Record gameplay and dedicated-server results separately when available.
