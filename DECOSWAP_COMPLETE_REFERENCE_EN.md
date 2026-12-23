# DecoSwap Complete Product and Technical Reference

Version covered: **0.1.17**. Reference date: **25 October 2026**.

DecoSwap captures selected Minecraft blocks and entities as reusable Decorations, organizes Decorations into Groups, and places them through recorded Deployments that can restore the previous block state. Its editing tools support exact object selection, additive region selection, optional Anchors, private visual outlines, and inspection of changes and incomplete operations.

This reference contains product descriptions, administrator instructions, implementation details, design rationale, commands, permissions, configuration, storage formats, extension interfaces, compatibility boundaries, tests, and a context handoff for ChatGPT. The behavior described is the current repository implementation of 0.1.17. The compatibility and limitations sections qualify the descriptions wherever behavior depends on Paper, external plugins, or the type of saved object.

## Contents

1. [Plugin identity](#1-plugin-identity)
2. [Ready to use descriptions](#2-ready-to-use-descriptions)
3. [Core concepts and data model](#3-core-concepts-and-data-model)
4. [Design decisions and their reasons](#4-design-decisions-and-their-reasons)
5. [Requirements and installation](#5-requirements-and-installation)
6. [Selection and wand controls](#6-selection-and-wand-controls)
7. [Anchors coordinates and rotations](#7-anchors-coordinates-and-rotations)
8. [Saving editing packing and deleting](#8-saving-editing-packing-and-deleting)
9. [Deployment and restoration](#9-deployment-and-restoration)
10. [Ownership visibility and recovery](#10-ownership-visibility-and-recovery)
11. [Groups](#11-groups)
12. [Change detection](#12-change-detection)
13. [Block serialization](#13-block-serialization)
14. [Entity serialization](#14-entity-serialization)
15. [Editor visuals and feedback](#15-editor-visuals-and-feedback)
16. [Graphical interface and guide book](#16-graphical-interface-and-guide-book)
17. [Complete command reference](#17-complete-command-reference)
18. [Complete permission reference](#18-complete-permission-reference)
19. [Complete configuration reference](#19-complete-configuration-reference)
20. [Languages messages and resource updates](#20-languages-messages-and-resource-updates)
21. [Files storage and binary formats](#21-files-storage-and-binary-formats)
22. [Architecture lifecycle threading and performance](#22-architecture-lifecycle-threading-and-performance)
23. [Developer API and events](#23-developer-api-and-events)
24. [Compatibility and optional plugins](#24-compatibility-and-optional-plugins)
25. [Automated tests and server validation](#25-automated-tests-and-server-validation)
26. [Troubleshooting and operational examples](#26-troubleshooting-and-operational-examples)
27. [Current limitations and implementation details](#27-current-limitations-and-implementation-details)
28. [Corrections represented in the current implementation](#28-corrections-represented-in-the-current-implementation)
29. [ChatGPT handoff instructions](#29-chatgpt-handoff-instructions)
30. [Source inventory and related documentation](#30-source-inventory-and-related-documentation)

The appendices reproduce the bundled configuration and English language resource so their exact names and messages travel with this reference.

- [Appendix A Bundled configuration](#appendix-a-bundled-configuration)
- [Appendix B Bundled English messages](#appendix-b-bundled-english-messages)
- [Appendix C Automated test case inventory](#appendix-c-automated-test-case-inventory)
- [Appendix D Repository license text](#appendix-d-repository-license-text)

## 1 Plugin identity

| Item | Current value |
|---|---|
| Product name | DecoSwap |
| Author | MrDinoCarlos, also identified as Mr.Dino in configuration comments |
| Plugin version | 0.1.17 |
| Java package | `es.mrdino.decoswap` |
| Main plugin class | `es.mrdino.decoswap.DecoSwapPlugin` |
| Gradle group | `es.mrdino` |
| Main command | `/decoswap` |
| Main command alias | `/ds` |
| Compile APIs | Paper 1.21.4 baseline plus separate pinned 26.1/26.2/26.3 family builds; see `EXPORTS.md` |
| Declared API version | `1.21.4` |
| Java bytecode targets | Java 21 for Paper 1.21.4–1.21.11; Java 25 for Paper 26.x |
| Build system | Gradle Kotlin DSL; wrapper distribution 9.6.0 |
| Binary format version | 1 |
| Decoration schema version | 1 |
| Bundled configuration version | 2 |
| Mandatory plugin dependencies | None |
| Declared soft dependency | EasyArmorStands |
| Bundled languages | English `en_US` and Spanish `es_ES` |
| Runtime artifacts | Four family-qualified JARs; organized package in `build/exports/DecoSwap-0.1.17` |
| Source artifact | `build/libs/DecoSwap-0.1.17-sources.jar` |
| Repository license declaration | PolyForm Noncommercial License 1.0.0; source-available with a noncommercial permission; see `LICENSE` for the governing text |

Project links configured in the repository are [the author website](https://mrdino.es/), [the author GitHub profile](https://github.com/MrDinoCarlos), [the DecoSwap repository](https://github.com/MrDinoCarlos/DecoSwap), and [the project wiki](https://github.com/MrDinoCarlos/DecoSwap/wiki).

The license file identifies the copyright owner as follows:

```text
Required Notice: Copyright 2026 MrDinoCarlos (https://github.com/MrDinoCarlos/DecoSwap)
```

From the 0.1.16 distribution, the project uses PolyForm Noncommercial License 1.0.0. It permits using, studying, building, modifying, and redistributing the original Software and derived works for permitted noncommercial purposes. Redistributions must include the license terms or their URL and the required notices. The general noncommercial permission does not authorize commercial modification or redistribution; a separate permission from the rights holder is needed for purposes not granted by the license. The actual terms also define specific permissions for nonprofit and public organizations; do not replace those provisions with a different private definition of "noncommercial". The official license text is available from [PolyForm Project](https://polyformproject.org/licenses/noncommercial/1.0.0).

Both the runtime and sources JARs include the exact license at `META-INF/LICENSE`, with its name and path recorded in their manifests. Earlier copies retain their applicable terms. The license expressly preserves fair-use rights and defines its patent, notice, violation, and liability provisions. Third-party materials retain their own applicable terms. This is source-available licensing, not OSI open-source licensing: the [Open Source Definition](https://opensource.org/osd) requires permission for modifications, redistribution, and commercial fields of endeavor. This change does not alter repository visibility.

The version number identifies this implementation. It does not establish a public release date, a download price, or certification on every server version mentioned in the intended compatibility range.

## 2 Ready to use descriptions

### Very short description

Save, organize, place, and restore Minecraft decorations made from exact blocks and entities.

### Short description

DecoSwap is a Paper plugin for reusable Minecraft decorations. Select blocks, armor stands, displays, and other entities with a wand, save them as Decorations, and organize them into Groups. Place models at their saved location or elsewhere with quarter-turn rotation, then restore the block state recorded before placement. Private outlines, additive region selection, change reports, a management GUI, English and Spanish messages, and transaction recovery support the editing workflow.

### Long description

DecoSwap helps server administrators manage decorations that combine ordinary blocks with Minecraft entities. A festive tree, an armor stand display, a collection of custom heads, a lobby ornament, or an event installation can become a reusable Decoration containing the exact selected objects.

The selection wand provides three modes. OBJECT toggles individual blocks and entities. REGION defines a cuboid and adds its contents to the same exact selection. ANCHOR sets an optional reference position and facing. Switching modes preserves the selection: administrators can select a region, move to OBJECT mode, add objects outside the region, and remove individual objects without losing the rest. Private Display Entity outlines show selected objects, the current target, region bounds, and detected changes.

Saving creates or updates a template while leaving the selected objects in the world. Packing saves first and then removes the relevant objects. Placement creates a separate Deployment: DecoSwap records the current blocks at the coordinates it will modify, saves a compressed rollback snapshot and transaction journal, and applies the decoration in batches. Restoration removes tracked deployed entities and restores the recorded blocks. Changed blocks are checked before restoration, with configurable conflict policies and a permission-controlled force option.

Decorations can be placed at their saved home position or at a player's position, with rotations of 0, 90, 180, or 270 degrees. Groups collect multiple Decorations for coordinated placement and removal. Group operations account for members already visible or hidden, and failed deployments retain information needed for recovery.

The plugin includes paginated menus, customizable Group head icons, a localized written-book guide, automatic reports for monitored edits, manual change scans, readable inspection commands, and recovery commands that accept names or unique deployment ID prefixes. Supported entity serializers preserve common state and specialized properties for armor stands, displays, hanging entities, living entities, and vehicles. Paper entity snapshots complement this semantic data where available.

DecoSwap requires no WorldEdit, FAWE, ProtocolLib, resource pack, or custom item plugin. EasyArmorStands is optional, and known temporary lighting effects from TRPServerEdition and StrobeLights are excluded from decoration workflows. Separate exports target Paper 1.21.4–1.21.11 with Java 21 and Paper 26.1.x, 26.2.x, and 26.3.x with Java 25. Compilation, binary API linkage, and automated fixtures are checked against the published API matrix; live server/client/editor validation remains separate. State preservation depends on the serializers available for each object type, as detailed below.

### Main feature inventory

- Exact block coordinates and entity UUID selections, including mixed selections.
- OBJECT, REGION, and ANCHOR wand modes; commands and Sneak plus swap hand controls.
- Additive region imports, category filters, removal by type, block inversion, cancellation, and selection undo.
- Region retention across mode changes and preservation of individual edits after import.
- Targeting assistance for marker armor stands and entities with tiny or absent normal interaction boxes.
- Optional Anchors, saved home positions, relative coordinates, and quarter-turn placement.
- Save, update, explicit edit, pack, save-and-hide, place, restore, and template deletion workflows.
- Ordered Groups, state-aware member operations, rollback attempts after group deployment failures, and custom Group icons.
- Private BlockDisplay and TextDisplay editor feedback, exact merged block outlines, and red change outlines.
- Semantic block and entity serializers, serialized items and PDC, supported relationships, and Paper entity snapshots.
- Per-deployment rollback snapshots, expected block fingerprints, ownership stacks, transaction journals, and recovery.
- Inspection by name, full UUID, or unique prefix; contextual completion and copy actions for UUID components.
- Paginated management GUI, localized guide book, English and Spanish messages, and persistent language overrides.
- Configuration and language default merging with backups, template backups, migration support, and bounded binary reads.
- Console and command-block world operations, Bukkit service API, and plugin events.

## 3 Core concepts and data model

### Names and identifiers

Name normalization trims whitespace, uses Unicode NFKD normalization to remove diacritics, converts to lowercase, keeps ASCII letters/digits/spaces/underscores/hyphens, collapses separator runs to underscores, and removes leading/trailing underscores. For example, the string `Árbol de Navidad` normalizes to `arbol_de_navidad`. In commands, use a single name argument such as `Arbol_de_Navidad` because command routing does not join separate words.

Input containing `..`, `/`, or a backslash is rejected before normalization. A safe ID starts with a lowercase ASCII letter or digit, is at most 64 characters, and otherwise allows lowercase ASCII letters, digits, underscores, and hyphens. The declared reserved set is `con`, `prn`, `aux`, `nul`, `clock$`, `decorations`, `snapshots`, `transactions`, and `backups`. This is the actual set, rather than a claim that every possible operating-system device name is recognized.

Lookups normalize input; storage also validates the final ID and normalized path inside the Decorations directory. Human-readable display names and stable template UUIDs serve different purposes from that directory/lookup ID.

### Selection

A Selection is a player's temporary editing state. `PlayerSelection` stores a `LinkedHashSet<BlockKey>` for blocks, a `LinkedHashSet<UUID>` for entities, region positions, the active mode, an optional Anchor, imported-region revision tracking, and up to 20 undo states. `SelectionManager` associates this state with a player UUID and separately tracks the Decoration being edited and any running region scan.

Selections are memory state. They are removed when the player quits and are not persisted for reconnects or server restarts. Changing worlds retains the data but rebuilds outlines for the player's current world; saving still requires a consistent capture world.

### Decoration

A Decoration is the reusable template. Its stable UUID identifies it independently of its normalized name. Its fields are:

| Field | Meaning |
|---|---|
| `uuid` | Stable template identity |
| `id` | Safe normalized lookup and directory name |
| `displayName` | Human-readable name supplied when captured |
| `schemaVersion` | Decoration data schema |
| `creatorUuid`, `creatorName` | Player identity recorded on capture; a subsequent capture records the saving player |
| `createdAt`, `modifiedAt` | Original creation time and latest capture time |
| `sourceMinecraft`, `sourcePlugin` | Versions recorded at capture |
| `homeAnchor` | Saved reference world, position, yaw, and pitch |
| `bounds` | Minimum and maximum relative block coordinates and entity origins |
| `description`, `tags` | Persisted metadata fields; no dedicated editing commands in this release |
| `checksum` | Generated semantic content fingerprint, with the scope described in section 21 |
| `blocks`, `entities` | Captured records |

Collections are copied into the record. Bounds describe stored positions, rather than the complete rendered shape of transformed Display Entities.

### Block record

`BlockRecord` stores integer `x`, `y`, and `z` offsets, a canonical BlockData string, PDC bytes, a string property map, and an integer-slot-to-item-bytes map. Block offsets are measured from the floor of the Anchor coordinates. Blocks are ordered by x, then y, then z when ordering is required.

### Entity record

`EntityRecord` stores a template-local integer ID, namespaced entity type, double-precision relative position, relative yaw and pitch, semantic properties, named binary item fields, PDC bytes, scoreboard tags, passenger local IDs, and an optional leash-holder local ID. Entity order uses local ID.

The local ID is a relationship identifier inside the template. It is separate from the live entity UUID generated for a deployment.

### Anchor

An Anchor stores world UUID and name, double x/y/z, and float yaw/pitch. It establishes the template origin and a saved home location. It is optional during selection because saving can derive one from the player's location.

### Deployment

A Deployment is one recorded placement of a Decoration. It stores its own UUID, the Decoration UUID and display name, optional actor and Group IDs, creation time, target Anchor, rotation, transaction state, expected block fingerprints, template-local-ID-to-live-UUID mappings, and entity chunk locations.

The same Decoration can have multiple Deployments when the configured and positional restrictions allow it. Each has an independent rollback baseline. A saved template and its deployments are therefore separate objects.

### Rollback snapshot expected state and entity snapshot

These three data types have different purposes:

| Data | Captures | Used for |
|---|---|---|
| Deployment rollback snapshot | Previous blocks at the exact modified coordinates | Returning those coordinates to their pre-placement block state |
| Expected-state file | Blocks expected after placement | Detecting conflicts and reconstructing ownership on startup |
| Paper entity snapshot | The captured entity's detailed Paper state as text bytes inside its entity record | Recreating a saved entity with more type-specific detail than the semantic fallback alone |

Deployment rollback snapshots do not capture all pre-existing nearby entities or a complete cuboid/world history.

### Group transaction and change report

A Group stores an ordered list of Decoration IDs and an optional icon texture. It references templates rather than duplicating them or storing one combined origin.

A transaction journal records a Deployment's current operation type, lifecycle state, spawned UUIDs, entity locations, timestamps, and latest error. A change report compares a saved home template with current world objects and records changed blocks, changed entities, missing entity locations, and readable entity details.

## 4 Design decisions and their reasons

| Decision | Reason and resulting behavior |
|---|---|
| Exact object sets | Mixed decorations often contain gaps and nearby unrelated content. Only selected block coordinates and selected/captured entities become template members. A region is a way to populate these sets. |
| Separate template and deployment | Editing or reusing a model must remain distinct from the previous world state at each placement. Each deployment retains its own rollback data. |
| Preserve selection while changing modes | Region selection is a convenience for the same editing task. Committing the region before leaving its mode makes individual additions and removals possible without rebuilding the selection. |
| Track imported region revisions | Automatically importing the same corners repeatedly would reselect objects that were deliberately removed. New corners or an explicit import request indicate a new import. |
| Stage region scan results | Cancellation and limit failures should not leave half of a region added to the existing selection. Results are merged after the scan finishes. |
| Optional Anchor | Simple captures should work without an extra setup command. Explicit Anchors remain available when a deliberate origin and facing matter. |
| Quarter-turn rotation | Integer-grid block coordinates map cleanly to the Minecraft grid, and Paper exposes corresponding block rotations. Arbitrary-angle block resampling is outside the implementation. |
| Snapshot before deployment | Restore must use the blocks present at placement time, including their supported tile state, rather than guessing that the area was air. |
| Expected semantic fingerprints | BlockData, properties, PDC, and stored item bytes reveal modifications that a material-only comparison would miss. |
| Default conflict policy ABORT | Restoration should report changed tracked blocks before overwriting the edits. Administrators can select another policy or explicitly force restoration. |
| Per-coordinate ownership stacks | When overlap is allowed, the upper deployment must restore first so an older rollback does not overwrite it. |
| Journal incomplete operations | A restart or operation failure must leave enough state to inspect, roll back, or explicitly accept the result. |
| Load recorded entity chunks | A missing loaded-world UUID lookup does not prove that an entity in an unloaded chunk has disappeared. |
| Semantic entity state plus Paper snapshot | Semantic fields remain readable by plugin serializers; exact snapshots can retain additional type-specific data. Either route alone would have different portability and completeness limits. |
| Namespaced registry keys | Stored type identities use values such as `minecraft:item_display`, reducing dependence on ordinal positions. |
| Exclude exact runtime light markers | Lighting effects are temporary infrastructure and should not become saved models or substitutes for missing decoration entities. Exact markers preserve ordinary entities from the same plugins. |
| Private Display Entity visuals | Administrators receive outlines without particle spam or exposing editor helpers to other players. |
| Compressed content and readable metadata | Large object payloads are stored compactly while YAML exposes identities, counts, state, and errors. |
| Atomic replacement of key files | A complete new file replaces the previous one, reducing partially written persistent data. This is per-file durability, rather than a database transaction spanning every file. |
| Permission and configuration gates | Server-wide sensitive block policies and per-player capture permissions serve different administrative purposes. |

## 5 Requirements and installation

### Runtime requirements

Choose the export for your Paper family. The 1.21.4–1.21.11 export emits Java 21 bytecode. The 26.1.x, 26.2.x, and 26.3.x exports are compiled separately against their own APIs and emit Java 25 bytecode. Paper's documented Java requirements are [Java 21 for the older family and Java 25 for 26.1+](https://docs.papermc.io/paper/getting-started/). Each runtime JAR carries a family-specific `api-version`, manifest fields, and `decoswap-build.properties`; a mismatched family is rejected before persistent plugin data is loaded.

No mandatory companion plugin, database, WorldEdit/FAWE installation, ProtocolLib installation, resource pack, ItemsAdder installation, or Oraxen installation is declared. EasyArmorStands is a soft dependency. Folia and plain Spigot are not declared supported targets.

### Build and install

You may build and modify the project for purposes permitted by PolyForm Noncommercial License 1.0.0. Follow its notice and distribution terms when sharing original or modified copies. Commercial purposes outside the license's grants need separate authorization.

1. Use the Gradle wrapper with the configured Java 21 and Java 26 build toolchains available. Modern output targets Java 25 through `--release 25`.
2. Run `./gradlew exportRelease`, or `gradlew.bat exportRelease` on Windows, to verify and package every family.
3. Install the single matching runtime JAR from `build/exports/DecoSwap-0.1.17/paper-<family>` in the server's `plugins` directory. Source archives are development artifacts.
4. Start the server and inspect the startup log.
5. Review `plugins/DecoSwap/config.yml`, grant the required permissions, and use `/ds version` to inspect the detected runtime information.
6. Validate the intended workflows on a test world before relying on a new server build or plugin combination.

The current `gradle.properties` includes machine-specific Windows paths for `jdk-21.0.12` and `jdk-26.0.1`. A different build machine must provide its own valid toolchain locations or let Gradle discover them. [EXPORTS.md](EXPORTS.md) lists all filenames, task names, API dependencies, checks, and the release-folder layout. The complete ZIP includes runtime JARs, sources, license, changelog, compatibility results, and SHA-256 checksums.

### Updating configuration and plugin files

Replacing the plugin JAR requires a server restart to load the new Java classes. `/ds reload` reloads supported settings and language resources inside the already running plugin; it is not a JAR upgrade operation.

Keep Decorations, snapshots, transactions, Groups, and relevant world data together when backing up an installation. A saved Decoration is not a backup of every block previously occupying an original build's area.

### Removing the plugin

Stopping or disabling DecoSwap removes its editor visuals and unregisters its service. It retains persistent transaction data and does not automatically restore every deployment. Removing the JAR therefore does not itself remove placed Decorations or revert their blocks. Restore deployments first when reversion is the desired result; preserve the data directory if future recovery is needed.

## 6 Selection and wand controls

### Getting and identifying the wand

Use `/ds wand` or the main GUI's selector button. The default material is `BLAZE_ROD`, configurable through `selection.selector-material`. The item is identified by its `decoswap:selector` PDC marker, rather than its visible name or material alone. A normal blaze rod is not automatically a selection tool.

The GUI drops leftover selector items at the player's feet if their inventory is full. The command adds the item through the inventory API but does not currently handle returned leftovers in the same way.

### Controls

| Mode or action | Control | Result |
|---|---|---|
| OBJECT block selection | Left or right action on a block with the marked wand | Toggle that exact block coordinate; an eligible targeted entity takes priority when found |
| OBJECT entity selection | Interact, attack, or supported arm-swing targeting with the marked wand | Toggle the entity UUID while cancelling the normal selection interaction/damage path |
| REGION first corner | Left click a block | Store Position 1 |
| REGION second corner | Right click a block | Store Position 2 |
| ANCHOR on a block | Use the wand on a block | Set a reference at block x+0.5, block y, block z+0.5, with the player's yaw/pitch |
| ANCHOR without a clicked block | Use the relevant interaction | Set the reference from the player's location and facing |
| Mode cycle | Sneak and press the swap-hand key, normally Shift + F | OBJECT → REGION → ANCHOR → OBJECT |
| Explicit mode | `/ds mode object`, `/ds mode region`, `/ds mode anchor` | Request that mode |

Wand interaction handlers use the main-hand selector and cancel their normal event paths. Entity toggles suppress duplicate events for the same entity and player within 100 milliseconds. The selection controls require `decoswap.select`; command-based Anchor management separately requires `decoswap.anchor`.

### Targeting small or non-interactive entities

Target assistance checks up to eight blocks from the player's eye direction. The nearest block hit limits the ray, with a small tolerance. Candidate points include the entity origin, a usable bounding-box center, a standing armor stand body point, and a Display transformation's translated origin. Displays and armor stands use a 0.65-block targeting radius; other entities use 0.4 blocks.

A zero-size outline fallback is a 0.6-block box around the entity origin. Aim at the origin/pivot when an editor's visible display model has no conventional interaction hitbox. This does not turn every pixel of a transformed rendered model into a ray-trace hitbox.

### Region import behavior

A complete region requires two positions in the same available world. Its inclusive volume is `(abs(dx)+1) * (abs(dy)+1) * (abs(dz)+1)`, including air coordinates for the volume limit and scan work.

The scan visits positions in batches using `operations.blocks-per-tick`, loads each required chunk, stages non-air block coordinates, and optionally collects eligible entities from the region bounding box. `/ds select region all`, `blocks`, or `entities` selects which content to add. An entities-only import still traverses the region to make its chunks available.

Imported objects merge with the existing exact sets. Duplicate coordinates or UUIDs do not create duplicate template members. The final entity enumeration and merge happen after block traversal; they are not separately governed by `operations.entities-per-tick`.

Leaving REGION with a complete, not-yet-imported region automatically imports all its contents before completing the mode change. Saving in REGION does the same. Incomplete corners may remain stored when leaving the mode, but saving while in REGION requires a complete region.

Once a region has been imported, returning to REGION and saving does not import it again automatically. Removed objects and category filters therefore stay removed. Marking either corner changes the region revision; explicitly running `/ds select region ...` also requests another import. A successful blocks-only or entities-only import marks that region as processed and keeps its chosen category on a later mode switch.

### Combining selections

For example:

```text
/ds wand
/ds mode region
Mark both corners of the main model
/ds mode object
Wait for the region scan to complete
Select extra blocks and entities outside it
Click selected objects again to exclude them
/ds save festival_display
```

Marking another region adds its objects to the existing selection. Mode changes preserve individual members, corners, and the optional Anchor. Selection is shared between the modes; each mode does not have an independent saved list.

### Limits cancellation filtering and undo

| Command | Selection effect |
|---|---|
| `/ds select info` | Report exact block and entity counts |
| `/ds select blocks` | Remove selected entities |
| `/ds select entities` | Remove selected blocks |
| `/ds select remove <type>` or `filter <type>` | Remove matching current block materials and/or entity types; entity filtering also removes missing selected UUIDs |
| `/ds select invert` | Toggle non-air blocks within the stored region, respecting the block limit |
| `/ds select cancel` | Cancel a running region scan |
| `/ds undo` | Restore a recent block/entity selection state and imported-region marker |
| `/ds clear` or `/ds select clear` | Cancel scanning and clear selected objects, region corners, and Anchor |
| `/ds deselect` | Also cancel editing, reset mode to OBJECT, clear undo history and change/selection outlines |

Normal selection limits default to 500,000 blocks, 10,000 entities, and 1,000,000 region volume. Exceeding a scan's object limit fails instead of committing a truncated region. Cancellation or a scan error before the final merge retains the previous selection and mode. Mode changes, saving, undo, edit, and modifying selection actions are guarded while a region scan is active; clear, deselect, information, and scan cancellation remain available as appropriate.

Region import contributes one bulk undo entry. Undo is selection editing, not world history: it does not revert deployed blocks, restore a packed build, undo an Anchor change, or rewind the wand mode and region corners. Clear retains earlier undo entries but does not make corners and Anchor restorable through selection undo. Deselect deliberately removes the old undo history so stale objects cannot be reselected accidentally.

Block inversion currently scans its region synchronously; it does not use the batched region-import staging workflow. Save/resolve operations may build effective template selections beyond the normal manual selection count, so the configured selection limits are not a universal bound on all repository or API data.

## 7 Anchors coordinates and rotations

### Choosing the saved origin

Capture chooses an Anchor in this order: the selection's explicit Anchor, an existing Decoration's home Anchor when updating, or the player's current location for a new template. All selected blocks and captured entities must belong to the capture world. The world UUID is the operational identity; the world name is also retained for messages and metadata.

`/ds anchor set` uses the player's exact location and facing. Wand ANCHOR mode uses a clicked block's horizontal center at the block's base y coordinate, or the player's location when there is no clicked block. `/ds anchor clear` removes the explicit selection Anchor; it does not delete a saved template's home position.

### Coordinate formulas

| Value | Calculation |
|---|---|
| Saved block offset | `block coordinate - floor(capture Anchor coordinate)` |
| Saved entity offset | `entity position - capture Anchor position` |
| Saved entity yaw/pitch | `entity angle - capture Anchor angle` |
| Placed block coordinate | `floor(target coordinate) + rotated integer offset` |
| Placed entity position | `target position + rotated relative position` |
| Placed entity yaw | `target yaw + saved relative yaw + rotation degrees` |
| Placed entity pitch | `target pitch + saved relative pitch` |

Rotation acts on the horizontal x/z plane and preserves y:

| Rotation | Transformed x and z |
|---|---|
| 0 | `(x, z)` |
| 90 clockwise | `(-z, x)` |
| 180 | `(-x, -z)` |
| 270, equivalent to 90 counterclockwise | `(z, -x)` |

`Rotation.ofDegrees` normalizes with modulo 360, so equivalent negative or larger quarter turns work. Other angles are rejected. BlockData is rotated using Paper/Bukkit `StructureRotation` before application, preserving explicitly stored properties such as waterlogging.

### Home and here

`/ds place <name>` uses the saved home Anchor with no extra rotation by default. `/ds place <name> here` uses the player's current position. Without an explicit `--rotation`, `here` derives a quarter-turn difference between the player's rounded yaw and the home Anchor's rounded yaw. An explicit rotation supplies that relative rotation directly.

For `here`, the target Anchor retains the home yaw/pitch while using the player's position; the rotation supplies the facing adjustment. This avoids applying the requested facing twice.

A home Deployment is specifically an active placement with `Rotation.NONE` and target world/position matching the saved home within 0.01 blocks. The engine's position comparison ignores yaw/pitch, whereas the explicit active-edit Anchor-change check also compares yaw/pitch. A rotated placement at the home coordinates therefore does not count as the normal home instance used by Group and GUI home workflows.

Entity position and yaw rotate, but semantic properties such as hanging facing or a vehicle's displayed BlockData are restored by their own serializers. The implementation does not perform a general rewrite of every entity-specific internal direction or vector.

## 8 Saving editing packing and deleting

### Action meanings

| Action | Template effect | World effect |
|---|---|---|
| Save | Create or update a Decoration | Keep captured world objects |
| Update | Explicitly request an update | Keep captured world objects |
| Edit | Resolve the current saved model into a player's selection | Keep world objects; allow deliberate membership changes |
| Pack | Save/update before removal | Remove the selected original objects, or restore tracked home deployments |
| Save with `--hide` | Update and follow the removal path | Same removal intent as packing |
| Pack/hide with `--keep-world` | Save through the requested path | Keep the world content |
| Place/deploy | Reuse an existing template | Write a recorded placement |
| Remove/restore | Leave the template available | Restore a selected Deployment's baseline |
| Delete Decoration | Delete the saved template and remove Group references | Retain deployed world content and detach its tracking |
| Delete Group | Delete that Group record | Keep member templates and world content |

### Capture and persistence

`DecorationService.capture` reads selected blocks and eligible live entities on the server thread. It captures supported state, assigns local entity IDs, records relationships among selected entities, calculates bounds and the semantic checksum, and produces a Decoration record.

`DecorationService.save` checks for an existing template, optionally merges records, and writes through `DecorationRepository`. With `operations.save-async: true`, repository work runs asynchronously after world capture. Setting it to false changes the repository write scheduling; it does not change the selection or serializer format.

### Updating an existing name

The command normally treats `/ds save <existing-name>` as an update unless `--new` was supplied. The resulting membership depends on the current context:

| Existing model context | Effective capture behavior |
|---|---|
| Visible tracked home model, no explicit edit session | Resolve the current full model and union explicit selections, preventing a small accidental selection from replacing the whole model |
| Explicit `/ds edit <name>` session | Capture the edited exact selection, so deliberate deselections can remove template members |
| Existing template without a visible tracked home model and no edit session | Merge selected records into existing template records, retaining unselected saved members |

For a visible model, current resolution checks saved block coordinates for non-air blocks and finds entity candidates using type, identity tags, and proximity. It does not automatically adopt every nearby block or entity. Use explicit selection for additions.

Merge uses relative block coordinates to replace or add block records. Entity merging prefers matching DecoSwap local identity tags, then an unclaimed same-type entity record within 0.1 blocks, and otherwise assigns another local ID. Passenger and leash local IDs are remapped. Description, tags, stable template UUID, and original creation time are retained.

### Explicit editing

```text
/ds edit festival_display
Toggle existing members off to remove them
Select additional blocks or entities
/ds save festival_display
```

Edit resolves the model at home, sets the saved Anchor, replaces the player's exact selection, switches to OBJECT, and records an edit target. It requires current objects to be resolvable; an entirely absent model cannot be loaded into an edit selection through this command. `edit cancel` clears the edit selection and edit target. It is an exit from selection editing, rather than a rollback of world modifications made by an external editor.

During an edit, save/pack completion suggests the current edit target name. Saving finishes the matching edit target and clears the corresponding change visuals. An explicit edit may not change the Anchor of a visible tracked home model; its deployment relationship would otherwise become inconsistent.

### Updating a tracked home deployment

After saving current home content, `synchronizeHomeDeployments` aligns the rollback transaction with the new template membership:

- Retained block coordinates keep their original pre-deployment block records.
- Added block coordinates receive an air rollback record because they were adopted after the original snapshot.
- Deselected coordinates are released from that Deployment and no longer restored by it.
- Expected records and fingerprints are rewritten for retained and added members.
- Retained/adopted entities receive current deployment, Decoration, and local ID tags.
- Entities released from the Deployment retain their world presence and lose the matching runtime ownership tags when found.

An added block's historical contents cannot be reconstructed from a snapshot that never included that coordinate. The air baseline is the current design choice for that adopted member. Snapshot synchronization is separate from writing the template, and an error is reported if it cannot finish.

### Packing an original and restoring a tracked model

For an original build with no tracked home Deployment, pack saves the effective selection and then removes those exact entities and sets those exact block coordinates to air without physics. It cannot recover earlier terrain, supporting blocks, or previous contents that predate DecoSwap's tracking.

When tracked home Deployments exist, the command restores them newest first after saving/synchronizing, using the retained baselines. This internal pack/save-and-hide path forces block conflict restoration through `restoreOnly`, but retains the ownership-order check: it does not automatically restore another Deployment covering this model. Explicit command `--force` cleanup is a separate operation. Removal completes only after the save and required synchronization succeed. A normal completed pack clears selected objects, region corners, and Anchor; `--keep-world` retains content and reports the save result.

The GUI's first-hide workflow is stricter about locating an original: it requires all expected objects and matching block materials, saves their current state, then rechecks exact selected IDs/coordinates before removal. Its behavior is described in section 16.

### Deletion

Deleting a Decoration detaches both active and pending-recovery records for that template. It removes block ownership claims and matching ownership tags from entities it can find, marks records committed, and attempts to archive transaction data. The world content remains ordinary placed content and can no longer be restored through that deleted template's normal deployment records.

The repository can back up the template before deletion. Membership references are removed from every Group, Group data is saved, and online edit targets/change reports for that template are cleared. Command deletion runs immediately; GUI deletion has an explicit confirmation screen. Deleting a Group only removes its Group data.

## 9 Deployment and restoration

### Deployment sequence

`DeploymentEngine.deploy` returns a `CompletableFuture<Deployment>`. Calls from outside the primary thread are scheduled onto the server thread before world operations.

Forced command placement first uses `deployForced` or whole-Group `resolveConflicts` to restore old home records, incomplete member transactions, and overlapping owners. The core `deploy(..., forceOverlap)` method retains an overlap-allowing flag for internal coordinated placement, including overlapping new Group members. These are distinct layers of the implementation.

1. Check for incomplete transactions belonging to the requested Decoration. Normal placement requires recovery; forced command preparation restores them before entering this core path.
2. Reconcile completely missing tracked home instances when applicable by restoring and closing their old snapshots.
3. Acquire the busy flag for this Decoration UUID.
4. Resolve the target world and fire cancellable `DecorationPreDeployEvent`.
5. Calculate exact rotated target block coordinates.
6. Enforce duplicate-home restrictions and reconcile completely missing active owners of the target coordinates.
7. Check exact block ownership overlap, unless permitted by configuration or placement force.
8. Calculate entity locations and load/ticket the required block and entity chunks.
9. Capture current target blocks as rollback records; calculate expected placed records/fingerprints.
10. Write the compressed rollback snapshot, expected-state file, and PREPARED journal before world application.
11. Persist APPLYING and reserve the block footprint.
12. Apply block records in tick batches. After the blocks finish, spawn entity records in entity batches and persist newly spawned UUID mappings.
13. Rebuild passenger and captured leash relationships after all relevant entities exist.
14. Persist ACTIVE, register the active Deployment, release the busy flag/chunk tickets, close progress feedback, fire `DecorationDeployEvent`, and complete the future.

Block placement uses the recorded BlockData and supported state rather than copying a complete surrounding cuboid. The snapshot includes only modified block coordinates, while entity locations contribute chunk loading and tracking.

### Restoration sequence

`DeploymentEngine.restore` returns a `CompletableFuture<RestoreResult>` containing the Deployment, missing tracked entity count, and skipped conflict count.

1. Inspect physical absence, acquire the Decoration busy flag, and fire cancellable `DecorationPreRestoreEvent`.
2. If another Deployment is above this one on an owned coordinate, normal restoration rejects it. Forced restoration prepares the full dependency chain and restores newer blockers before this Deployment.
3. Resolve the target world and read the retained rollback snapshot asynchronously.
4. Load/ticket expected block and recorded entity chunks, including entity contents.
5. Compare every expected block fingerprint with current supported block state.
6. Choose the configured conflict policy, or FORCE when explicitly forced or the Deployment is already physically absent.
7. If ABORT finds conflicts, retain the active record, store the conflict reason, release operation resources, and report `ConflictException`.
8. Persist RESTORING before the removal/application stage.
9. Remove tracked spawned UUIDs found in the server and additionally loaded entities tagged with this Deployment ID. Count tracked UUIDs that cannot be found.
10. Apply original block records in tick batches, skipping conflicts only for WARN_AND_SKIP.
11. Persist COMMITTED, release active/recovery/details records and block ownership, complete/archive snapshot files, close feedback, fire `DecorationRestoreEvent`, and complete the future.

Restoration does not require the current saved template to remain byte-for-byte identical to the version deployed. Its rollback data belongs to the Deployment. Updating a visible home model deliberately synchronizes relevant transaction membership as described above.

Internal callers use `restoreOnly(deployment, actor, force)` when they need block conflict handling for just that Deployment. Its `force` flag can overwrite changed blocks, but cannot automatically remove another owner above it. The normal pack, GUI hide, absent-record cleanup, and Group rollback paths use this narrower operation. Explicit forced cleanup plans use it after establishing dependency order, so an unexpected new blocker fails the prepared cleanup instead of being silently added during execution.

### Conflict policies

| Policy | Conflicting tracked blocks | Transaction result |
|---|---|---|
| `ABORT` | Do not restore them or proceed with world removal after the conflict check | Operation fails with conflict count; record remains available for inspection and retry |
| `WARN_AND_SKIP` | Leave conflicting coordinates unchanged; restore the other snapshot members | Restoration completes and releases tracking, reporting skipped count in the result |
| `FORCE` | Restore every snapshot block despite current differences | Restoration completes if other checks and application succeed |

The default is ABORT. An unknown configured policy falls back to ABORT. `--force` on restore requires `decoswap.restore.force`, selects FORCE for block conflicts, and restores newer blocking deployments first. `--force` on place requires `decoswap.deploy.force` and restores/closes the old conflicting/home/pending deployments before placement. A forced Group prepares all member footprints together so newly placed members do not remove one another.

Conflict fingerprints protect blocks, including supported inventories/PDC/properties. There is no equivalent entity-content conflict veto before tracked deployed entities are removed: edits to the same tracked entity do not stop that entity's removal.

### Progress and failures

Block and entity application run on repeating tasks with one-tick scheduling. Players receive a blue progress BossBar; console and command-block operations use no player UI. Completion/error messages return to the original command sender. Some successful player command operations also play a configured sound.

Handled application failures enter RECOVERY_REQUIRED, keep rollback files and footprint claims, retain their reason, clear the busy flag, attempt cleanup, log the exception, and complete the future exceptionally. Chunk/preflight errors before world application return errors without claiming an active deployment. A failed durable ACTIVE or COMMITTED write cannot be treated as successful world-operation completion.

After durable completion, a progress-UI, event-notification, task-cancellation, or archive cleanup failure is logged without changing the completed world operation back into recovery. Cleanup failures cannot suppress the same exception into itself.

## 10 Ownership visibility and recovery

### Ownership and overlap

The engine maps each exact `BlockKey` to an ordered stack of Deployment UUIDs. Active operations and incomplete transactions reserve their expected footprints. Startup reconstructs the order by transaction creation time.

Overlap is a count of target block coordinates already owned by another recorded placement. It is not a geometric collision check against all rendered entity bounds. Two entity-only models can therefore intersect without an ownership overlap, although same-template home and recovery restrictions still apply.

With overlap explicitly enabled, or during coordinated placement of new Group members, newer placements go above older owners. Normal restoration follows reverse deployment order: restore B before A when B covers A. Forced restoration performs this dependency cleanup automatically, including transitive blockers covering other parts of a blocking model. Each restored model is closed completely, including its tracked entities.

Duplicate-home prevention is a separate core check controlled by `deployments.allow-duplicate-home`. Forced command preparation closes existing home records and recoverable pending transactions before a fresh placement, rather than silently skipping those members. It prechecks required snapshot existence and refuses to discard a running busy transaction. Missing worlds, cancelled pre-events, invalid snapshot content, and serializer failures can still stop cleanup with the blocking record identified. Force never implicitly accepts a transaction whose rollback data cannot be restored.

### Visible absent and registered states

`isPhysicallyHidden` checks every expected block coordinate and tracked entity UUID. Any remaining non-air block keeps the placement physically present for this purpose, even when that block differs from the template. Any valid tracked entity also keeps it present.

If entity UUIDs are not initially found, the engine loads all recorded entity chunks and checks again. Legacy records can derive missing positions from the saved Decoration. If positions cannot be established, absence is not assumed. An unavailable world is also not treated as proof that content disappeared.

An empty Deployment with no expected blocks and no spawned UUIDs is physically absent. The check is recalculated; a placement previously found absent can become present again. There is no permanent hidden cache or first-128-block sample.

When all objects of a recorded active placement are genuinely absent by these checks, a new placement can first restore and close its old transaction before proceeding. This removes stale ownership while preserving the previous rollback baseline. Incomplete transactions are retained for explicit recovery rather than automatically discarded.

`/ds active` lists registered active records and marks those with no remaining visible objects. `/ds status <name>` distinguishes visible instances, absent-object records, and pending recovery. `/ds list` and some GUI state labels remain simpler views, as detailed in section 27.

### Transaction states

| State | Meaning |
|---|---|
| `PREPARED` | Snapshot and initial transaction information prepared before application |
| `APPLYING` | Placement is applying or about to apply world changes |
| `ACTIVE` | Placement completed and remains tracked |
| `RESTORING` | Restoration is applying or about to apply world changes |
| `COMMITTED` | Restoration/acceptance has closed tracking |
| `FAILED` | Defined enum value; normal current failure handling goes directly to RECOVERY_REQUIRED |
| `RECOVERY_REQUIRED` | An incomplete operation needs administrator action |

```mermaid
stateDiagram-v2
    [*] --> PREPARED
    PREPARED --> APPLYING
    APPLYING --> ACTIVE
    ACTIVE --> RESTORING
    RESTORING --> COMMITTED
    APPLYING --> RECOVERY_REQUIRED: application failure
    RESTORING --> RECOVERY_REQUIRED: restoration failure
    PREPARED --> RECOVERY_REQUIRED: incomplete at startup
    RECOVERY_REQUIRED --> RESTORING: rollback
    RECOVERY_REQUIRED --> COMMITTED: accept current world
    COMMITTED --> [*]
```

On startup, ACTIVE records load as active; other non-COMMITTED records become RECOVERY_REQUIRED. The original failure text is retained where present. COMMITTED records are not resurrected as active or pending. Loading clears and rebuilds the engine's runtime indexes.

### Inspect rollback and accept

```text
/ds active
/ds status festival_display
/ds recovery list
/ds inspect festival_display
/ds recovery inspect <unique-id-prefix>
/ds recovery rollback festival_display
```

Inspection searches active, currently running, and incomplete records, including APPLYING operations that own coordinates before becoming ACTIVE. Rollback and accept search incomplete records only. References can be an exact UUID, a normalized recorded Decoration name, or an unambiguous UUID prefix; use at least four characters and longer prefixes when needed. Matching ignores UUID hyphens for prefixes. Ambiguous references do not choose an arbitrary record.

Inspection shows transaction ID, operation type, state, Decoration name, Deployment ID, update timestamp, and retained error. UUID objects formatted by the language component resolver have a copy-to-clipboard action and insertion text. TAB offers appropriate names and IDs for the operation.

Recovery rollback restores the retained snapshot with force semantics, including overwriting current changes at those tracked coordinates, while preserving overlap ordering. Recovery accept keeps the world as it is and durably commits the transaction before releasing its claims. Acceptance archives the snapshot and journal where possible; it is not a world restoration. It does not perform the same entity-tag detachment as deleting the Decoration.

An existing active conflict record uses ordinary `/ds restore <name> [id] --force` when forced restoration is intended. It does not need to appear in `/ds recovery list` to be inspectable.

## 11 Groups

A Group has a normalized ID, display name, insertion-ordered member Decoration IDs, and optional icon texture hash. Additions reject existing members; removals report absent members. A Decoration may belong to several Groups. Groups do not contain nested Groups or a combined cuboid/template.

```text
/ds group create christmas
/ds group add christmas tree
/ds group add christmas lanterns
/ds group info christmas
/ds place christmas
/ds remove christmas
```

Normal placement visits members in their stored order, at each member's saved home Anchor with no rotation. Visible home members are skipped; absent recorded home members are closed before fresh placement. Pending recovery requires intervention in normal mode. Forced placement instead resolves old home, incomplete, and overlapping records for the complete Group before placing any new member. New members can share coordinates without the next member removing the previous one. A missing referenced template fails Group deployment.

If Group deployment fails, the service attempts to restore newly completed member Deployments in reverse order, forcing block conflict restoration while retaining ownership-order checks. Already-visible members that were skipped are not in that rollback list. The partially failed member may itself remain in recovery. A rollback failure is attached to the original failure, and the rollback chain stops at that failure. This is best-effort coordinated behavior, rather than a single atomic transaction covering the whole Group.

Normal Group restoration gathers active home Deployments, sorts them newest first, and rejects incomplete members with recovery guidance. Forced Group restoration additionally includes incomplete transactions for its member Decoration UUIDs and follows all newer blocking dependencies. A missing template member is skipped in restoration. Already absent members automatically override block conflicts, while retaining the ownership-order check. Active placements elsewhere or rotated placements outside the home definition are not ordinary Group restore targets, but can be removed if they block a forced cleanup.

Root place/show/deploy and remove/hide/restore can resolve a Group when no Decoration with that normalized name exists. A Decoration wins if both share a name. Explicit `/ds group ...` avoids that ambiguity. Extra root `here` or `--rotation` arguments do not relocate a Group: the Group service uses member home positions.

The bundled `groups.rollback-on-failure` key currently does not control the service: rollback is attempted unconditionally after a Group deployment failure. Group event notifications are `GroupDeployEvent` and `GroupRestoreEvent` after their respective successful chains.

## 12 Change detection

### Comparison scope

Change detection compares the saved model at its home Anchor. Manual `/ds changes <name>` and the GUI's scan action require a visible tracked home Deployment. They do not scan every instance placed elsewhere.

For each saved block coordinate, the service captures current supported state and compares BlockData and semantic properties. It compares PDC when the template contains PDC, and inventory bytes when the template contains item entries. Capture failure marks the block changed. Additional blocks outside saved membership are not discovered automatically.

Entity matching considers preferred explicitly selected UUIDs and nearby candidates of the saved type within a four-block x/y/z search around the expected origin. Entities tagged to a different Decoration are excluded. Priority goes to the same Decoration and local ID, then other entities of that Decoration, then untagged candidates, with distance as the next ordering criterion. An untagged nearby entity can therefore be matched; identity is not always provable from proximity alone.

Current captured entity fingerprints include local ID, type, position, yaw/pitch, semantic properties, normalized tag order, relationships, PDC, and semantic item bytes. Exact snapshot bytes are excluded so volatile snapshot details do not generate false reports. A change only represented inside the exact snapshot is consequently outside this semantic comparison.

Missing entities receive a red location marker and a readable expected name/type. Found changed entities receive their current UUID, name/type, and location. Explicitly selected unused entities can be reported as additional; standard automatic/manual command scans use an empty explicit selection, so they do not discover every unrelated extra nearby entity.

### Automatic scheduling

`ChangeMonitor` listens to block break/place, entity damage/death, entity teleport/transform, player entity interaction, armor stand manipulation, and entity-change-block events. Eligible events near a visible home template queue that template. Checks ignore busy templates and use bounds followed by proximity to saved coordinates/origins.

A repeating task flushes the queued templates every 10 ticks. Online players with `decoswap.decoration.changes` or `decoswap.admin` receive red outlines and a report. Repeated report signatures suppress duplicate chat notifications. Teleports of tracked capturable entities also retain newly reached chunks for later entity lookup.

Changes made directly by another plugin without one of these monitored event paths may need a manual scan. Inventory edits, sign edits, or continuous animation are not each covered by a dedicated listener in this implementation. The monitor is event-driven rather than a full-world polling system.

### Reports and accepting changes

Manual chat output limits detailed entries to 12 block locations and 12 entity details; automatic output limits each to eight. Counts and visual information are separate from these chat limits. Reports distinguish changed, missing, and additional entities.

Saving a visible home model accepts its current resolved content into the template and synchronizes deployment membership. The player does not have to select a red marker first. Use `/ds edit` for deliberate membership removal or explicit additions.

Reports clear when saved, when corresponding tracking is removed, or when the model is no longer visible. VisualService retains one change report per player, so showing another model's report replaces the previous visual report. `DecorationChanges.totalChanges()` adds the changed-entity list and additional-entity count separately; explicitly selected extras can contribute to both, so the total is not always a count of unique world objects.

## 13 Block serialization

### Common block state

Every block record retains its complete `BlockData.getAsString()` representation, keeping explicit properties such as waterlogging, orientation, connections, and other state exposed through BlockData. Capture can also retain a persistent block state's serialized PDC, specialized semantic properties, and serialized ItemStack bytes.

Template capture runs sensitive-category and permission checks first, then applies the configured template PDC/inventory policies. Rollback capture calls the unrestricted internal block capture path: it must preserve the blocks being overwritten even when template-capture permissions would forbid adopting them as a reusable Decoration.

Applying a block creates its BlockData, rotates it as required, sets it without physics, restores PDC bytes where present, applies the supported tile-state serializer, and calls `state.update(true, false)`. It does not run a separate general-purpose neighbor-physics repair phase.

### Specialized semantic fields

| State family | Stored fields and behavior |
|---|---|
| Any BlockState | `state.type` identifies the concrete Java state class; common BlockData is stored separately |
| InventoryHolder | Non-empty slots in `items`; apply clears the target inventory then restores valid slots |
| Signs and hanging signs | Front/back Adventure JSON lines, text colors, glow flags, and waxed flag |
| Banners | Base color, pattern count, and pattern colors/namespaced registry types; patterns are rebuilt on apply |
| Player heads/skulls | Owner/profile UUID, optional name, complete sorted profile properties with optional signatures, note-block sound, and captured rotation property |
| CreatureSpawner | Namespaced entity type, delay, minimum/maximum delay, spawn count, required player range, spawn range, and maximum nearby entities |
| CommandBlock | Command and command-block name |
| Lectern | Inventory contents where exposed and current page |
| Jukebox | Record ItemStack bytes under special slot `-1` |
| Campfire | Item bytes under `1000 + slot`, per-slot cook time, and total cook time |
| Lockable | Lock string |
| Nameable | Adventure JSON custom name |

The block property key families are `state.type`, `sign.front.<line>`, `sign.back.<line>`, side `.glowing` and `.color`, `sign.waxed`, `banner.base`, `banner.count`, `banner.<index>.color`, `banner.<index>.type`, `skull.profile`, `skull.name`, `skull.rotation`, `skull.sound`, `skull.properties.count`, `skull.property.<index>.name/value/signature`, `spawner.type`, `spawner.delay`, `spawner.minDelay`, `spawner.maxDelay`, `spawner.count`, `spawner.range`, `spawner.spawnRange`, `spawner.maxNearby`, `command.command`, `command.name`, `lectern.page`, `campfire.cook.<slot>`, `campfire.total.<slot>`, `lock`, and `customName`.

An absent or empty saved `lock` means unlocked. Apply uses `Lockable.setLock(null)` in that case and preserves every nonempty key exactly, including whitespace and legacy color codes. Paper 1.21.4 build 232 has an implementation defect: `setLock("")` builds a CUSTOM_NAME predicate containing a null component, which throws during subsequent block-state serialization/update. The affected implementation is visible in [Paper's CraftContainer at commit 12d8fe0](https://github.com/PaperMC/Paper/blob/12d8fe0/paper-server/src/main/java/org/bukkit/craftbukkit/block/CraftContainer.java#L37-L43), together with [its empty-string conversion](https://github.com/PaperMC/Paper/blob/12d8fe0/paper-server/src/main/java/org/bukkit/craftbukkit/util/CraftChatMessage.java#L179-L185). The null conversion works with already saved empty-string records; it requires no template or rollback-format migration. It applies to every Lockable state handled by the shared serializer, rather than only barrels.

Skull profile properties preserve distinct signed texture payloads even when heads share an owner UUID. Texture-only profiles receive a deterministic synthetic identity when necessary. Apply validates a maximum of 16 profile properties. Older UUID-only head records remain readable, but missing historical texture payloads cannot be reconstructed from data that was never saved; recapture the original textured heads when available.

Some captured properties are descriptive or redundant with BlockData. For example, skull rotation is captured but restored orientation primarily comes from BlockData, and banner base color is not separately assigned by the pattern apply routine.

### Sensitive categories and scope

- Command blocks require both `dangerous-data.command-blocks` and `decoswap.capture.commandblock`.
- Structure blocks require both `dangerous-data.structure-blocks` and `decoswap.capture.dangerous`.
- Spawners require both `dangerous-data.spawners` and `decoswap.capture.dangerous`.
- When block inventory capture is enabled, capturing an InventoryHolder requires `decoswap.capture.inventory`.
- `blocks.capture-pdc` and `blocks.capture-inventories` trim template data; internal rollback capture still captures available state.

Enabling a sensitive category authorizes capture; it does not add a missing specialized serializer. Structure-block programming, beehive occupants, furnace burn/cook timers, and other type-specific state without explicit handling are not guaranteed by BlockData/PDC alone. Containers, furnaces, hoppers, and other InventoryHolders preserve their exposed inventory entries, but this is not a promise to preserve every internal field.

Unsupported TileState families can produce a warning once per concrete state class. The warning identifies retained BlockData/PDC and possible incomplete type-specific state. The specialized-warning exclusion list and the serializer fields are not identical, so absence of a warning is not a completeness certificate.

## 14 Entity serialization

### Selection eligibility and serializer order

Players, DecoSwap visual helpers, and the exact known temporary lighting markers listed in section 24 are excluded. Selection normally requires persistence unless `entities.capture-non-persistent` is enabled, with explicit exceptions allowing Displays, Interactions, armor stands, and hanging entities.

Serializer dispatch uses the first matching serializer in this order: Display/Interaction, ArmorStand, Hanging, other LivingEntity, Vehicle, and Generic. Each specialized serializer also captures/applies the generic common fields.

Capture assigns local IDs only to capturable selected live entities. Passengers and leash holders are recorded only when their referenced entities are part of the captured local-ID map. Relationships to external unselected entities are not reconstructed as template-local relationships.

### Common fields and metadata

Every entity record carries type, relative position and angles, properties/items, PDC, tags, and relationships. Common semantic properties are:

| Property key | State |
|---|---|
| `name` | Adventure JSON custom name when present |
| `nameVisible` | Custom name visibility |
| `gravity` | Gravity flag |
| `glowing` | Glowing flag |
| `invulnerable` | Invulnerability flag |
| `silent` | Silent flag |
| `persistent` | Persistence flag |
| `fireTicks`, `freezeTicks`, `visualFire` | Exposed fire/freezing state |
| `velocity` | Comma-separated x/y/z velocity vector |

Entity PDC is copied into a clean container and DecoSwap's `spawned`, `decoration_id`, `deployment_id`, `local_entity_id`, and `visual` keys are removed from the semantic PDC copy. Other plugin data is retained. New deployment values replace runtime ownership when the entity is spawned. Scoreboard tags are stored separately when enabled.

### Armor stands

Armor stand semantics include arms, base plate, marker mode, small size, visibility, six limb/body Euler poses, equipment bytes for supported slots, and supported equipment locks.

Keys include `arms`, `basePlate`, `marker`, `small`, `visible`, `pose.head/body/leftArm/rightArm/leftLeg/rightLeg`, `equipment.<SLOT>`, `drop.<SLOT>`, and `lock.<SLOT>.<LOCK_TYPE>`.

Equipment processing checks `canUseEquipmentSlot` before accessing a slot, including when reading older records containing unsupported slots. Armor stands do not use Mob-only drop-chance setters. Non-Mob drop chances are represented as 1 in capture; Mob equipment retains its API-supported drop chances. Equipment and lock operations tolerate unsupported slot argument cases.

This distinction prevents invalid slot or non-Mob drop-chance operations from breaking an otherwise valid armor stand model, including editor-created stands.

### Displays and Interactions

| Type | Specialized semantic fields |
|---|---|
| Common Display | Translation, scale, left/right quaternion rotations, billboard, interpolation delay/duration, teleport duration, shadow radius/strength, view range, display width/height, optional block/sky brightness, optional glow override |
| BlockDisplay | BlockData content under `blockDisplay.data` |
| ItemDisplay | Serialized item under `itemDisplay.item` when non-empty, plus `itemDisplay.transform` |
| TextDisplay | Adventure JSON text, line width, text opacity, alignment, see-through, shadowed, default background, and optional ARGB background color |
| Interaction | Interaction width/height and responsiveness |

Transform keys are `transform.translation`, `transform.scale`, `transform.left`, and `transform.right`. Display keys use `display.billboard`, `display.interpolationDelay`, `display.interpolationDuration`, `display.teleportDuration`, `display.shadowRadius`, `display.shadowStrength`, `display.viewRange`, `display.width`, `display.height`, `display.blockLight`, `display.skyLight`, and `display.glowColor`. Text keys are `text.text`, `text.lineWidth`, `text.opacity`, `text.alignment`, `text.seeThrough`, `text.shadowed`, `text.defaultBackground`, and `text.background`. Interaction keys are `interaction.width`, `interaction.height`, and `interaction.responsive`.

Missing transform components use zero translation, unit scale, and identity quaternions on semantic apply. Teleport duration is clamped to 0 through 59. An ItemDisplay with a null or empty item is captured without item bytes; semantic apply explicitly clears its item when those bytes are absent. Interactions return after their own fields rather than being cast to Display.

### Hanging entities

Hanging semantics store facing. Item frames, including glow item frames through their API type, add item bytes, item rotation, fixed state, visibility, and item drop chance. Paintings add the namespaced art registry key.

Keys are `hanging.facing`, `frame.item`, `frame.rotation`, `frame.fixed`, `frame.visible`, `frame.dropChance`, and `painting.art`. Facing and art are applied through the hanging APIs with force flags where used by the implementation. These stored directions are not independently rewritten for each placement rotation.

### Other living entities

LivingEntity semantics include AI, collidability, item pickup, remove-when-far behavior, health, captured pose, supported attribute base values, active potion effects, and equipment. Ageables add age and age lock; Tameables add tamed state and owner UUID; Villagers add profession, type, and level.

Keys are `ai`, `collidable`, `canPickup`, `removeWhenFar`, `health`, `pose`, `attribute.<namespaced-key>`, `effects.count`, `effect.<index>.type/duration/amplifier/ambient/particles/icon`, `equipment.<SLOT>`, `drop.<SLOT>`, `age`, `ageLock`, `tamed`, `owner`, `villager.profession`, `villager.type`, and `villager.level`.

Effect types, attributes, and villager identities use registries. Health is constrained against the entity's available maximum when applied. Villager level is clamped to 1 through 5. Pose is captured as a semantic property, but this serializer has no corresponding general `setPose` application; exact snapshots may retain additional pose/state details. Mob drop chances are applied only to Mobs.

### Vehicles and generic types

Minecarts store damage, maximum speed, displayed BlockData, and display offset under `minecart.damage`, `minecart.maxSpeed`, `minecart.display`, and `minecart.offset`. Vehicle InventoryHolders store serialized `inventory.<slot>` entries. Command minecarts store `commandMinecart.command` and `commandMinecart.name`.

Other vehicle/type-specific details may depend on the Paper snapshot. Generic fallback retains common semantic state and PDC and logs a warning once per generic entity type. Having a registered spawnable entity type does not mean every field of that type has a specialized semantic serializer.

### Exact Paper snapshots and spawn behavior

Capture attempts `Entity.createSnapshot()` and stores its text as UTF-8 bytes at the reserved named binary key `_entity.snapshot`. Failure to create one is logged at fine level and semantic capture can continue.

Spawn resolves the namespaced type, rejects unknown/non-spawnable types and players, calculates the rotated location, and attempts to recreate an entity from the snapshot if its type matches. If snapshot restoration throws a runtime error, it logs a warning and falls back to `world.spawnEntity`. Semantic application then runs in either case, followed by cleaned PDC, current ownership tags, and stored scoreboard tags. If subsequent application fails, the partially spawned entity is removed before the error is propagated.

Full snapshot preservation and stable cross-version semantics are different capabilities. An exact snapshot accepted by one server may be incompatible on another. The fallback preserves only fields handled through that type's semantic path. Snapshot bytes are deliberately omitted from semantic change fingerprints.

The block inventory/PDC configuration and sensitive block permission gates are not global entity-data filters. Entity serializers and snapshots can retain equipment, vehicle inventories, command-minecart commands, tags, and other data independently. Disabling semantic tag capture also does not scrub tags from an already captured full snapshot. Limit access to capture and world operations according to the actual entity content being managed.

## 15 Editor visuals and feedback

Visuals use actual temporary BlockDisplay entities for lines and a TextDisplay for the Anchor label. They are non-persistent, invulnerable, silent, gravity-free, tagged with `decoswap:visual`, invisible by default, and explicitly shown to the owning player. Other players do not receive the normal editor view. DecoSwap does not use particle effects for selection feedback.

| Visual | Default representation |
|---|---|
| Selected blocks | Light-blue glass line material with aqua glow |
| Selected entities | Lime glass line material with lime glow |
| Current target | White glass material; the current glow-color fallback is aqua |
| Detected changes | Red glass line material with red glow |
| Pending region | One cuboid outline; individual selected members inside it are suppressed visually |
| Missing entity | Small red box at the expected block location |
| Anchor | Small configured block marker, facing guide, and localized label; shown in ANCHOR mode |

A complete region shows its pending region outline until imported. Once imported, exact object outlines represent its actual membership, including removed objects and irregular shapes. Selected data stays intact when an outline is capped or outside the player's current world.

`BlockOutlineMesher` greedily expands selected coordinates along x, then z planes, then y layers, creating exact axis-aligned cuboids. Every coordinate within each cuboid must be selected. Diagonal blocks and gaps therefore remain separate; the algorithm does not use one loose bounding box around unrelated pieces. This is an exact greedy partition, not a claim to find the mathematical minimum possible number of cuboids.

Each outlined box uses 12 thin BlockDisplay lines with thickness 0.025. Lines use maximum block/sky brightness and view range 1.0. Block outline limits count merged cuboids rather than source blocks and prefer cuboids nearest the editor. Selected entity outlines have a separate count limit. Changed block outlines are meshed independently; changed/missing entity outline loops are not capped by the selected-entity limit.

Target outlines refresh every five ticks while the player holds the marked selector in OBJECT mode. Selection changes and report changes rebuild relevant permanent editor outlines. The action bar shows mode and exact counts; region scans show percentage, processed coordinates, and volume. Selection additions/removals can play button/bass sounds; certain successful player command placements/restorations play a level-up sound.

Clear, deselect, quit, world-change rebuilds, plugin shutdown, and startup orphan cleanup manage visual lifetime. Startup orphan cleanup inspects loaded world entities for the visual PDC marker. Non-persistence prevents the normal editor entities from becoming permanent saved content.

`visuals.enabled` gates permanent selection/change rebuilds. The current target-refresh task does not check that flag separately. The declared `region-outline`, `anchor-gizmo`, and `labels` switches are not consumed by the current renderer, and `detail-radius` is loaded without being used. These configuration details matter when describing visual customization.

## 16 Graphical interface and guide book

### Main menu

`/ds gui` opens a 27-slot inventory with controls for Decorations, Groups, active Deployments, selection information, deselecting everything, receiving the configured selector, and opening the guide. World-changing actions check their relevant permissions when clicked.

The main menu's internal slots are 11 Decorations, 13 Groups, 15 Active, 20 selection information, 21 deselect, 22 selector, and 24 guide. Selector delivery drops inventory leftovers at the player's feet.

### Lists navigation and clicks

Decoration, Group, and Active menus use 54 slots, with 45 entries per page. Navigation uses previous at slot 45, main-menu return at 49, and next at 53. Requested pages are clamped to valid bounds. Decorations are displayed by readable name, Groups by readable name, and Active deployments newest first.

| Menu entry | Input | Action |
|---|---|---|
| Decoration | Left click | Place at saved home with no extra rotation or force |
| Decoration | Right click | Hide: restore tracked home records, or save and pack the original when applicable |
| Decoration | Middle click | Manual change scan and red report |
| Decoration | Shift + left click | Show template information |
| Decoration | Shift + right click | Open deletion confirmation |
| Group | Left click | Deploy members at their home positions |
| Group | Right click | Restore home members |
| Group | Shift + left click | Open Group icon picker |
| Active Deployment | Click mapped entry | Restore that specific Deployment without explicit force |
| Delete confirmation | Confirm at slot 11 | Delete the template while retaining its world content |
| Delete confirmation | Cancel at slot 15 | Return to the previous Decoration page |

Decoration lore includes object counts, world, saved/tracked state, update time, and click actions. Active lore includes world, recorded state, and creation time. The GUI does not expose every command option: `here`, custom rotation, force, editing membership, Group creation, and recovery actions use commands or other interfaces.

### Hiding originals and tracked content

Before placement/hiding, the GUI checks pending recovery and active/busy operations. A visible home model blocks another ordinary home placement and reports inspectable IDs.

An original hide resolves exactly the saved home membership and requires the expected block and entity counts, plus matching block materials. A partial or replaced original reports an incomplete-model error instead of adopting arbitrary surrounding blocks. The GUI saves current state, checks the resolved coordinates/UUIDs again, removes those exact objects, fires a pack event, clears change reports, and deselects the player's editor state.

Tracked home records restore newest first with normal conflict policy unless already physically absent. After their restoration, the GUI checks whether matching original content is still present. Where required and permitted, it can save and hide that remaining content. This means a GUI right-click is a state-aware hide workflow, rather than a direct alias for one unconditional entity-removal operation.

### Custom Group icons

The picker offers five built-in themes: Christmas, a festive cap, snow globe, Halloween, and lantern. It also offers the default icon and custom texture input. Custom input consumes the player's next chat message and applies it on the server thread. `cancel` exits; invalid input returns an error and the Group list. Quit clears the pending prompt.

Accepted input is a 32-to-64-character hexadecimal texture hash or an HTTP/HTTPS URL on the exact `textures.minecraft.net` host with a `/texture/<hash>` path and no query or fragment. It is normalized to a lowercase hash and persisted in `groups.yml`; profiles use an HTTPS skin URL. The validator does not authenticate a texture's visual content.

Decoration heads inherit the icon of the first Group containing the Decoration when Groups are sorted by ID, or use the generic decoration head. An inherited Group with no custom texture uses the default Group head. This deterministic choice handles Decorations belonging to several Groups.

Custom heads use ordinary player profiles and Mojang texture URLs, with cached profile results and one warning per failed hash. Failure can fall back to an ordinary head while keeping the menu text. No custom resource pack is required; client availability/caching of Mojang textures still affects appearance.

### Written book guide

`/ds guide`, `/ds book`, and the GUI Help control open a localized vanilla written book directly to the player. It has 10 configured pages: introduction, getting started, exact objects, regions, save/edit, place/restore, Groups, changes, safety, and key commands. Text and links come from the language bundle, including the author website and wiki. The book is not an additional inventory purchase or a resource-pack interface.

## 17 Complete command reference

`/decoswap` and `/ds` are equivalent. `[]` means optional, `<...>` means a required value, and `|` separates alternatives. Command paths and options are case-insensitive where parsed as keywords. Examples use single-token names such as `festival_display`; the command implementation reads one argument for a name and does not join an arbitrary multiword name or implement a quoted-name parser.

### Tools selection and information

| Command | Sender | Behavior |
|---|---|---|
| `/ds` or `/ds help` | Player/console/command block | Show localized help; requires help permission after base command access |
| `/ds wand` | Player | Give the marked configured selector |
| `/ds mode <object\|region\|anchor>` | Player | Preserve selection and request the mode; leaving a pending complete region imports it first |
| `/ds select` or `/ds select info` | Player | Show current exact selection counts |
| `/ds clear` | Player | Clear selected objects, corners, and Anchor; cancel scanning |
| `/ds select clear` | Player | Same selection clear path |
| `/ds deselect` | Player | Clear full editor state, undo history, edit target, scans, and visuals |
| `/ds undo` | Player | Undo selection membership; unavailable during a region scan |
| `/ds select region [all\|blocks\|entities]` | Player | Import the completed region; default is all |
| `/ds select blocks` | Player | Keep selected blocks, remove selected entities |
| `/ds select entities` | Player | Keep selected entities, remove selected blocks |
| `/ds select invert` | Player | Invert current non-air block membership inside the stored region |
| `/ds select remove <material-or-entity-type>` | Player | Filter matching current selected objects |
| `/ds select filter <material-or-entity-type>` | Player | Alias of select remove |
| `/ds select cancel` | Player | Cancel a running region scan, or report none running |
| `/ds anchor set` | Player | Use current player location and facing as explicit Anchor |
| `/ds anchor` or `/ds anchor info` | Player | Show Anchor world, coordinates, yaw, and pitch |
| `/ds anchor clear` | Player | Remove the explicit selection Anchor |
| `/ds info <decoration>` | Any permitted sender | Show name/ID, counts, world, timestamps, and shortened semantic checksum |
| `/ds list` | Any permitted sender | List saved templates and simple active-record state |
| `/ds active` | Any permitted sender | List active records, marking records with absent objects |
| `/ds status <decoration>` | Any sender with base access | Show visible/absent counts or pending recovery |
| `/ds changes <decoration>` | Player | Manually compare the visible tracked home template and show changes |
| `/ds check <decoration>` | Player | Alias of changes |
| `/ds scan <decoration>` | Player | Alias of changes |

### Template and world operations

| Command | Sender | Behavior |
|---|---|---|
| `/ds save <name> [options]` | Player | Save current effective selection; an existing name normally updates |
| `/ds update <name> [options]` | Player | Explicit update path |
| `/ds edit <name>` | Player | Resolve current home objects into a deliberate edit selection |
| `/ds edit cancel` | Player | Exit the current edit and clear its selection |
| `/ds pack <name> [--keep-world]` | Player | Save/update and then remove or restore the relevant content |
| `/ds save <name> --hide` | Player | Save/update and follow the pack/removal path |
| `/ds delete <name>` | Any permitted sender | Delete template and detach deployments while retaining world objects |
| `/ds deploy <name> [home\|here] [--rotation <degrees>] [--force]` | Player or non-player for home | Place a Decoration, or Group when no same-named Decoration resolves |
| `/ds place ...` | Same as deploy | Alias of deploy |
| `/ds show ...` | Same as deploy | Alias of deploy |
| `/ds restore <name> [deployment-id-or-prefix] [--force]` | Any permitted sender | Restore the resolved Decoration instance or Group home targets |
| `/ds remove ...` | Same as restore | Alias of restore |
| `/ds hide ...` | Same as restore | Alias of restore |

Save/update/pack parsing recognizes `--hide` or bare `hide`, `--keep-world`, `--new`, `--overwrite`, and `--force`. `--new` suppresses the usual automatic existing-name update, so an existing file fails unless another explicit overwrite path is also requested. Save `--force` is an overwrite signal; it is not the deploy/restore force policy and does not have a separate capture permission override.

On a Decoration deployment, `home` is the default and `here` requires a player. `--rotation` accepts integer quarter-turn equivalents. A malformed numeric argument produces an invalid-number error. Not all extra arguments are strictly rejected: argument validation is implemented per command, so unrecognized trailing values must not be treated as documented features.

Without an explicit restore ID, exactly one active instance must resolve. Multiple active instances require an ID/prefix. An invalid explicit ID produces an error and never silently falls back to another instance. Recovery-required records receive recovery guidance instead of a false inactive result.

With `--force`, single-Decoration restore can also resolve an incomplete record by name/ID; multiple matching active/pending records remain ambiguous and require an ID. Forced Group commands handle the collected member records together. Cleanup can extend outside the requested region because a conflicting model and its upper blockers are restored as complete Deployments. Players receive `force.restored` messages with the closed names/IDs, and the console log records the same actions. A missing rollback snapshot is reported before other records in that prepared cleanup are removed.

### Groups

| Command | Behavior |
|---|---|
| `/ds group create <group>` | Create an empty Group |
| `/ds group delete <group>` | Delete the Group record |
| `/ds group add <group> <decoration>` | Add a saved Decoration to the ordered member list |
| `/ds group remove <group> <decoration>` | Remove a member |
| `/ds group info <group>` | Show name, member count, and member IDs |
| `/ds group list` | List Groups |
| `/ds group deploy <group> [--force]` | Deploy home members |
| `/ds group place <group> [--force]` | Alias of Group deploy |
| `/ds group show <group> [--force]` | Alias of Group deploy |
| `/ds group enable <group> [--force]` | Alias of Group deploy |
| `/ds group restore <group> [--force]` | Restore member home deployments |
| `/ds group hide <group> [--force]` | Alias of Group restore |
| `/ds group disable <group> [--force]` | Alias of Group restore |

These Group commands support permitted non-player senders. `group remove` edits membership; root `remove <group>` performs world restoration. There is no `group remove` world-operation alias.

### Inspection recovery and administration

| Command | Behavior |
|---|---|
| `/ds inspect <name\|id-prefix\|id>` | Inspect active or incomplete transaction details |
| `/ds recovery` or `/ds recovery list` | List incomplete transactions |
| `/ds recovery inspect <name\|id-prefix\|id>` | Same combined inspection lookup |
| `/ds recovery rollback <name\|id-prefix\|id>` | Force-restore the retained snapshot of an incomplete transaction |
| `/ds recovery accept <name\|id-prefix\|id>` | Keep current world state and close incomplete tracking |
| `/ds gui` | Open main GUI; player required |
| `/ds guide` or `/ds book` | Open localized guide; player required |
| `/ds language <auto\|en_US\|es_ES>` | Set or remove the player's persisted language override |
| `/ds reload` | Reload supported settings, languages, and visual configuration |
| `/ds version` | Show plugin, Minecraft, Paper, adapter, optional integration, and schema information |

Recovery operations and information commands can be used by permitted console and command blocks. For command blocks, omit the leading slash when entering `ds place festival_display`, `ds remove festival_display`, or `ds group enable christmas`. No online player is required for home placement/restoration. Player-only actions report that requirement.

### Legacy compatibility command paths

The `/ds decoration` compatibility router supports `create`, `save`, `update`, `edit`, `delete`, `info`, `list`, `pack`, `deploy`, and `restore` with their corresponding arguments. In particular, `/ds decoration create <name>` is a recognized create-only route. There is no implemented root `/ds create` dispatch in 0.1.17.

The older namespace is omitted from root completion, but remains executable and has subcommand suggestions when typed. Root words such as `place` and `hide` are not automatically valid as every legacy `decoration` subcommand.

### Completion

Completion includes root commands, modes, selection actions, region import categories, Anchors, saved template names, the edit target, Groups, Group subcommands, languages, recovery actions, and appropriate inspection/recovery names and IDs. Group add excludes current members and Group remove suggests only current members.

The implementation does not complete every flag, rotation, restore-instance position, or root Group name. Completion is not generally filtered by the sender's operation permissions. Displaying a suggestion therefore does not grant permission to execute it.

## 18 Complete permission reference

All declared nodes default to server operators. `decoswap.admin` declares every other node as a child. Base command execution allows `decoswap.use` or `decoswap.admin`; individual actions then apply their own checks.

| Permission | Actual role |
|---|---|
| `decoswap.use` | Base command access and GUI entry |
| `decoswap.help` | Help output |
| `decoswap.wand` | Receive the selector through command or GUI |
| `decoswap.select` | Selection commands, wand interaction, mode changes, undo, and deselect |
| `decoswap.anchor` | Anchor command set/info/clear |
| `decoswap.decoration.create` | Legacy explicit Decoration create path |
| `decoswap.decoration.save` | Ordinary save command entry |
| `decoswap.decoration.update` | Explicit update command and explicit edit entry |
| `decoswap.decoration.delete` | Template deletion and GUI delete confirmation |
| `decoswap.decoration.pack` | Pack/save-and-hide entry and GUI original save/removal |
| `decoswap.decoration.deploy` | Decoration placement |
| `decoswap.decoration.restore` | Normal Decoration/active-entry restoration |
| `decoswap.decoration.info` | Template info/list, active list, and GUI template information |
| `decoswap.decoration.changes` | Manual change scans and automatic change-report audience |
| `decoswap.group.create` | Group creation |
| `decoswap.group.edit` | Group add/remove/info/list and GUI Group icon edits |
| `decoswap.group.delete` | Group deletion |
| `decoswap.group.deploy` | Group placement |
| `decoswap.group.restore` | Group restoration |
| `decoswap.capture.inventory` | Block InventoryHolder template capture when enabled globally |
| `decoswap.capture.commandblock` | Command-block template capture when enabled globally |
| `decoswap.capture.dangerous` | Structure-block and spawner template capture when enabled globally |
| `decoswap.deploy.force` | Restore old blocking/home/pending records before forced placement |
| `decoswap.restore.force` | Overwrite block conflicts and restore newer blocking deployments in order |
| `decoswap.recovery` | Root inspect, recovery inspect/list/rollback/accept |
| `decoswap.reload` | Configuration/language reload |
| `decoswap.admin` | Administrative child-node grant and normal action-check fallback |

### Enforcement details

The permission names do not form a complete role or ownership system. Templates and Groups are global plugin data; creator identity is metadata, not an enforced per-template ACL.

`/ds save <existing-name>` begins with the ordinary save permission and can then automatically become an update. The command does not recheck the update node after that promotion. `--overwrite` and save `--force` likewise do not introduce their own node. Granting save therefore permits more than creation of new unique names in the current implementation.

`/ds status`, `/ds version`, language selection, and guide opening do not add the info/help nodes beyond base access and player checks where relevant. Merely browsing some menus also differs from clicking an operation that checks its node. ANCHOR wand mode uses selection permission, while `/ds anchor ...` uses the Anchor node.

Explicit force checks use `hasPermission` for the specific force node. The admin grant normally supplies it through declared children; a permission configuration explicitly denying a child can still block force. Capture code checks the exact capture nodes. API consumers invoke services without the command permission checks and must enforce their own authorization policy.

Older repository permission wording labels some creation or sensitive capture nodes as reserved. The current legacy create router and `BlockSerializerRegistry.validateSensitive` actively check the nodes described here. Entity inventories, equipment, snapshots, and command minecarts are outside those block-specific capture gates.

## 19 Complete configuration reference

The bundled file is `src/main/resources/config.yml`; the server copy is `plugins/DecoSwap/config.yml`. Appendix A reproduces its full current contents. Values below are defaults, not a performance guarantee or server certification.

### Metadata language and selection

| Key | Default | Effective behavior |
|---|---|---|
| `config-version` | `2` | Resource metadata; not the Decoration binary schema |
| `plugin-version` | `0.1.17` | Bundled configuration metadata; the actual plugin version comes from built plugin metadata |
| `language.default` | `en_US` | Default language, including non-player senders |
| `language.fallback` | `en_US` | Fallback locale choice; missing message fallback ultimately uses bundled English |
| `language.auto-detect-client-locale` | `true` | Allow client locale resolution after any manual player override |
| `selection.selector-material` | `BLAZE_ROD` | Marked selector item material |
| `selection.max-region-volume` | `1000000` | Inclusive region volume limit, clamped to 1–20,000,000 |
| `selection.max-blocks` | `500000` | Normal manual/imported block selection limit, clamped to 1–2,000,000 |
| `selection.max-entities` | `10000` | Normal entity selection limit, clamped to 1–100,000 |

Locale syntax is validated as two lowercase letters, underscore, and two uppercase letters. Only `en_US` and `es_ES` bundles are actually loaded. Invalid material names fall back to defaults; a valid Material is not additionally checked for suitability as a visual block or functional selector item.

### Visuals

| Key | Default | Effective behavior |
|---|---|---|
| `visuals.enabled` | `true` | Gate permanent selection/change rebuilds; target refresh currently has no separate check |
| `visuals.block-outline-limit` | `200` | Cap exact merged block cuboids per block-outline render call; clamped 0–2000, but renderer uses at least 1 |
| `visuals.entity-outline-limit` | `200` | Cap selected entity outlines; clamped 0–2000; zero suppresses that selected-entity loop |
| `visuals.detail-radius` | `48` | Loaded and clamped 4–256, but not consumed by the renderer |
| `visuals.region-outline` | `true` | Present in YAML; no corresponding runtime gate is implemented |
| `visuals.anchor-gizmo` | `true` | Present in YAML; no corresponding runtime gate is implemented |
| `visuals.labels` | `true` | Present in YAML; no corresponding runtime gate is implemented |
| `visuals.line-material` | `LIGHT_BLUE_STAINED_GLASS` | Selected block/region line material |
| `visuals.entity-line-material` | `LIME_STAINED_GLASS` | Selected entity line material |
| `visuals.changed-line-material` | `RED_STAINED_GLASS` | Change line material |
| `visuals.anchor-material` | `GOLD_BLOCK` | Anchor marker/facing-guide material |

### Operations snapshots and conflicts

| Key | Default | Effective behavior |
|---|---|---|
| `operations.blocks-per-tick` | `2500` | Placement/restore block batch and region position traversal budget; clamped 1–100,000 |
| `operations.entities-per-tick` | `100` | Placement entity spawning budget; clamped 1–10,000 |
| `operations.save-async` | `true` | Write captured templates asynchronously; world capture remains on the server thread |
| `snapshots.archive-completed` | `true` | Archive completed rollback snapshots instead of deleting them for normal completion/detachment; recovery accept explicitly archives |
| `conflicts.restore-policy` | `ABORT` | ABORT, WARN_AND_SKIP, or FORCE; invalid values fall back to ABORT |
| `deployments.allow-overlap` | `false` | Permit layered block ownership during normal placement; normal restoration still follows stack order and forced restoration resolves blockers |
| `deployments.allow-duplicate-home` | `false` | Permit additional home placements subject to separate overlap/recovery checks |
| `groups.rollback-on-failure` | `true` | Declared YAML option; current Group deploy failure rollback is unconditional |

Entity removal during restore, relationship rebuilding, initial block capture, conflict scans, and the final region entity query are not all spread out by the entity/block application budgets. The budgets do not mean every stage of every operation is asynchronous or bounded to that amount of work each tick.

### Capture and backups

| Key | Default | Effective behavior |
|---|---|---|
| `entities.capture-non-persistent` | `false` | Expand normal entity selection eligibility; decoration-type exceptions and excluded effects remain as described earlier |
| `entities.capture-scoreboard-tags` | `true` | Store semantic tag list; does not scrub full snapshot data |
| `blocks.capture-inventories` | `true` | Retain block template item maps; enabled capture also requires block inventory permission |
| `blocks.capture-pdc` | `true` | Retain block template PDC bytes; entity PDC follows its own capture path |
| `dangerous-data.command-blocks` | `false` | Global gate in addition to command-block capture permission |
| `dangerous-data.structure-blocks` | `false` | Global gate in addition to dangerous capture permission |
| `dangerous-data.spawners` | `true` | Global gate in addition to dangerous capture permission |
| `backups.enabled` | `true` | Enable automatic template backups at applicable boundaries |
| `backups.keep` | `10` | Template backup retention count per filename-prefix group; clamped 1–100 |
| `backups.before-update` | `true` | Back up the previous template payload before update |
| `backups.before-delete` | `true` | Back up the previous template payload before deletion |
| `backups.before-migration` | `true` | Back up an older schema template before migration |

### Integration diagnostics and sound

| Key | Default | Effective behavior |
|---|---|---|
| `integrations.easyarmorstands` | `true` | Enable startup detection/reporting of an enabled EasyArmorStands plugin; semantic entity support exists independently |
| `logging.verbose` | `false` | Present in YAML; no runtime verbose-logging switch consumes it |
| `sounds.enabled` | `true` | Selection sounds and the player command completion sounds using this setting |

### Reload boundaries

Reload merges config defaults, reloads configuration/language resources and player language overrides, updates relevant service settings, and rebuilds online editor visuals. It does not reload the JAR, reload Decorations/Groups from edited data files, recreate all services, or replace the EasyArmorStands hook object instantiated at startup. A changed integration-detection flag therefore needs restart to affect that cached diagnostic hook.

Unknown YAML keys are preserved by the merge but are not automatically implemented features. Options declared but unused above must not be advertised as working controls.

## 20 Languages messages and resource updates

English `en_US` and Spanish `es_ES` are loaded from the plugin's `lang` directory. Player language resolution uses a valid manual override first, then the client locale when automatic detection is enabled, then the configured default/fallback and an available language. Spanish client variants beginning with `es` can resolve to `es_ES`. Non-player senders use the default language.

`/ds language auto` removes an override. Explicit overrides persist by player UUID in `players.yml` and survive reconnects. Adding an arbitrary extra locale file does not make it a loaded language: the current service explicitly loads the two bundled locale names.

Messages use Adventure Components and MiniMessage syntax. The message-send helper adds the configured prefix; direct component uses such as GUI labels, action bars, book pages, and individual help lines have their own presentation. Newline-separated lore is split into individual components. Ordinary string placeholders are inserted unparsed, while Component placeholders preserve their formatting. UUID objects receive copy-to-clipboard and insertion actions.

Message families cover errors and permissions, wand/modes/selection, Anchors, save/edit/pack/delete, changes and entity status, deployment progress/results, active/status, Groups, recovery/force cleanup, GUI navigation/actions/icons, guide pages, help, language selection, reload, version information, and readable state/value labels. Appendix B reproduces the exact bundled English keys and strings.

### Default merging

On startup and relevant reloads, `ResourceUpdater` compares three versions of a YAML leaf: the current server value, the previous bundled default stored in a sibling `.defaults.yml`, and the new bundled value. It adds missing leaves, updates values that still match the old default, and retains administrator-modified values. Unknown server keys are kept.

Before a merge changes a file, a dated sibling `.bak-<timestamp>` is created. Updated YAML is written through `AtomicFiles`, and the default snapshot is refreshed. First creation copies the bundled file and creates its default snapshot. Without a previous default snapshot, existing values cannot generally be identified as unchanged old defaults, so they are retained while missing keys are added.

This updater handles configuration and the two language resources. Groups and player preference files have different persistence paths. YAML serialization can normalize formatting; the updater preserves bundled leading header comments where applicable rather than promising exact preservation of every original comment or whitespace choice.

## 21 Files storage and binary formats

### Data directory

The operational root is `plugins/DecoSwap/`:

```text
config.yml
config.yml.defaults.yml
config.yml.bak-<timestamp>
groups.yml
players.yml
lang/en_US.yml
lang/en_US.yml.defaults.yml
lang/en_US.yml.bak-<timestamp>
lang/es_ES.yml
lang/es_ES.yml.defaults.yml
lang/es_ES.yml.bak-<timestamp>
decorations/<safe-id>/meta.yml
decorations/<safe-id>/data.dswap
snapshots/<deployment-uuid>.dsnap
transactions/<deployment-uuid>.expected
transactions/<deployment-uuid>.yml
transactions/archive/<deployment-uuid>-<epoch-milliseconds>.yml
backups/<safe-id>-<timestamp>.dswap
backups/<safe-id>-pre-migration-<timestamp>.dswap
backups/completed-snapshots/<deployment-uuid>.dsnap
```

The repository declares a `quarantine` path, but does not implement automatic relocation of invalid templates into it. Invalid content is logged and left in place.

### Template metadata

`meta.yml` exposes format/schema, template UUID and safe ID, display name, creator UUID/name, created/modified times, source Minecraft/DecoSwap versions, home world UUID/name, an Anchor list of x/y/z/yaw/pitch, block/entity counts, description, tags, and semantic checksum.

`data.dswap` is the authoritative complete Decoration payload loaded by the repository. Editing `meta.yml` alone does not modify that payload's template data. Bounds are recomputed from records on decoding instead of being separately serialized in the current binary payload.

### Binary structure

Files are GZIP streams. After decompression, Decoration payloads start with magic `0x44535750` (`DSWP`) and format version 1. Snapshot/expected payloads start with `0x44534E50` (`DSNP`) and format version 1. The magic is inside compression, not a promise about the first uncompressed-looking bytes of the on-disk file.

A Decoration payload writes, in order: magic/format, template UUID, ID, display name, schema version, optional creator UUID, creator name, creation/modification epoch milliseconds, source Minecraft/plugin strings, Anchor fields, description, tags, checksum, block records, and entity records. A snapshot/expected payload writes magic/format and its block records.

UUIDs use two longs. Optional UUIDs/local leash IDs have presence booleans. Strings use a four-byte length followed by UTF-8 bytes. Binary fields use a four-byte length followed by raw bytes. String maps and item maps are encoded with sorted keys. Lists use counts followed by their elements.

| Read field | Maximum accepted value |
|---|---|
| Block count | 2,000,000 |
| Entity count | 100,000 |
| Passenger count per entity | 10,000 |
| String/property/item map count | 100,000 |
| String-list count | 100,000 |
| One UTF-8 string length | 16,777,216 bytes |
| One binary field length | 64,000,000 bytes |

Negative lengths/counts and values over these bounds throw I/O errors. These are per-field/read bounds, not a total decompressed-file or heap-memory budget. Unknown newer binary/schema versions are rejected. Schema 0 has an explicit migration to schema 1 that retains the record content and updates its schema marker; other unsupported schema migrations fail.

### Transaction journals

Journal YAML format 1 stores `transaction-id`, `type`, `state`, Decoration UUID/name, nullable actor, nullable Group, created/updated timestamps, target world and x/y/z/yaw/pitch, rotation, error, `spawned.<local-id>` UUIDs, and optional `entity-locations` maps containing absolute x/y/z in the target world.

Expected block coordinates/fingerprints are reconstructed from the companion `.expected` records and target Anchor. Spawned UUIDs and recorded entity locations are reconstructed from YAML. Legacy journals without `entity-locations` remain readable; the engine can derive locations from the saved template. New chunks reached by eligible tracked entity teleport events are added to the location history. History is by chunk discovery, not a continuous full movement recorder.

Transaction scanning logs malformed journals and skips them. Missing/corrupt data is not reconstructed from a live model with a claim of perfect recovery. Forced preparation reports missing snapshot files before it starts removing its prepared set of conflicts; an invalid file discovered while decoding can still fail an operation.

### Fingerprints and equality

Block SHA-256 fingerprints include BlockData, sorted semantic properties, PDC bytes, and sorted item slots with their bytes. Restore uses this supported-content comparison.

Entity SHA-256 fingerprints include local ID, type, relative position, yaw/pitch, sorted properties, sorted tags, passenger order, leash reference, PDC, and semantic named item bytes. `_entity.snapshot` is excluded.

The whole-Decoration checksum includes ordered block membership and block fingerprints, plus entity local ID/type/position/properties/PDC/semantic item bytes. Its entity portion does not include every separately stored entity field, such as yaw/pitch/tags/relationships. It is not a cryptographic validation of the entire file, is not used as a signature/authentication mechanism, and is not independently recomputed to reject every checksum mismatch during load.

`BlockRecord.equals` compares item key membership but not all item byte values. Content checks must use the appropriate fingerprint/comparison logic rather than assume Java record equality proves full inventory equality. PDC byte arrays are defensively copied; item byte-array values inside copied maps are not all deep-copied immutable objects.

### Atomic writes backups and retention

`AtomicFiles.write` creates parent directories, writes a uniquely named sibling temporary file, forces its file channel, and attempts atomic replacement. If atomic move is unsupported, it falls back to ordinary replacement. A finally block deletes the temporary file. This protects individual file replacement; a template's binary and metadata files, or several transaction files, are not one indivisible multi-file transaction.

Template update/delete/migration can copy the previous binary payload to `backups`. Pruning after save keeps the configured count by the repository's filename-prefix grouping and modification time. Delete/migration paths do not each independently run every pruning step. Completed snapshots and archived journals have their own directories and are not governed by that same template backup count. Resource merge backups also have no automatic pruning in this implementation.

Completing a snapshot removes the companion expected file, then archives or deletes the rollback snapshot. Journals are moved to `transactions/archive`. Recovery accept explicitly archives its snapshot; normal restore/detach use the configured snapshot policy. Player language preferences use the YAML save API directly, rather than `AtomicFiles`.

## 22 Architecture lifecycle threading and performance

### Main responsibilities

```mermaid
flowchart LR
    Input[Wand and commands] --> Selection[SelectionManager]
    Selection --> Capture[DecorationService]
    Capture --> Templates[DecorationRepository]
    UI[GUI commands and Bukkit API] --> Engine[DeploymentEngine]
    Templates --> Engine
    Groups[GroupService] --> Engine
    Engine --> Snapshot[SnapshotStore]
    Engine --> Journal[TransactionJournal]
    Engine --> World[Paper world blocks and entities]
    Monitor[ChangeMonitor] --> Capture
    Monitor --> Visuals[VisualService]
    Selection --> Visuals
```

### Startup

`onLoad` initializes the six DecoSwap NamespacedKeys. `onEnable` writes/merges config defaults, creates the initial Groups file if absent, loads PluginConfig and languages/preferences, reports capabilities, loads templates and Groups, creates serializers/storage, and loads Deployment journals.

It then creates the selector and visual services, cleans loaded orphan visuals, starts target refresh, registers the selection listener, creates the capture/change monitor/Group/guide/GUI services, detects the optional EasyArmorStands plugin, registers command execution/completion, and publishes the Bukkit API service at `ServicePriority.Normal`. Logs report the plugin version, server, loaded Decoration/Group counts, and readiness.

### Runtime state and thread boundaries

The engine keeps active records, ownership stacks, busy Decoration UUIDs, recovery entries, and latest transaction details in memory. Inspectable details include running APPLYING/RESTORING stages. A busy flag belongs to its operation; a rejected second request must not clear the first one's flag.

World reads, entity/block application, visuals, and Bukkit event operations follow the server's primary-thread model. Engine deploy, restore, home synchronization, conflict preparation, and forced multi-restore marshal their operational entry where implemented. The architecture is not a Folia region-scheduler implementation, and API getters/mutable records are not a general thread-safe data service.

Template repository writes after capture, deployment snapshot preparation/reading, and snapshot membership rewrites use CompletableFuture worker tasks. Critical journal transitions also occur synchronously at relevant world-operation boundaries. A returned future lets callers receive success or failure without blocking world ticks. Calling `join()` on a pending world operation from the server thread can prevent its scheduled work from progressing.

The GUI's custom-icon chat capture receives an asynchronous chat event and schedules the application onto the server thread. Other consumers should likewise schedule subsequent world/player work rather than assume an arbitrary future continuation is a safe thread context.

### Performance characteristics

- The application batch limits reduce long placement/restore runs, but initial block capture and conflict comparison can still process the entire membership synchronously.
- Region traversal is batched; chunk loading, its final entity enumeration, and the final selection merge have different costs.
- Entity spawning is budgeted, while entity removal and relationship linking have no equivalent per-tick removal/link budget.
- Main-thread chunk loading and plugin chunk tickets are used during operations. Entity locations can cause chunks away from the Anchor to load.
- Display outlines are real entities: one box is 12 line Displays, and selected/changed block renders have separate caps.
- Greedy meshing reduces filled rectangular selections but requires membership traversal and temporary collections. Undo states and staged region sets also consume memory.
- Target refresh runs every five ticks; queued change checks run every 10 ticks and can compare a model separately for multiple online administrators.
- Template data, snapshots, and binary compression use in-memory byte arrays during encoding/decoding. The maximum selection values are protective bounds rather than recommendations for simultaneous large captures.
- Forced cleanup can restore several complete models and their dependency chain before placing replacements. It is not one constant-time collision toggle.
- Archived snapshot/journal/resource backup growth requires an operator retention plan outside the template backup limit.

The implementation has no benchmark-derived promise of a fixed placements-per-second rate, zero TPS impact, or complete asynchronous world editing.

### Disable and reload

Disable stops/removes editor visuals and unregisters Bukkit services. It keeps deployment files and does not automatically revert placed world content. Scheduled plugin tasks follow Bukkit's plugin lifecycle. Reload updates supported settings and language resources as described in section 19; it does not reconstruct all runtime services from their data files.

## 23 Developer API and events

### Bukkit service

The plugin registers `es.mrdino.decoswap.api.DecoSwapAPI` through Bukkit ServicesManager. Another plugin can obtain it using `Bukkit.getServicesManager().load(DecoSwapAPI.class)` after DecoSwap is enabled. Declare the appropriate dependency/load order in the consumer. No published Maven coordinate for an external API artifact is configured in this project; a local compile-only JAR dependency is one available development approach.

| Method | Return and behavior |
|---|---|
| `getDecoration(String name)` | `Optional<Decoration>` using normalized lookup |
| `getDecorations()` | Collection copy of saved Decoration references |
| `getGroup(String name)` | `Optional<DecorationGroup>` |
| `getGroups()` | Collection copy of Group references |
| `deployDecoration(Decoration, Anchor, Rotation, Player actor)` | `CompletableFuture<Deployment>`; delegates to core deploy with no Group ID and no overlap force |
| `restoreDeployment(UUID deploymentId, Player actor, boolean force)` | `CompletableFuture<DeploymentEngine.RestoreResult>`; resolves an active Deployment by exact UUID, then restores it; force can resolve upper blockers |
| `isDecorationActive(UUID decorationId)` | Whether an active registered instance exists; not a physical visibility proof |
| `getActiveDeployments()` | Collection copy of current active Deployment references |

Actor can be null for non-player operations. An unknown active Deployment ID returns a failed future. Recovery lookup by name/prefix, Group world operations, saving selections, and conflict-preparation methods are not methods of this service interface, even though underlying implementation classes have additional methods.

The API does not run command permission checks for the caller. Consumer plugins are responsible for their own permissions, trust boundaries, main-thread use, and failure handling. Collections are copied, but Deployment and Group instances are live mutable objects; treating a returned collection as unmodifiable does not make every contained object immutable or durably save mutations.

### Example consumer code

These examples describe the API technically. Reuse of project code is governed by PolyForm Noncommercial License 1.0.0, including its permitted-purpose and notice requirements; these examples do not grant a separate commercial license.

The following belongs in a consumer JavaPlugin method after service availability:

```java
DecoSwapAPI api = Bukkit.getServicesManager().load(DecoSwapAPI.class);
if (api == null) {
  getLogger().warning("DecoSwap service is unavailable");
  return;
}
Decoration model = api.getDecoration("festival_display").orElseThrow();
api.deployDecoration(model, model.homeAnchor(), Rotation.NONE, null)
    .whenComplete((deployment, failure) ->
        Bukkit.getScheduler().runTask(this, () -> {
          if (failure != null) {
            getLogger().log(java.util.logging.Level.WARNING,
                "Decoration placement failed", failure);
          } else {
            getLogger().info("Placed deployment " + deployment.id());
          }
        }));
```

Required types are `org.bukkit.Bukkit`, `es.mrdino.decoswap.api.DecoSwapAPI`, `es.mrdino.decoswap.decoration.Decoration`, and `es.mrdino.decoswap.util.Rotation`. A consumer can restore the returned deployment ID later through the API. Do not synchronously wait for that pending future on the server thread.

### Events

| Event | Payload accessors | Cancellable | Firing scope |
|---|---|---|---|
| `DecorationPreDeployEvent` | `decoration()`, `target()` | Yes | Before core placement |
| `DecorationDeployEvent` | `decoration()`, `deployment()` | No | Completed core placement |
| `DecorationPreRestoreEvent` | `deployment()` | Yes | Before a restore attempt |
| `DecorationRestoreEvent` | `deployment()`, `missingEntities()`, `skippedConflicts()` | No | Completed restoration |
| `DecorationSaveEvent` | `decoration()`, `actor()` | No | Save completion in the command workflow |
| `DecorationPackEvent` | `decoration()`, `actor()` | No | Command pack path and GUI original pack completion |
| `GroupDeployEvent` | `group()` | No | Successful Group deployment chain |
| `GroupRestoreEvent` | `group()` | No | Successful Group restoration chain |

These Bukkit Event classes expose normal static HandlerLists. Their accessors use the names above, not assumed JavaBean `getDecoration()` names. Pre-events permit cancellation, not replacement of their final target/model fields.

Directly calling a lower-level capture/repository method does not imply every command-layer Save/Pack event will fire. There are no declared dedicated delete, recovery-accept, selection-change, or pre-save events. Forced cleanup fires the actual restoration events for its retired Deployments before final replacement events. Protection integration can use the exposed pre-events, but no WorldGuard-specific hook is supplied.

### Serializer and engine extension boundaries

Block/entity registry classes expose `register`, but current dispatch selects the first supporting serializer and built-in catch-all serializers are already registered. Appending a new serializer does not automatically override those catch-alls. The Bukkit API service exposes no serializer-priority configuration.

The engine additionally exposes placement preparation and `restoreAllForced` for internal coordinated operations. Its raw `deploy(..., forceOverlap)` permits layering; command-level `deployForced` performs replacement cleanup. Its `restoreOnly(..., force)` can override changed-block conflicts while preserving the ownership-order check; public `restore(..., force=true)` can automatically restore upper blockers. Consumers must distinguish these semantics and avoid mutating ownership/expected maps behind ongoing operations.

## 24 Compatibility and optional plugins

### Server versions

The legacy export uses Paper 1.21.4 as its compile baseline and Java 21 as its bytecode target. Separate modern exports compile against Paper `26.1.2.build.74-stable`, `26.2.build.135-stable`, and `26.3.build.223-stable`, emitting Java 25 bytecode. Their declared API versions are `26.1`, `26.2`, and `26.3`. Individual JARs include their target family in the filename and manifest.

`BaselineCapabilities` matches only 1.21 patches 4–11 or the 26.1/26.2/26.3 families, and checks that the loaded export targets that same family. Malformed/pre-release strings and unrelated major/minor versions are rejected. Adapter reporting names the selected family. An invalid pairing disables startup with a clear message before loading or changing persistent plugin data. The API matrix checks every published 1.21.4–1.21.11 line and the configured 26.1.1, 26.1.2, 26.2, and 26.3 APIs; it does not certify unknown future patches or all live implementations.

The code avoids direct NMS imports and external plugin class linkage. Namespaced registry identities and semantic fallbacks reduce coupling, but Paper entity snapshot strings, ItemStack/PDC formats, deprecated APIs, registry differences, and concrete block-state class strings can still vary between releases.

### EasyArmorStands

The optional plugin is found by the exact Bukkit name `EasyArmorStands` and must be enabled when the hook is instantiated. Detection caches the plugin reference and reports its version. There is no direct dependency on EasyArmorStands classes, no separate editor-data API adapter, and no version-branch enforcement in the current runtime detector.

Compatibility comes mainly from capturing the resulting Bukkit/Paper armor stands, displays, transformations, item bytes, PDC, tags, and snapshots, plus targeting their origins/pivots. This supports models edited by EasyArmorStands without requiring the external editor at runtime. Compatibility with a particular editor release and its additional private state still needs that combination tested.

The integration flag controls startup diagnostic detection. Generic armor stand/Display serialization and selection remain available independently. Holding an unrelated EasyArmorStands tool does not activate DecoSwap's selector handlers because DecoSwap identifies its own marked item.

### Temporary lighting exclusions

The exact PDC markers excluded by `DecorationEntities` are:

```text
trpserveredition:beam_display
strobelights:strobe_marker
strobelights:offscreen_light_proxy
strobelights:camera_flash_marker
strobelights:throwable_flash_light
strobelights:discovery_light_proxy
strobelights:strobe_display
```

Presence of one of these keys is enough for exclusion. These effects cannot be newly selected/captured, treated as replacement candidates for saved decoration entities, counted as selected extras, removed through either pack-selection overload, or queued as ordinary lighting-teleport changes. DecoSwap visual helpers are separately excluded with `decoswap:visual`.

The implementation does not exclude every entity in those plugin namespaces. Ordinary non-persistent Displays and editor handles without the exact effect markers remain eligible. TRPServerEdition and StrobeLights do not need to be declared dependencies for these marker checks.

### Other systems

WorldEdit, FAWE, ProtocolLib, WorldGuard, schematic plugins, databases, custom resource packs, custom-item platforms, economy plugins, and PlaceholderAPI are not required or integrated here. There is no built-in cron/calendar scheduler, cross-server synchronization, template marketplace, or schematic import/export command. Command blocks and external plugins using the API can provide their own automation.

There is no declared Folia support or independent plain-Spigot certification. A Paper-derived distribution is not automatically certified merely because it shares the API. Client-side texture rendering and another plugin's protection/event policy can also affect the result independently of template storage.

## 25 Automated tests and server validation

The completed 0.1.17 compatibility matrix ran **286 cases on each of 12 Paper APIs: 3,432 executions, with zero failures, zero errors, and zero skipped cases**. The test stack uses JUnit Jupiter 5.11.4, AssertJ 3.27.3, Mockito 5.23.0, and ASM 9.9. The baseline uses Java 21; modern API fixtures run on the installed Java 26 toolchain with Java 25-targeted plugin classes.

| Test suite | Cases | Main coverage |
|---|---:|---|
| `CoreLogicTest` | 18 | Rotations, Anchors, names, Groups/icons, codec, migration, fingerprints, clearing, and exact block meshing |
| `ResourceTest` | 2 | Matching language keys and parseable plugin/config resources |
| `PaperVersionCompatibilityTest` | 49 | Requested version ranges, malformed/unrelated versions, export-family matching, and rejection before persistent data access |
| `PublicApiLinkageTest` | 1 | Compiled Bukkit/Paper/Adventure/JOML method, constructor, field, method-handle, and class/interface references against each runtime API |
| `DecoSwapCommandTest` | 81 | Command aliases, non-player actors, permissions, force routing, inspection, prefixes, completion, status, and pending restore |
| `LightingCompatibilityTest` | 13 | Exact effect exclusions, ordinary entities, targeting eligibility, monitor scheduling, and rejection of stale selected effects |
| `DecorationServiceLightingTest` | 11 | Capture, matching, reports, updates, and packing exclusions without hiding real changes |
| `DecorationServiceWaterloggingTest` | 4 | Explicit waterlogged BlockData through relevant capture/update paths |
| `DeploymentEngineVisibilityTest` | 4 | Recomputed visibility, a single remaining block, empty deployments, and content beyond the former sample boundary |
| `DeploymentEngineLifecycleTest` | 28 | Real snapshot/journal files, simulated restart, failures, busy ownership, entity chunk tracking, force cleanup chains, Group replacement, legacy empty-lock rollback recovery, internal restoration boundaries, and progress cleanup |
| `GroupServiceTest` | 8 | Member force propagation, whole-Group preparation, hidden member cleanup, and normal pending-recovery behavior |
| `LanguageServiceTest` | 1 | UUID component copy actions across both languages |
| `SelectionModeTest` | 14 | Mode switching, Shift + F, region union, individual removals, limits, cancellation/errors, undo, filtering, and combined save/reload |
| `BlockSerializerRegistryTest` | 24 | Canonical block properties, rotation/application, sensitive category checks, and template/rollback policy distinctions |
| `ContainerLockSerializationTest` | 17 | Existing empty-lock snapshots, capture/codec/restore across eleven container interfaces, missing lock fields, named keys, whitespace, and color codes under the Paper 1.21.4 codec constraint |
| `SkullProfileCodecTest` | 3 | Distinct signed head textures, texture-only identity, and legacy profile records |
| `ArmorStandEntitySerializerTest` | 4 | Supported equipment slots, poses/locks, old records, and Mob drop chance behavior |
| `DisplayEntitySerializerTest` | 4 | Empty/null item handling and item Display save/reload/application with metadata |

The lifecycle and some capture tests use actual temporary disk repositories/codecs while mocking Paper world/entity APIs. Restart tests rebuild services from saved files; they do not launch an actual Paper server process. The automated result does not certify live clients, every entity subtype, every Paper version, or a particular installed EasyArmorStands release.

The container-lock fixture models the null-rejecting encoding constraint in the exact Paper implementation identified in the supplied server log. Before the fix, 14 of its 17 cases failed with a NullPointerException at update; the three nonempty-key cases passed. Debugger evidence showed a captured `lock` entry with value `""` reaching `BlockSerializerRegistry.apply` and the container update. After the fix, all 17 pass. The additional lifecycle test uses the real block serializer with disk snapshots/journals to recover an old empty-lock record after a simulated restart, force-deploy the Group, and force-restore its original unlocked barrel. These are automated fixtures rather than a live Paper server run.

The manual matrix is `MANUAL_TESTING.md`. It covers selection and private visuals with multiple players, supported block/entity families, four rotations, wet/dry BlockData, custom heads, original pack versus tracked restore, active edits, deletion, lighting plugins, force Groups, interrupted transaction stages, unloaded/moved entities, GUI/icons/guide, languages, resource updates, console/command blocks, and target server versions.

For a server validation record, retain the exact server build, Java version, plugin version/JAR checksum, optional plugin versions, relevant configuration, tested workflow, and differences observed. [CHANGELOG.md](CHANGELOG.md) records the initial snapshot, verified working builds, and changes without reliable individual version assignments. It does not invent missing public release dates or intermediate history. The export's `compatibility-report.json` records exact API pins and completed cases; no benchmark dataset is established by these tests.

## 26 Troubleshooting and operational examples

| Symptom or question | Explanation and useful action |
|---|---|
| A marked region shows zero exact objects | Corners are stored before importing members. Leave REGION, save in REGION, or explicitly import it. Wait for the scan to finish. |
| Objects disappear when switching modes on an older build | 0.1.17 incorporates the region before leaving and retains exact selections. Confirm the loaded version with `/ds version` after replacing the JAR and restarting. |
| Removed region members return | New corners or explicit import request a new union. Ordinary return-to-REGION/save preserves removals after a successful import. |
| Saving still keeps old template members | Outside an explicit edit session, hidden/non-active template updates merge. Use `/ds edit` on resolvable current content for deliberate membership removal. |
| An empty selection cannot accept active edits | A visible tracked home model can resolve its complete content on save. Untracked or non-home models do not use that same active-home resolution. |
| Another deployment blocks placement but nothing appears visible | Old records, valid invisible/marker entities, non-air replacement blocks, or incomplete operations can reserve coordinates. Inspect the named/ID record and use the authorized forced cleanup path when replacement is intended. |
| Force-place a blocked Group | `/ds group deploy <group> --force` or `/ds place <group> --force` restores old recorded blockers/home/pending members before placing the complete Group. |
| Paper 1.21.4 restore fails with `LockCode`, `DataComponentPredicate`, and `BarrelBlockEntity` in the NullPointerException stack | Version 0.1.14 and later convert empty saved container locks to null before updating the block state. Replace the runtime JAR, restart, confirm `/ds version`, and retry `/ds group deploy <group> --force` or the intended forced restore. Existing snapshots remain usable; the pending transaction can be retried. |
| Force-hide a Group | `/ds group restore <group> --force` or `/ds remove <group> --force` restores home/pending member records and newer dependencies. |
| Force restores objects outside the selected Group area | Blockers are complete Deployments, and their upper blockers may extend farther. Whole-model restoration is intentional; names/IDs are reported. |
| A record says busy | An operation owns the Decoration's busy flag. Inspect current transaction details; force does not discard a running APPLYING operation. |
| Inspect says no match | Inspect accepts recorded names, exact IDs, and unique prefixes. Check the loaded build and correct reference/list; rollback/accept intentionally search only recovery records. |
| More than one instance matches | Use an exact UUID or a longer unique prefix. Commands do not pick an arbitrary active/pending instance. |
| Restore stops with changed blocks | Inspect the conflict, preserve the edit through save if intended, or use authorized `--force` to restore the retained baseline. |
| A forced cleanup reports a missing snapshot | Its original rollback data is unavailable. Inspect the identified transaction and restore its files from a backup, or explicitly choose recovery accept for a pending record when keeping current world state is intended. Force does not invent the missing baseline. |
| A world is missing | The stored target uses a world UUID. Make the correct world available; matching a display name alone does not replace that identity. |
| A saved original is incomplete in the GUI | The original hide requires complete resolvable counts and matching block materials. Reconcile the original or explicitly edit/save its intended membership. |
| EasyArmorStands object cannot be clicked | Hold the marked DecoSwap selector in OBJECT mode and aim at the entity's origin/pivot; inspect eligibility and whether the object is an excluded runtime effect. |
| Empty displays or invisible stands still count as present | Physical tracking checks live UUID validity, not whether a player currently sees rendered content. Forced replacement closes the recorded model and its tracked entities. |
| Container/command/spawner capture is denied | Check the relevant configuration gate and exact capture permission; block inventory and dangerous categories have different requirements. |
| Full state does not survive a server upgrade | Check whether exact snapshot restoration fell back, whether a specialized semantic field exists, and the actual item/PDC/registry compatibility. Recapture from an intact original where appropriate. |
| A custom head lost its texture in an old template | A UUID-only record cannot supply a texture property that was never stored. Update by recapturing the original textured head. |
| A new message stays in an older form | Administrator-modified language values are deliberately retained by default merging. Review the server language file and its backups/default snapshots. |
| No automatic red report appears for a plugin edit | The automatic monitor depends on subscribed event paths and visible home tracking. Request `/ds changes <name>` for a manual comparison. |
| Group command acts on a Decoration instead | Root name resolution prefers a Decoration. Use `/ds group deploy/restore <name>` for explicit Group selection. |
| Group command removed a Group member rather than hiding it | `/ds group remove` edits membership. `/ds remove <group>` or `/ds group restore` changes the world. |
| Deleted Group members remain active | Group deletion removes grouping data only. Existing member Deployments can still be restored by Decoration name/ID. |
| Config edits do not take effect | Use reload for supported settings. Changed JARs, cached integration detection, and manual Group/template file changes have different restart/reload boundaries. |
| `NullPointerException` appears in chat | The simple class name is used when the error has no message. Read the console exception and first relevant project frame; the chat word alone does not identify the cause. |

### Example complete decoration cycle

```text
/ds wand
/ds mode object
Select the intended blocks and entities
/ds anchor set
/ds save festival_display
/ds pack festival_display
/ds place festival_display
/ds changes festival_display
/ds remove festival_display
```

Save keeps world objects. The first pack removes them without reconstructing prior terrain. The later placement records the current target blocks, and its removal restores those recorded blocks.

### Example forced Group replacement

```text
/ds version
/ds group info christmas
/ds active
/ds recovery list
/ds group deploy christmas --force
```

The command closes prepared old conflicts in dependency order, reports retired names/IDs, and places new members together. To force-hide later:

```text
/ds group restore christmas --force
```

Normal Group commands without force retain their state-aware skipping and conflict safeguards.

### Investigating a failed operation

Keep the command, complete player-visible error, console stack trace, loaded `/ds version` output, server/Java versions, optional editor versions, and the identified transaction files together. Inspect the record before deciding between restoration and explicit acceptance. Do not remove recovery files merely to silence a collision: that can separate the world from its only retained baseline.

## 27 Current limitations and implementation details

The preceding sections describe the working features together with their conditions. The following boundaries are especially relevant when writing marketing, planning integrations, or changing the plugin:

1. Rollback covers recorded blocks and tracked deployed entities. It does not restore every pre-existing nearby entity, player state, whole chunks, or historical terrain before the first pack.
2. Template membership is exact. Cuboid bounds, nearby blocks, transformed render volume, and entity collision geometry are different concepts.
3. Some block/entity fields depend on specialized serializers or exact snapshots. Unknown tile internals, every subtype variant, every private external-plugin system, and all future data formats are not universally preserved.
4. Rotation covers block grid coordinates/BlockData and entity position/yaw; it is not arbitrary-angle world editing or automatic rotation of every semantic direction/vector.
5. Current automated tests use a simulated Paper environment. The intended server range and optional editor detection do not replace live certification.
6. Selection state, mode, corners, and edit targets do not survive quitting/restart. Language overrides and persistent template/deployment data do.
7. Selection undo does not undo world modifications, modes, Anchors, or region corners. Its state history is limited to 20 entries.
8. A Selection's configured cap does not universally constrain every internal resolved/merged record or direct API payload.
9. Work is partly batched and partly synchronous. Snapshot preparation, full conflict scans, final region entity collection, meshing, and entity cleanup can still have substantial cost.
10. Active APIs/list labels can reflect a registered record even when content is absent. Visibility checks are conservative and treat any remaining non-air expected block or valid tracked UUID as presence.
11. Ordinary Group operations use home instances. Rotated/elsewhere active instances are separate unless they become dependencies of a forced cleanup.
12. Force replaces recorded conflicts and can close whole models beyond the immediate target area. It does not sweep all untracked entities, bypass cancelled pre-events, ignore a running busy operation, or fabricate a missing snapshot.
13. Forced preparation and Group rollback are sequential best-effort workflows. Previously retired old models are not automatically redeployed if a later replacement fails. Archive/backups and retained failures remain distinct recovery tools.
14. Individual files are replaced atomically where supported; the data directory is not one transactional database. Corrupt/missing journals or payloads require inspection and appropriate backup recovery.
15. Entity chunk history tracks captured locations and eligible teleport-discovered chunks. Arbitrary movement without that event path, cross-world relocation, and missing legacy position data have limits.
16. Change detection is home-scoped and event-driven. Its standard scans do not enumerate all new blocks or unrelated extra entities, and semantic fingerprint scope excludes exact snapshot bytes.
17. Report totals can count an explicitly selected extra entity in more than one component. Whole-template checksums omit some separately stored entity fields and are not full-file signatures.
18. `visuals.detail-radius`, `visuals.region-outline`, `visuals.anchor-gizmo`, `visuals.labels`, `groups.rollback-on-failure`, and `logging.verbose` are not working independent controls in the current implementation. The target outline task is not independently gated by `visuals.enabled`.
19. Block inventory/PDC/sensitive-data policies do not act as complete entity snapshot scrubbing policies. Command-minecart and vehicle data need their actual entity capture behavior considered.
20. Permission enforcement is command/action-specific. Save can auto-update with save permission, status/version/guide have base-access differences, and creator metadata is not a private-template permission system.
21. UI workflows are not identical aliases for all commands. GUI original hiding has completeness/revalidation checks, and the GUI has no force-placement control.
22. Custom head icons depend on player profile/texture rendering. Failed profiles can retain usable menu text without a textured icon.
23. Extra language files are not dynamically registered. Resource merge preserves modified values, and reload does not replace every service or reload manually edited data repositories.
24. Public collection copies can contain live mutable models and shallow binary maps. API callers should not mutate engine state or assume every returned field is a thread-safe immutable snapshot.
25. There are no dedicated region-protection, arbitrary schematic, economy, scheduler, network, marketplace, or Folia subsystems hidden behind the advertised commands.
26. Template backup retention does not prune all completed snapshots, transaction archives, or resource `.bak` copies.
27. A valid invisible or marker entity may explain why a model looks absent but is still tracked. Forced cleanup handles recorded UUIDs; visual appearance alone cannot establish that no deployed objects exist.

These are current implementation boundaries. A desired future feature must be described as proposed until its code and validation exist.

## 28 Corrections represented in the current implementation

The current code and tests include these correction families. This is an implementation inventory, not an invented dated changelog for every earlier release:

- Preserve complete canonical block properties, including waterlogging, in templates and rollback snapshots.
- Restore empty or missing container lock strings with `setLock(null)` to avoid the Paper 1.21.4 lock-predicate encoding failure, while preserving existing snapshots and nonempty keys.
- Preserve complete custom head profile properties/signatures and note-block sounds, including texture-only profiles and legacy records.
- Skip unsupported equipment/lock slots and avoid Mob-only drop-chance changes on armor stands.
- Handle null/empty ItemDisplay item capture and explicitly clear an absent stored item during semantic restore.
- Preserve exact Paper entity snapshots with a semantic fallback and exclude volatile snapshots from semantic change fingerprints.
- Keep temporary lighting effects out of selection, capture, matching, change reports, and both selection removal paths.
- Recalculate physical presence without permanent hidden caching, partial-block thresholds, or the old small sample limit.
- Load recorded/moved entity chunks before declaring entities missing or removing a deployment, including entity-only models and legacy position reconstruction.
- Retain incomplete footprint ownership, latest failure information, restart state, and operation busy ownership.
- Keep active and running transactions inspectable alongside pending recovery, with unique prefixes and normalized names.
- Reject invalid explicit restore IDs rather than restoring another matching instance.
- Log unexpected command/GUI errors with their exception, including errors whose message is null.
- Separate durable operation completion from noncritical progress/archive cleanup errors so completed world changes do not reopen as phantom recovery records.
- Propagate force permissions/options through root commands, legacy aliases, and Group operations.
- Prepare complete Group conflict cleanup before replacement, restore upper dependencies automatically with force, recover pending members, preserve new overlapping Group members, and identify missing rollback records.
- Preserve regions, individual blocks/entities, and their edits across wand mode changes; apply region scans as one staged undoable change.
- Compile separate Paper-family exports, reject unsupported/mismatched families before data access, and verify the compiled API surface across the configured version matrix.

The original server-side NullPointerException was described without its full server stack trace. The tests establish these concrete paths and fixes; they do not prove that every possible exception in every external plugin/version has the same cause.

A controlled reproduction of the former forced Group path observed `forceOverlap=true`, one recorded home Deployment, zero new placements, and the previous record still ACTIVE. That confirmed that the visible-home skip branch ignored the requested replacement intent. The current test verifies that forced Group preparation commits the old record and returns a fresh active placement instead. Additional cases cover pending records after simulated restart, newer blockers outside the first footprint, distant tracked entities, missing snapshots, and preserving overlapping new members.

The supplied 0.1.13 server log established a separate failure after forced cleanup had already closed 17 deployments: restoring `arbolmarket` failed in Paper's barrel LockCode encoder and left deployment `02d6da16-64bc-4b8c-ba0a-b5e0e5326018` in RECOVERY_REQUIRED. The shared block serializer had applied an empty lock string. The 0.1.14 correction removes that invalid setter input instead of ignoring the exception or discarding the rollback. The broader lock tests and the Group retry test described in section 25 cover this path.

## 29 ChatGPT handoff instructions

Attach this complete file as context for documentation, wiki pages, website copy, technical reviews, tutorials, translations, release notes, support material, or feature planning. Include a separate instruction describing the output you want. The short and long descriptions in section 2 can be reused directly.

Suggested handoff:

```text
Use the attached DecoSwap Complete Product and Technical Reference as context
for DecoSwap 0.1.17. Produce the following deliverable: [describe it here].

Write in English unless I request another language. Preserve the product name,
author identity, terminology, actual commands, defaults, permissions, and the
distinction between Decorations, Deployments, rollback snapshots, expected state,
and Paper entity snapshots.

Describe implemented behavior accurately. Keep compatibility qualifications and
material data-preservation limits with the claims they affect. Do not advertise
unused configuration switches as functioning settings. Explain the current force
cleanup behavior, including whole blocking Deployments and Group preparation.

Do not invent release dates, prices, historical changelogs, benchmarks, certified
server/editor versions, license terms, dependencies, integrations, API methods,
commands, or planned features. The repository declares PolyForm Noncommercial
License 1.0.0; use its actual LICENSE text for any license-specific statement.
Describe it as source-available, not OSI open source, and preserve its permissions
for noncommercial modification and redistribution.

If I ask for a future feature, identify it as proposed and distinguish it from
the implementation documented here. Ask only for information genuinely required
for the requested deliverable. For a technical modification, inspect the current
source because this reference describes the 0.1.17 state and can become outdated.
```

Useful follow-up deliverables include an administrator manual, a beginner guide, wiki page hierarchy, product listing descriptions, a feature/limitation matrix, a technical architecture explanation, a developer integration guide, a manual test plan, a troubleshooting article, and a feature specification with explicit acceptance criteria. Each should select the relevant depth without changing the underlying facts.

## 30 Source inventory and related documentation

The current code and bundled resources govern behavior when an older prose document differs. The build metadata establishes version 0.1.17. Older wiki-brief paragraphs can contain stale historical version or reserved-permission wording; this reference's actual command/configuration/permission sections describe the current implementation.

| Repository document | Purpose |
|---|---|
| `README.md` | Product introduction, requirements, workflow, and safety model |
| `GUIDE.md` | Practical user guide |
| `COMMANDS.md` | Commands, aliases, Group force, and GUI behavior |
| `PERMISSIONS.md` | Permission overview |
| `STORAGE.md` | File layout, serialization, and retained recovery data |
| `COMPATIBILITY.md` | Compile baseline and intended runtime/plugin combinations |
| `MANUAL_TESTING.md` | Live server test matrix |
| `CHANGELOG.md` | Verified initial snapshot, recent working versions, cumulative notes, and documented history gaps |
| `CHANGELOG_DISCORD_EN.txt` | Copy-ready English announcement with the requested emoji formatting |
| `EXPORTS.md` | Runtime family selection, Java requirements, export layout, API pins, checks, and source package |
| `WIKI_BRIEF.md` | Earlier wiki/context brief with additional historical prose |
| `LICENSE` | Governing PolyForm Noncommercial license, required notice, permitted purposes, and restrictions |
| `build.gradle.kts` | Build version, Java target, dependencies, and artifacts |
| `gradle/paper-matrix.gradle.kts` | API compile/test matrix, family JARs, complete source/archive exports, compatibility report, and checksums |
| `settings.gradle.kts` | Gradle project name |
| `gradle.properties` | Current JVM/toolchain settings |
| `gradle/wrapper/gradle-wrapper.properties` | Wrapper distribution |
| `src/main/resources/plugin.yml` | Plugin metadata, alias, soft dependency, and all declared permission nodes |
| `src/main/resources/config.yml` | All bundled defaults |
| `src/main/resources/groups.yml` | Initial empty Group resource |
| `src/main/resources/lang/en_US.yml` | Exact English messages and guide pages |
| `src/main/resources/lang/es_ES.yml` | Equivalent Spanish language keys |

### Java implementation inventory

The following inventory includes every production Java source file. Class responsibilities are explained in the relevant chapters; paths are retained so another coding assistant can find the precise implementation.


| Source | Package | Responsibility |
|---|---|---|
| [DecoSwapAPI.java](src/main/java/es/mrdino/decoswap/api/DecoSwapAPI.java) | `es.mrdino.decoswap.api` | Public Bukkit service interface. |
| [DecoSwapApiImpl.java](src/main/java/es/mrdino/decoswap/api/DecoSwapApiImpl.java) | `es.mrdino.decoswap.api` | Service implementation backed by template, Group, and deployment services. |
| [DecorationDeployEvent.java](src/main/java/es/mrdino/decoswap/api/event/DecorationDeployEvent.java) | `es.mrdino.decoswap.api.event` | Completed placement event. |
| [DecorationPackEvent.java](src/main/java/es/mrdino/decoswap/api/event/DecorationPackEvent.java) | `es.mrdino.decoswap.api.event` | Pack workflow event and actor. |
| [DecorationPreDeployEvent.java](src/main/java/es/mrdino/decoswap/api/event/DecorationPreDeployEvent.java) | `es.mrdino.decoswap.api.event` | Cancellable placement pre-event. |
| [DecorationPreRestoreEvent.java](src/main/java/es/mrdino/decoswap/api/event/DecorationPreRestoreEvent.java) | `es.mrdino.decoswap.api.event` | Cancellable restoration pre-event. |
| [DecorationRestoreEvent.java](src/main/java/es/mrdino/decoswap/api/event/DecorationRestoreEvent.java) | `es.mrdino.decoswap.api.event` | Completed restoration event with missing/skipped counts. |
| [DecorationSaveEvent.java](src/main/java/es/mrdino/decoswap/api/event/DecorationSaveEvent.java) | `es.mrdino.decoswap.api.event` | Save workflow event and actor. |
| [GroupDeployEvent.java](src/main/java/es/mrdino/decoswap/api/event/GroupDeployEvent.java) | `es.mrdino.decoswap.api.event` | Completed Group placement event. |
| [GroupRestoreEvent.java](src/main/java/es/mrdino/decoswap/api/event/GroupRestoreEvent.java) | `es.mrdino.decoswap.api.event` | Completed Group restoration event. |
| [DecoSwapCommand.java](src/main/java/es/mrdino/decoswap/command/DecoSwapCommand.java) | `es.mrdino.decoswap.command` | Command routing, permissions, aliases, errors, reference resolution, and completion. |
| [BaselineCapabilities.java](src/main/java/es/mrdino/decoswap/compat/BaselineCapabilities.java) | `es.mrdino.decoswap.compat` | Exact version-family matching, generated build-target reading, and family adapter reporting. |
| [EasyArmorStandsHook.java](src/main/java/es/mrdino/decoswap/compat/easyarmorstands/EasyArmorStandsHook.java) | `es.mrdino.decoswap.compat.easyarmorstands` | Optional integration reporting interface. |
| [RuntimeEasyArmorStandsHook.java](src/main/java/es/mrdino/decoswap/compat/easyarmorstands/RuntimeEasyArmorStandsHook.java) | `es.mrdino.decoswap.compat.easyarmorstands` | Cached runtime lookup of an enabled EasyArmorStands plugin. |
| [ServerCapabilities.java](src/main/java/es/mrdino/decoswap/compat/ServerCapabilities.java) | `es.mrdino.decoswap.compat` | Capability reporting interface. |
| [PluginConfig.java](src/main/java/es/mrdino/decoswap/config/PluginConfig.java) | `es.mrdino.decoswap.config` | Parsed settings, defaults, material/locale handling, and numeric clamping. |
| [Anchor.java](src/main/java/es/mrdino/decoswap/decoration/Anchor.java) | `es.mrdino.decoswap.decoration` | Origin, facing, relative transforms, and cardinal/forward helpers. |
| [BlockRecord.java](src/main/java/es/mrdino/decoswap/decoration/BlockRecord.java) | `es.mrdino.decoswap.decoration` | Stored block state and binary item/PDC fields. |
| [Bounds.java](src/main/java/es/mrdino/decoswap/decoration/Bounds.java) | `es.mrdino.decoswap.decoration` | Relative coordinate/origin bounds. |
| [ChangeMonitor.java](src/main/java/es/mrdino/decoswap/decoration/ChangeMonitor.java) | `es.mrdino.decoswap.decoration` | Event-driven queue, automatic reports, and entity teleport chunk tracking. |
| [Decoration.java](src/main/java/es/mrdino/decoswap/decoration/Decoration.java) | `es.mrdino.decoswap.decoration` | Saved template record and metadata. |
| [DecorationChanges.java](src/main/java/es/mrdino/decoswap/decoration/DecorationChanges.java) | `es.mrdino.decoswap.decoration` | Immutable change report collections and aggregate counts. |
| [DecorationService.java](src/main/java/es/mrdino/decoswap/decoration/DecorationService.java) | `es.mrdino.decoswap.decoration` | Capture, save, merge, current-world resolution, comparison, and exact removal. |
| [EntityChange.java](src/main/java/es/mrdino/decoswap/decoration/EntityChange.java) | `es.mrdino.decoswap.decoration` | Readable entity difference details. |
| [EntityRecord.java](src/main/java/es/mrdino/decoswap/decoration/EntityRecord.java) | `es.mrdino.decoswap.decoration` | Stored entity state, local identity, and relationships. |
| [DecoSwapPlugin.java](src/main/java/es/mrdino/decoswap/DecoSwapPlugin.java) | `es.mrdino.decoswap` | Plugin lifecycle, service wiring, keys, command registration, and reload. |
| [ConflictDetector.java](src/main/java/es/mrdino/decoswap/deployment/ConflictDetector.java) | `es.mrdino.decoswap.deployment` | Generic expected-versus-actual map difference helper. |
| [ConflictPolicy.java](src/main/java/es/mrdino/decoswap/deployment/ConflictPolicy.java) | `es.mrdino.decoswap.deployment` | Restore policy enum and fallback parser. |
| [Deployment.java](src/main/java/es/mrdino/decoswap/deployment/Deployment.java) | `es.mrdino.decoswap.deployment` | Recorded placement state and expected/spawned/location mappings. |
| [DeploymentEngine.java](src/main/java/es/mrdino/decoswap/deployment/DeploymentEngine.java) | `es.mrdino.decoswap.deployment` | Placement, restoration, force dependency cleanup, ownership, visibility, and recovery. |
| [TransactionState.java](src/main/java/es/mrdino/decoswap/deployment/TransactionState.java) | `es.mrdino.decoswap.deployment` | Transaction lifecycle enum. |
| [DecorationGroup.java](src/main/java/es/mrdino/decoswap/group/DecorationGroup.java) | `es.mrdino.decoswap.group` | Ordered member IDs and optional icon state. |
| [GroupRepository.java](src/main/java/es/mrdino/decoswap/group/GroupRepository.java) | `es.mrdino.decoswap.group` | Group YAML loading, normalization, persistence, creation, and deletion. |
| [GroupService.java](src/main/java/es/mrdino/decoswap/group/GroupService.java) | `es.mrdino.decoswap.group` | Member coordination, whole-Group force preparation, and rollback attempts. |
| [CustomHeadFactory.java](src/main/java/es/mrdino/decoswap/gui/CustomHeadFactory.java) | `es.mrdino.decoswap.gui` | Cached vanilla textured player-head menu items. |
| [GuideBookService.java](src/main/java/es/mrdino/decoswap/gui/GuideBookService.java) | `es.mrdino.decoswap.gui` | Localized 10-page written-book guide. |
| [GuiService.java](src/main/java/es/mrdino/decoswap/gui/GuiService.java) | `es.mrdino.decoswap.gui` | Menus, pagination, actions, icon chat input, and original/tracked hiding workflows. |
| [LanguageService.java](src/main/java/es/mrdino/decoswap/language/LanguageService.java) | `es.mrdino.decoswap.language` | Bundled messages, MiniMessage components, UUID actions, and player overrides. |
| [LocaleResolver.java](src/main/java/es/mrdino/decoswap/language/LocaleResolver.java) | `es.mrdino.decoswap.language` | Manual/client/default/fallback locale selection. |
| [SelectionListener.java](src/main/java/es/mrdino/decoswap/listener/SelectionListener.java) | `es.mrdino.decoswap.listener` | Wand input events, mode cycle, sounds, and player cleanup. |
| [PlayerSelection.java](src/main/java/es/mrdino/decoswap/selection/PlayerSelection.java) | `es.mrdino.decoswap.selection` | Exact sets, corners, Anchor, mode, imported-region revision, and undo. |
| [SelectionManager.java](src/main/java/es/mrdino/decoswap/selection/SelectionManager.java) | `es.mrdino.decoswap.selection` | Per-player edit state, region scans, target assistance, and visual coordination. |
| [SelectionMode.java](src/main/java/es/mrdino/decoswap/selection/SelectionMode.java) | `es.mrdino.decoswap.selection` | OBJECT, REGION, ANCHOR, and cyclic next mode. |
| [SelectorTool.java](src/main/java/es/mrdino/decoswap/selection/SelectorTool.java) | `es.mrdino.decoswap.selection` | Configured selector item and PDC identification. |
| [BlockSerializerRegistry.java](src/main/java/es/mrdino/decoswap/serialization/block/BlockSerializerRegistry.java) | `es.mrdino.decoswap.serialization.block` | Sensitive capture gates and block capture/application dispatch. |
| [BlockStateSerializer.java](src/main/java/es/mrdino/decoswap/serialization/block/BlockStateSerializer.java) | `es.mrdino.decoswap.serialization.block` | Block serializer interface. |
| [CoreBlockStateSerializer.java](src/main/java/es/mrdino/decoswap/serialization/block/CoreBlockStateSerializer.java) | `es.mrdino.decoswap.serialization.block` | Common and specialized supported tile-state semantics. |
| [SkullProfileCodec.java](src/main/java/es/mrdino/decoswap/serialization/block/SkullProfileCodec.java) | `es.mrdino.decoswap.serialization.block` | Complete head profile properties, signatures, identity, and note sound. |
| [ArmorStandEntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/ArmorStandEntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Armor stand poses, equipment, locks, and flags. |
| [DisplayEntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/DisplayEntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Display transformation/content and Interaction state. |
| [EntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/EntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Entity semantic serializer interface. |
| [EntitySerializerRegistry.java](src/main/java/es/mrdino/decoswap/serialization/entity/EntitySerializerRegistry.java) | `es.mrdino.decoswap.serialization.entity` | Entity eligibility, dispatch, snapshot fallback, PDC, and deployment tags. |
| [GenericEntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/GenericEntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Common entity fields and primitive property parsing. |
| [HangingEntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/HangingEntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Hanging facing, frame item/state, and painting art. |
| [LivingEntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/LivingEntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Living attributes, effects, equipment, age/taming, and villagers. |
| [VehicleEntitySerializer.java](src/main/java/es/mrdino/decoswap/serialization/entity/VehicleEntitySerializer.java) | `es.mrdino.decoswap.serialization.entity` | Vehicle inventory, minecart state, and command-minecart semantics. |
| [BinaryCodec.java](src/main/java/es/mrdino/decoswap/storage/BinaryCodec.java) | `es.mrdino.decoswap.storage` | GZIP Decoration/snapshot encoding and bounded decoding. |
| [DecorationMigrator.java](src/main/java/es/mrdino/decoswap/storage/DecorationMigrator.java) | `es.mrdino.decoswap.storage` | Explicit schema migration. |
| [DecorationRepository.java](src/main/java/es/mrdino/decoswap/storage/DecorationRepository.java) | `es.mrdino.decoswap.storage` | Template cache, safe paths, metadata, backups, and retention. |
| [SnapshotStore.java](src/main/java/es/mrdino/decoswap/transaction/SnapshotStore.java) | `es.mrdino.decoswap.transaction` | Rollback/expected files and snapshot completion. |
| [TransactionJournal.java](src/main/java/es/mrdino/decoswap/transaction/TransactionJournal.java) | `es.mrdino.decoswap.transaction` | Transaction YAML, expected reconstruction, scan, and archive. |
| [AtomicFiles.java](src/main/java/es/mrdino/decoswap/util/AtomicFiles.java) | `es.mrdino.decoswap.util` | Temporary-file writes, file force, and replacement. |
| [BlockKey.java](src/main/java/es/mrdino/decoswap/util/BlockKey.java) | `es.mrdino.decoswap.util` | Exact world UUID and integer coordinate identity. |
| [DecorationEntities.java](src/main/java/es/mrdino/decoswap/util/DecorationEntities.java) | `es.mrdino.decoswap.util` | Shared player/editor/runtime-light exclusion filter. |
| [Fingerprint.java](src/main/java/es/mrdino/decoswap/util/Fingerprint.java) | `es.mrdino.decoswap.util` | Block/entity/template semantic SHA-256 helpers. |
| [Names.java](src/main/java/es/mrdino/decoswap/util/Names.java) | `es.mrdino.decoswap.util` | Safe normalized IDs and reserved-name validation. |
| [ResourceUpdater.java](src/main/java/es/mrdino/decoswap/util/ResourceUpdater.java) | `es.mrdino.decoswap.util` | Current/previous/new YAML default merging and backups. |
| [Rotation.java](src/main/java/es/mrdino/decoswap/util/Rotation.java) | `es.mrdino.decoswap.util` | Quarter-turn normalization and x/z transform. |
| [TextureReference.java](src/main/java/es/mrdino/decoswap/util/TextureReference.java) | `es.mrdino.decoswap.util` | Mojang texture reference validation and normalization. |
| [BlockOutlineMesher.java](src/main/java/es/mrdino/decoswap/visual/BlockOutlineMesher.java) | `es.mrdino.decoswap.visual` | Exact greedy cuboid partition of selected block coordinates. |
| [VisualService.java](src/main/java/es/mrdino/decoswap/visual/VisualService.java) | `es.mrdino.decoswap.visual` | Private display outlines, target/Anchor/change visuals, and cleanup. |

## Appendix A Bundled configuration

The following is the complete current default resource. The configuration chapter identifies which settings are active and which declared keys are not consumed.

```yaml
# ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
# ┃                            DecoSwap                              ┃
# ┃       Exact decorations  •  Safe deployment  •  Easy rollback    ┃
# ┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
# Plugin configuration
#
# Version: 0.1.17
# Author: MrDinoCarlos (Mr.Dino)
# Website: https://mrdino.es/
# GitHub: https://github.com/MrDinoCarlos
# Wiki: https://github.com/MrDinoCarlos/DecoSwap/wiki
#
# New settings are merged automatically during updates. Existing values that
# you changed are preserved. A dated .bak file is created before a merge.
# ============================================================================
config-version: 2
plugin-version: 0.1.17

# Language and player locale handling.
language:
  default: en_US
  fallback: en_US
  auto-detect-client-locale: true

# The selector and limits used by exact and region selections.
selection:
  selector-material: BLAZE_ROD
  max-region-volume: 1000000
  max-blocks: 500000
  max-entities: 10000

# Temporary editor visuals. These are Display Entities, never particles.
visuals:
  enabled: true
  # Maximum exact merged block prisms shown to one editor at once.
  block-outline-limit: 200
  entity-outline-limit: 200
  detail-radius: 48
  region-outline: true
  anchor-gizmo: true
  labels: true
  line-material: LIGHT_BLUE_STAINED_GLASS
  entity-line-material: LIME_STAINED_GLASS
  changed-line-material: RED_STAINED_GLASS
  anchor-material: GOLD_BLOCK

# Per-tick budgets. World access remains on the server thread.
operations:
  blocks-per-tick: 2500
  entities-per-tick: 100
  save-async: true

# Snapshot and deployment safety policies.
snapshots:
  archive-completed: true
conflicts:
  restore-policy: ABORT
deployments:
  allow-overlap: false
  allow-duplicate-home: false

# Group rollback and capture behavior.
groups:
  rollback-on-failure: true
entities:
  capture-non-persistent: false
  capture-scoreboard-tags: true
blocks:
  capture-inventories: true
  capture-pdc: true

# Privileged data is disabled or permission-gated by default.
dangerous-data:
  command-blocks: false
  structure-blocks: false
  spawners: true

# Automatic backups for templates and migrations.
backups:
  enabled: true
  keep: 10
  before-update: true
  before-delete: true
  before-migration: true

# Optional integrations and diagnostics.
integrations:
  easyarmorstands: true
logging:
  verbose: false
sounds:
  enabled: true
```

## Appendix B Bundled English messages

The following is the complete English resource, including errors, action labels, all guide pages, and help text. Server administrators can override values, and resource merging preserves their modified strings.

```yaml
prefix: "<dark_gray>[<aqua>DecoSwap</aqua>]</dark_gray> "
error.no-permission: "<red>You do not have permission.</red>"
error.player-only: "<red>This command can only be used by a player.</red>"
error.usage: "<red>Usage: <white><usage></white></red>"
error.unknown-command: "<red>Unknown subcommand. Use <white>/ds help</white>.</red>"
error.not-found: "<red>Decoration <white><name></white> was not found.</red>"
error.group-not-found: "<red>Group <white><name></white> was not found.</red>"
error.already-exists: "<red><name> already exists.</red>"
error.invalid-name: "<red>That name is invalid. Use letters, numbers, spaces, underscores or hyphens.</red>"
error.invalid-number: "<red><value> is not a valid number.</red>"
error.busy: "<gold>This decoration is currently busy.</gold>"
error.world-missing: "<red>The required world is not loaded: <white><world></white>.</red>"
error.no-selection: "<red>Your selection is empty.</red>"
error.selection-world: "<red>All selected objects and the Anchor must be in the same world.</red>"
error.no-anchor: "<red>Set an anchor first with <white>/ds anchor set</white>.</red>"
error.limit: "<red>The selection limit was reached (<limit>).</red>"
error.region-incomplete: "<red>Set both region positions first.</red>"
error.region-too-large: "<red>The region volume <volume> exceeds the limit <limit>.</red>"
error.operation: "<red>The operation failed: <white><reason></white></red>"
error.active: "<gold>This decoration already has an active home deployment.</gold>"
error.not-active: "<red>No matching active deployment was found.</red>"
error.transaction-not-found: "<red>No transaction matching <reference> was found in this list. Use /ds active or /ds recovery list.</red>"
error.transaction-ambiguous: "<gold>Several transactions match <reference>. Use a longer ID prefix; TAB completion is available.</gold>"
error.recovery-required: "<gold><name> has an incomplete transaction: <id>. Inspect it with /ds inspect <name> and recover it with /ds recovery rollback <name>.</gold>"
deployment.inspect: "<gray>Inspect: <white>/ds inspect <id></white> · click the ID to copy it or use TAB completion.</gray>"
error.ambiguous: "<gold>Several deployments match. Add a deployment ID.</gold>"
error.overlap: "<red>The deployment overlaps <count> blocks reserved by another recorded deployment. Inspect the indicated ID to see its state.</red>"
error.force-resolution: "<red>Could not close the conflicting deployment <name> (<id>): <reason>. Use /ds inspect <id> to inspect it.</red>"
force.restored: "<gold>Force restored and closed <name> (<id>).</gold>"
error.conflicts: "<red>Restore stopped because <count> changed blocks conflict. Use <white>/ds recovery inspect <id></white> or restore with <white>--force</white>.</red>"
error.dangerous: "<red>Selection contains protected data that you may not capture.</red>"
error.edit-inactive: "<gold>No objects from this decoration are present at its home. Deploy it before editing its selection.</gold>"
error.anchor-active: "<gold>You cannot move the Anchor while the decoration is active. Hide it, change the Anchor, then deploy it again.</gold>"
error.group-already-member: "<gold><decoration> already belongs to <group>.</gold>"
error.group-not-member: "<gold><decoration> does not belong to <group>.</gold>"
wand.received: "<green>Selector received.</green> <gray>Sneak + swap hand cycles modes.</gray>"
wand.name: "<aqua>DecoSwap Selector</aqua>"
wand.lore.1: "<gray>Object: click blocks or entities</gray>"
wand.lore.2: "<gray>Region: left/right click positions</gray>"
wand.lore.3: "<gray>Anchor: click to set the anchor</gray>"
mode.changed: "<aqua>Mode: <white><mode></white></aqua>"
mode.object: "OBJECT"
mode.region: "REGION"
mode.anchor: "ANCHOR"
selection.added-block: "<green>Block selected.</green>"
selection.removed-block: "<gold>Block deselected.</gold>"
selection.added-entity: "<green>Entity selected.</green>"
selection.removed-entity: "<gold>Entity deselected.</gold>"
selection.clear: "<green>Selection cleared.</green>"
selection.deselected: "<green>Selection, editing and outlines reset.</green>"
selection.info: "<aqua>Selection:</aqua> <white><blocks> blocks · <entities> entities</white>"
selection.region-pos: "<aqua>Position <position>:</aqua> <white><x>, <y>, <z></white>"
selection.region-imported: "<green>Imported <blocks> blocks and <entities> entities from the region.</green>"
selection.region-progress: "<aqua>Scanning region</aqua> <white><percent>% · <done>/<total></white>"
selection.cancelled: "<gold>Region scan cancelled.</gold>"
selection.no-operation: "<gray>No region scan is running.</gray>"
selection.filtered: "<green>Removed <count> selected objects.</green>"
selection.undo: "<green>Selection change undone.</green>"
selection.undo-empty: "<gold>No selection change can be undone.</gold>"
selection.actionbar: "<aqua>DecoSwap</aqua> <dark_gray>·</dark_gray> <white><mode></white> <dark_gray>·</dark_gray> <gray><blocks> blocks · <entities> entities</gray>"
anchor.set: "<green>Anchor set at <x>, <y>, <z> facing <facing>.</green>"
anchor.cleared: "<green>Anchor cleared. Saving now uses your current position automatically.</green>"
anchor.info: "<aqua>Anchor:</aqua> <white><world> · <x>, <y>, <z> · yaw <yaw> · pitch <pitch></white>"
anchor.label: "<gold>Anchor</gold>"
save.success: "<green>Saved <white><name></white> with <blocks> blocks and <entities> entities.</green>"
save.exists: "<gold><name> exists. Use <white>/ds save <name></white> to update it, or add <white>--force</white> to confirm an overwrite.</gold>"
edit.started: "<green>Editing <white><name></white>.</green> <gray>Loaded <blocks> blocks and <entities> entities. Add or remove objects, then run <white>/ds save <name></white>.</gray>"
edit.cancelled: "<gold>Edit cancelled and selection cleared.</gold>"
edit.none: "<gray>You are not editing a decoration.</gray>"
changes.none: "<green>No changes detected in <white><name></white>.</green>"
changes.found: "<gold>Changes detected in <white><name></white>: <total> total (<blocks> blocks, <entities> entities, <missing> missing, <additional> additional).</gold>"
changes.block: "<red>Changed block: <world> <x>, <y>, <z></red>"
changes.entity: "<red>Entity <white><name></white> <gray>(<type>)</gray> · <status> · <world> · <x>, <y>, <z></red>"
changes.entity-position: "<red>Missing entity expected near <x>, <y>, <z></red>"
changes.apply: "<aqua>Red outlines are visible. Run <white>/ds save <name></white> to automatically accept the current state; you do not need to select the error. Add <white>--hide</white> to save and remove it.</aqua>"
changes.status.changed: "changed"
changes.status.missing: "missing"
changes.status.additional: "additional"
pack.success: "<green>Packed <white><name></white>; the exact selected objects were removed.</green>"
pack.warning: "<gold>First-time packing cannot recover blocks that existed before DecoSwap began tracking them.</gold>"
delete.success: "<green>Deleted <white><name></white>. Its deployed blocks and entities remain in the world.</green>"
decoration.list-header: "<aqua>Decorations (<count>):</aqua>"
decoration.list-entry: "<gray>• <white><name></white> · <blocks> blocks · <entities> entities · <state></gray>"
decoration.info: "<aqua><name></aqua> <gray>(<id>)</gray>\n<white><blocks> blocks · <entities> entities · <world>\nCreated <created> · Updated <updated>\nChecksum <checksum></white>"
deploy.preparing: "<aqua>Preparing a safe rollback snapshot for <white><name></white>…</aqua>"
deploy.progress: "<aqua>Deploying <name></aqua> <white><percent>% · <done>/<total></white>"
deploy.success: "<green>Deployed <white><name></white>. Deployment ID: <id></green>"
restore.progress: "<aqua>Restoring <name></aqua> <white><percent>% · <done>/<total></white>"
restore.success: "<green>Restored <white><name></white>. Missing spawned entities: <missing>.</green>"
active.header: "<aqua>Deployments recorded as active (<count>):</aqua>"
active.entry: "<gray>• <white><name></white> · <id> · <world> · <state> · <time></gray>"
active.hidden-entry: "<gold>• <white><name></white> · <id> · <world> · no visible objects; restore to close the record · <time></gold>"
status.inactive: "<gray><name> has no active deployments.</gray>"
status.active: "<green><name> has <count> active deployment(s).</green>"
status.hidden: "<gold><name> has <count> deployment record(s) with no visible objects. Use /ds restore <name> to close them.</gold>"
group.created: "<green>Created group <white><name></white>.</green>"
group.deleted: "<green>Deleted group <white><name></white>.</green>"
group.added: "<green>Added <white><decoration></white> to <white><group></white>.</green>"
group.removed: "<green>Removed <white><decoration></white> from <white><group></white>.</green>"
group.list-header: "<aqua>Groups (<count>):</aqua>"
group.list-entry: "<gray>• <white><name></white> · <count> decorations</gray>"
group.info: "<aqua><name></aqua> <gray>· <count> decorations</gray>\n<white><members></white>"
group.deploy-success: "<green>Deployed group <white><name></white>.</green>"
group.restore-success: "<green>Restored group <white><name></white>.</green>"
group.failure: "<red>Group operation failed at <member>: <reason></red>"
recovery.header: "<aqua>Incomplete/recovery transactions (<count>):</aqua>"
recovery.entry: "<gray>• <white><id></white> · <type> · <state> · <decoration></gray>"
recovery.info: "<aqua>Transaction <id></aqua>\n<white>Type: <type> · State: <state>\nDecoration: <decoration> · Deployment: <deployment>\nUpdated: <updated> · Error: <error></white>"
recovery.none: "<gray>No recovery transactions require attention.</gray>"
recovery.accepted: "<green>Accepted the current world state and archived transaction <id>.</green>"
recovery.rollback-started: "<green>Recovery rollback started for <id>.</green>"
language.changed: "<green>Language set to <language>.</green>"
language.auto: "<green>Automatic client language selection enabled.</green>"
reload.success: "<green>Configuration, languages and visuals reloaded.</green>"
gui.main-title: "<dark_aqua>DecoSwap</dark_aqua>"
gui.decorations: "<aqua>Decorations</aqua>"
gui.groups: "<aqua>Groups</aqua>"
gui.active: "<aqua>Active Deployments</aqua>"
gui.selection: "<aqua>Current Selection</aqua>"
gui.deselect: "<red>Deselect everything</red>"
gui.deselect-lore: "<gray>Clears blocks, entities, region and anchor.</gray>\n<gray>Exits editing and removes selection outlines.</gray>\n<gray>Cancels active region scans.</gray>"
gui.selector: "<gold>Get selector</gold>"
gui.selector-lore: "<gray>Click to receive the selection tool.\nIf your inventory is full, it will appear at your feet.</gray>"
gui.help: "<aqua>Help</aqua>"
gui.back: "<gray>Back</gray>"
gui.previous-page: "<aqua>Previous page</aqua>"
gui.next-page: "<aqua>Next page</aqua>"
gui.page: "<gray>Page <page> of <pages></gray>"
gui.close: "<red>Close</red>"
gui.confirm-title: "<dark_red>Confirm deletion</dark_red>"
gui.confirm: "<green>Confirm</green>"
gui.cancel: "<red>Cancel</red>"
gui.decoration-title: "<dark_aqua>Decorations</dark_aqua>"
gui.group-title: "<dark_aqua>Groups</dark_aqua>"
gui.group-icon-title: "<dark_aqua>Choose group icon</dark_aqua>"
gui.group-icon-select: "<gray>Click to use this festive icon.</gray>"
gui.group-icon-christmas: "<green>Christmas tree</green>"
gui.group-icon-cap: "<red>Christmas cap</red>"
gui.group-icon-snowglobe: "<aqua>Snow globe</aqua>"
gui.group-icon-halloween: "<gold>Halloween pumpkin</gold>"
gui.group-icon-lantern: "<yellow>Festival lantern</yellow>"
gui.group-icon-custom: "<aqua>Custom Minecraft texture</aqua>"
gui.group-icon-custom-lore: "<gray>Click, then paste a full\nhttps://textures.minecraft.net/texture/... URL in chat.</gray>"
gui.group-icon-default: "<gray>Use default icon</gray>"
gui.group-icon-default-lore: "<gray>Reset this group to the standard icon.</gray>"
gui.group-icon-prompt: "<aqua>Paste the Minecraft texture URL in chat.</aqua> <gray>Type <white>cancel</white> to abort.</gray>"
gui.group-icon-cancelled: "<gray>Custom group icon cancelled.</gray>"
gui.group-icon-invalid: "<red>Invalid texture URL.</red> <gray>Use https://textures.minecraft.net/texture/[hash].</gray>"
gui.group-icon-saved: "<green>Icon saved for group <white><name></white>.</green>"
gui.active-title: "<dark_aqua>Active Deployments</dark_aqua>"
gui.decoration-state.visible: "<green>Placed at home</green>"
gui.decoration-state.hidden: "<gold>Tracked deployment, currently hidden</gold>"
gui.decoration-state.saved: "<aqua>Saved template</aqua>"
gui.decoration-right.restore: "<white>Restore and hide deployment</white>"
gui.decoration-right.save-hide: "<white>Save current objects and hide them</white>"
gui.decoration-hidden: "<green><name> is hidden at its saved location.</green>"
gui.decoration-incomplete: "<gold>The home model is incomplete or contains different block types. Review it before hiding the remaining objects.</gold>"
gui.decoration-lore: "<gray><blocks> blocks · <entities> entities</gray>\n<gray>World: <world></gray>\n<gray>Status: <state></gray>\n<gray>Updated: <updated></gray>\n\n<green>Left click:</green> <white>Place at saved location</white>\n<red>Right click:</red> <right_action>\n<yellow>Middle click:</yellow> <white>Find changes</white>\n<aqua>Shift + left:</aqua> <white>Information</white>\n<dark_red>Shift + right:</dark_red> <white>Delete</white>"
gui.group-lore: "<gray><count> decorations</gray>\n\n<green>Left click:</green> <white>Place group</white>\n<red>Right click:</red> <white>Hide group</white>\n<aqua>Shift + left:</aqua> <white>Change icon</white>"
gui.active-lore: "<gray><world> · <state>\n<time>\n\n<white>Click to restore</white></gray>"
guide.title: "<dark_aqua><bold>DecoSwap</bold></dark_aqua>"
guide.author: "<black>MrDinoCarlos · 0.1.17</black>"
guide.page.1: "<dark_blue><bold>━━━━━━━━━━━━━━━━</bold></dark_blue><newline><newline><dark_aqua><bold>◆  D E C O S W A P  ◆</bold></dark_aqua><newline><newline><dark_red><bold>QUICK GUIDE</bold></dark_red><newline><black>Save · place · restore</black><newline><newline><dark_gray>Your decoration, always ready.</dark_gray><newline><newline><dark_aqua><bold>v<version></bold></dark_aqua><newline><black>Turn the page to get started</black><newline><newline><dark_aqua><bold>━━━━━━━━━━━━━━━━</bold></dark_aqua>"
guide.page.2: "<dark_blue><bold>01 · START</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><dark_red><bold>1</bold></dark_red> <dark_aqua>/ds gui</dark_aqua><newline><black>Click Get selector.</black><newline><newline><dark_red><bold>2</bold></dark_red> <dark_aqua>/ds mode object</dark_aqua><newline><black>Use individual selection mode.</black><newline><newline><dark_red><bold>3</bold></dark_red> <dark_aqua>/ds save MyDecoration</dark_aqua><newline><black>Save without removing anything.</black><newline><newline><dark_red>Tip</dark_red><newline><black>Your current position becomes the initial home location.</black><newline><black>Also works with armor stands and displays edited with EasyArmorStands.</black>"
guide.page.3: "<dark_blue><bold>02 · EXACT OBJECTS</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><black>In OBJECT mode:</black><newline><dark_aqua>◆</dark_aqua> <dark_aqua>Click</dark_aqua> <black>a block to select it.</black><newline><dark_aqua>◆</dark_aqua> <dark_aqua>Click</dark_aqua> <black>an entity to select it.</black><newline><dark_aqua>◆</dark_aqua> <dark_aqua>Click again</dark_aqua> <black>to remove it.</black><newline><newline><dark_red>Works with</dark_red><newline><black>ArmorStand · ItemDisplay · BlockDisplay</black><newline><black>TextDisplay · Interaction · item frames</black><newline><newline><dark_aqua>◆</dark_aqua> <black>Blue outlines are private.</black>"
guide.page.4: "<dark_blue><bold>03 · REGIONS</bold></dark_blue><newline><black>────────────</black><newline><newline><dark_aqua>/ds mode region</dark_aqua><newline><black>Left click · Position 1<newline>Right click · Position 2</black><newline><newline><black>Save or change mode to import. Then add or remove individual objects.</black><newline><newline><dark_aqua>/ds select region blocks|entities|all</dark_aqua><newline><black>You can also import them manually.</black>"
guide.page.5: "<dark_blue><bold>04 · SAVE AND EDIT</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><dark_aqua>/ds edit [name]</dark_aqua><newline><black>Load the whole model to add or remove selections.</black><newline><newline><dark_aqua>/ds save [name]</dark_aqua><newline><black>Save without deleting the rest of the model.</black><newline><newline><dark_aqua>/ds save [name] --hide</dark_aqua><newline><black>Save and remove the decoration.</black>"
guide.page.6: "<dark_blue><bold>05 · PLACE AND RESTORE</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><dark_aqua>/ds place [name]</dark_aqua><newline><black>Place it at its saved location.</black><newline><black>Add </black><dark_aqua>here</dark_aqua><black> to place it where you stand.</black><newline><newline><dark_aqua>/ds remove [name]</dark_aqua><newline><black>Remove the deployment and restore the previous state.</black><newline><newline><dark_red>Shortcut</dark_red><newline><black>/ds pack saves and removes the selection.</black>"
guide.page.7: "<dark_blue><bold>06 · GROUPS</bold></dark_blue><newline><black>────────────</black><newline><newline><dark_aqua>/ds group create Christmas</dark_aqua><newline><dark_aqua>/ds group add Christmas Tree</dark_aqua><newline><dark_aqua>/ds group add Christmas Lights</dark_aqua><newline><newline><dark_aqua>/ds place Christmas</dark_aqua><newline><dark_aqua>/ds remove Christmas</dark_aqua><newline><newline><black>The same commands work for a Decoration or a Group.</black>"
guide.page.8: "<dark_blue><bold>07 · CHANGES</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><dark_red><bold>◆ RED = CHANGE DETECTED</bold></dark_red><newline><black>Admins receive red outlines and a report with names, types and coordinates.</black><newline><newline><dark_aqua>/ds changes [name]</dark_aqua><newline><black>Request an immediate scan.</black><newline><newline><dark_aqua>/ds save [name]</dark_aqua><newline><black>Automatically accept the current state.</black><newline><black>You do not need to select the error.</black>"
guide.page.9: "<dark_blue><bold>08 · SAFETY</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><dark_green>✓</dark_green> <black>Place snapshots the world before changes.</black><newline><dark_green>✓</dark_green> <black>Remove checks conflicts before restoring.</black><newline><dark_green>✓</dark_green> <black>Only DecoSwap-spawned entities are removed.</black><newline><newline><dark_red>First pack</dark_red><newline><black>An old block DecoSwap never tracked cannot be recovered magically.</black><newline><newline><click:open_url:'https://github.com/MrDinoCarlos/DecoSwap/wiki'><underlined><dark_aqua>Advanced help → Wiki</dark_aqua></underlined></click>"
guide.page.10: "<dark_blue><bold>09 · KEY COMMANDS</bold></dark_blue><newline><dark_gray>━━━━━━━━━━━━</dark_gray><newline><newline><dark_aqua>/ds wand</dark_aqua> <black>Get selector</black><newline><dark_aqua>/ds select info</dark_aqua> <black>View selection</black><newline><dark_aqua>/ds deselect</dark_aqua> <black>Exit selection and editing</black><newline><dark_aqua>/ds save House</dark_aqua> <black>Save</black><newline><dark_aqua>/ds save House --hide</dark_aqua> <black>Save and remove</black><newline><dark_aqua>/ds place House</dark_aqua> <black>Place</black><newline><dark_aqua>/ds remove House</dark_aqua> <black>Restore</black><newline><newline><dark_red>/ds gui</dark_red> <black>Open the visual menu.</black>"
help.header: "<aqua>DecoSwap commands</aqua>"
help.line.1: "<white>/ds wand</white> <gray>Get the selector</gray>"
help.line.2: "<white>/ds mode object|region|anchor</white> <gray>Change selector mode</gray>"
help.line.3: "<white>/ds deselect · /ds select ...</white> <gray>Reset or manage the exact selection</gray>"
help.line.4: "<white>/ds anchor set</white> <gray>Set the reference position</gray>"
help.line.5: "<white>/ds edit <name></white> <gray>Load the model to add or remove selections</gray>"
help.line.6: "<white>/ds save <name> [--hide]</white> <gray>Save; --hide removes it afterward</gray>"
help.line.7: "<white>/ds place|remove <name></white> <gray>Deploy or restore simply</gray>"
help.line.8: "<white>/ds changes <name></white> <gray>Find edits in red · /ds group · /ds recovery</gray>"
version.info: "<aqua>DecoSwap <plugin></aqua>\n<white>Minecraft: <minecraft>\nPaper: <paper>\nAdapter: <adapter>\nEasyArmorStands: <easy>\nStorage schema: <schema></white>"
state.active: "active"
state.inactive: "inactive"
value.none: "none"
value.enabled: "enabled"
value.disabled: "disabled"
```

## Appendix C Automated test case inventory

These are the exact case names in one successful 286-case matrix lane, including expanded parameter cases. The same suite runs against each of the 12 API dependencies. These fixtures do not imply live server certification.

### DecoSwapCommandTest

- `hereStillRequiresAPlayerLocation()`
- `unexpectedDeploymentFailureIsLoggedWithItsCauseAndReported()`
- `commandBlockCanRollbackRecovery()`
- `[1] prefix=deploy`
- `[2] prefix=place`
- `[3] prefix=show`
- `[4] prefix=group deploy`
- `[5] prefix=group place`
- `[6] prefix=group show`
- `[7] prefix=group enable`
- `statusReportsIncompleteTransactionsInsteadOfClaimingTheModelIsInactive()`
- `recoveryRollbackAcceptsADecorationName()`
- `commandBlockStillNeedsDeploymentPermission()`
- `deploymentFailureReturnsToTheCommandBlock()`
- `[1] prefix=restore`
- `[2] prefix=remove`
- `[3] prefix=hide`
- `[4] prefix=decoration restore`
- `[1] prefix=deploy`
- `[2] prefix=place`
- `[3] prefix=show`
- `[4] prefix=group deploy`
- `[5] prefix=group place`
- `[6] prefix=group show`
- `[7] prefix=group enable`
- `[1] prefix=deploy`
- `[2] prefix=place`
- `[3] prefix=show`
- `[4] prefix=decoration deploy`
- `[1] prefix=restore`
- `[2] prefix=remove`
- `[3] prefix=hide`
- `[4] prefix=decoration restore`
- `forceRestoreStillNeedsItsPermission()`
- `inspectionTabCompletionIncludesActiveIdsAndDecorationNames()`
- `[1] prefix=deploy`
- `[2] prefix=place`
- `[3] prefix=show`
- `[4] prefix=group deploy`
- `[5] prefix=group place`
- `[6] prefix=group show`
- `[7] prefix=group enable`
- `recoveryInspectionAlsoFindsAnActiveDeployment()`
- `[1] prefix=restore`
- `[2] prefix=remove`
- `[3] prefix=hide`
- `[4] prefix=group restore`
- `[5] prefix=group hide`
- `[6] prefix=group disable`
- `playerIsStillPassedAsTheOperationActor()`
- `[1] prefix=inspect`
- `[2] prefix=recovery inspect`
- `[1] prefix=deploy`
- `[2] prefix=place`
- `[3] prefix=show`
- `[4] prefix=decoration deploy`
- `[1] prefix=restore`
- `[2] prefix=remove`
- `[3] prefix=hide`
- `[4] prefix=group restore`
- `[5] prefix=group hide`
- `[6] prefix=group disable`
- `[1] prefix=deploy`
- `[2] prefix=place`
- `[3] prefix=show`
- `[4] prefix=decoration deploy`
- `consoleCanDeployWithExplicitHomeAndRotation()`
- `[1] prefix=restore`
- `[2] prefix=remove`
- `[3] prefix=hide`
- `[4] prefix=group restore`
- `[5] prefix=group hide`
- `[6] prefix=group disable`
- `anIncorrectExplicitRestoreIdNeverFallsBackToAnotherActiveDeployment()`
- `inspectionAcceptsAnUnambiguousIdPrefix()`
- `ambiguousInspectionNamesDoNotChooseAnArbitraryDeployment()`
- `[1] prefix=restore`
- `[2] prefix=remove`
- `[3] prefix=hide`
- `[4] prefix=decoration restore`
- `statusDistinguishesMissingObjectsFromVisibleDeployments()`

### LightingCompatibilityTest

- `ordinaryNonPersistentDisplaysRemainSelectable()`
- `editorHandlesAndUnrelatedPluginDataRemainSelectable()`
- `ordinaryEntityTeleportsStillCheckNearbyDecorations()`
- `serializerRejectsAnEffectFromAnOldSelection()`
- `[1] marker=trpserveredition:beam_display`
- `[2] marker=strobelights:strobe_marker`
- `[1] marker=trpserveredition:beam_display`
- `[2] marker=strobelights:strobe_marker`
- `[3] marker=strobelights:offscreen_light_proxy`
- `[4] marker=strobelights:camera_flash_marker`
- `[5] marker=strobelights:throwable_flash_light`
- `[6] marker=strobelights:discovery_light_proxy`
- `[7] marker=strobelights:strobe_display`

### PaperVersionCompatibilityTest

- `unsupportedExportsStopBeforeReadingOrChangingServerData()`
- `[1] family=paper121, version=1.21.4`
- `[2] family=paper121, version=1.21.5`
- `[3] family=paper121, version=1.21.6`
- `[4] family=paper121, version=1.21.7`
- `[5] family=paper121, version=1.21.8`
- `[6] family=paper121, version=1.21.9`
- `[7] family=paper121, version=1.21.10`
- `[8] family=paper121, version=1.21.11`
- `[9] family=paper261, version=26.1`
- `[10] family=paper261, version=26.1.1`
- `[11] family=paper261, version=26.1.2`
- `[12] family=paper261, version=26.1.99`
- `[13] family=paper262, version=26.2`
- `[14] family=paper262, version=26.2.1`
- `[15] family=paper262, version=26.2.99`
- `[16] family=paper263, version=26.3`
- `[17] family=paper263, version=26.3.1`
- `[18] family=paper263, version=26.3.99`
- `[1] version=null`
- `[2] version=`
- `[3] version=1.21`
- `[4] version=1.21.3`
- `[5] version=1.21.12`
- `[6] version=1.22.1`
- `[7] version=2.0`
- `[8] version=25.1`
- `[9] version=26.0`
- `[10] version=26.4`
- `[11] version=27.1`
- `[12] version=26.3-pre1`
- `[13] version=26.3.0.1`
- `[14] version=26.3.-1`
- `[15] version=invalid`
- `[16] version=999999999999999999999999.1`
- `[1] family=paper121, version=26.1.2`
- `[2] family=paper121, version=26.2`
- `[3] family=paper121, version=26.3`
- `[4] family=paper261, version=1.21.4`
- `[5] family=paper261, version=26.2`
- `[6] family=paper261, version=26.3`
- `[7] family=paper262, version=1.21.11`
- `[8] family=paper262, version=26.1.2`
- `[9] family=paper262, version=26.3`
- `[10] family=paper263, version=1.21.11`
- `[11] family=paper263, version=26.1.2`
- `[12] family=paper263, version=26.2`
- `[13] family=unknown, version=1.21.4`
- `[14] family=unknown, version=26.3`

### PublicApiLinkageTest

- `everyServerApiReferenceInTheBuiltPluginExistsOnThisPaperApi()`

### CoreLogicTest

- `groupMembershipIsOrderedAndUnique()`
- `rotationsCoverAllQuarterTurns()`
- `conflictDetectionFindsOnlyChangedAndMissingValues()`
- `transactionStatesContainRecoveryLifecycle()`
- `adjacentSelectionBlocksCollapseIntoExactCuboids()`
- `clearingSelectionAlsoClearsRegionAndAnchorState()`
- `groupIconTextureAcceptsOnlyMojangTextureReferences()`
- `binaryStorageRoundTrips()`
- `diagonalSelectionBlocksKeepSeparateOutlines()`
- `irregularSelectionMeshNeverIncludesUnselectedBlocks()`
- `exactEntitySnapshotDoesNotCreateFalseChangeReports()`
- `deselectCannotRestoreStaleObjectsThroughUndo()`
- `fingerprintsAreStableAndSensitiveToContent()`
- `localeResolutionUsesSpanishAndFallback()`
- `namesAreNormalizedAndTraversalRejected()`
- `futureSchemaIsRejected()`
- `legacySchemaMigratesToCurrent()`
- `anchorTransformsRelativeCoordinates()`

### DecorationServiceLightingTest

- `packingAStaleSelectionLeavesLightEffectsAlive()`
- `[1] marker=trpserveredition:beam_display`
- `[2] marker=strobelights:strobe_marker`
- `captureKeepsNormalEntitiesAndTheirLocalIdsWhileIgnoringStaleEffects()`
- `realSavedDisplayChangesAreStillReportedWhenLightingIsPresent()`
- `updatingASelectionDoesNotAdoptEffects()`
- `selectedLightEffectsDoNotAppearAsAdditionalChanges()`
- `packingSavedSelectionIdsAlsoLeavesLightEffectsAlive()`
- `normalAdditionalEntitiesAreStillReportedAlongsideEffects()`
- `[1] marker=trpserveredition:beam_display`
- `[2] marker=strobelights:strobe_marker`

### DecorationServiceWaterloggingTest

- `[1] material=OAK_FENCE, wet=true`
- `[2] material=OAK_FENCE, wet=false`
- `[3] material=OAK_STAIRS, wet=true`
- `[4] material=OAK_STAIRS, wet=false`

### DeploymentEngineLifecycleTest

- `forcedGroupRetryRestoresLegacyUnlockedBarrelSnapshotsAfterARestart()`
- `entityOnlyDeploymentsLoadTheirActualChunksAfterRestartBeforeCheckingVisibility()`
- `forcedGroupPlacementKeepsItsOwnNewOverlappingMembers()`
- `applyingOwnersRemainInspectableAndCannotBeDiscardedAsOrphans()`
- `forcedRestoreFindsTransitiveBlockersOutsideTheOriginalFootprint()`
- `acceptingRecoveryRetainsWorldBlocksAndClearsTheOwnershipAfterRestart()`
- `aConflictIsInspectableAndAForcedRestoreUsesTheOriginalSnapshot()`
- `forcedGroupPlacementReplacesAModelStillRecordedAtHome()`
- `failedOperationsStillCompleteWhenProgressCleanupThrowsTheSameException()`
- `duplicateHomeReportsTheSameDeploymentsIdInsteadOfAnUnrelatedOverlap()`
- `aProgressCleanupFailureCannotMarkAnActiveDeploymentAsFailed()`
- `entitiesMovedToAnotherChunkRemainDiscoverableAfterRestart()`
- `aFailedRestoreLeavesRecoveryInsteadOfAFakeActiveDeploymentAndCanBeRetried()`
- `forcedRestoreAlsoClosesTheNewerDeploymentBlockingItsFootprint()`
- `aProgressCleanupFailureCannotReopenACommittedRestore()`
- `legacyEntityJournalsRecoverTheirPositionsFromTheSavedDecoration()`
- `anotherRequestCannotClearAnOperationsBusyFlag()`
- `chunkLoadingFailuresCompleteTheOperationWithoutLeavingItBusy()`
- `failureBeforeTheFirstScheduledBatchStillCompletesAndReleasesBusy()`
- `unforcedRestoreStillRequiresNewestToOldestOrder()`
- `aRemovedDecorationDoesNotBlockAnotherDecorationForever()`
- `missingRollbackDataIsReportedBeforeRemovingOtherConflicts()`
- `forcedGroupHideRecoversPendingMembersAndTheirNewerBlockers()`
- `aFailedDeploymentReservesItsFootprintBeforeAndAfterRestart()`
- `forcedGroupPlacementRecoversPendingAndOverlappingRecordsAfterRestart()`
- `aJournalWriteFailureNeverReportsTheDeploymentAsSuccessfullyActive()`
- `internalBlockConflictOverrideDoesNotRemoveOtherDeploymentsWithoutExplicitForceCleanup()`
- `forcedPlacementRemovesTheWholeBlockingModelIncludingItsDistantEntities()`

### DeploymentEngineVisibilityTest

- `aBlockBeyondTheOldSampleLimitStillKeepsTheDecorationVisible()`
- `aRemainingBlockKeepsAPartiallyRemovedDecorationVisible()`
- `emptyDeploymentsDoNotStayVisibleForever()`
- `aPreviouslyMissingDecorationCanBecomeVisibleAgain()`

### GroupServiceTest

- `[1] force=false, hidden=false, effectiveForce=false`
- `[2] force=true, hidden=false, effectiveForce=true`
- `[3] force=false, hidden=true, effectiveForce=true`
- `[4] force=true, hidden=true, effectiveForce=true`
- `[1] operation=deploy`
- `[2] operation=restore`
- `[1] force=false`
- `[2] force=true`

### LanguageServiceTest

- `transactionIdsCanBeCopiedFromBothLanguageBundles()`

### ResourceTest

- `pluginAndConfigResourcesParse()`
- `languageBundlesHaveIdenticalKeys()`

### SelectionModeTest

- `failureToScheduleAScanDoesNotLeaveTheSelectionBusy()`
- `blockLimitDoesNotTruncateTheRegionOrChangeTheMode()`
- `anIncompleteRegionCanChangeModeWithoutLosingItsFirstCornerOrObjects()`
- `saveWritesTheCombinedSelectionWithoutReselectingRemovedRegionBlocks()`
- `returningToRegionDoesNotReselectObjectsRemovedIndividually()`
- `cancellationKeepsTheModeCornersAndEntirePreviousSelection()`
- `markingAnotherRegionAddsToThePreviousRegionAndIndividualObjects()`
- `theWholeRegionImportCanBeUndoneInOneStep()`
- `savingOrSwitchingAgainWhileTheRegionIsScanningReportsBusy()`
- `changingModeImportsTheRegionAndKeepsIndividualObjects()`
- `scanFailureDoesNotLeaveAPartialRegionOrABusySelection()`
- `entityLimitDoesNotLeaveImportedBlocksBehind()`
- `anExplicitBlocksImportKeepsItsFilterWhenChangingMode()`
- `shiftSwapPreservesTheRegionThroughAnchorAndObjectModes()`

### BlockSerializerRegistryTest

- `[1] complete=minecraft:oak_fence[east=false,north=false,south=false,waterlogged=true,west=false], compact=minecraft:oak_fence[east=false,north=false,south=false,waterlogged=true,west=false]`
- `[2] complete=minecraft:oak_fence[east=false,north=false,south=false,waterlogged=false,west=false], compact=minecraft:oak_fence`
- `[3] complete=minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=true], compact=minecraft:oak_stairs[waterlogged=true]`
- `[4] complete=minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false], compact=minecraft:oak_stairs`
- `[5] complete=minecraft:oak_slab[type=bottom,waterlogged=true], compact=minecraft:oak_slab[waterlogged=true]`
- `[6] complete=minecraft:oak_slab[type=bottom,waterlogged=false], compact=minecraft:oak_slab`
- `[7] complete=minecraft:ladder[facing=north,waterlogged=true], compact=minecraft:ladder[waterlogged=true]`
- `[8] complete=minecraft:ladder[facing=north,waterlogged=false], compact=minecraft:ladder`
- `[9] complete=minecraft:brain_coral[waterlogged=true], compact=minecraft:brain_coral`
- `[10] complete=minecraft:brain_coral[waterlogged=false], compact=minecraft:brain_coral[waterlogged=false]`
- `[1] rotation=NONE`
- `[2] rotation=CLOCKWISE_90`
- `[3] rotation=CLOCKWISE_180`
- `[4] rotation=COUNTERCLOCKWISE_90`
- `[1] complete=minecraft:oak_fence[east=false,north=false,south=false,waterlogged=true,west=false], compact=minecraft:oak_fence[east=false,north=false,south=false,waterlogged=true,west=false]`
- `[2] complete=minecraft:oak_fence[east=false,north=false,south=false,waterlogged=false,west=false], compact=minecraft:oak_fence`
- `[3] complete=minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=true], compact=minecraft:oak_stairs[waterlogged=true]`
- `[4] complete=minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false], compact=minecraft:oak_stairs`
- `[5] complete=minecraft:oak_slab[type=bottom,waterlogged=true], compact=minecraft:oak_slab[waterlogged=true]`
- `[6] complete=minecraft:oak_slab[type=bottom,waterlogged=false], compact=minecraft:oak_slab`
- `[7] complete=minecraft:ladder[facing=north,waterlogged=true], compact=minecraft:ladder[waterlogged=true]`
- `[8] complete=minecraft:ladder[facing=north,waterlogged=false], compact=minecraft:ladder`
- `[9] complete=minecraft:brain_coral[waterlogged=true], compact=minecraft:brain_coral`
- `[10] complete=minecraft:brain_coral[waterlogged=false], compact=minecraft:brain_coral[waterlogged=false]`

### ContainerLockSerializationTest

- `anExistingUnlockedBarrelSnapshotCanBeRestoredOnPaper1214()`
- `[1] type=interface org.bukkit.block.Barrel`
- `[2] type=interface org.bukkit.block.Chest`
- `[3] type=interface org.bukkit.block.ShulkerBox`
- `[4] type=interface org.bukkit.block.Hopper`
- `[5] type=interface org.bukkit.block.Furnace`
- `[6] type=interface org.bukkit.block.BlastFurnace`
- `[7] type=interface org.bukkit.block.Smoker`
- `[8] type=interface org.bukkit.block.BrewingStand`
- `[9] type=interface org.bukkit.block.Dispenser`
- `[10] type=interface org.bukkit.block.Dropper`
- `[11] type=interface org.bukkit.block.Crafter`
- `[1] lock=null`
- `[2] lock=`
- `[3] lock=Halloween key`
- `[4] lock=   `
- `[5] lock=§6Halloween`

### SkullProfileCodecTest

- `textureOnlyHeadsGetAStableProfileId()`
- `distinctSignedTexturesSurviveSnapshotAndRestoreEvenWithTheSameOwner()`
- `oldUuidOnlyRecordsStillUseTheAvailableCachedProfile()`

### ArmorStandEntitySerializerTest

- `captureOnlyReadsSlotsSupportedByTheStand()`
- `restoreKeepsEquipmentPosesAndLocksWithoutSettingMobDropChances()`
- `restoreSkipsEquipmentForUnsupportedSlotsInOldTemplates()`
- `mobEquipmentAndDropChancesStillRoundTrip()`

### DisplayEntitySerializerTest

- `restoringAnEmptyDisplayClearsItsPreviousItem()`
- `[1] hasItem=false`
- `[2] hasItem=true`
- `captureTreatsAMissingItemAsAnEmptyDisplay()`

## Appendix D Repository license text

The repository's license text is reproduced below for context. This reproduction does not change the governing terms or add a separate permission grant.

```text
# PolyForm Noncommercial License 1.0.0

<https://polyformproject.org/licenses/noncommercial/1.0.0>

Required Notice: Copyright 2026 MrDinoCarlos (https://github.com/MrDinoCarlos/DecoSwap)

## Acceptance

In order to get any license under these terms, you must agree to them as both strict obligations and conditions to all your licenses.

## Copyright License

The licensor grants you a copyright license for the software to do everything you might do with the software that would otherwise infringe the licensor's copyright in it for any permitted purpose.  However, you may only distribute the software according to [Distribution License](#distribution-license) and make changes or new works based on the software according to [Changes and New Works License](#changes-and-new-works-license).

## Distribution License

The licensor grants you an additional copyright license to distribute copies of the software.  Your license to distribute covers distributing the software with changes and new works permitted by [Changes and New Works License](#changes-and-new-works-license).

## Notices

You must ensure that anyone who gets a copy of any part of the software from you also gets a copy of these terms or the URL for them above, as well as copies of any plain-text lines beginning with `Required Notice:` that the licensor provided with the software.  For example:

> Required Notice: Copyright Yoyodyne, Inc. (http://example.com)

## Changes and New Works License

The licensor grants you an additional copyright license to make changes and new works based on the software for any permitted purpose.

## Patent License

The licensor grants you a patent license for the software that covers patent claims the licensor can license, or becomes able to license, that you would infringe by using the software.

## Noncommercial Purposes

Any noncommercial purpose is a permitted purpose.

## Personal Uses

Personal use for research, experiment, and testing for the benefit of public knowledge, personal study, private entertainment, hobby projects, amateur pursuits, or religious observance, without any anticipated commercial application, is use for a permitted purpose.

## Noncommercial Organizations

Use by any charitable organization, educational institution, public research organization, public safety or health organization, environmental protection organization, or government institution is use for a permitted purpose regardless of the source of funding or obligations resulting from the funding.

## Fair Use

You may have "fair use" rights for the software under the law. These terms do not limit them.

## No Other Rights

These terms do not allow you to sublicense or transfer any of your licenses to anyone else, or prevent the licensor from granting licenses to anyone else.  These terms do not imply any other licenses.

## Patent Defense

If you make any written claim that the software infringes or contributes to infringement of any patent, your patent license for the software granted under these terms ends immediately. If your company makes such a claim, your patent license ends immediately for work on behalf of your company.

## Violations

The first time you are notified in writing that you have violated any of these terms, or done anything with the software not covered by your licenses, your licenses can nonetheless continue if you come into full compliance with these terms, and take practical steps to correct past violations, within 32 days of receiving notice.  Otherwise, all your licenses end immediately.

## No Liability

***As far as the law allows, the software comes as is, without any warranty or condition, and the licensor will not be liable to you for any damages arising out of these terms or the use or nature of the software, under any kind of legal claim.***

## Definitions

The **licensor** is the individual or entity offering these terms, and the **software** is the software the licensor makes available under these terms.

**You** refers to the individual or entity agreeing to these terms.

**Your company** is any legal entity, sole proprietorship, or other kind of organization that you work for, plus all organizations that have control over, are under the control of, or are under common control with that organization.  **Control** means ownership of substantially all the assets of an entity, or the power to direct its management and policies by vote, contract, or otherwise.  Control can be direct or indirect.

**Your licenses** are all the licenses granted to you for the software under these terms.

**Use** means anything you do with the software requiring one of your licenses.
```
