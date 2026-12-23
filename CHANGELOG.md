# DecoSwap Changelog

Current implementation: **1.0.0**.

The announcement text follows the requested 🆕 / 🛠️ / 🔧 format and is available separately in [CHANGELOG_DISCORD_EN.txt](CHANGELOG_DISCORD_EN.txt). It combines initial features and subsequent verified improvements into one 0.1.X announcement. The detailed notes below separate the earliest recorded implementation, recent working builds, and changes whose individual release assignment is unavailable.

## Changelog 1.0.0

- Added a Paper 26.4.x runtime export accepting 26.4 and 26.4.1.
- Added compilation and regression/API linkage checks for published Paper 26.4 and 26.4.1 APIs, using the same exported 26.4 classes in both runtime lanes.
- Updated plugin and bundled resource versions to 1.0.0; runtime JARs are generated in build/libs.

## Changelog 0.1.X

```text
Changelog 0.1.X
From the initial recorded implementation to 0.1.17.

🆕 Added reusable Decorations made from exact blocks and selected entities.
🆕 Added OBJECT, REGION, and ANCHOR wand modes, region import, filters, inversion, and undo.
🆕 Added save, update, edit, pack, place, restore, and delete workflows.
🆕 Added home placement, placement at the player, and four quarter-turn rotations.
🆕 Added Groups for managing several Decorations at their saved home locations.
🆕 Added localized menus, custom Group icons, a selector shortcut, and an in-game guide.
🆕 Added English and Spanish messages with per-player language preferences.
🆕 Added automatic change reports with private red outlines and readable entity details.
🆕 Added supported block-state, inventory, PDC, sign, banner, head, and spawner serialization.
🆕 Added armor stand, Display, Interaction, hanging entity, living entity, and vehicle support.
🆕 Added exact Paper entity snapshots with a semantic restoration fallback.
🆕 Added optional EasyArmorStands detection and targeting for small or invisible entities.
🆕 Added rollback snapshots, persistent transaction journals, backups, and recovery commands.
🆕 Added a Bukkit developer API and Decoration/Group lifecycle events.
🆕 Added a complete English reference, operator guides, and verified changelog files.
🆕 Added separate exports for Paper 1.21.4–1.21.11, 26.1.x, 26.2.x, and 26.3.x.
🆕 Added an export bundle with sources, license, compatibility reports, and SHA-256 checksums.
🛠️ Fixed armor stand equipment handling, unsupported slots, and Mob-only drop-chance calls.
🛠️ Fixed saving and restoring ItemDisplays with an empty or null item.
🛠️ Fixed wand mode changes clearing existing region, block, or entity selections.
🛠️ Fixed removed region members returning during a later save or mode switch.
🛠️ Fixed partial selection changes after cancelled, failed, or oversized region scans.
🛠️ Fixed partial saves replacing existing model members outside an explicit edit.
🛠️ Fixed active home edits leaving snapshot membership and ownership out of sync.
🛠️ Fixed waterlogged block properties being lost in captured or restored data.
🛠️ Fixed different custom head textures sharing an owner identity losing their distinct profiles.
🛠️ Fixed known temporary lighting effects being captured, tracked, or removed as decorations.
🛠️ Fixed stale visibility results and checks missing blocks beyond the former sample limit.
🛠️ Fixed unloaded or moved tracked entities being mistaken for permanently missing objects.
🛠️ Fixed inspection missing active, running, or recoverable deployment records.
🛠️ Fixed ambiguous or invalid deployment references selecting an unrelated instance.
🛠️ Fixed force options and permissions not reaching every supported command route.
🛠️ Fixed forced Group placement skipping members that still had recorded home deployments.
🛠️ Fixed forced cleanup failing to restore newer and transitive blocking deployments in order.
🛠️ Fixed overlapping new Group members removing one another during forced placement.
🛠️ Fixed forced Group restoration leaving incomplete member transactions behind.
🛠️ Fixed internal hide/rollback paths removing other owners without explicit force cleanup.
🛠️ Fixed completed operations reopening as recovery records after UI or cleanup errors.
🛠️ Fixed failures leaving incorrect busy flags or losing persistent footprint reservations.
🛠️ Fixed the Paper 1.21.4 LockCode crash when restoring an unlocked container.
🛠️ Fixed unexpected command and GUI errors losing their exception details.
🛠️ Fixed version detection accepting unrelated Minecraft major versions.
🔧 Improved copyable UUID messages, name/prefix lookup, and command completion.
🔧 Improved original-model hiding checks, save-before-hide behavior, and GUI feedback.
🔧 Improved exact wireframe meshing without outlining unselected gaps.
🔧 Improved entity chunk tracking and recovery after restart.
🔧 Improved durable ACTIVE/COMMITTED transitions and operation resource cleanup.
🔧 Improved semantic fingerprints by excluding volatile exact entity snapshot payloads.
🔧 Added API compilation, binary linkage, version matching, and regression checks across Paper lines.
🔧 Added early rejection of an export installed on the wrong Paper family.
🔧 Updated the license to PolyForm Noncommercial 1.0.0 for permitted noncommercial changes and sharing.
```

