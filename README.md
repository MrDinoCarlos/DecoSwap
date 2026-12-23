# DecoSwap

DecoSwap 1.0.0 is a Paper plugin for capturing exact blocks and entities as reusable Decorations, organizing them into Groups, and deploying them with a fresh rollback Snapshot. Separate runtime exports target Paper 1.21.4–1.21.11, 26.1.x, 26.2.x, 26.3.x, and 26.4.x (26.4 and 26.4.1).

Created by [MrDinoCarlos](https://github.com/MrDinoCarlos) · [mrdino.es](https://mrdino.es/) · [GitHub](https://github.com/MrDinoCarlos)

## Requirements

XmasLights 2.7+ is an optional integration. Selecting one visible light part captures its entire segment with its logical state. Placement creates independent, animated copies and supports rotation, regeneration and rollback. RGB carriers and owned native LIGHT blocks remain temporary effects. Both plugins must be updated to preserve working lights; older templates containing only XmasLights displays must be saved again. No extra controller entity or hard dependency is added.


- The export matching your Paper family: 1.21.4–1.21.11, 26.1.x, 26.2.x, 26.3.x, or 26.4.x
- Java 21+ for the 1.21 export; Java 25+ for the 26.x exports
- No mandatory plugins. EasyArmorStands is detected optionally.

Build with `./gradlew build` (`gradlew.bat build` on Windows) for purposes permitted by the license. Run `gradlew.bat exportRelease` for the organized five-family package in `build/exports/DecoSwap-1.0.0` and its ZIP in `build/distributions`. Individual JARs in `build/libs` include their Paper family in the filename. See [EXPORTS.md](EXPORTS.md) for exact files, build toolchains, API pins, and verification scope.

## Basic workflow

1. Run `/ds wand`.
2. In OBJECT mode, click only the blocks and entities that belong to the Decoration. Sneak + swap hand cycles OBJECT, REGION, and ANCHOR.
3. Run `/ds save christmas_tree`; the player's current position is used automatically when no Anchor was set. In region mode, saving imports the completed region automatically.
4. Run `/ds pack christmas_tree` only when you want to remove those exact selected objects.
5. Later, run `/ds place christmas_tree`.
6. Run `/ds remove christmas_tree` to remove the exact spawned entities and restore the blocks captured immediately before deployment.

`SAVE` captures or updates a template and keeps the selected world objects. An Anchor is optional: new templates use the player's current position. Use `/ds edit <name>` to load a template, add or deselect exact objects, and save it without replacing the rest accidentally. `/ds clear` clears the current selection; `/ds deselect` also exits edit mode, cancels region scanning, and removes selection outlines. Saving an active home deployment accepts detected edits without selecting the red marker and updates its rollback transaction. `/ds save <name> --hide` writes the template and restores its active snapshot. `PLACE`/`DEPLOY` writes a fresh pre-deployment snapshot before changing the world. `REMOVE`/`RESTORE` validates the deployed state, removes spawned entity UUIDs, and restores that snapshot. Deleting a deployed Decoration detaches its transactions and leaves its current blocks and entities in the world.

The first Pack cannot reconstruct a permanent block that was replaced before DecoSwap began tracking the position. Prefer exact selection and make a world backup before the first pack of an existing build. Every normal Deploy does capture the current state first.

## Selection and visuals

Selections are sets of exact block coordinates and entity UUIDs. Saving or changing away from REGION imports its objects into the same exact set, keeping previously selected objects and the region corners. Continue in OBJECT mode to add or remove individual objects; switching back and saving preserves those edits. Players and DecoSwap editor entities cannot be captured. Non-persistent runtime entities are excluded by default, with explicit exceptions for decoration types such as displays, armor stands, interactions, and hanging entities. Zero-hitbox entities can be selected by aiming at their origin/pivot.

`/ds gui` opens localized, paginated menus for Decorations, Groups, active Deployments, selection information, the selector tool, and help. Click **Get selector** in the main menu to receive the configured selection tool directly; if the inventory is full, it is safely dropped at the player's feet. **Deselect everything** resets the selection and edit state. In Decorations, left click places a model at home and right click hides it; an original model is saved again before its first hide, while a tracked deployment restores its rollback snapshot. Its other controls use vanilla custom player heads backed by Mojang skin textures. In the Groups menu, Shift + left click opens festive presets or a validated custom `textures.minecraft.net` URL; the selected icon is persisted in `groups.yml` and inherited by member Decoration heads. No resource pack, ItemsAdder, Oraxen, or other asset plugin is required.

Selection feedback uses temporary BlockDisplay and TextDisplay entities. Face-connected blocks that fill a rectangle or cuboid share one exact wireframe; diagonal and irregular pieces remain separate, so the outline never includes unselected gaps. Red change outlines are meshed independently and contain only changed coordinates. Visuals are non-persistent, PDC tagged, interaction-free, visible only to their owner, and removed on clear, quit, disable, and startup orphan cleanup. DecoSwap does not use particles.

## Deployment safety

Deployment follows `capture current blocks → atomically write compressed snapshot → atomically journal PREPARED → batch world changes → journal ACTIVE`. Restoration compares semantic fingerprints that include BlockData, tile PDC, properties, and inventory bytes. The default `ABORT` policy preserves changed world data. `WARN_AND_SKIP` and `FORCE` are configurable; `/ds restore ... --force` requires its own permission.

Overlaps are rejected by default. With overlap enabled, ownership is tracked per exact block and normal restoration follows reverse deployment order. Forced placement restores conflicting old deployments before replacing the model; Group force prepares the entire Group first so its new members remain together. Forced restoration also restores newer blocking deployments in order. Incomplete transactions survive restart and can be included in a forced Group cleanup. `/ds inspect <name|id-prefix|id>` inspects active, running, and incomplete records; UUID components can be clicked to copy. Recovery rollback and accept support names and unique UUID prefixes. Completely missing active models have their old snapshots restored and closed before another placement; unloaded entities are checked in their recorded chunks first.

For the complete English product and technical reference, including descriptions and ChatGPT handoff instructions, see [DECOSWAP_COMPLETE_REFERENCE_EN.md](DECOSWAP_COMPLETE_REFERENCE_EN.md). See also [GUIDE.md](GUIDE.md), [COMMANDS.md](COMMANDS.md), [PERMISSIONS.md](PERMISSIONS.md), [STORAGE.md](STORAGE.md), [COMPATIBILITY.md](COMPATIBILITY.md), and [MANUAL_TESTING.md](MANUAL_TESTING.md).

The verified history is in [CHANGELOG.md](CHANGELOG.md). [CHANGELOG_DISCORD_EN.txt](CHANGELOG_DISCORD_EN.txt) provides the cumulative English announcement in the requested emoji format.

Version 0.1.14 fixes Paper 1.21.4 container restoration failing in `LockCode`/`DataComponentPredicate`: saved empty locks are cleared with a null key. Existing templates and rollback snapshots remain compatible. After replacing the JAR and restarting, retry the intended forced Group operation to recover its pending members.

The in-game quick guide is available with `/ds guide` and from the GUI help button. It explains selection, saving, updating, packing, placement, restoration, change detection, and Groups. More advanced operational details belong in the [project wiki](https://github.com/MrDinoCarlos/DecoSwap/wiki).

## License

Copyright 2026 MrDinoCarlos. DecoSwap is source-available under the [PolyForm Noncommercial License 1.0.0](LICENSE). You may use, study, build, modify, and redistribute original or modified copies for noncommercial purposes permitted by the license. Redistributions must include the license or its URL and all `Required Notice:` notices. Commercial purposes, including commercial modification and redistribution, are not granted under the general noncommercial permission; obtain a separate authorization from the rights holder where needed. The license defines permitted purposes, including its specific provisions for nonprofit and public organizations.

The exact license is included in both JARs at `META-INF/LICENSE`, with its name and path in their manifests. From 0.1.16, new copies are distributed under these terms; earlier copies retain the terms attached to them. Third-party components retain their own licenses.

Because it restricts commercial purposes, this is a source-available license rather than an OSI open-source license. The [Open Source Definition](https://opensource.org/osd) requires permission for modification, redistribution, and commercial fields of use.
