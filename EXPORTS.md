# DecoSwap exports and compatibility

Current build: **1.0.0**.

## Choose a runtime JAR

Install one JAR for your server's Paper family. Replace the previous DecoSwap JAR and restart the server.

| Paper family | Runtime file | Minimum server Java | Declared API |
|---|---|---:|---|
| 1.21.4–1.21.11 | `DecoSwap-1.0.0-paper-1.21.4-1.21.11.jar` | 21 | 1.21.4 |
| 26.1.x | `DecoSwap-1.0.0-paper-26.1.x.jar` | 25 | 26.1 |
| 26.2.x | `DecoSwap-1.0.0-paper-26.2.x.jar` | 25 | 26.2 |
| 26.3.x | `DecoSwap-1.0.0-paper-26.3.x.jar` | 25 | 26.3 |
| 26.4.x (26.4 / 26.4.1) | `DecoSwap-1.0.0-paper-26.4.x.jar` | 25 | 26.4 |

Paper documents [Java 21 for 1.20–1.21.11 and Java 25 for 26.1+](https://docs.papermc.io/paper/getting-started/). New Paper API artifacts use the [version/build/channel dependency format](https://docs.papermc.io/paper/dev/project-setup/). The export task compiles each 26.x family separately against its pinned API; the files are not just renamed copies.

The 1.21 export is compiled against its oldest supported API and its actual compiled classes are checked on every listed 1.21 API. Runtime metadata also checks that the chosen export matches the server family before loading persistent plugin data.

## Generate the complete export

From the project root on Windows:

```powershell
.\gradlew.bat exportRelease
```

On Linux/macOS:

```sh
bash gradlew exportRelease
```

The current build machine uses installed JDK 21 and JDK 26 toolchains. Modern builds use `--release 25`, so the resulting 26.x plugin classes require Java 25, not Java 26. Configure local JDK discovery/installation paths in `gradle.properties` as necessary on another build machine. No JDK is bundled in the plugin.

Useful tasks:

| Task | Purpose |
|---|---|
| `build` | Compile all five runtime variants and run the complete verification matrix |
| `compilePaperMatrix` | Compile shared plugin sources against every configured API |
| `checkPaperMatrix` | Run compilation, binary linkage, and regression checks for every matrix lane |
| `exportRelease` | Complete verification and create the organized release folder and ZIP |
| `sourceDistribution` | Package complete sources, tests, wrapper/build files, documentation, and license |

## Output layout

```text
build/exports/DecoSwap-1.0.0/
  paper-1.21.4-1.21.11/
    DecoSwap-1.0.0-paper-1.21.4-1.21.11.jar
  paper-26.1.x/
    DecoSwap-1.0.0-paper-26.1.x.jar
  paper-26.2.x/
    DecoSwap-1.0.0-paper-26.2.x.jar
  paper-26.3.x/
    DecoSwap-1.0.0-paper-26.3.x.jar
  paper-26.4.x/
    DecoSwap-1.0.0-paper-26.4.x.jar
  sources/
    DecoSwap-1.0.0-sources.jar
    DecoSwap-1.0.0-source.zip
  LICENSE
  CHANGELOG.md
  CHANGELOG_DISCORD_EN.txt
  EXPORTS.md
  README.txt
  compatibility-report.json
  SHA256SUMS.txt

build/distributions/DecoSwap-1.0.0-paper-exports.zip
```

Runtime JARs are also available individually in `build/libs`. The source JAR and source ZIP are development artifacts.

Every runtime export includes its generated `decoswap-build.properties`, a family-specific `plugin.yml`, and the exact license at `META-INF/LICENSE`. The manifest records the plugin version, API dependency, Minecraft family, Java target, and license.

`SHA256SUMS.txt` covers every other file inside the organized export folder. The package report identifies the checked APIs and successful case counts. Export preparation rejects reports with failures, errors, or skipped cases.

## Verification matrix

| API lane | Dependency |
|---|---|
| Paper 1.21.4 | `1.21.4-R0.1-SNAPSHOT` |
| Paper 1.21.5 | `1.21.5-R0.1-SNAPSHOT` |
| Paper 1.21.6 | `1.21.6-R0.1-SNAPSHOT` |
| Paper 1.21.7 | `1.21.7-R0.1-SNAPSHOT` |
| Paper 1.21.8 | `1.21.8-R0.1-SNAPSHOT` |
| Paper 1.21.9 | `1.21.9-R0.1-SNAPSHOT` |
| Paper 1.21.10 | `1.21.10-R0.1-SNAPSHOT` |
| Paper 1.21.11 | `1.21.11-R0.1-SNAPSHOT` |
| Paper 26.1.1 | `26.1.1.build.29-alpha` |
| Paper 26.1.2 | `26.1.2.build.74-stable` |
| Paper 26.2 | `26.2.build.135-stable` |
| Paper 26.3 | `26.3.build.223-stable` |
| Paper 26.4 | `26.4.build.71-alpha` |
| Paper 26.4.1 | `26.4.1.build.85-alpha` |

The 26.1 export is built against the stable 26.1.2 API. The older published 26.1.1 alpha API is an additional compatibility lane; it is not the API used to build the production export.

Each lane runs the same behavior regressions plus version/export matching and compiled API-reference checks. The 1.21 lanes execute the actual baseline-compiled plugin classes against the selected API. Modern lanes execute the separately compiled family classes; the 26.1.1 lane also checks the exported 26.1 classes against that older API. The 26.4.x export is compiled against 26.4 and those same exported classes are checked against 26.4.1. Binary checks inspect constructors, methods, fields, method handles, and class/interface identity in Bukkit/Paper/Adventure/JOML references.

The test suite uses mocked world/entity APIs and real temporary codec/repository/journal files. It does not start a live Paper process. Run the manual matrix on the exact server build and installed editor/plugin combination before treating that combination as live-validated.

The `.x` labels identify supported families and are enforced by version matching. Future patch releases still need validation against their published APIs and implementations. The generated report records the versions actually checked.

## Existing data

The export split does not introduce a new DecoSwap template/snapshot schema. Templates, groups, language settings, active deployments, and recovery files remain in the same plugin data folder.

Paper-native entity snapshots, item bytes, PDC, and block types can still depend on Minecraft data versions. This build matrix does not make newer Minecraft world or item data safe to downgrade to an older server.

## License

The runtime and sources use [PolyForm Noncommercial License 1.0.0](LICENSE). Noncommercial modification and redistribution are permitted under its terms and required notices. Commercial purposes outside its grants need separate authorization. This is source-available software, not OSI open source.