## Version history

### Changelog 0.1.3 — initial recorded implementation

The initial Git commit, `833d99c`, records version 0.1.3 on 30 September 2026. This is a repository snapshot date, not a verified public release date.

- 🆕 Included reusable Decorations with exact block coordinates, entity records, home Anchors, and quarter-turn rotation.
- 🆕 Included the OBJECT, REGION, and ANCHOR selector modes, region scanning, filters, inversion, undo, and scan cancellation.
- 🆕 Included saving/updating, packing selected originals, placing templates, restoring deployments, and deleting saved records.
- 🆕 Included Groups with saved members, home placement, Group menus, and custom icon textures.
- 🆕 Included supported semantic block serializers for inventories, PDC, signs, banners, heads, spawners, command blocks, lecterns, jukeboxes, campfires, locks, and custom names.
- 🆕 Included serializers for generic entities, armor stands, Displays/Interactions, hanging entities, other living entities, and vehicles.
- 🆕 Included automatic home-model change detection, manual change inspection, readable entity reports, and private editor visuals.
- 🆕 Included localized menus, the in-game guide, English/Spanish bundles, player language settings, and permission/configuration controls.
- 🆕 Included batched placement/restoration, per-deployment rollback snapshots, expected block fingerprints, and persistent transaction journals.
- 🆕 Included ABORT, WARN_AND_SKIP, and FORCE conflict policies, per-coordinate ownership, and recovery inspection/rollback/acceptance.
- 🆕 Included compressed binary template storage, metadata, backups, atomic file replacement, and legacy template migration.
- 🆕 Included the Bukkit service API, lifecycle events, optional EasyArmorStands detection, and semantic Paper capability reporting.
- 🔧 Used Paper 1.21.4 as the compile baseline and Java 21 as the bytecode target.
- 🔧 Used PolyForm Noncommercial License 1.0.0 in the recorded baseline.

### Changelog 0.1.12 — serialization, selection, and deployment stability

These notes describe the fixes verified in the 0.1.12 working build during this development session.

- 🛠️ Fixed armor stand equipment capture/application when equipment is absent or a slot is unsupported.
- 🛠️ Restricted Mob-only drop-chance changes to Mob implementations.
- 🛠️ Fixed empty/null ItemDisplay capture and explicitly cleared a missing stored item on restore.
- 🛠️ Preserved region membership and individually selected blocks/entities when switching wand modes.
- 🛠️ Prevented an already imported region from restoring manually deselected members during save.
- 🛠️ Staged region imports before committing them, keeping the previous selection intact on cancellation, failure, or limits.
- 🛠️ Recalculated physical visibility instead of retaining a permanent hidden result or checking only a small block sample.
- 🛠️ Loaded recorded entity chunks, retained moved entity positions, and reconstructed legacy positions when possible.
- 🛠️ Preserved recovery reasons, ownership reservations, and busy-flag ownership across operation failures and restarts.
- 🛠️ Kept durable completed deployments/restores completed when progress UI, notification, or archive cleanup failed.
- 🛠️ Made active and incomplete records inspectable by their correct identity.
- 🛠️ Rejected invalid explicit restore IDs instead of falling back to another deployment.
- 🛠️ Passed force options and permission checks through the supported command aliases and non-player routes.
- 🔧 Added copyable UUID messages, unique name/UUID-prefix lookup, and matching completion suggestions.
- 🔧 Retained full exceptions in unexpected command/GUI error logs, including exceptions with no message.

