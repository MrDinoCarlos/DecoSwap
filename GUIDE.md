# DecoSwap quick guide

DecoSwap 0.1.17 is designed around four readable actions:

```mermaid
flowchart LR
  A[Select exact objects] --> B[Save template]
  B --> C[Place or deploy]
  C --> D[Remove or restore]
  B --> E[Change world objects]
  E --> F[Changes scan in red]
  F --> B
```

## First decoration

1. Click **Get selector** in `/ds gui`, or run `/ds wand`.
2. Use `/ds mode object`.
3. Click each block and entity that belongs to the decoration. The blue Display wireframes are private to you.
4. Run `/ds save SpawnChristmas`.

The Anchor step is optional. New templates use the player's current position. Existing templates keep their original home position when updated.

`/ds save` never removes world objects. Use `/ds edit SpawnChristmas` to load the current model before adding or removing selections. Use `/ds save SpawnChristmas --hide` (or `/ds pack SpawnChristmas`) when the selected objects should be removed after the file is safely written.

## Region convenience selection

Use `/ds mode region`, then left click Position 1 and right click Position 2. Saving or switching away from REGION automatically adds its blocks and entities to the current selection. Continue in OBJECT mode to add blocks or entities outside the region, or remove individual objects inside it. Both `/ds mode` and Sneak + swap hand retain the selection and region corners. To import only one category, use one of:

```text
/ds select region all
/ds select region blocks
/ds select region entities
```

The imported content becomes an exact object list, deduplicated with previously selected objects. Marking another region adds to this list. Returning to REGION and saving preserves individual removals and category filters; new corners or an explicit import start another import. Scans are applied as a single undoable change and leave the previous selection intact if cancelled or over a limit. Use `/ds clear` to reset the current selection and region positions, or `/ds deselect` to also exit edit mode and remove all selection outlines. The main GUI has a **Deselect everything** button.

## Place and restore

```text
/ds place SpawnChristmas
/ds remove SpawnChristmas
```

`place` creates a fresh pre-deployment snapshot before changing blocks. `remove` checks for conflicts, removes only entities spawned by that deployment, and restores the captured world state. The longer names `/ds deploy` and `/ds restore` remain available.

The same words work for Groups:

```text
/ds place Christmas2026
/ds remove Christmas2026
```

You can also use `/ds group deploy Christmas2026` and `/ds group restore Christmas2026`.

## Updating edits

After changing a block, armor stand, Display Entity, item frame, sign, or other object in an active home deployment, DecoSwap detects the affected coordinates automatically. Hidden templates are not scanned. Admins see red Display outlines and a localized chat report with the object name and coordinates. You can also request an immediate scan with:

```text
/ds changes SpawnChristmas
```

Changed blocks and found entities are outlined red for administrators. Missing entities are marked at their expected location and listed by type/name and coordinates, never by raw UUID. Run `/ds save SpawnChristmas` to accept the current state automatically; selecting the red error is not required. Use `/ds save SpawnChristmas --hide` to save and remove all current objects from the template location.

Saving an existing name updates the template and creates a backup when enabled. It does not remove anything from the world.

## Groups

```text
/ds group create Christmas2026
/ds group add Christmas2026 SpawnChristmas
/ds group add Christmas2026 MainStreetLights
/ds place Christmas2026
/ds remove Christmas2026
```

Group members retain their order. Group deployment is transactional where safe: if a member fails, already-applied members are rolled back and the failure is reported.

## In-game guide and advanced help

Run `/ds guide` or click Help in `/ds gui` to open the localized vanilla written-book guide. Minecraft written books cannot contain raster screenshots without a resource pack, so the guide uses clear pages and the GUI uses vanilla custom heads as visual icons.

For storage, permissions, recovery transactions, compatibility, and the complete manual test matrix, use the repository documents or the [DecoSwap wiki](https://github.com/MrDinoCarlos/DecoSwap/wiki).
