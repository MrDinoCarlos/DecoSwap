# Commands

`/decoswap` and `/ds` are equivalent. Arguments in brackets are optional.

| Command | Purpose |
|---|---|
| `/ds help` | Localized command overview |
| `/ds gui` | Open the management GUI |
| `/ds reload` | Reload configuration, languages, integrations, and visuals |
| `/ds wand` | Receive the PDC-identified selector |
| `/ds mode <object\|region\|anchor>` | Change selector mode, retaining the selection and importing a completed region when leaving REGION |
| `/ds select info` | Show exact selection counts |
| `/ds clear` | Clear the current blocks, entities, and region positions |
| `/ds deselect` | Reset the entire selection, cancel scanning and editing, and remove its outlines |
| `/ds select clear` | Clear blocks and entities |
| `/ds select region [blocks\|entities\|all]` | Import the current cuboid into the exact selection |
| `/ds select blocks` / `entities` | Keep only that category |
| `/ds select invert` | Invert non-air blocks inside the current region |
| `/ds select remove <type>` | Remove a Material or EntityType from selection |
| `/ds undo` | Undo a recent selection edit |
| `/ds anchor set` / `info` / `clear` | Set, inspect, or hide the optional Anchor |
| `/ds save <name> [--force]` | Save or update a Decoration; in REGION mode it first imports a completed cuboid that has not yet been imported |
| `/ds update <name>` | Explicit update alias for a saved Decoration |
| `/ds edit <name>` / `/ds edit cancel` | Load a Decoration's current objects into the selector so members can be added or removed safely |
| `/ds delete <name>` / `/ds info <name>` / `/ds list` | Manage saved Decorations; deleting an active one leaves its deployed objects in the world |
| `/ds pack <name> [--keep-world]` | Safely update, then optionally remove exact selected objects |
| `/ds changes <name>` | Optional manual scan; block/entity edits are also detected automatically and shown in red to admins |
| `/ds deploy <name> [home\|here] [--rotation 0\|90\|180\|270] [--force]` | Deploy a Decoration or Group; `/ds place` is the simple alias |
| `/ds restore <name> [deployment-id-or-prefix] [--force]` | Restore a Decoration or Group; `/ds remove` is the simple alias |
| `/ds group create\|delete <name>` | Create or delete a Group |
| `/ds group add\|remove <group> <decoration>` | Edit ordered Group membership |
| `/ds group info\|list` | Inspect Groups |
| `/ds group deploy\|restore <name> [--force]` | Deploy or restore a Group; `place`, `show`, `hide`, and `disable` are aliases where unambiguous |
| `/ds group enable\|disable <name> [--force]` | Aliases for deploy and restore |
| `/ds active` | List registered active Deployments, marking records with no remaining visible objects |
| `/ds status <decoration>` | Show visible deployments, missing objects, or pending recovery |
| `/ds recovery list` | List incomplete transactions |
| `/ds inspect <name\|id-prefix\|id>` | Inspect an active deployment or incomplete transaction |
| `/ds recovery inspect <name\|id-prefix\|id>` | Alias for inspection, including active deployments |
| `/ds recovery rollback <name\|id-prefix\|id>` | Restore the retained snapshot of an incomplete transaction |
| `/ds recovery accept <name\|id-prefix\|id>` | Keep the current world and close an incomplete transaction |
| `/ds language <auto\|en_US\|es_ES>` | Set a persistent player language preference |
| `/ds version` | Show server, adapter, integration, and schema information |
| `/ds guide` | Open the localized in-game quick guide; `/ds book` is an alias |

In the Decorations GUI, left click places at home and right click hides. On the first hide of a saved original, the current model is saved before removal; tracked deployments restore their snapshot. Middle click scans changes, Shift + left shows information, and Shift + right opens deletion confirmation. The main menu has a Deselect button. In the Groups GUI, **Shift + left click** opens the icon picker. Choose a built-in festive head, reset to the default, or select **Custom Minecraft texture** and paste a `https://textures.minecraft.net/texture/<hash>` URL in chat. Type `cancel` to abort.

Group deployment is state-aware: deploy skips members already active at home, while restore skips members already hidden. Members with incomplete transactions report recovery instructions. Group-add completion excludes Decorations already in that Group, and group-remove completion lists only current members.

Changing wand mode with `/ds mode` or Sneak + swap hand preserves blocks, entities, region corners, and Anchor. Leaving REGION imports its completed cuboid into the existing exact selection; in OBJECT mode, add or remove individual blocks and entities. Returning to REGION and saving does not reselect removed objects unless new corners are marked or the region is explicitly imported again. Scans run in batches. If cancelled or over the volume/selection limit, the previous selection and mode remain intact.

Inspection, rollback, and accept support normalized Decoration names and unique UUID prefixes of at least four characters. UUIDs in messages can be clicked to copy them, and TAB completes the appropriate IDs and names. Ambiguous references require a longer prefix. Active records use normal restore; incomplete transactions use recovery rollback. Deploying over a completely missing active model first restores and closes its retained snapshot; incomplete transactions remain available for explicit recovery.

`--force` on placement requires `decoswap.deploy.force` and restores/closes existing home records, incomplete member transactions, and overlapping deployments before placement. Group force prepares every member footprint together, then places all new members, preserving intentional overlap inside the new Group. On restoration, `--force` requires `decoswap.restore.force`, overwrites changed-block conflicts, and restores newer blocking deployments first. `/ds group restore <name> --force` also includes incomplete member transactions. Each closed deployment is reported to the player and console log. Cleanup restores whole blocking models, including their entities and transitive blockers outside the immediate target footprint. Missing snapshots, busy operations, event cancellation, and internal errors still abort with the identified record; force does not silently accept or delete unavailable rollback data.

Console and command blocks can place and remove saved Decorations and Groups without an online player. For example, use `ds place festival` and `ds remove festival` in a command block, or `ds group enable party` and `ds group disable party` for a Group. Placement defaults to the saved home Anchor. The `here` option requires a player's location. Completion and error messages go to the original command sender; normal permissions and conflict checks still apply. Selection, saving, editing, GUI, and guide commands require a player. Recovery rollback also works from console and command blocks.

Names are normalized to safe internal IDs. Display names remain readable. Path separators, traversal, device names, and unsafe characters are rejected.

The root commands are the recommended interface so Decorations and Groups use the same words (`save`, `pack`, `place`, `remove`). The older `/ds decoration ...` forms remain accepted as compatibility aliases but are intentionally hidden from tab completion.