### Changelog 0.1.13 — forced Group replacement and recovery

- 🆕 Added whole-Group conflict preparation before placing replacement members.
- 🛠️ Fixed `group deploy --force` skipping a member merely because a home deployment was still recorded.
- 🛠️ Restored old home records, incomplete member transactions, and overlapping owners before replacement.
- 🛠️ Restored newer blocking deployments in dependency order, including transitive blockers outside the immediate target footprint.
- 🛠️ Closed entire blocking models, including their tracked entities.
- 🛠️ Preserved intentional overlap among newly placed members of the same forced Group operation.
- 🛠️ Included incomplete member transactions in forced Group restoration.
- 🛠️ Kept APPLYING owners inspectable and prevented running operations from being discarded as orphan claims.
- 🛠️ Retained ownership-order checks for ordinary pack/hide/rollback operations without explicit dependency cleanup.
- 🔧 Reported the name and ID of each force-closed model and identified blockers whose restoration failed.
- 🔧 Prechecked required worlds, busy operations, and rollback snapshot existence before starting prepared cleanup.
- 🆕 Added the complete English product/technical reference and its ChatGPT handoff section.
- 🔧 Verified 218 automated cases in the completed working build.

### Changelog 0.1.14 — Paper 1.21.4 container restoration

- 🛠️ Fixed the `LockCode` / `DataComponentPredicate` NullPointerException produced by `setLock("")` during container restoration.
- 🛠️ Applied `setLock(null)` to empty/missing saved locks while preserving nonempty keys, whitespace, and color codes.
- 🛠️ Kept existing templates and rollback snapshots usable without a format migration.
- 🛠️ Allowed the pending Group cleanup to retry instead of ignoring the exception or discarding the saved baseline.
- 🔧 Added 17 lock regression cases covering eleven container interfaces and legacy/named lock records.
- 🔧 Added a restart/recovery/forced-deploy/forced-restore lifecycle case using the real block serializer with disk snapshots.
- 🔧 Verified 236 automated cases across 16 suites.

### Changelog 0.1.15 — proprietary licensing and packaged notices

- 🔧 Replaced the previous noncommercial license with DecoSwap Proprietary License 1.0 for that distribution.
- 🔧 Restricted program modifications, redistribution, derivatives, code reuse, and commercial use to separately authorized activities.
- 🔧 Kept normal noncommercial use, administrative configuration, and necessary runtime transformations permitted.
- 🔧 Included the exact license in runtime/source JARs at `META-INF/LICENSE`.
- 🔧 Added license name/path information to JAR manifests and synchronized the documentation.
- 🔧 Retained the existing 236-case regression result with the updated resource metadata.

### Changelog 0.1.16 — noncommercial source availability

- 🔧 Replaced the proprietary license with the official PolyForm Noncommercial License 1.0.0.
- 🔧 Permitted studying, building, modifying, and sharing original or modified code for purposes allowed by the noncommercial license.
- 🔧 Required the license or its URL and the project's required copyright notice with redistributed copies.
- 🔧 Documented that commercial purposes outside the license's grants require separate authorization.
- 🔧 Described the project as source-available rather than OSI open source.
- 🔧 Updated packaged notices, manifests, build instructions, and the English reference.
- 🔧 Verified the runtime and sources JARs contain the exact current license; 236 automated cases passed.

