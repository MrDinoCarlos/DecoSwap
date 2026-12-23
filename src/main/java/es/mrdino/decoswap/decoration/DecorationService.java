package es.mrdino.decoswap.decoration;

import es.mrdino.decoswap.DecoSwapPlugin;
import es.mrdino.decoswap.compat.XmasLightsIntegration;
import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.storage.BinaryCodec;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.util.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class DecorationService {
  private final JavaPlugin plugin;
  private final DecorationRepository repository;
  private final BlockSerializerRegistry blocks;
  private final EntitySerializerRegistry entities;

  public DecorationService(
      JavaPlugin plugin,
      DecorationRepository repository,
      BlockSerializerRegistry blocks,
      EntitySerializerRegistry entities) {
    this.plugin = plugin;
    this.repository = repository;
    this.blocks = blocks;
    this.entities = entities;
  }

  public Decoration capture(
      Player player, String name, PlayerSelection selection, Decoration existing) throws Exception {
    String id = Names.normalize(name);
    if (id.isBlank()) throw new IllegalArgumentException("invalid-name");
    Anchor anchor =
        selection.anchor() != null
            ? selection.anchor()
            : existing != null ? existing.homeAnchor() : Anchor.from(player.getLocation());
    World world = Bukkit.getWorld(anchor.worldId());
    if (world == null) throw new IllegalStateException("world-missing:" + anchor.worldName());
    XmasLightsIntegration.expand(selection, player, plugin.getConfig().getInt("selection.max-entities", 10000));
    List<BlockRecord> blockRecords = new ArrayList<>();
    for (BlockKey key : selection.blocks()) {
      if (!key.worldId().equals(world.getUID())) throw new IllegalStateException("selection-world");
      if (XmasLightsIntegration.originalBlock(world.getBlockAt(key.x(), key.y(), key.z())) != null) continue;
      blockRecords.add(
          blocks.captureTemplate(
              world.getBlockAt(key.x(), key.y(), key.z()),
              anchor,
              player.hasPermission("decoswap.capture.inventory"),
              player.hasPermission("decoswap.capture.commandblock"),
              player.hasPermission("decoswap.capture.dangerous")));
    }
    Map<UUID, Integer> ids = new LinkedHashMap<>();
    int next = 0;
    for (UUID uuid : selection.entities()) {
      Entity e = Bukkit.getEntity(uuid);
      if (DecorationEntities.isCapturable(e)) {
        if (e.getWorld() != world) throw new IllegalStateException("selection-world");
        ids.put(uuid, next++);
      }
    }
    List<EntityRecord> entityRecords = new ArrayList<>();
    for (var entry : ids.entrySet()) {
      Entity e = Bukkit.getEntity(entry.getKey());
      if (e != null) entityRecords.add(entities.capture(e, anchor, entry.getValue(), ids));
    }
    if (existing == null && blockRecords.isEmpty() && entityRecords.isEmpty())
      throw new IllegalStateException("no-selection");
    Instant now = Instant.now();
    UUID uuid = existing == null ? UUID.randomUUID() : existing.uuid();
    Instant created = existing == null ? now : existing.createdAt();
    String checksum = Fingerprint.decoration(blockRecords, entityRecords);
    return new Decoration(
        uuid,
        id,
        name,
        BinaryCodec.SCHEMA_VERSION,
        player.getUniqueId(),
        player.getName(),
        created,
        now,
        Bukkit.getMinecraftVersion(),
        plugin.getPluginMeta().getVersion(),
        anchor,
        Bounds.of(blockRecords, entityRecords),
        existing == null ? "" : existing.description(),
        existing == null ? Set.of() : existing.tags(),
        checksum,
        blockRecords,
        entityRecords);
  }

  public CompletableFuture<Decoration> save(
      Player player, String name, PlayerSelection selection, boolean update) {
    return save(player, name, selection, update, false);
  }

  public CompletableFuture<Decoration> save(
      Player player, String name, PlayerSelection selection, boolean update, boolean mergeExisting) {
    try {
      Decoration existing = repository.find(name).orElse(null);
      if (existing != null && !update)
        return CompletableFuture.failedFuture(
            new java.nio.file.FileAlreadyExistsException(existing.id()));
      PlayerSelection captureSelection =
          existing != null && mergeExisting
              ? anchoredCopy(selection, existing.homeAnchor())
              : selection;
      Decoration captured = capture(player, name, captureSelection, existing);
      Decoration saved =
          existing != null && mergeExisting
              ? merge(existing, captured, captureSelection)
              : captured;
      if (plugin.getConfig().getBoolean("operations.save-async", true))
        return CompletableFuture.supplyAsync(
            () -> {
              try {
                repository.save(saved, existing != null);
                return saved;
              } catch (Exception e) {
                throw new java.util.concurrent.CompletionException(e);
              }
            });
      repository.save(saved, existing != null);
      return CompletableFuture.completedFuture(saved);
    } catch (Exception e) {
      return CompletableFuture.failedFuture(e);
    }
  }

  /**
   * Builds the complete current selection for an existing template. This lets an administrator
   * accept detected changes with /ds save even when the normal selection is empty, and prevents a
   * partial edit selection from accidentally replacing the rest of the template.
   */
  public PlayerSelection resolveExistingSelection(
      Decoration existing, PlayerSelection explicitSelection) {
    if (existing == null) return explicitSelection;
    World world = Bukkit.getWorld(existing.homeAnchor().worldId());
    if (world == null)
      throw new IllegalStateException("world-missing:" + existing.homeAnchor().worldName());
    PlayerSelection resolved = new PlayerSelection();
    resolved.anchor(existing.homeAnchor());
    for (BlockRecord expected : existing.blocks()) {
      int x = (int) Math.floor(existing.homeAnchor().x()) + expected.x();
      int y = (int) Math.floor(existing.homeAnchor().y()) + expected.y();
      int z = (int) Math.floor(existing.homeAnchor().z()) + expected.z();
      if (!world.getBlockAt(x, y, z).getType().isAir())
        resolved.add(new BlockKey(world.getUID(), x, y, z), Integer.MAX_VALUE);
    }
    Set<UUID> used = new HashSet<>();
    for (EntityRecord expected : existing.entities()) {
      Entity current =
          findCurrentEntity(
              world,
              existing.homeAnchor(),
              expected,
              explicitSelection.entities(),
              used,
              existing.uuid());
      if (current != null) {
        used.add(current.getUniqueId());
        resolved.add(current.getUniqueId(), Integer.MAX_VALUE);
      }
    }
    for (BlockKey key : explicitSelection.blocks()) resolved.add(key, Integer.MAX_VALUE);
    for (UUID id : explicitSelection.entities())
      if (DecorationEntities.isCapturable(Bukkit.getEntity(id)))
        resolved.add(id, Integer.MAX_VALUE);
    return resolved;
  }

  /** Finds the saved model at home before the GUI's first hide, without adopting other blocks. */
  public PlayerSelection homeSelectionForHide(Decoration decoration) {
    PlayerSelection selected = resolveExistingSelection(decoration, new PlayerSelection());
    if (selected.blocks().isEmpty() && selected.entities().isEmpty()) return selected;
    if (selected.blocks().size() != decoration.blockCount()
        || selected.entities().size() != decoration.entityCount())
      throw new IllegalStateException("incomplete-home-decoration");
    World world = Bukkit.getWorld(decoration.homeAnchor().worldId());
    for (BlockRecord expected : decoration.blocks()) {
      int x = (int) Math.floor(decoration.homeAnchor().x()) + expected.x();
      int y = (int) Math.floor(decoration.homeAnchor().y()) + expected.y();
      int z = (int) Math.floor(decoration.homeAnchor().z()) + expected.z();
      if (world.getBlockAt(x, y, z).getType()
          != Bukkit.createBlockData(expected.blockData()).getMaterial())
        throw new IllegalStateException("incomplete-home-decoration");
    }
    return selected;
  }

  private PlayerSelection anchoredCopy(PlayerSelection source, Anchor anchor) {
    PlayerSelection copy = new PlayerSelection();
    copy.anchor(anchor);
    for (BlockKey key : source.blocks()) copy.add(key, Integer.MAX_VALUE);
    for (UUID id : source.entities()) copy.add(id, Integer.MAX_VALUE);
    return copy;
  }

  private Decoration merge(
      Decoration existing, Decoration selected, PlayerSelection explicitSelection) {
    Anchor oldAnchor = existing.homeAnchor();
    Anchor newAnchor = selected.homeAnchor();
    if (!oldAnchor.worldId().equals(newAnchor.worldId()))
      throw new IllegalStateException("selection-world");

    int dx = (int) Math.floor(oldAnchor.x()) - (int) Math.floor(newAnchor.x());
    int dy = (int) Math.floor(oldAnchor.y()) - (int) Math.floor(newAnchor.y());
    int dz = (int) Math.floor(oldAnchor.z()) - (int) Math.floor(newAnchor.z());
    Map<RelativeBlock, BlockRecord> mergedBlocks = new LinkedHashMap<>();
    for (BlockRecord block : existing.blocks()) {
      BlockRecord rebased =
          new BlockRecord(
              block.x() + dx,
              block.y() + dy,
              block.z() + dz,
              block.blockData(),
              block.pdc(),
              block.properties(),
              block.items());
      mergedBlocks.put(RelativeBlock.of(rebased), rebased);
    }
    for (BlockRecord block : selected.blocks())
      mergedBlocks.put(RelativeBlock.of(block), block);

    double ex = oldAnchor.x() - newAnchor.x();
    double ey = oldAnchor.y() - newAnchor.y();
    double ez = oldAnchor.z() - newAnchor.z();
    Map<Integer, EntityRecord> mergedEntities = new LinkedHashMap<>();
    for (EntityRecord entity : existing.entities())
      mergedEntities.put(
          entity.localId(),
          new EntityRecord(
              entity.localId(),
              entity.type(),
              entity.x() + ex,
              entity.y() + ey,
              entity.z() + ez,
              entity.yaw(),
              entity.pitch(),
              entity.properties(),
              entity.items(),
              entity.pdc(),
              entity.scoreboardTags(),
              entity.passengers(),
              entity.leashHolder()));

    int nextId = mergedEntities.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
    Map<Integer, Integer> remappedIds = new HashMap<>();
    Set<Integer> claimed = new HashSet<>();
    List<UUID> selectedIds =
        explicitSelection.entities().stream()
            .filter(id -> DecorationEntities.isCapturable(Bukkit.getEntity(id)))
            .toList();
    for (EntityRecord entity : selected.entities()) {
      Integer matched = taggedLocalId(existing, selectedIds, entity.localId());
      if (matched == null || !mergedEntities.containsKey(matched) || claimed.contains(matched))
        matched = nearestExactEntity(mergedEntities.values(), entity, claimed);
      if (matched == null) matched = nextId++;
      claimed.add(matched);
      remappedIds.put(entity.localId(), matched);
    }
    for (EntityRecord entity : selected.entities()) {
      int localId = remappedIds.get(entity.localId());
      List<Integer> passengers =
          entity.passengers().stream().map(id -> remappedIds.getOrDefault(id, id)).toList();
      Integer leash =
          entity.leashHolder() == null
              ? null
              : remappedIds.getOrDefault(entity.leashHolder(), entity.leashHolder());
      mergedEntities.put(
          localId,
          new EntityRecord(
              localId,
              entity.type(),
              entity.x(),
              entity.y(),
              entity.z(),
              entity.yaw(),
              entity.pitch(),
              entity.properties(),
              entity.items(),
              entity.pdc(),
              entity.scoreboardTags(),
              passengers,
              leash));
    }

    List<BlockRecord> blockRecords =
        mergedBlocks.values().stream().sorted(BlockRecord.ORDER).toList();
    List<EntityRecord> entityRecords =
        mergedEntities.values().stream().sorted(EntityRecord.ORDER).toList();
    return new Decoration(
        existing.uuid(),
        selected.id(),
        selected.displayName(),
        selected.schemaVersion(),
        selected.creatorUuid(),
        selected.creatorName(),
        existing.createdAt(),
        selected.modifiedAt(),
        selected.sourceMinecraft(),
        selected.sourcePlugin(),
        newAnchor,
        Bounds.of(blockRecords, entityRecords),
        existing.description(),
        existing.tags(),
        Fingerprint.decoration(blockRecords, entityRecords),
        blockRecords,
        entityRecords);
  }

  private Integer taggedLocalId(
      Decoration existing, List<UUID> selectedIds, int capturedLocalId) {
    if (capturedLocalId < 0 || capturedLocalId >= selectedIds.size()) return null;
    Entity entity = Bukkit.getEntity(selectedIds.get(capturedLocalId));
    if (entity == null) return null;
    String decorationId =
        entity
            .getPersistentDataContainer()
            .get(DecoSwapPlugin.DECORATION_ID_KEY, PersistentDataType.STRING);
    if (!existing.uuid().toString().equals(decorationId)) return null;
    return entity
        .getPersistentDataContainer()
        .get(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY, PersistentDataType.INTEGER);
  }

  private Integer nearestExactEntity(
      Collection<EntityRecord> existing, EntityRecord selected, Set<Integer> claimed) {
    return existing.stream()
        .filter(entity -> !claimed.contains(entity.localId()))
        .filter(entity -> entity.type().equals(selected.type()))
        .filter(entity -> entityDistanceSquared(entity, selected) < .01)
        .min(Comparator.comparingDouble(entity -> entityDistanceSquared(entity, selected)))
        .map(EntityRecord::localId)
        .orElse(null);
  }

  private double entityDistanceSquared(EntityRecord a, EntityRecord b) {
    double x = a.x() - b.x(), y = a.y() - b.y(), z = a.z() - b.z();
    return x * x + y * y + z * z;
  }

  public void removeSelected(Player player, PlayerSelection selection) {
    XmasLightsIntegration.remove(selection.entities(), player);
    for (UUID id : new ArrayList<>(selection.entities())) {
      Entity e = Bukkit.getEntity(id);
      if (DecorationEntities.isCapturable(e)) e.remove();
    }
    for (BlockKey key : selection.blocks()) {
      World world = Bukkit.getWorld(key.worldId());
      if (world != null)
        world.getBlockAt(key.x(), key.y(), key.z()).setType(org.bukkit.Material.AIR, false);
    }
  }

  public void removeSelected(Set<BlockKey> selectedBlocks, Set<UUID> selectedEntities) {
    XmasLightsIntegration.remove(selectedEntities, null);
    for (UUID id : selectedEntities) {
      Entity e = Bukkit.getEntity(id);
      if (DecorationEntities.isCapturable(e)) e.remove();
    }
    for (BlockKey key : selectedBlocks) {
      World world = Bukkit.getWorld(key.worldId());
      if (world != null)
        world.getBlockAt(key.x(), key.y(), key.z()).setType(org.bukkit.Material.AIR, false);
    }
  }

  public DecorationChanges detectChanges(
      Player player, Decoration decoration, PlayerSelection selection) throws Exception {
    Anchor anchor = decoration.homeAnchor();
    World world = Bukkit.getWorld(anchor.worldId());
    if (world == null) throw new IllegalStateException("world-missing:" + anchor.worldName());
    List<BlockKey> changedBlocks = new ArrayList<>();
    for (BlockRecord expected : decoration.blocks()) {
      int x = (int) Math.floor(anchor.x()) + expected.x();
      int y = (int) Math.floor(anchor.y()) + expected.y();
      int z = (int) Math.floor(anchor.z()) + expected.z();
      BlockKey key = new BlockKey(world.getUID(), x, y, z);
      try {
        BlockRecord actual = blocks.capture(world.getBlockAt(x, y, z), anchor);
        if (!sameBlock(expected, actual)) changedBlocks.add(key);
      } catch (Exception ignored) {
        changedBlocks.add(key);
      }
    }

    List<UUID> selected =
        selection.entities().stream()
            .filter(id -> DecorationEntities.isCapturable(Bukkit.getEntity(id)))
            .toList();
    Map<UUID, Integer> localIds = new LinkedHashMap<>();
    for (int i = 0; i < selected.size(); i++) localIds.put(selected.get(i), i);
    List<UUID> changedEntities = new ArrayList<>();
    List<BlockKey> changedEntityLocations = new ArrayList<>();
    List<EntityChange> entityDetails = new ArrayList<>();
    Set<UUID> used = new HashSet<>();
    for (EntityRecord expected : decoration.entities()) {
      NamespacedKey typeKey = NamespacedKey.fromString(expected.type());
      EntityType expectedType = typeKey == null ? null : Registry.ENTITY_TYPE.get(typeKey);
      Location expectedLocation =
          new Location(
              world,
              anchor.x() + expected.x(),
              anchor.y() + expected.y(),
              anchor.z() + expected.z());
      List<Entity> candidates = new ArrayList<>();
      for (UUID id : selected) {
        Entity candidate = Bukkit.getEntity(id);
        if (DecorationEntities.isCapturable(candidate)
            && candidate.getWorld() == world
            && !used.contains(id)
            && XmasLightsIntegration.matches(expected, candidate, expectedType)
            && belongsToDecoration(candidate, decoration.uuid()))
          candidates.add(candidate);
      }
      for (Entity candidate : world.getNearbyEntities(expectedLocation, 4, 4, 4))
        if (DecorationEntities.isCapturable(candidate)
            && !used.contains(candidate.getUniqueId())
            && XmasLightsIntegration.matches(expected, candidate, expectedType)
            && belongsToDecoration(candidate, decoration.uuid())
            && candidates.stream().noneMatch(e -> e.getUniqueId().equals(candidate.getUniqueId())))
          candidates.add(candidate);
      candidates.sort(
          Comparator.comparingInt(
                  (Entity entity) -> entityPriority(entity, decoration.uuid(), expected.localId()))
              .thenComparingDouble(e -> e.getLocation().distanceSquared(expectedLocation)));
      Entity entity = candidates.isEmpty() ? null : candidates.getFirst();
      if (entity == null) {
        BlockKey location =
            new BlockKey(
                world.getUID(),
                expectedLocation.getBlockX(),
                expectedLocation.getBlockY(),
                expectedLocation.getBlockZ());
        changedEntityLocations.add(location);
        entityDetails.add(
            new EntityChange(
                expected.localId(),
                friendlyType(expected.type()),
                expectedName(expected),
                location,
                null,
                true,
                false));
        continue;
      }
      used.add(entity.getUniqueId());
      localIds.put(entity.getUniqueId(), expected.localId());
      EntityRecord actual = entities.capture(entity, anchor, expected.localId(), localIds);
      if (!Fingerprint.entity(actual).equals(Fingerprint.entity(expected)))
        {
          changedEntities.add(entity.getUniqueId());
          entityDetails.add(
              new EntityChange(
                  expected.localId(),
                  friendlyType(expected.type()),
                  displayName(entity),
                  blockKey(entity.getLocation()),
                  entity.getUniqueId(),
                  false,
                  false));
        }
    }
    for (UUID id : selected)
      if (!used.contains(id)) {
        Entity extra = Bukkit.getEntity(id);
        if (extra != null) {
          changedEntities.add(id);
          entityDetails.add(
              new EntityChange(
                  -1,
                  friendlyType(extra.getType().getKey().toString()),
                  displayName(extra),
                  blockKey(extra.getLocation()),
                  id,
                  false,
                  true));
        }
      }
    return new DecorationChanges(
        decoration.id(),
        changedBlocks,
        changedEntities,
        changedEntityLocations,
        changedEntityLocations.size(),
        Math.max(0, selected.size() - used.size()),
        entityDetails);
  }

  private Entity findCurrentEntity(
      World world,
      Anchor anchor,
      EntityRecord expected,
      Collection<UUID> preferred,
      Set<UUID> used,
      UUID decorationId) {
    NamespacedKey typeKey = NamespacedKey.fromString(expected.type());
    EntityType expectedType = typeKey == null ? null : Registry.ENTITY_TYPE.get(typeKey);
    Location expectedLocation =
        new Location(
            world,
            anchor.x() + expected.x(),
            anchor.y() + expected.y(),
            anchor.z() + expected.z());
    List<Entity> candidates = new ArrayList<>();
    for (UUID id : preferred) {
      Entity candidate = Bukkit.getEntity(id);
      if (DecorationEntities.isCapturable(candidate)
          && candidate.getWorld() == world
          && !used.contains(id)
          && XmasLightsIntegration.matches(expected, candidate, expectedType)
          && belongsToDecoration(candidate, decorationId)) candidates.add(candidate);
    }
    for (Entity candidate : world.getNearbyEntities(expectedLocation, 4, 4, 4))
      if (DecorationEntities.isCapturable(candidate)
          && !used.contains(candidate.getUniqueId())
          && XmasLightsIntegration.matches(expected, candidate, expectedType)
          && belongsToDecoration(candidate, decorationId)
          && candidates.stream().noneMatch(e -> e.getUniqueId().equals(candidate.getUniqueId())))
        candidates.add(candidate);
    return candidates.stream()
        .min(
            Comparator.comparingInt(
                    (Entity entity) -> entityPriority(entity, decorationId, expected.localId()))
                .thenComparingDouble(e -> e.getLocation().distanceSquared(expectedLocation)))
        .orElse(null);
  }

  private boolean belongsToDecoration(Entity entity, UUID decorationId) {
    String owner =
        entity
            .getPersistentDataContainer()
            .get(DecoSwapPlugin.DECORATION_ID_KEY, PersistentDataType.STRING);
    return owner == null || owner.equals(decorationId.toString());
  }

  private int entityPriority(Entity entity, UUID decorationId, int localId) {
    String owner =
        entity
            .getPersistentDataContainer()
            .get(DecoSwapPlugin.DECORATION_ID_KEY, PersistentDataType.STRING);
    Integer currentLocal =
        entity
            .getPersistentDataContainer()
            .get(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY, PersistentDataType.INTEGER);
    if (decorationId.toString().equals(owner) && Objects.equals(currentLocal, localId)) return 0;
    if (decorationId.toString().equals(owner)) return 1;
    return 2;
  }

  private BlockKey blockKey(Location location) {
    return new BlockKey(
        location.getWorld().getUID(),
        location.getBlockX(),
        location.getBlockY(),
        location.getBlockZ());
  }

  private String displayName(Entity entity) {
    if (entity.customName() != null) {
      String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
          .serialize(entity.customName()).trim();
      if (!plain.isBlank()) return plain;
    }
    return friendlyType(entity.getType().getKey().toString());
  }

  private String expectedName(EntityRecord record) {
    String json = record.properties().get("name");
    if (json != null) {
      try {
        String plain =
            net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(
                    net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson()
                        .deserialize(json))
                .trim();
        if (!plain.isBlank()) return plain;
      } catch (RuntimeException ignored) {
        // Fall back to the stable entity type when an older template has invalid name data.
      }
    }
    return friendlyType(record.type());
  }

  private String friendlyType(String key) {
    String value = key == null ? "entity" : key.substring(key.indexOf(':') + 1);
    return java.util.Arrays.stream(value.split("[_-]"))
        .filter(s -> !s.isBlank())
        .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(Locale.ROOT))
        .collect(java.util.stream.Collectors.joining(" "));
  }

  private boolean sameBlock(BlockRecord expected, BlockRecord actual) {
    if (!expected.blockData().equals(actual.blockData())
        || !expected.properties().equals(actual.properties())) return false;
    if (expected.pdc().length > 0 && !Arrays.equals(expected.pdc(), actual.pdc())) return false;
    if (!expected.items().isEmpty()) {
      if (!expected.items().keySet().equals(actual.items().keySet())) return false;
      for (Integer slot : expected.items().keySet())
        if (!Arrays.equals(expected.items().get(slot), actual.items().get(slot))) return false;
    }
    return true;
  }

  private record RelativeBlock(int x, int y, int z) {
    private static RelativeBlock of(BlockRecord block) {
      return new RelativeBlock(block.x(), block.y(), block.z());
    }
  }
}
