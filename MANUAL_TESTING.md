# Manual testing matrix

Use a disposable test world and retain its backup. Repeat the version section on each supported server build.

## Selection

- Get `/ds wand`; verify only the PDC-marked tool activates controls.
- In OBJECT mode, select and deselect separated blocks and entities with left/right actions. Verify no damage, normal interaction, or block breaking occurs.
- Set REGION positions and save directly; verify blocks and entities are imported before the model is written. Mix an OBJECT selection inside the region and verify it is stored once and only the region outline is shown. Also import blocks/entities/all manually, then remove individual objects. Test `/ds clear`, selection limits, and a region over the configured volume.
- Select individual objects, mark a REGION, and change to OBJECT with `/ds mode object` and with Sneak + swap hand through ANCHOR. Verify the complete region, earlier objects, corners, and Anchor remain selected. Add blocks/entities outside it, deselect some inside it, switch back to REGION, and save. Verify removed objects stay excluded after reload. Mark another region and verify it adds to the previous selection without duplicates. Test blocks-only and entities-only imports, undo, cancellation mid-scan, and both selection limits; a failed or cancelled scan must preserve the complete previous selection and mode.
- Confirm adjacent rectangular selections share one exact Display wireframe, diagonal blocks remain separate, irregular selections never include gaps, and the crosshair target stays highlighted. Aim at the origin/pivot of a zero-hitbox ItemDisplay, BlockDisplay, TextDisplay, Interaction, and marker armor stand; verify each can be toggled with the DecoSwap selector.
- Join with a second player and verify editor visuals are visible only to the owner. Quit, change worlds, clear, disable, and restart; verify no visual entity remains.
- Confirm no particle appears during any selector operation.
- Set an Anchor, switch back to OBJECT mode, and verify its gizmo disappears immediately; use `/ds anchor clear` and confirm it is also removed without reconnecting.
- Start an edit and region scan, then run `/ds deselect` and repeat with the main GUI button. Verify selection, anchor, region positions, edit target, undo history, and all selection/change outlines are cleared.

## Blocks

Round-trip stairs, doors, trapdoors, rails, repeaters, comparators, signs/hanging signs, containers, shulker boxes, furnaces, hoppers, player heads, banners, lecterns, jukeboxes, beehives, campfires, decorated pots, spawners, and waterlogged blocks. Test rotations 0/90/180/270. Verify inventory permission and dangerous-data configuration.

Save wet and dry fences, stairs, slabs, ladders, signs, and coral together. Pack, place, hide/show, restart, and place again in every rotation; verify each block retains its saved `waterlogged=true/false` state and orientation. Deploy over existing wet and dry blocks, then restore and verify the original waterlogging also returns. Change only a saved block's waterlogging, confirm the change detector reports it, and save the update before repeating the round-trip.

Place two custom player heads with different textures, including signed textures or heads that share an owner UUID. Save, pack, place, restart, and place again; verify each head keeps its original texture and note-block sound. Restore the deployment and verify the original heads also retain their textures.

## Entities

Round-trip armor stands with every pose, equipment slot and lock; an EasyArmorStands-edited armor stand; BlockDisplay; ItemDisplay; TextDisplay; Interaction; normal and glow item frames; paintings; mobs with potion effects/colors; boats; minecarts; passenger stacks; and captured leashes. Verify item components, position, yaw/pitch, quaternion transformations, scale, glow color, brightness, interpolation, effects, PDC, and transient deployment-tag replacement.

Save and reload ItemDisplays containing a custom item and empty ItemDisplays. Verify item bytes, transformation, custom name, PDC, and scoreboard tags survive saving and restart; restoring an empty display must clear any previous item.

## Deployment and recovery

- With TRPServerEdition and StrobeLights running, sweep moving beams and impacts over a saved decoration and toggle strobes, discovery lights, and flashes. Verify no false change notification or red outline appears. Select/import/save/pack the decoration with the lights active; verify light effects are excluded and remain alive. Repeat a manual change scan with a saved ItemDisplay removed and a beam nearby: the decoration entity must be reported missing. Change a real block or display while the lights run and verify that edit is still reported. Confirm ordinary non-persistent displays and StrobeLights editor handles remain selectable.
- Save without an Anchor, confirm the current player position becomes the home location, and verify Save leaves every selected object in the world.
- Change an armor stand pose, Display transformation, entity equipment, sign, and block state in an active home deployment. Verify the automatic detector reports names/types and only changed coordinates in red for each online admin. Hide it, place a block at one of its old coordinates, and verify no change report appears. Run `/ds save <name>` while active and verify the current template and rollback transaction are updated and every red report clears. Verify an empty selection cannot erase the complete template.
- Run `/ds edit <name>`, add one block, deselect one existing block, and save. Verify every untouched block/entity remains in the template, the added object hides on restore, and the deselected object remains in the world.
- Delete an actively deployed Decoration from the command and GUI. Verify its blocks and entities remain, their deployment tags are removed, and the deployment is absent after restart. Delete an active Group and verify its deployed world objects also remain.
- Save, pack, deploy home, and restore. Compare containers, signs, PDC and exact spawned UUID cleanup.
- Deploy `here` in all four rotations. Verify relative positions, entity yaw, and directional BlockData.
- Change a deployed normal block, container item, sign, and tile PDC. Verify default restore aborts and reports the conflict count; test WARN_AND_SKIP and an authorized `--force`.
- Repeat forced placement and restoration for Groups through `/ds place`, `/ds remove`, `/ds group enable`, and `/ds group disable`. Verify `--force` reaches every member and missing force permissions report an error before the operation starts.
- With old active and incomplete records covering Group targets, force-place the Group and verify old records close before any new member is placed. Include two new members sharing block coordinates and verify both remain active. Force-hide an old member with a newer blocker extending outside its footprint; verify the full dependency chain restores newest first, including distant spawned entities. Remove a required snapshot in a disposable copy and verify the named error occurs before other conflicts are removed. Running APPLYING records must remain inspectable and busy rather than being pruned as orphan claims.
- Stop the server after PREPARED, during APPLYING, and during RESTORING in separate runs. Verify startup reports recovery and retains `.dsnap`; inspect and rollback each case.
- Inspect both active and incomplete records using `/ds inspect <name>`, `/ds recovery inspect <id>`, and a unique UUID prefix. Copy IDs by clicking them and complete IDs/names with TAB. Verify ambiguous names/prefixes do not choose a record arbitrarily, invalid explicit restore IDs do not restore another instance, and incomplete members of Groups report recovery instructions.
- Remove all tracked objects externally, then place the same and another Decoration over those coordinates. Verify old rollback snapshots close correctly and do not leave permanent overlap errors. Leave one block or entity and verify it still prevents automatic cleanup. Check `/ds active` and `/ds status` distinguish missing objects from visible deployments and incomplete transactions.
- Deploy an entity-only model away from its Anchor chunk, move one entity across chunk boundaries with an editor, unload its chunks, and restart. Verify visibility and restore load the recorded chunks and remove the correct UUIDs. Repeat with a journal created before `entity-locations` was added.
- Manually delete one spawned entity and restore. Verify unrelated nearby entities remain and the missing count is reported.
- Attempt duplicate home and overlapping deployments. Verify rejection by default. When overlap is explicitly enabled, restore in reverse order.