### Changelog 0.1.17 — Paper-family exports and compatibility verification

- 🆕 Added separate runtime exports for Paper 1.21.4–1.21.11, 26.1.x, 26.2.x, and 26.3.x.
- 🆕 Compiled the 1.21 family with Java 21 bytecode and the 26.x families with Java 25 bytecode.
- 🆕 Added family-specific `api-version`, manifest information, and generated build-target metadata.
- 🆕 Added `compilePaperMatrix`, `checkPaperMatrix`, and `exportRelease` tasks.
- 🆕 Added an export ZIP with family folders, a complete source archive, license, documentation, and SHA-256 checksums.
- 🆕 Added a machine-readable compatibility report identifying the exact Paper APIs and automated test results.
- 🛠️ Restricted version matching to the requested Minecraft families instead of accepting unrelated major versions.
- 🛠️ Stopped a mismatched export before loading or changing server data, with an actionable startup message.
- 🔧 Added checks for method, field, class/interface, and method-reference linkage throughout the compiled plugin.
- 🔧 Ran the regression suite against each available 1.21.4–1.21.11 API and representative published 26.1/26.2/26.3 APIs.
- 🔧 Updated test tooling for Java 26 and Adventure 5 while retaining Java 21 coverage.
- 🆕 Added this verified English changelog and the announcement text matching the requested image style.

## Additional 0.1.X changes without individual release assignments

These changes are visible between the recorded 0.1.3 snapshot and the current working tree. The available history does not establish an individual release number for each, so they are preserved here without invented version labels.

- 🆕 Added explicit edit sessions for loading a current model into selection and deliberately removing saved members.
- 🆕 Added clear/deselect commands and a GUI selector shortcut with inventory-full fallback.
- 🔧 Made ordinary partial updates preserve untouched saved members, while explicit edits retain exact membership changes.
- 🔧 Synchronized active home edits with rollback snapshot membership, expected fingerprints, and coordinate ownership.
- 🔧 Revalidated complete original-model membership before saving/hiding through the GUI.
- 🔧 Improved GUI placement/restoration feedback, recovery guidance, and Group icon inheritance on member entries.
- 🆕 Stored exact Paper entity snapshots with semantic fallback for unsupported or unreadable snapshots.
- 🛠️ Excluded volatile snapshot payloads from semantic change fingerprints.
- 🛠️ Preserved explicit waterlogging in captured BlockData and rollback snapshots.
- 🛠️ Preserved distinct signed custom head profiles, texture-only identities, legacy profiles, and note-block sounds.
- 🛠️ Excluded the known temporary TRPServerEdition/StrobeLights effect markers from selection, capture, matching, change reports, and packing.
- 🔧 Improved targeting for small, zero-hitbox, or invisible eligible decoration entities.
- 🔧 Replaced aggregate bounds outlines with greedy meshing of exact filled block groups and separate exact change outlines.

## History and validation scope

- The earliest available Git record is the 0.1.3 snapshot in commit `833d99c`. There are no tags or separate commits for the intermediate working versions.
- Versions 0.1.0–0.1.2 and individual 0.1.4–0.1.11 notes cannot be reconstructed reliably from the available history. No features, publication dates, or release notes have been invented for them.
- The 0.1.12–0.1.17 entries describe working builds and changes directly recorded during this development session; they do not establish public publication dates.
- The cumulative announcement includes both baseline features and later changes. It does not claim every line was newly introduced in 0.1.17.
- Compatibility checks combine compilation, binary API linkage, mocked Paper fixtures, and real temporary snapshot/journal files. They do not start a live Paper server or certify every external plugin/client combination.
- The export's `compatibility-report.json` is the authoritative record of the APIs and completed checks for that package. See [EXPORTS.md](EXPORTS.md) and [MANUAL_TESTING.md](MANUAL_TESTING.md).
- The current [LICENSE](LICENSE) governs new copies distributed under it; earlier copies retain their applicable license terms.
