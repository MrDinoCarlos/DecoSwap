# Storage

DecoSwap creates this layout below `plugins/DecoSwap/`:

```text
config.yml
groups.yml
players.yml
lang/en_US.yml
lang/es_ES.yml
config.yml.defaults.yml
lang/en_US.yml.defaults.yml
lang/es_ES.yml.defaults.yml
decorations/<safe-id>/meta.yml
decorations/<safe-id>/data.dswap
snapshots/<deployment-uuid>.dsnap
transactions/<deployment-uuid>.yml
transactions/<deployment-uuid>.expected
transactions/archive/
backups/
```

Large content uses a bounded, versioned GZIP binary format. `DSWP` identifies Decoration payloads and `DSNP` identifies Snapshot/expected-state payloads. Each header has a format version; Decorations also carry a schema version. Lengths and collection counts are validated while reading. Metadata and transaction state remain YAML for inspection.

`groups.yml` stores ordered Group membership and an optional `icon-texture` Mojang texture hash for the Groups GUI. Existing groups without `icon-texture` continue using the default group head.

Writes use a same-directory temporary file, close/force the file channel, and atomically replace the destination where the filesystem supports it. Existing templates are backed up before update or delete. Retention is configurable.

The `.defaults.yml` files are internal snapshots of the bundled defaults. During startup and `/ds reload`, DecoSwap adds missing keys and updates values that still match the previous bundled default, while preserving administrator-modified values. A dated `.bak-*` copy is created before a merge.

Saved blocks contain relative coordinates, canonical BlockData, supported tile-state properties, serialized ItemStack bytes, and PDC bytes. Saved entities contain local IDs, relative transforms, semantic properties, ItemStack bytes, scoreboard tags, PDC, passenger IDs, captured leash relationships, and an exact Paper entity snapshot. The exact snapshot preserves type-specific data such as items, effects, colors, brightness, poses, transformations, and plugin-owned PDC; semantic fields remain the cross-version fallback. Exact snapshots are excluded from change fingerprints so volatile NBT cannot create false reports. Runtime `decoswap:*` editor/deployment keys are replaced with the current deployment values when entities are spawned.
Player-head block properties include the complete Paper profile properties, including signed texture values, as well as the owner ID, name, and note-block sound. Decorations saved by earlier versions only contain the owner UUID, so their missing custom textures cannot be reconstructed from the stored file; capture the original heads again to update those templates.

Snapshots contain only exact coordinates that the Deployment will change, relative to its target Anchor. Expected-state files hold the semantic deployed block state used for conflict checks. When an active home model is saved, its snapshot membership and expected fingerprints are updated: newly adopted blocks receive an air rollback baseline, deselected blocks are released, and retained blocks keep their original rollback state. Completed files are deleted or archived according to configuration. Files needed by an incomplete transaction are never silently discarded.

Transaction YAML includes optional `entity-locations` entries with absolute `x`, `y`, and `z` coordinates in the target world. These retain entity chunks, including new chunks reached by editor teleports, so unloaded displays and armor stands can be found before deciding a deployment is missing or restoring it. Old journals without this field remain readable; positions are reconstructed from the saved Decoration where available. A missing position alone never proves that a tracked entity has disappeared.

Active and incomplete transactions both reserve their expected block coordinates, in creation order. The latest failure reason remains available through inspection and restart. A failed world operation enters recovery and releases its busy flag; durable ACTIVE/COMMITTED writes precede success. Errors closing progress UI or archiving completed files are logged without reopening a finished world operation. Accepting recovery durably closes the record before releasing ownership and retaining the current world state.

Data with a newer schema is rejected without overwriting it. Invalid files remain in place and are reported; administrators can recover from `backups/`.