## Groups

- Create an eight-member group with a mixture of active and hidden members. Verify deploy changes only hidden members and does not roll back newly deployed members; restore changes only active home members. Verify add completion excludes current members and remove completion includes only current members.
- Deploy and restore it. Introduce a simulated failure in member four (unload/remove its world) and verify already deployed members roll back or a retained recovery record clearly identifies any rollback failure.

## GUI, language, and restart

- Exercise decoration, group, active, restore, and deletion-confirmation screens. In Groups, Shift-left click a group, apply each festive preset, reset to default, and paste a valid `https://textures.minecraft.net/texture/<hash>` URL; restart and verify the selected icon persists.
- Save an individual decoration without packing it, then right-click its entry to save and hide its original objects. Left-click to place it, right-click to restore, and verify it disappears. Repeat for a member of a Group and after restart. Verify the colored lore matches the actual left/right actions and Shift-left opens information.
- Verify the main GUI shows the configured selector material. Click it with free inventory space and with a full inventory; verify it is respectively added to the inventory or dropped safely at the player's feet.
- Verify the remaining actionable GUI icons use custom player heads, their Mojang textures render without a resource pack, and previous/next navigation reaches entries beyond the first 45.
- Run `/ds guide` and click the GUI Help icon. Verify the vanilla written book is localized, uses high-contrast dark text on parchment, and includes selection, Save, Pack, Place, Remove, changes, Groups, safety, and website/wiki links.
- Test `en_US`, `es_ES`, automatic Spanish client selection, English fallback, console output, and persistence across reconnect.
- Change a value in `config.yml` and one value in each language file, then add a synthetic missing key to a disposable older copy. Start the newer plugin and verify modified values remain, new bundled keys appear, and dated backups are created before merges.
- Restart with active deployments. Verify `/ds active` is reconstructed and restore still uses the original snapshot after updating the template.

## Versions

- With command blocks enabled on the test server, execute `ds place <decoration>` and `ds remove <decoration>` without any players online. Verify placement at the saved home Anchor, snapshot restoration, and completion output on the block.
- Repeat with `ds group enable <group>` and `ds group disable <group>`, and with the root Group aliases. Confirm member state checks still skip already visible or hidden members.
- From console, verify placement with `home --rotation 90`, restore, and recovery rollback. Check that conflicts and failed operations return messages to the sender, and that `here` and selection commands report the player requirement.

Record server build, Java version, DecoSwap checksum, results, and deviations for:

- Paper 1.21.4 through 1.21.11 using the 1.21 export and Java 21+
- Published Paper 26.1.x builds using the 26.1 export and Java 25+
- Published Paper 26.2.x builds using the 26.2 export and Java 25+
- Published Paper 26.3.x builds using the 26.3 export and Java 25+
- Paper 26.4 and 26.4.1 using the same 26.4.x export and Java 25+

Run `gradlew.bat exportRelease` to generate the five-family package. Confirm the selected JAR's `plugin.yml`, build-target properties, manifest, and checksum match its folder. Deliberately try a mismatched family export and verify the startup error identifies the required family before the plugin reads or changes persistent data. The automated matrix covers compilation, binary linkage, and fixtures for 14 APIs; record live server/client/editor validation separately.

Record the plugin artifact as `1.0.0` for this release.

For the Paper 1.21.4 empty-lock regression, include an unlocked barrel, chest, hopper, furnace, shulker box, brewing stand, dispenser, dropper, and crafter in a save/deploy/restore cycle. Confirm that block-state update succeeds and inventory contents remain intact. Check a nonempty named lock separately. If retaining an old empty-lock rollback fixture from 0.1.13, restart with 0.1.17 and retry `/ds group deploy <group> --force`, then `/ds group restore <group> --force`; confirm the pending record closes, the Group appears, and its original containers restore without a `LockCode` exception.

Run `./gradlew clean build` first and install the exact generated JAR for every matrix entry.
