# Compatibility

DecoSwap 1.0.0 provides five Paper-family runtime exports.

| Paper family | Minimum server Java | Compile API |
|---|---:|---|
| 1.21.4–1.21.11 | 21 | 1.21.4 baseline |
| 26.1.x | 25 | 26.1.2 build 74 stable |
| 26.2.x | 25 | 26.2 build 135 stable |
| 26.3.x | 25 | 26.3 build 223 stable |
| 26.4.x | 25 | 26.4 build 71 alpha; also checked on 26.4.1 build 85 alpha |

The 1.21 artifact uses Java 21 bytecode. Each 26.x artifact is compiled separately against its own API with Java 25 bytecode. Select one matching JAR from the organized export folder; [EXPORTS.md](EXPORTS.md) lists filenames, task commands, API pins, and package contents. Paper documents its [server Java requirements](https://docs.papermc.io/paper/getting-started/).

Capability reporting is exposed through `/ds version`. The version matcher accepts only 1.21 patches 4–11 and the requested 26.1/26.2/26.3/26.4 families. Generated build metadata identifies the chosen export; a mismatch stops plugin startup before persistent data is read or changed.

The automated matrix covers 14 API dependencies: every 1.21.4–1.21.11 line, 26.1.1, 26.1.2, 26.2, 26.3, 26.4, and 26.4.1. The 26.4.x export uses the 26.4 API and the same compiled classes are checked against 26.4.1. The older published 26.1.1 alpha API is an extra compatibility check; the 26.1 production export uses the stable 26.1.2 dependency. Tests check compilation, actual compiled API references, and behavior with mocked Paper objects and real temporary codec/journal files. They do not start a live Paper server.

Live server/client/editor certification requires [MANUAL_TESTING.md](MANUAL_TESTING.md) on the exact installed builds. Future patches in an `.x` family still need their published APIs and implementation checked. The export's `compatibility-report.json` records the versions actually verified.

The code avoids direct NMS imports and optional plugin class linkage. Namespaced registries, semantic serializers, and exact Paper snapshot fallbacks reduce coupling. Native snapshot strings, ItemStack/PDC data, registry contents, and concrete block-state classes can still vary by Minecraft version; this does not enable downgrading newer world/item data safely.

EasyArmorStands is a soft dependency. Runtime detection checks whether a plugin named `EasyArmorStands` is enabled; it does not enforce a specific editor version or link to its classes. DecoSwap targets eligible small/zero-hitbox displays and marker armor stands at their origin/pivot. Exact snapshots plus semantic serializers retain supported poses, equipment, transformations, content, living effects, positions, PDC, and tags. DecoSwap identifies its own marked selector, preserving unrelated editor interactions. Each actual server/editor combination still needs validation.

Known temporary TRPServerEdition and StrobeLights effects are excluded using their exact PDC markers. They cannot enter selection/capture, stand in for saved entities, trigger ordinary entity change scans, or be removed by packing. Ordinary eligible displays and editor handles remain selectable; neither lighting plugin is required.

WorldEdit, FAWE, ProtocolLib, WorldGuard, and schematic plugins are neither required nor integrated. There is no declared Folia support or plain-Spigot certification. Protection-specific hooks are outside this release.
