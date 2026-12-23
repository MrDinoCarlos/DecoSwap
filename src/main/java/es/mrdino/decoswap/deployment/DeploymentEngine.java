package es.mrdino.decoswap.deployment;

import es.mrdino.decoswap.DecoSwapPlugin;
import es.mrdino.decoswap.compat.XmasLightsIntegration;
import es.mrdino.decoswap.api.event.*;
import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.transaction.*;
import es.mrdino.decoswap.util.*;
import es.mrdino.decoswap.util.Rotation;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class DeploymentEngine {
  private final JavaPlugin plugin;
  private PluginConfig config;
  private final LanguageService lang;
  private final BlockSerializerRegistry blockCodec;
  private final EntitySerializerRegistry entityCodec;
  private final SnapshotStore snapshots;
  private final TransactionJournal journal;
  private final Map<UUID, Deployment> active = new LinkedHashMap<>();
  private final Map<BlockKey, Deque<UUID>> owners = new HashMap<>();
  private final Set<UUID> busyDecorations = new HashSet<>();
  private final Map<UUID, TransactionJournal.Entry> recovery = new LinkedHashMap<>();
  private final Map<UUID, TransactionJournal.Entry> details = new LinkedHashMap<>();
  private final DecorationRepository decorations;

  public DeploymentEngine(
      JavaPlugin plugin,
      PluginConfig config,
      LanguageService lang,
      BlockSerializerRegistry blocks,
      EntitySerializerRegistry entities,
      SnapshotStore snapshots,
      TransactionJournal journal) {
    this(plugin, config, lang, blocks, entities, snapshots, journal, null);
  }

  public DeploymentEngine(
      JavaPlugin plugin, PluginConfig config, LanguageService lang,
      BlockSerializerRegistry blocks, EntitySerializerRegistry entities,
      SnapshotStore snapshots, TransactionJournal journal, DecorationRepository decorations) {
    this.plugin = plugin;
    this.config = config;
    this.lang = lang;
    this.blockCodec = blocks;
    this.entityCodec = entities;
    this.snapshots = snapshots;
    this.journal = journal;
    this.decorations = decorations;
  }

  public void config(PluginConfig c) {
    config = c;
  }

  public void load() {
    active.clear();
    recovery.clear();
    owners.clear();
    busyDecorations.clear();
    details.clear();
    List<TransactionJournal.Entry> entries = journal.scan();
    entries.stream().filter(e -> e.state() != TransactionState.COMMITTED)
        .sorted(Comparator.comparing(e -> e.deployment().createdAt()))
        .forEach(
            e -> {
              Deployment d = e.deployment();
              populateEntityLocations(d);
              if (e.state() == TransactionState.ACTIVE) {
                active.put(d.id(), d);
                details.put(d.id(), e);
              } else {
                d.state(TransactionState.RECOVERY_REQUIRED);
                String error = e.error().isBlank()
                    ? "Incomplete transaction detected during startup" : e.error();
                persistQuiet(d, e.type(), error);
                recovery.put(d.id(), details.get(d.id()));
                plugin.getLogger().severe("DecoSwap detected an incomplete transaction: " + d.id());
              }
              d.expectedBlocks().keySet().forEach(key -> addOwner(key, d.id()));
            });
  }

  public Collection<Deployment> active() {
    return List.copyOf(active.values());
  }

  public boolean syncExternalDeployment(UUID id, Set<Integer> managedIds) {
    if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Server thread required");
    Deployment deployment = active.get(id);
    if (deployment == null || busyDecorations.contains(deployment.decorationId())) return false;
    reconcileExternalEntities(deployment, managedIds);
    try { persistRequired(deployment, "DEPLOY", ""); }
    catch (IOException failure) { throw new IllegalStateException("Could not persist regenerated entities", failure); }
    return true;
  }
  public String externalDeploymentState(UUID id) {
    if (active.containsKey(id) || recovery.containsKey(id)) return "LIVE";
    return journal.retained(id) ? "RETAINED" : "REMOVED";
  }

  private void reconcileExternalEntities(Deployment deployment, Set<Integer> managedIds) {
    World world = Bukkit.getWorld(deployment.target().worldId());
    if (world == null) throw new IllegalStateException("world-missing:" + deployment.target().worldName());
    Map<Integer, UUID> entities = new LinkedHashMap<>(deployment.spawnedEntities());
    managedIds.forEach(entities::remove);
    Set<BlockKey> locations = new LinkedHashSet<>(deployment.entityLocations());
    int next = -1;
    for (Entity entity : world.getEntities()) {
      var data = entity.getPersistentDataContainer();
      if (!deployment.id().toString().equals(data.get(DecoSwapPlugin.DEPLOYMENT_ID_KEY, PersistentDataType.STRING))
          || !XmasLightsIntegration.managed(entity)) continue;
      Integer local = data.get(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY, PersistentDataType.INTEGER);
      if (local == null || entities.containsKey(local) && !entities.get(local).equals(entity.getUniqueId())) {
        while (entities.containsKey(next) || managedIds.contains(next)) next--;
        local = next--;
        data.set(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY, PersistentDataType.INTEGER, local);
      }
      entities.put(local, entity.getUniqueId()); locations.add(BlockKey.of(entity.getLocation()));
    }
    deployment.replaceSpawned(entities); deployment.replaceEntityLocations(locations);
  }

  public Collection<TransactionJournal.Entry> recovery() {
    return List.copyOf(recovery.values());
  }

  public Collection<TransactionJournal.Entry> transactions() {
    Map<UUID, TransactionJournal.Entry> result = new LinkedHashMap<>();
    details.forEach((id, entry) -> {
      if (entry.state() != TransactionState.COMMITTED) result.put(id, entry);
    });
    for (Deployment d : active.values())
      result.put(d.id(), details.getOrDefault(d.id(), new TransactionJournal.Entry(
          d.id(), "DEPLOY", d.state(), d, d.createdAt().toString(), "")));
    result.putAll(recovery);
    return List.copyOf(result.values());
  }

  public boolean isBusy(UUID decoration) {
    return busyDecorations.contains(decoration);
  }

  public void trackEntityLocation(Entity entity, Location destination) {
    if (destination == null || destination.getWorld() == null) return;
    String storedId = entity.getPersistentDataContainer()
        .get(DecoSwapPlugin.DEPLOYMENT_ID_KEY, PersistentDataType.STRING);
    if (storedId == null) return;
    UUID id;
    try { id = UUID.fromString(storedId); } catch (IllegalArgumentException ignored) { return; }
    TransactionJournal.Entry entry = details.get(id);
    if (entry == null) return;
    Deployment deployment = entry.deployment();
    if (!deployment.target().worldId().equals(destination.getWorld().getUID())) return;
    BlockKey key = BlockKey.of(destination);
    boolean knownChunk = deployment.entityLocations().stream()
        .anyMatch(position -> (position.x() >> 4) == (key.x() >> 4)
            && (position.z() >> 4) == (key.z() >> 4));
    if (knownChunk) return;
    Set<BlockKey> locations = new LinkedHashSet<>(deployment.entityLocations());
    locations.add(key);
    deployment.replaceEntityLocations(locations);
    persistQuiet(deployment, entry.type(), entry.error());
  }

  public List<Deployment> forDecoration(UUID id) {
    return active.values().stream().filter(d -> d.decorationId().equals(id)).toList();
  }

  public List<Deployment> homeDeployments(Decoration decoration) {
    List<Deployment> home = active.values().stream()
        .filter(d -> d.decorationId().equals(decoration.uuid()))
        .filter(d -> d.rotation() == Rotation.NONE)
        .filter(d -> sameAnchor(d.target(), decoration.homeAnchor()))
        .toList();
    for (Deployment d : home)
      if (d.entityLocations().isEmpty())
        d.replaceEntityLocations(entityLocations(decoration, d.target(), d.rotation()));
    return home;
  }

  public boolean isActiveAtHome(Decoration decoration) {
    return !homeDeployments(decoration).isEmpty();
  }

  public boolean isVisibleAtHome(Decoration decoration) {
    return homeDeployments(decoration).stream().anyMatch(d -> !isPhysicallyHidden(d));
  }

  public boolean isPhysicallyHidden(Deployment deployment) {
    World world = Bukkit.getWorld(deployment.target().worldId());
    if (world == null) return false;
    for (BlockKey key : deployment.expectedBlocks().keySet()) {
      if (!world.getBlockAt(key.x(), key.y(), key.z()).getType().isAir()) return false;
    }
    for (UUID entityId : deployment.spawnedEntities().values()) {
      Entity entity = Bukkit.getEntity(entityId);
      if (entity != null && entity.isValid()) return false;
    }
    if (deployment.spawnedEntities().isEmpty()) return true;
    populateEntityLocations(deployment);
    // Old journals without positions cannot prove an unloaded entity is missing.
    if (deployment.entityLocations().isEmpty()) return false;
    Set<Chunk> loaded = new HashSet<>();
    for (BlockKey location : deployment.entityLocations()) {
      Chunk chunk = world.getChunkAt(location.x() >> 4, location.z() >> 4);
      if (loaded.add(chunk)) chunk.getEntities();
    }
    return deployment.spawnedEntities().values().stream()
        .map(Bukkit::getEntity).noneMatch(entity -> entity != null && entity.isValid());
  }

  public CompletableFuture<Void> synchronizeHomeDeployments(
      Decoration decoration, Collection<Deployment> homeDeployments, List<UUID> currentEntities) {
    CompletableFuture<Void> future = new CompletableFuture<>();
    if (!Bukkit.isPrimaryThread()) {
      sync(
          () ->
              synchronizeHomeDeployments(decoration, homeDeployments, currentEntities)
                  .whenComplete(copy(future)));
      return future;
    }
    List<Deployment> deploymentsToSync =
        homeDeployments.stream().filter(d -> active.containsKey(d.id())).toList();
    if (deploymentsToSync.isEmpty()) return CompletableFuture.completedFuture(null);
    if (!busyDecorations.add(decoration.uuid()))
      return CompletableFuture.failedFuture(new IllegalStateException("busy"));

    List<DeploymentSync> plans = new ArrayList<>();
    try {
      for (Deployment deployment : deploymentsToSync) {
        World world = Bukkit.getWorld(deployment.target().worldId());
        if (world == null)
          throw new IllegalStateException("world-missing:" + deployment.target().worldName());
        LinkedHashMap<BlockKey, String> expected = new LinkedHashMap<>();
        List<BlockRecord> expectedRecords = new ArrayList<>();
        for (TargetBlock target : targets(decoration, deployment.target(), deployment.rotation(), world)) {
          org.bukkit.block.data.BlockData data =
              Bukkit.createBlockData(target.record().blockData());
          data.rotate(structure(deployment.rotation()));
          BlockRecord record =
              new BlockRecord(
                  target.x() - (int) Math.floor(deployment.target().x()),
                  target.y() - (int) Math.floor(deployment.target().y()),
                  target.z() - (int) Math.floor(deployment.target().z()),
                  data.getAsString(),
                  target.record().pdc(),
                  target.record().properties(),
                  target.record().items());
          Deque<UUID> stack = owners.get(target.key());
          if (stack != null
              && stack.stream()
                  .map(this::ownerDeployment)
                  .filter(Objects::nonNull)
                  .anyMatch(owner -> !owner.decorationId().equals(decoration.uuid())))
            throw new OverlapException(1, List.copyOf(stack));
          expected.put(target.key(), Fingerprint.block(record));
          expectedRecords.add(record);
        }
        plans.add(
            new DeploymentSync(
                deployment,
                expected,
                expectedRecords,
                currentEntityMap(decoration, deployment, currentEntities)));
      }
    } catch (Exception error) {
      busyDecorations.remove(decoration.uuid());
      return CompletableFuture.failedFuture(error);
    }

    CompletableFuture.runAsync(
            () -> {
              try {
                for (DeploymentSync plan : plans) rewriteDeploymentSnapshot(plan);
              } catch (Exception error) {
                throw new CompletionException(error);
              }
            })
        .whenComplete(
            (unused, error) ->
                sync(
                    () -> {
                      if (error != null) {
                        busyDecorations.remove(decoration.uuid());
                        future.completeExceptionally(unwrap(error));
                        return;
                      }
                      try {
                        for (DeploymentSync plan : plans) applyDeploymentSync(decoration, plan);
                        future.complete(null);
                      } catch (Exception applyError) {
                        future.completeExceptionally(applyError);
                      } finally {
                        busyDecorations.remove(decoration.uuid());
                      }
                    }));
    return future;
  }

  private Map<Integer, UUID> currentEntityMap(
      Decoration decoration, Deployment deployment, List<UUID> selected) {
    LinkedHashMap<Integer, UUID> result = new LinkedHashMap<>();
    int count = Math.min(decoration.entities().size(), selected.size());
    for (int index = 0; index < count; index++) {
      Entity entity = Bukkit.getEntity(selected.get(index));
      if (entity == null || !entity.getWorld().getUID().equals(deployment.target().worldId())) continue;
      result.put(decoration.entities().get(index).localId(), entity.getUniqueId());
    }
    return result;
  }

  private void rewriteDeploymentSnapshot(DeploymentSync plan) throws IOException {
    Map<RelativeBlock, BlockRecord> old = new HashMap<>();
    for (BlockRecord record : snapshots.readSnapshot(plan.deployment().id()))
      old.put(RelativeBlock.of(record), record);
    List<BlockRecord> before = new ArrayList<>(plan.expectedRecords().size());
    for (BlockRecord expected : plan.expectedRecords())
      before.add(
          old.getOrDefault(
              RelativeBlock.of(expected),
              new BlockRecord(
                  expected.x(),
                  expected.y(),
                  expected.z(),
                  "minecraft:air",
                  new byte[0],
                  Map.of(),
                  Map.of())));
    snapshots.writeSnapshot(plan.deployment().id(), before);
    snapshots.writeExpected(plan.deployment().id(), plan.expectedRecords());
  }

  private void applyDeploymentSync(Decoration decoration, DeploymentSync plan) {
    Deployment deployment = plan.deployment();
    Set<BlockKey> oldKeys = Set.copyOf(deployment.expectedBlocks().keySet());
    oldKeys.forEach(key -> removeOwner(key, deployment.id()));
    deployment.replaceExpected(plan.expected());
    plan.expected().keySet().forEach(key -> addOwner(key, deployment.id()));

    Set<UUID> retained = new HashSet<>(plan.entities().values());
    for (UUID oldId : deployment.spawnedEntities().values()) {
      if (retained.contains(oldId)) continue;
      Entity old = Bukkit.getEntity(oldId);
      if (old != null) releaseEntity(old, deployment.id());
    }
    for (var entry : plan.entities().entrySet()) {
      Entity entity = Bukkit.getEntity(entry.getValue());
      if (entity == null) continue;
      entity
          .getPersistentDataContainer()
          .set(DecoSwapPlugin.SPAWNED_KEY, PersistentDataType.BYTE, (byte) 1);
      entity
          .getPersistentDataContainer()
          .set(
              DecoSwapPlugin.DECORATION_ID_KEY,
              PersistentDataType.STRING,
              decoration.uuid().toString());
      entity
          .getPersistentDataContainer()
          .set(
              DecoSwapPlugin.DEPLOYMENT_ID_KEY,
              PersistentDataType.STRING,
              deployment.id().toString());
      entity
          .getPersistentDataContainer()
          .set(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY, PersistentDataType.INTEGER, entry.getKey());
    }
    deployment.replaceSpawned(plan.entities());
    deployment.replaceEntityLocations(entityLocations(decoration, deployment.target(), deployment.rotation()));
    persistQuiet(deployment, "DEPLOY", "");
  }

  private Deployment ownerDeployment(UUID id) {
    Deployment deployment = active.get(id);
    if (deployment != null) return deployment;
    TransactionJournal.Entry pending = recovery.get(id);
    if (pending == null) pending = details.get(id);
    return pending == null ? null : pending.deployment();
  }

  public record Placement(Decoration decoration, Anchor target, Rotation rotation) {}

  public CompletableFuture<Deployment> deployForced(
      Decoration decoration, Anchor target, Rotation rotation, Player actor, String groupId) {
    return resolveConflicts(List.of(new Placement(decoration, target, rotation)), actor)
        .thenCompose(ignored -> deploy(decoration, target, rotation, actor, groupId, true));
  }

  /** Restores old blockers for the entire request before any replacement member is placed. */
  public CompletableFuture<List<RestoreResult>> resolveConflicts(
      Collection<Placement> placements, Player actor) {
    if (!Bukkit.isPrimaryThread()) {
      CompletableFuture<List<RestoreResult>> future = new CompletableFuture<>();
      List<Placement> requests = List.copyOf(placements);
      sync(() -> resolveConflicts(requests, actor).whenComplete(copy(future)));
      return future;
    }
    try {
      Map<UUID, Deployment> conflicts = new LinkedHashMap<>();
      for (Placement placement : placements) {
        Decoration decoration = placement.decoration();
        if (isBusy(decoration.uuid())) throw new IllegalStateException("busy");
        World world = Bukkit.getWorld(placement.target().worldId());
        if (world == null)
          throw new IllegalStateException("world-missing:" + placement.target().worldName());
        for (TransactionJournal.Entry entry : recovery.values())
          if (entry.deployment().decorationId().equals(decoration.uuid()))
            conflicts.put(entry.id(), entry.deployment());
        if (sameHome(decoration, placement.target()))
          for (Deployment home : homeDeployments(decoration)) conflicts.put(home.id(), home);
        for (TargetBlock block : targets(decoration, placement.target(), placement.rotation(), world))
          for (UUID id : ownerIds(block.key())) conflicts.put(id, ownerDeployment(id));
      }
      return restoreAllForced(conflicts.values(), actor);
    } catch (Exception error) {
      return CompletableFuture.failedFuture(error);
    }
  }

  /** Includes blockers above every requested footprint, including outside the replacement area. */
  public CompletableFuture<List<RestoreResult>> restoreAllForced(
      Collection<Deployment> requested, Player actor) {
    if (!Bukkit.isPrimaryThread()) {
      CompletableFuture<List<RestoreResult>> future = new CompletableFuture<>();
      List<Deployment> targets = List.copyOf(requested);
      sync(() -> restoreAllForced(targets, actor).whenComplete(copy(future)));
      return future;
    }
    try {
      Map<UUID, Deployment> pending = new LinkedHashMap<>();
      Deque<Deployment> queue = new ArrayDeque<>(requested);
      while (!queue.isEmpty()) {
        Deployment deployment = queue.removeFirst();
        if (deployment.state() == TransactionState.COMMITTED
            || pending.putIfAbsent(deployment.id(), deployment) != null) continue;
        if (isBusy(deployment.decorationId())) throw new IllegalStateException("busy");
        for (BlockKey key : deployment.expectedBlocks().keySet()) {
          boolean above = false;
          for (UUID id : ownerIds(key)) {
            if (id.equals(deployment.id())) above = true;
            else if (above) queue.addLast(ownerDeployment(id));
          }
        }
      }
      for (Deployment deployment : pending.values()) {
        if (Bukkit.getWorld(deployment.target().worldId()) == null)
          throw new IllegalStateException("world-missing:" + deployment.target().worldName());
        if (!java.nio.file.Files.isRegularFile(snapshots.snapshotPath(deployment.id())))
          throw new ConflictResolutionException(deployment,
              new IOException("Rollback snapshot is missing; inspect or explicitly accept this transaction"));
      }
      List<Deployment> ordered = new ArrayList<>();
      Set<UUID> planned = new HashSet<>();
      while (!pending.isEmpty()) {
        Deployment next = pending.values().stream()
            .filter(deployment -> deployment.expectedBlocks().keySet().stream().allMatch(key -> {
              List<UUID> remaining = ownerIds(key).stream().filter(id -> !planned.contains(id)).toList();
              return remaining.isEmpty() || remaining.getLast().equals(deployment.id());
            }))
            .max(Comparator.comparing(Deployment::createdAt))
            .orElseThrow(() -> new OverlapException(pending.size(), List.copyOf(pending.keySet())));
        pending.remove(next.id());
        planned.add(next.id());
        ordered.add(next);
      }
      List<RestoreResult> restored = new ArrayList<>();
      CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
      for (Deployment deployment : ordered)
        chain = chain.thenCompose(ignored -> {
          if (deployment.state() == TransactionState.COMMITTED)
            return CompletableFuture.completedFuture(null);
          return restoreOnly(deployment, actor, true).handle((result, error) -> {
            if (error != null) throw new CompletionException(
                new ConflictResolutionException(deployment, unwrap(error)));
            restored.add(result);
            finishCleanup(deployment, () -> {
              plugin.getLogger().info("Forced operation restored " + deployment.decorationName()
                  + " (" + deployment.id() + ")");
              if (actor != null) lang.send(actor, "force.restored",
                  Map.of("name", deployment.decorationName(), "id", deployment.id()));
            });
            return null;
          });
        });
      return chain.thenApply(ignored -> List.copyOf(restored));
    } catch (Exception error) {
      return CompletableFuture.failedFuture(error);
    }
  }

  private List<UUID> ownerIds(BlockKey key) {
    Deque<UUID> stack = owners.get(key);
    if (stack == null) return List.of();
    for (UUID id : List.copyOf(stack))
      if (ownerDeployment(id) == null) {
        stack.removeLastOccurrence(id);
        plugin.getLogger().warning("Removed orphan ownership claim " + id + " at " + key);
      }
    if (stack.isEmpty()) owners.remove(key);
    return List.copyOf(stack);
  }

  private void addOwner(BlockKey key, UUID deploymentId) {
    Deque<UUID> stack = owners.computeIfAbsent(key, ignored -> new ArrayDeque<>());
    if (!stack.contains(deploymentId)) stack.addLast(deploymentId);
  }

  private void removeOwner(BlockKey key, UUID deploymentId) {
    Deque<UUID> stack = owners.get(key);
    if (stack == null) return;
    stack.removeLastOccurrence(deploymentId);
    if (stack.isEmpty()) owners.remove(key);
  }

  private void releaseEntity(Entity entity, UUID deploymentId) {
    String owner =
        entity
            .getPersistentDataContainer()
            .get(DecoSwapPlugin.DEPLOYMENT_ID_KEY, PersistentDataType.STRING);
    if (!deploymentId.toString().equals(owner)) return;
    entity.getPersistentDataContainer().remove(DecoSwapPlugin.SPAWNED_KEY);
    entity.getPersistentDataContainer().remove(DecoSwapPlugin.DECORATION_ID_KEY);
    entity.getPersistentDataContainer().remove(DecoSwapPlugin.DEPLOYMENT_ID_KEY);
    entity.getPersistentDataContainer().remove(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY);
  }

  /**
   * Stops tracking every deployment of a decoration while preserving its current world blocks and
   * entities. This is used when the template is deleted: the deployed result becomes ordinary,
   * permanent world content and can no longer be restored by DecoSwap.
   */
  public int detachDecoration(Decoration decoration) {
    if (!Bukkit.isPrimaryThread())
      throw new IllegalStateException("detachDecoration must run on the server thread");
    if (busyDecorations.contains(decoration.uuid())) throw new IllegalStateException("busy");
    List<Deployment> detached = new ArrayList<>(forDecoration(decoration.uuid()));
    recovery.values().stream().map(TransactionJournal.Entry::deployment)
        .filter(d -> d.decorationId().equals(decoration.uuid()))
        .filter(d -> detached.stream().noneMatch(existing -> existing.id().equals(d.id())))
        .forEach(detached::add);
    for (Deployment deployment : detached) {
      journal.markRetained(deployment.id());
      XmasLightsIntegration.detach(deployment.id());
      World world = Bukkit.getWorld(deployment.target().worldId());
      for (UUID entityId : deployment.spawnedEntities().values()) {
        Entity entity = Bukkit.getEntity(entityId);
        if (entity != null) releaseEntity(entity, deployment.id());
      }
      if (world != null)
        for (Entity entity : world.getEntities()) releaseEntity(entity, deployment.id());

      deployment.expectedBlocks()
          .keySet()
          .forEach(key -> removeOwner(key, deployment.id()));
      deployment.state(TransactionState.COMMITTED);
      persistQuiet(deployment, "ACCEPT", "Decoration deleted; world state retained");
      active.remove(deployment.id());
      details.remove(deployment.id());
      recovery.remove(deployment.id());
      try {
        snapshots.complete(
            deployment.id(),
            plugin.getConfig().getBoolean("snapshots.archive-completed", true));
        journal.archive(deployment.id());
      } catch (IOException error) {
        plugin
            .getLogger()
            .log(
                Level.WARNING,
                "Could not archive detached deployment " + deployment.id(),
                error);
      }
    }
    busyDecorations.remove(decoration.uuid());
    return detached.size();
  }

  public CompletableFuture<Deployment> deploy(
      Decoration decoration,
      Anchor target,
      Rotation rotation,
      Player actor,
      String groupId,
      boolean forceOverlap) {
    CompletableFuture<Deployment> future = new CompletableFuture<>();
    if (!Bukkit.isPrimaryThread()) {
      sync(
          () ->
              deploy(decoration, target, rotation, actor, groupId, forceOverlap)
                  .whenComplete(copy(future)));
      return future;
    }
    Set<Chunk> tickets = new HashSet<>();
    boolean acquired = false;
    try {
      List<UUID> pending = recovery.values().stream()
          .filter(entry -> entry.deployment().decorationId().equals(decoration.uuid()))
          .map(TransactionJournal.Entry::id).toList();
      if (!pending.isEmpty())
        return CompletableFuture.failedFuture(new RecoveryRequiredException(decoration.id(), pending));
      if (sameHome(decoration, target)) {
        List<Deployment> home = homeDeployments(decoration);
        if (!home.isEmpty() && home.stream().allMatch(this::isPhysicallyHidden)) {
          List<Deployment> reverse =
              home.stream()
                  .sorted(Comparator.comparing(Deployment::createdAt).reversed())
                  .toList();
          CompletableFuture<Void> cleanup = CompletableFuture.completedFuture(null);
          for (Deployment hidden : reverse)
            cleanup =
                cleanup.thenCompose(
                    ignored -> restoreOnly(hidden, actor, true).thenAccept(result -> {}));
          cleanup
              .thenCompose(
                  ignored -> deploy(decoration, target, rotation, actor, groupId, forceOverlap))
              .whenComplete(copy(future));
          return future;
        }
      }
      if (!busyDecorations.add(decoration.uuid()))
        return CompletableFuture.failedFuture(new IllegalStateException("busy"));
      acquired = true;
      World world = Bukkit.getWorld(target.worldId());
      if (world == null) {
        busyDecorations.remove(decoration.uuid());
        return CompletableFuture.failedFuture(
            new IllegalStateException("world-missing:" + target.worldName()));
      }
      DecorationPreDeployEvent event = new DecorationPreDeployEvent(decoration, target);
      Bukkit.getPluginManager().callEvent(event);
      if (event.isCancelled()) {
        busyDecorations.remove(decoration.uuid());
        return CompletableFuture.failedFuture(new CancellationException("Cancelled by event"));
      }
      List<TargetBlock> targets = targets(decoration, target, rotation, world);
      if (!config.allowDuplicateHome() && sameHome(decoration, target) && isActiveAtHome(decoration)) {
        busyDecorations.remove(decoration.uuid());
        return CompletableFuture.failedFuture(new ActiveDeploymentException(
            homeDeployments(decoration).stream().map(Deployment::id).toList()));
      }
      List<Deployment> missingOwners = targets.stream().map(TargetBlock::key)
          .flatMap(key -> owners.getOrDefault(key, new ArrayDeque<>()).stream())
          .distinct().map(active::get).filter(Objects::nonNull)
          .filter(this::isPhysicallyHidden)
          .sorted(Comparator.comparing(Deployment::createdAt).reversed()).toList();
      if (!missingOwners.isEmpty()) {
        busyDecorations.remove(decoration.uuid());
        CompletableFuture<Void> cleanup = CompletableFuture.completedFuture(null);
        for (Deployment missing : missingOwners)
          cleanup = cleanup.thenCompose(ignored ->
              isPhysicallyHidden(missing) ? restoreOnly(missing, actor, true).thenAccept(result -> {})
                  : CompletableFuture.completedFuture(null));
        cleanup.thenCompose(ignored -> deploy(decoration, target, rotation, actor, groupId, forceOverlap))
            .whenComplete(copy(future));
        return future;
      }
      List<UUID> blockers = targets.stream().map(TargetBlock::key)
          .flatMap(key -> owners.getOrDefault(key, new ArrayDeque<>()).stream()).distinct().toList();
      long overlap = targets.stream().map(TargetBlock::key).filter(owners::containsKey).count();
      if (overlap > 0 && !config.allowOverlap() && !forceOverlap) {
        busyDecorations.remove(decoration.uuid());
        return CompletableFuture.failedFuture(new OverlapException((int) overlap, blockers));
      }
      List<BlockKey> entityLocations = entityLocations(decoration, target, rotation);
      Set<BlockKey> chunkLocations = new LinkedHashSet<>(targets.stream().map(TargetBlock::key).toList());
      chunkLocations.addAll(entityLocations);
      if (decoration.entities().stream().anyMatch(e -> e.items().containsKey(XmasLightsIntegration.STATE))) {
        for (BlockKey location : entityLocations) for (int x : new int[]{-3, 3}) for (int z : new int[]{-3, 3})
          chunkLocations.add(new BlockKey(location.worldId(), location.x() + x, location.y(), location.z() + z));
      }
      tickets.addAll(loadChunks(world, chunkLocations));
      XmasLightsIntegration.validate(decoration, target, rotation, actor == null ? null : actor.getUniqueId());
      UUID id = UUID.randomUUID();
      Deployment deployment =
          new Deployment(
              id,
              decoration.uuid(),
              decoration.displayName(),
              actor == null ? null : actor.getUniqueId(),
              groupId,
              Instant.now(),
              target,
              rotation,
              TransactionState.PREPARED);
      deployment.replaceEntityLocations(entityLocations);
      List<BlockRecord> before = new ArrayList<>(), expected = new ArrayList<>();
      try {
        for (TargetBlock t : targets) {
          world.getChunkAt(t.x() >> 4, t.z() >> 4);
          BlockRecord old = blockCodec.capture(world.getBlockAt(t.x(), t.y(), t.z()), target);
          before.add(old);
          org.bukkit.block.data.BlockData data = Bukkit.createBlockData(t.record().blockData());
          data.rotate(structure(rotation));
          String finalData = data.getAsString();
          BlockRecord expectedRecord =
              new BlockRecord(
                  t.x() - (int) Math.floor(target.x()),
                  t.y() - (int) Math.floor(target.y()),
                  t.z() - (int) Math.floor(target.z()),
                  finalData,
                  t.record().pdc(),
                  t.record().properties(),
                  t.record().items());
          deployment.expect(t.key(), Fingerprint.block(expectedRecord));
          expected.add(expectedRecord);
        }
      } catch (Exception e) {
        release(tickets);
        busyDecorations.remove(decoration.uuid());
        return CompletableFuture.failedFuture(e);
      }
      if (actor != null)
        lang.send(actor, "deploy.preparing", Map.of("name", decoration.displayName()));
      CompletableFuture.runAsync(
              () -> {
                try {
                  snapshots.writeSnapshot(id, before);
                  snapshots.writeExpected(id, expected);
                  journal.persist(deployment, "DEPLOY", "");
                } catch (Exception e) {
                  throw new CompletionException(e);
                }
              })
          .whenComplete(
              (unused, error) ->
                  sync(
                      () -> {
                        if (error != null) {
                          release(tickets);
                          busyDecorations.remove(decoration.uuid());
                          future.completeExceptionally(unwrap(error));
                          return;
                        }
                        try {
                          deployment.state(TransactionState.APPLYING);
                          persistRequired(deployment, "DEPLOY", "");
                          deployment.expectedBlocks().keySet().forEach(key -> addOwner(key, deployment.id()));
                          applyDeployment(decoration, deployment, targets, world, actor, tickets, future);
                        } catch (Exception failure) {
                          failOperation(deployment, "DEPLOY", failure, actor, null, tickets, future);
                        }
                      }));
      return future;
    } catch (Exception failure) {
      if (acquired) busyDecorations.remove(decoration.uuid());
      try { release(tickets); } catch (RuntimeException cleanup) {
        if (cleanup != failure) failure.addSuppressed(cleanup);
      }
      future.completeExceptionally(failure);
      return future;
    }
  }

  private void applyDeployment(
      Decoration decoration,
      Deployment deployment,
      List<TargetBlock> targets,
      World world,
      Player actor,
      Set<Chunk> tickets,
      CompletableFuture<Deployment> future) {
    BossBar bar =
        bar(
            actor,
            "deploy.progress",
            decoration.displayName(),
            0,
            Math.max(1, targets.size() + decoration.entityCount()));
    new BukkitRunnable() {
      int bi, ei;
      final Map<Integer, Entity> spawned = new HashMap<>();

      public void run() {
        try {
          int budget = config.blocksPerTick();
          while (bi < targets.size() && budget-- > 0) {
            TargetBlock t = targets.get(bi++);
            blockCodec.apply(
                world.getBlockAt(t.x(), t.y(), t.z()),
                t.record(),
                structure(deployment.rotation()));
            progress(
                bar,
                actor,
                "deploy.progress",
                decoration.displayName(),
                bi,
                targets.size() + decoration.entityCount());
          }
          if (bi < targets.size()) return;
          int entities = config.entitiesPerTick(), entityStart = ei;
          while (ei < decoration.entities().size() && entities-- > 0) {
            EntityRecord record = decoration.entities().get(ei++);
            Entity entity =
                record.items().containsKey(XmasLightsIntegration.STATE) ? entityCodec.spawn(
                    record,
                    world,
                    deployment.target(),
                    deployment.rotation(),
                    deployment.decorationId(),
                    deployment.id(), deployment.actor()) : entityCodec.spawn(record, world, deployment.target(), deployment.rotation(), deployment.decorationId(), deployment.id());
            spawned.put(record.localId(), entity);
            deployment.spawned(record.localId(), entity.getUniqueId());
            progress(
                bar,
                actor,
                "deploy.progress",
                decoration.displayName(),
                bi + ei,
                targets.size() + decoration.entityCount());
          }
          if (ei > entityStart) persistRequired(deployment, "DEPLOY", "");
          if (ei < decoration.entities().size()) return;
          for (EntityRecord r : decoration.entities()) {
            Entity parent = spawned.get(r.localId());
            if (parent == null) continue;
            for (int child : r.passengers()) {
              Entity passenger = spawned.get(child);
              if (passenger != null) parent.addPassenger(passenger);
            }
            if (r.leashHolder() != null && parent instanceof LivingEntity leashable) {
              Entity holder = spawned.get(r.leashHolder());
              if (holder != null) leashable.setLeashHolder(holder);
            }
          }
          boolean managedLights = decoration.entities().stream().anyMatch(e -> e.items().containsKey(XmasLightsIntegration.STATE));
          if (managedLights) {
            XmasLightsIntegration.finish(deployment, true);
            Set<Integer> managedIds = new HashSet<>();
            for (EntityRecord record : decoration.entities()) if (record.items().containsKey(XmasLightsIntegration.STATE)) managedIds.add(record.localId());
            reconcileExternalEntities(deployment, managedIds);
          }
          deployment.state(TransactionState.ACTIVE);
          persistRequired(deployment, "DEPLOY", "");
          active.put(deployment.id(), deployment);
          busyDecorations.remove(decoration.uuid());
          finishCleanup(deployment, () -> release(tickets));
          finishCleanup(deployment, () -> hide(bar, actor));
          finishCleanup(deployment, () ->
              Bukkit.getPluginManager().callEvent(new DecorationDeployEvent(decoration, deployment)));
          future.complete(deployment);
          finishCleanup(deployment, this::cancel);
        } catch (Exception e) {
          failOperation(deployment, "DEPLOY", e, actor, bar, tickets, future);
          cancel();
        }
      }
    }.runTaskTimer(plugin, 1, 1);
  }

  public CompletableFuture<RestoreResult> restore(
      Deployment deployment, Player actor, boolean force) {
    return restore(deployment, actor, force, true);
  }

  /** Applies block conflict policy to this deployment while retaining the normal ownership check. */
  public CompletableFuture<RestoreResult> restoreOnly(
      Deployment deployment, Player actor, boolean force) {
    return restore(deployment, actor, force, false);
  }

  private CompletableFuture<RestoreResult> restore(
      Deployment deployment, Player actor, boolean force, boolean removeBlockers) {
    CompletableFuture<RestoreResult> future = new CompletableFuture<>();
    if (!Bukkit.isPrimaryThread()) {
      sync(() -> restore(deployment, actor, force, removeBlockers).whenComplete(copy(future)));
      return future;
    }
    Set<Chunk> tickets = new HashSet<>();
    boolean acquired = false;
    try {
      boolean alreadyHidden = isPhysicallyHidden(deployment);
      if (!busyDecorations.add(deployment.decorationId()))
        return CompletableFuture.failedFuture(new IllegalStateException("busy"));
      acquired = true;
      DecorationPreRestoreEvent event = new DecorationPreRestoreEvent(deployment);
      Bukkit.getPluginManager().callEvent(event);
      if (event.isCancelled()) {
        busyDecorations.remove(deployment.decorationId());
        return CompletableFuture.failedFuture(new CancellationException("Cancelled by event"));
      }
      World world = Bukkit.getWorld(deployment.target().worldId());
      long covered =
          deployment.expectedBlocks().keySet().stream()
              .filter(
                  k -> {
                    Deque<UUID> stack = owners.get(k);
                    return stack != null
                        && !stack.isEmpty()
                        && !stack.peekLast().equals(deployment.id());
                  })
              .count();
      if (covered > 0) {
        busyDecorations.remove(deployment.decorationId());
        acquired = false;
        if (force && removeBlockers) {
          restoreAllForced(List.of(deployment), actor).whenComplete((restored, error) -> {
            if (error != null) future.completeExceptionally(unwrap(error));
            else future.complete(restored.stream()
                .filter(result -> result.deployment().id().equals(deployment.id())).findFirst()
                .orElse(new RestoreResult(deployment, 0, 0)));
          });
          return future;
        }
        List<UUID> blockers = deployment.expectedBlocks().keySet().stream()
            .map(owners::get).filter(Objects::nonNull).filter(stack -> !stack.isEmpty())
            .map(Deque::peekLast).filter(id -> !id.equals(deployment.id())).distinct().toList();
        return CompletableFuture.failedFuture(new OverlapException((int) covered, blockers));
      }
      if (world == null) {
        busyDecorations.remove(deployment.decorationId());
        return CompletableFuture.failedFuture(
            new IllegalStateException("world-missing:" + deployment.target().worldName()));
      }
      CompletableFuture.supplyAsync(
              () -> {
                try {
                  return snapshots.readSnapshot(deployment.id());
                } catch (Exception e) {
                  throw new CompletionException(e);
                }
              })
          .whenComplete(
              (before, error) ->
                  sync(
                      () -> {
                        if (error != null) {
                          busyDecorations.remove(deployment.decorationId());
                          future.completeExceptionally(unwrap(error));
                          return;
                        }
                        try {
                          populateEntityLocations(deployment);
                          Set<BlockKey> chunkLocations = new LinkedHashSet<>(deployment.expectedBlocks().keySet());
                          chunkLocations.addAll(deployment.entityLocations());
                          tickets.addAll(loadChunks(world, chunkLocations));
                          for (Chunk chunk : tickets) chunk.getEntities();
                          List<BlockKey> conflicts = new ArrayList<>();
                          for (var e : deployment.expectedBlocks().entrySet()) {
                            BlockKey k = e.getKey();
                            if (!currentFingerprint(world, k, deployment.target()).equals(e.getValue()))
                              conflicts.add(k);
                          }
                          ConflictPolicy policy =
                              force || alreadyHidden ? ConflictPolicy.FORCE : config.conflictPolicy();
                          if (!conflicts.isEmpty() && policy == ConflictPolicy.ABORT) {
                            release(tickets);
                            busyDecorations.remove(deployment.decorationId());
                            deployment.state(TransactionState.ACTIVE);
                            persistQuiet(deployment, "RESTORE", "Conflicts: " + conflicts.size());
                            future.completeExceptionally(
                                new ConflictException(deployment.id(), conflicts.size()));
                            return;
                          }
                          deployment.state(TransactionState.RESTORING);
                          persistRequired(deployment, "RESTORE", "");
                          Set<UUID> managedRemoved = new HashSet<>();
                          for (UUID id : deployment.spawnedEntities().values()) if (XmasLightsIntegration.managed(Bukkit.getEntity(id))) managedRemoved.add(id);
                          XmasLightsIntegration.release(deployment.id());
                          Set<BlockKey> skip =
                              policy == ConflictPolicy.WARN_AND_SKIP ? Set.copyOf(conflicts) : Set.of();
                          int missing = 0;
                          for (UUID id : deployment.spawnedEntities().values()) {
                            Entity entity = Bukkit.getEntity(id);
                            if (entity != null) entity.remove();
                            else if (!managedRemoved.contains(id)) missing++;
                          }
                          for (Entity entity : new ArrayList<>(world.getEntities())) {
                            String owner =
                                entity
                                    .getPersistentDataContainer()
                                    .get(
                                        es.mrdino.decoswap.DecoSwapPlugin.DEPLOYMENT_ID_KEY,
                                        org.bukkit.persistence.PersistentDataType.STRING);
                            if (deployment.id().toString().equals(owner)) entity.remove();
                          }
                          applyRestore(
                              deployment, before, world, actor, skip, missing, tickets, future);
                        } catch (Exception failure) {
                          failOperation(deployment, "RESTORE", failure, actor, null, tickets, future);
                        }
                      }));
      return future;
    } catch (Exception failure) {
      if (acquired) busyDecorations.remove(deployment.decorationId());
      try { release(tickets); } catch (RuntimeException cleanup) {
        if (cleanup != failure) failure.addSuppressed(cleanup);
      }
      future.completeExceptionally(failure);
      return future;
    }
  }

  private void applyRestore(
      Deployment d,
      List<BlockRecord> before,
      World world,
      Player actor,
      Set<BlockKey> skip,
      int missing,
      Set<Chunk> tickets,
      CompletableFuture<RestoreResult> future) {
    BossBar bar = bar(actor, "restore.progress", d.decorationName(), 0, Math.max(1, before.size()));
    new BukkitRunnable() {
      int index;

      public void run() {
        try {
          int budget = config.blocksPerTick();
          while (index < before.size() && budget-- > 0) {
            BlockRecord r = before.get(index++);
            int x = (int) Math.floor(d.target().x()) + r.x(),
                y = (int) Math.floor(d.target().y()) + r.y(),
                z = (int) Math.floor(d.target().z()) + r.z();
            BlockKey key = new BlockKey(world.getUID(), x, y, z);
            if (!skip.contains(key))
              blockCodec.apply(world.getBlockAt(x, y, z), r, StructureRotation.NONE);
            progress(bar, actor, "restore.progress", d.decorationName(), index, before.size());
          }
          if (index < before.size()) return;
          d.state(TransactionState.COMMITTED);
          persistRequired(d, "RESTORE", "");
          journal.clearRetained(d.id());
          active.remove(d.id());
          details.remove(d.id());
          recovery.remove(d.id());
          d.expectedBlocks()
              .keySet()
              .forEach(
                  k -> {
                    Deque<UUID> stack = owners.get(k);
                    if (stack != null) {
                      stack.removeLastOccurrence(d.id());
                      if (stack.isEmpty()) owners.remove(k);
                    }
                  });
          busyDecorations.remove(d.decorationId());
          finishCleanup(d, () -> release(tickets));
          try {
            snapshots.complete(
                d.id(), plugin.getConfig().getBoolean("snapshots.archive-completed", true));
            journal.archive(d.id());
          } catch (IOException | RuntimeException e) {
            plugin
                .getLogger()
                .log(Level.WARNING, "Could not archive completed snapshot " + d.id(), e);
          }
          finishCleanup(d, () -> hide(bar, actor));
          RestoreResult result = new RestoreResult(d, missing, skip.size());
          finishCleanup(d, () ->
              Bukkit.getPluginManager().callEvent(new DecorationRestoreEvent(d, missing, skip.size())));
          future.complete(result);
          finishCleanup(d, this::cancel);
        } catch (Exception e) {
          failOperation(d, "RESTORE", e, actor, bar, tickets, future);
          cancel();
        }
      }
    }.runTaskTimer(plugin, 1, 1);
  }

  public CompletableFuture<RestoreResult> recoveryRollback(UUID id, Player actor) {
    TransactionJournal.Entry e = recovery.get(id);
    if (e == null)
      return CompletableFuture.failedFuture(new IllegalArgumentException("not-active"));
    return restore(e.deployment(), actor, true);
  }

  public boolean recoveryAccept(UUID id) {
    TransactionJournal.Entry e = recovery.get(id);
    if (e == null || busyDecorations.contains(e.deployment().decorationId())) return false;
    Deployment d = e.deployment();
    journal.markRetained(id);
    d.state(TransactionState.COMMITTED);
    try {
      persistRequired(d, "ACCEPT", "Current world state accepted");
    } catch (IOException | RuntimeException error) {
      d.state(TransactionState.RECOVERY_REQUIRED);
      details.put(id, e);
      plugin.getLogger().log(Level.SEVERE, "Could not accept transaction " + id, error);
      return false;
    }
    XmasLightsIntegration.detach(id);
    active.remove(id);
    details.remove(id);
    recovery.remove(id);
    d.expectedBlocks()
        .keySet()
        .forEach(
            k -> {
              Deque<UUID> stack = owners.get(k);
              if (stack != null) {
                stack.removeLastOccurrence(id);
                if (stack.isEmpty()) owners.remove(k);
              }
            });
    busyDecorations.remove(d.decorationId());
    try {
      snapshots.complete(id, true);
      journal.archive(id);
    } catch (IOException | RuntimeException error) {
      plugin.getLogger().log(Level.WARNING, "Could not archive accepted transaction " + id, error);
    }
    return true;
  }

  private List<TargetBlock> targets(Decoration d, Anchor target, Rotation rotation, World world) {
    List<TargetBlock> result = new ArrayList<>(d.blockCount());
    for (BlockRecord b : d.blocks()) {
      double[] r = rotation.rotate(b.x(), b.z());
      int x = (int) Math.floor(target.x()) + (int) Math.round(r[0]),
          y = (int) Math.floor(target.y()) + b.y(),
          z = (int) Math.floor(target.z()) + (int) Math.round(r[1]);
      result.add(new TargetBlock(b, x, y, z, new BlockKey(world.getUID(), x, y, z)));
    }
    return result;
  }

  private StructureRotation structure(Rotation r) {
    return switch (r) {
      case NONE -> StructureRotation.NONE;
      case CLOCKWISE_90 -> StructureRotation.CLOCKWISE_90;
      case CLOCKWISE_180 -> StructureRotation.CLOCKWISE_180;
      case COUNTERCLOCKWISE_90 -> StructureRotation.COUNTERCLOCKWISE_90;
    };
  }

  private boolean sameHome(Decoration d, Anchor t) {
    return sameAnchor(d.homeAnchor(), t);
  }

  private boolean sameAnchor(Anchor a, Anchor b) {
    return a.worldId().equals(b.worldId())
        && Math.abs(a.x() - b.x()) < .01
        && Math.abs(a.y() - b.y()) < .01
        && Math.abs(a.z() - b.z()) < .01;
  }

  private void persistRequired(Deployment d, String type, String error) throws IOException {
    details.put(d.id(), new TransactionJournal.Entry(
        d.id(), type, d.state(), d, Instant.now().toString(), error));
    journal.persist(d, type, error);
  }

  private void persistQuiet(Deployment d, String type, String error) {
    try {
      persistRequired(d, type, error);
    } catch (IOException | RuntimeException e) {
      plugin.getLogger().log(Level.SEVERE, "Could not persist transaction " + d.id(), e);
    }
  }

  private void finishCleanup(Deployment deployment, Runnable cleanup) {
    try {
      cleanup.run();
    } catch (RuntimeException error) {
      plugin.getLogger().log(Level.WARNING,
          "Could not finish cleanup for deployment " + deployment.id(), error);
    }
  }

  private void failOperation(Deployment deployment, String type, Exception error,
      Player actor, BossBar bar, Collection<Chunk> tickets, CompletableFuture<?> future) {
    if ("DEPLOY".equals(type)) try { XmasLightsIntegration.release(deployment.id()); }
    catch (RuntimeException cleanup) { if (cleanup != error) error.addSuppressed(cleanup); }
    deployment.state(TransactionState.RECOVERY_REQUIRED);
    active.remove(deployment.id());
    deployment.expectedBlocks().keySet().forEach(key -> addOwner(key, deployment.id()));
    persistQuiet(deployment, type, error.toString());
    recovery.put(deployment.id(), details.get(deployment.id()));
    busyDecorations.remove(deployment.decorationId());
    try { release(tickets); } catch (RuntimeException cleanup) {
      if (cleanup != error) error.addSuppressed(cleanup);
    }
    try { hide(bar, actor); } catch (RuntimeException cleanup) {
      if (cleanup != error) error.addSuppressed(cleanup);
    }
    plugin.getLogger().log(Level.WARNING, type + " failed for deployment " + deployment.id(), error);
    future.completeExceptionally(error);
  }

  private Set<Chunk> loadChunks(World world, Collection<BlockKey> keys) {
    Set<Chunk> chunks = new HashSet<>();
    try {
      for (BlockKey key : keys) {
        Chunk chunk = world.getChunkAt(key.x() >> 4, key.z() >> 4);
        if (chunks.add(chunk)) chunk.addPluginChunkTicket(plugin);
      }
      return chunks;
    } catch (RuntimeException error) {
      try { release(chunks); } catch (RuntimeException cleanup) {
        if (cleanup != error) error.addSuppressed(cleanup);
      }
      throw error;
    }
  }

  private void release(Collection<Chunk> chunks) {
    RuntimeException failure = null;
    for (Chunk chunk : chunks) {
      try {
        chunk.removePluginChunkTicket(plugin);
      } catch (RuntimeException error) {
        if (failure == null) failure = error;
        else if (failure != error) failure.addSuppressed(error);
      }
    }
    if (failure != null) throw failure;
  }

  private String currentFingerprint(World world, BlockKey key, Anchor target) {
    try {
      return Fingerprint.block(
          blockCodec.capture(world.getBlockAt(key.x(), key.y(), key.z()), target));
    } catch (Exception e) {
      return "capture-error:" + e.getClass().getName();
    }
  }

  private BossBar bar(Player p, String key, String name, int done, int total) {
    BossBar b =
        BossBar.bossBar(
            p == null
                ? net.kyori.adventure.text.Component.text(name)
                : lang.component(
                    p, key, Map.of("name", name, "percent", 0, "done", done, "total", total)),
            0,
            BossBar.Color.BLUE,
            BossBar.Overlay.PROGRESS);
    if (p != null) p.showBossBar(b);
    return b;
  }

  private void progress(BossBar b, Player p, String key, String name, int done, int total) {
    if (p == null) return;
    float ratio = Math.min(1f, (float) done / Math.max(1, total));
    b.progress(ratio);
    b.name(
        lang.component(
            p,
            key,
            Map.of(
                "name", name, "percent", Math.round(ratio * 100), "done", done, "total", total)));
  }

  private void hide(BossBar b, Player p) {
    if (b != null && p != null) p.hideBossBar(b);
  }

  private void sync(Runnable r) {
    plugin.getServer().getScheduler().runTask(plugin, r);
  }

  private List<BlockKey> entityLocations(Decoration decoration, Anchor target, Rotation rotation) {
    return decoration.entities().stream().map(entity -> {
      double[] position = rotation.rotate(entity.x(), entity.z());
      return new BlockKey(target.worldId(), (int) Math.floor(target.x() + position[0]),
          (int) Math.floor(target.y() + entity.y()), (int) Math.floor(target.z() + position[1]));
    }).toList();
  }

  private void populateEntityLocations(Deployment deployment) {
    if (!deployment.entityLocations().isEmpty() || decorations == null) return;
    decorations.findByUuid(deployment.decorationId()).ifPresent(decoration ->
        deployment.replaceEntityLocations(entityLocations(decoration, deployment.target(), deployment.rotation())));
  }

  private Throwable unwrap(Throwable e) {
    return e instanceof CompletionException && e.getCause() != null ? e.getCause() : e;
  }

  private <T> java.util.function.BiConsumer<T, Throwable> copy(CompletableFuture<T> target) {
    return (v, e) -> {
      if (e != null) target.completeExceptionally(e);
      else target.complete(v);
    };
  }

  private record TargetBlock(BlockRecord record, int x, int y, int z, BlockKey key) {}

  private record RelativeBlock(int x, int y, int z) {
    private static RelativeBlock of(BlockRecord record) {
      return new RelativeBlock(record.x(), record.y(), record.z());
    }
  }

  private record DeploymentSync(
      Deployment deployment,
      LinkedHashMap<BlockKey, String> expected,
      List<BlockRecord> expectedRecords,
      Map<Integer, UUID> entities) {}

  public record RestoreResult(Deployment deployment, int missingEntities, int skippedConflicts) {}

  public static final class ConflictResolutionException extends IllegalStateException {
    private final UUID id;
    private final String decoration;

    public ConflictResolutionException(Deployment deployment, Throwable cause) {
      super("Could not restore blocking deployment " + deployment.id(), cause);
      id = deployment.id();
      decoration = deployment.decorationName();
    }

    public UUID id() { return id; }
    public String decoration() { return decoration; }
  }

  public static final class OverlapException extends IllegalStateException {
    private final int count;
    private final List<UUID> blockers;

    public OverlapException(int count) {
      this(count, List.of());
    }

    public OverlapException(int count, List<UUID> blockers) {
      super("overlap");
      this.count = count;
      this.blockers = List.copyOf(blockers);
    }

    public int count() {
      return count;
    }

    public List<UUID> blockers() { return blockers; }
  }

  public static final class RecoveryRequiredException extends IllegalStateException {
    private final String decoration;
    private final List<UUID> ids;

    public RecoveryRequiredException(String decoration, List<UUID> ids) {
      super("recovery-required");
      this.decoration = decoration;
      this.ids = List.copyOf(ids);
    }

    public String decoration() { return decoration; }
    public List<UUID> ids() { return ids; }
  }

  public static final class ActiveDeploymentException extends IllegalStateException {
    private final List<UUID> ids;
    public ActiveDeploymentException(List<UUID> ids) {
      super("active");
      this.ids = List.copyOf(ids);
    }
    public List<UUID> ids() { return ids; }
  }

  public static final class ConflictException extends IllegalStateException {
    private final UUID deploymentId;
    private final int count;

    public ConflictException(UUID id, int count) {
      super("conflicts");
      deploymentId = id;
      this.count = count;
    }

    public UUID deploymentId() {
      return deploymentId;
    }

    public int count() {
      return count;
    }
  }
}
