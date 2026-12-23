package es.mrdino.decoswap.deployment;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.DecoSwapPlugin;
import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.group.DecorationGroup;
import es.mrdino.decoswap.group.GroupService;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.transaction.SnapshotStore;
import es.mrdino.decoswap.transaction.TransactionJournal;
import es.mrdino.decoswap.util.BlockKey;
import es.mrdino.decoswap.util.Fingerprint;
import es.mrdino.decoswap.util.Rotation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Barrel;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class DeploymentEngineLifecycleTest {
  @TempDir Path directory;
  private final JavaPlugin plugin = mock(JavaPlugin.class, RETURNS_DEEP_STUBS);
  private final PluginConfig config = mock(PluginConfig.class);
  private final LanguageService language = mock(LanguageService.class);
  private final BlockSerializerRegistry blockCodec = mock(BlockSerializerRegistry.class);
  private final EntitySerializerRegistry entityCodec = mock(EntitySerializerRegistry.class);
  private final World world = mock(World.class);
  private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
  private final UUID worldId = UUID.randomUUID();
  private final Anchor anchor = new Anchor(worldId, "world", 0, 64, 0, 0, 0);
  private final Map<BlockKey, String> blocks = new HashMap<>();
  private final Map<UUID, Entity> entities = new LinkedHashMap<>();
  private final Map<String, Chunk> chunks = new HashMap<>();
  private final BlockingQueue<Runnable> scheduled = new LinkedBlockingQueue<>();
  private final Map<Integer, Runnable> repeatingTasks = new HashMap<>();
  private final AtomicBoolean failNextBlock = new AtomicBoolean();
  private SnapshotStore snapshots;
  private TransactionJournal journal;
  private DeploymentEngine engine;
  private MockedStatic<Bukkit> bukkit;

  @BeforeEach
  void setup() throws Exception {
    when(plugin.getDataFolder()).thenReturn(directory.toFile());
    when(plugin.getLogger()).thenReturn(mock(Logger.class));
    when(plugin.getConfig()).thenReturn(new YamlConfiguration());
    when(plugin.getServer().getScheduler()).thenReturn(scheduler);
    when(config.blocksPerTick()).thenReturn(100);
    when(config.entitiesPerTick()).thenReturn(100);
    when(config.conflictPolicy()).thenReturn(ConflictPolicy.ABORT);
    when(language.component(any(), anyString(), anyMap())).thenReturn(Component.empty());
    when(world.getUID()).thenReturn(worldId);
    when(world.getEntities()).thenAnswer(call -> new ArrayList<>(entities.values()));
    when(world.getChunkAt(anyInt(), anyInt())).thenAnswer(call -> chunk(call.getArgument(0), call.getArgument(1)));
    when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call ->
        block(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
    AtomicInteger taskIds = new AtomicInteger();
    when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(call -> {
      scheduled.add(call.getArgument(1));
      return task(taskIds.incrementAndGet());
    });
    when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong())).thenAnswer(call -> {
      int id = taskIds.incrementAndGet();
      Runnable task = call.getArgument(1);
      repeatingTasks.put(id, task);
      scheduled.add(task);
      return task(id);
    });
    doAnswer(call -> { repeatingTasks.remove(call.getArgument(0, Integer.class)); return null; })
        .when(scheduler).cancelTask(anyInt());
    when(blockCodec.capture(any(), any())).thenAnswer(call -> {
      Block block = call.getArgument(0);
      Anchor target = call.getArgument(1);
      return new BlockRecord(block.getX() - (int) target.x(), block.getY() - (int) target.y(),
          block.getZ() - (int) target.z(), value(block), new byte[0], Map.of(), Map.of());
    });
    doAnswer(call -> {
      if (failNextBlock.getAndSet(false)) throw new IllegalStateException("Simulated block failure");
      Block block = call.getArgument(0);
      BlockRecord record = call.getArgument(1);
      blocks.put(new BlockKey(worldId, block.getX(), block.getY(), block.getZ()), record.blockData());
      return null;
    }).when(blockCodec).apply(any(), any(), any());
    when(entityCodec.spawn(any(), any(), any(), any(), any(), any())).thenAnswer(call -> {
      UUID id = UUID.randomUUID();
      UUID deploymentId = call.getArgument(5);
      Entity entity = mock(Entity.class);
      PersistentDataContainer data = mock(PersistentDataContainer.class);
      when(entity.getUniqueId()).thenReturn(id);
      when(entity.isValid()).thenAnswer(ignored -> entities.containsKey(id));
      when(entity.getPersistentDataContainer()).thenReturn(data);
      when(data.get(DecoSwapPlugin.DEPLOYMENT_ID_KEY, PersistentDataType.STRING))
          .thenReturn(deploymentId.toString());
      doAnswer(ignored -> { entities.remove(id); return null; }).when(entity).remove();
      entities.put(id, entity);
      return entity;
    });
    bukkit = mockStatic(Bukkit.class);
    bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
    bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
    bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
    bukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
    bukkit.when(() -> Bukkit.getEntity(any(UUID.class))).thenAnswer(call -> entities.get(call.getArgument(0)));
    bukkit.when(() -> Bukkit.createBlockData(anyString())).thenAnswer(call -> {
      String value = call.getArgument(0);
      BlockData data = mock(BlockData.class);
      when(data.getAsString()).thenReturn(value);
      return data;
    });
    snapshots = new SnapshotStore(plugin);
    journal = new TransactionJournal(plugin, snapshots);
    engine = newEngine();
  }

  @AfterEach
  void cleanup() {
    bukkit.close();
  }

  @Test
  void aConflictIsInspectableAndAForcedRestoreUsesTheOriginalSnapshot() throws Exception {
    Decoration model = model("first", true, false);
    Deployment deployed = await(engine.deploy(model, anchor, Rotation.NONE, null, null, false));
    blocks.put(new BlockKey(worldId, 0, 64, 0), "minecraft:dirt");

    assertThatThrownBy(() -> await(engine.restore(deployed, null, false)))
        .hasCauseInstanceOf(DeploymentEngine.ConflictException.class);
    assertThat(engine.transactions()).singleElement().satisfies(entry -> {
      assertThat(entry.id()).isEqualTo(deployed.id());
      assertThat(entry.state()).isEqualTo(TransactionState.ACTIVE);
      assertThat(entry.error()).contains("Conflicts");
    });
    assertThat(engine.isBusy(model.uuid())).isFalse();

    await(engine.restore(deployed, null, true));

    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void aFailedDeploymentReservesItsFootprintBeforeAndAfterRestart() throws Exception {
    doThrow(new NullPointerException("Simulated entity failure"))
        .when(entityCodec).spawn(any(), any(), any(), any(), any(), any());
    Decoration first = model("first", true, true);
    assertThatThrownBy(() -> await(engine.deploy(first, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(NullPointerException.class);
    assertThat(engine.recovery()).hasSize(1);
    assertThat(engine.active()).isEmpty();
    Decoration second = model("second", true, false);

    assertThatThrownBy(() -> await(engine.deploy(second, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(DeploymentEngine.OverlapException.class);
    engine = newEngine();
    engine.load();
    engine.load();
    assertThat(engine.recovery()).singleElement()
        .satisfies(entry -> assertThat(entry.error()).contains("Simulated entity failure"));
    assertThatThrownBy(() -> await(engine.deploy(second, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(DeploymentEngine.OverlapException.class);
  }

  @Test
  void aFailedRestoreLeavesRecoveryInsteadOfAFakeActiveDeploymentAndCanBeRetried() throws Exception {
    Decoration model = model("first", true, false);
    Deployment deployed = await(engine.deploy(model, anchor, Rotation.NONE, null, null, false));
    failNextBlock.set(true);

    assertThatThrownBy(() -> await(engine.restore(deployed, null, true)))
        .hasCauseInstanceOf(IllegalStateException.class);
    assertThat(engine.active()).isEmpty();
    assertThat(engine.recovery()).hasSize(1);
    assertThat(engine.isBusy(model.uuid())).isFalse();
    assertThat(Files.exists(snapshots.snapshotPath(deployed.id()))).isTrue();

    await(engine.recoveryRollback(deployed.id(), null));
    assertThat(engine.transactions()).isEmpty();
    assertThat(await(engine.deploy(model, anchor, Rotation.NONE, null, null, false)).state())
        .isEqualTo(TransactionState.ACTIVE);
  }

  @Test
  void aRemovedDecorationDoesNotBlockAnotherDecorationForever() throws Exception {
    Deployment first = await(engine.deploy(model("first", true, false), anchor, Rotation.NONE, null, null, false));
    blocks.clear();

    Deployment second = await(engine.deploy(model("second", true, false), anchor, Rotation.NONE, null, null, false));

    assertThat(engine.active()).containsExactly(second);
    assertThat(first.state()).isEqualTo(TransactionState.COMMITTED);
    await(engine.restore(second, null, true));
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
  }

  @Test
  void failureBeforeTheFirstScheduledBatchStillCompletesAndReleasesBusy() throws Exception {
    Player actor = mock(Player.class);
    when(actor.getUniqueId()).thenReturn(UUID.randomUUID());
    when(language.component(eq(actor), eq("deploy.progress"), anyMap()))
        .thenThrow(new NullPointerException("Simulated progress failure"));
    Decoration model = model("first", true, false);

    assertThatThrownBy(() -> await(engine.deploy(model, anchor, Rotation.NONE, actor, null, false)))
        .isInstanceOf(CompletionException.class).hasCauseInstanceOf(NullPointerException.class);
    assertThat(engine.isBusy(model.uuid())).isFalse();
    assertThat(engine.active()).isEmpty();
    assertThat(engine.recovery()).hasSize(1);
  }

  @Test
  void unforcedRestoreStillRequiresNewestToOldestOrder() throws Exception {
    Deployment first = await(engine.deploy(model("first", true, false), anchor, Rotation.NONE, null, null, false));
    Deployment second = await(engine.deploy(model("second", true, false), anchor, Rotation.NONE, null, null, true));

    assertThatThrownBy(() -> await(engine.restore(first, null, false)))
        .hasCauseInstanceOf(DeploymentEngine.OverlapException.class);
    await(engine.restore(second, null, true));
    await(engine.restore(first, null, true));
    assertThat(engine.transactions()).isEmpty();
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
  }

  @Test
  void entityOnlyDeploymentsLoadTheirActualChunksAfterRestartBeforeCheckingVisibility() throws Exception {
    Deployment deployed = await(engine.deploy(model("display", false, true), anchor, Rotation.NONE, null, null, false));
    Entity entity = entities.values().iterator().next();
    AtomicBoolean loaded = new AtomicBoolean(false);
    bukkit.when(() -> Bukkit.getEntity(any(UUID.class)))
        .thenAnswer(call -> loaded.get() ? entities.get(call.getArgument(0)) : null);
    when(chunk(8, 0).getEntities()).thenAnswer(call -> {
      loaded.set(true);
      return new Entity[] {entity};
    });
    engine = newEngine();
    engine.load();
    Deployment restored = engine.active().iterator().next();

    assertThat(restored.entityLocations()).containsExactly(new BlockKey(worldId, 128, 64, 0));
    assertThat(engine.isPhysicallyHidden(restored)).isFalse();
    assertThat(loaded.get()).isTrue();
    loaded.set(false);
    await(engine.restore(restored, null, true));

    assertThat(entities).isEmpty();
    assertThat(engine.transactions()).isEmpty();
    assertThat(restored.id()).isEqualTo(deployed.id());
  }

  @Test
  void legacyEntityJournalsRecoverTheirPositionsFromTheSavedDecoration() throws Exception {
    Decoration model = model("display", false, true);
    Deployment deployed = await(engine.deploy(model, anchor, Rotation.NONE, null, null, false));
    deployed.replaceEntityLocations(List.of());
    journal.persist(deployed, "DEPLOY", "");
    es.mrdino.decoswap.storage.DecorationRepository repository = mock(es.mrdino.decoswap.storage.DecorationRepository.class);
    when(repository.findByUuid(model.uuid())).thenReturn(Optional.of(model));

    engine = new DeploymentEngine(plugin, config, language, blockCodec, entityCodec, snapshots, journal, repository);
    engine.load();

    assertThat(engine.active()).singleElement().satisfies(instance ->
        assertThat(instance.entityLocations()).containsExactly(new BlockKey(worldId, 128, 64, 0)));
  }

  @Test
  void entitiesMovedToAnotherChunkRemainDiscoverableAfterRestart() throws Exception {
    await(engine.deploy(model("display", false, true), anchor, Rotation.NONE, null, null, false));
    Entity entity = entities.values().iterator().next();
    engine.trackEntityLocation(entity, new Location(world, 512, 64, 0));
    AtomicBoolean loaded = new AtomicBoolean(false);
    bukkit.when(() -> Bukkit.getEntity(any(UUID.class)))
        .thenAnswer(call -> loaded.get() ? entities.get(call.getArgument(0)) : null);
    when(chunk(32, 0).getEntities()).thenAnswer(call -> {
      loaded.set(true);
      return new Entity[] {entity};
    });

    engine = newEngine();
    engine.load();
    Deployment restored = engine.active().iterator().next();

    assertThat(restored.entityLocations()).contains(new BlockKey(worldId, 512, 64, 0));
    assertThat(engine.isPhysicallyHidden(restored)).isFalse();
    await(engine.restore(restored, null, true));
    assertThat(entities).isEmpty();
  }

  @Test
  void chunkLoadingFailuresCompleteTheOperationWithoutLeavingItBusy() {
    doThrow(new IllegalStateException("Simulated chunk failure")).when(world).getChunkAt(anyInt(), anyInt());
    Decoration model = model("first", true, false);

    assertThatThrownBy(() -> await(engine.deploy(model, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(IllegalStateException.class);
    assertThat(engine.isBusy(model.uuid())).isFalse();
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void aJournalWriteFailureNeverReportsTheDeploymentAsSuccessfullyActive() throws Exception {
    TransactionJournal failing = spy(journal);
    doAnswer(call -> {
      Deployment instance = call.getArgument(0);
      if (instance.state() == TransactionState.ACTIVE)
        throw new java.io.IOException("Simulated journal failure");
      return call.callRealMethod();
    }).when(failing).persist(any(), anyString(), anyString());
    engine = new DeploymentEngine(plugin, config, language, blockCodec, entityCodec, snapshots, failing);
    Decoration model = model("first", true, false);

    assertThatThrownBy(() -> await(engine.deploy(model, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(java.io.IOException.class);
    assertThat(engine.active()).isEmpty();
    assertThat(engine.isBusy(model.uuid())).isFalse();
    engine = newEngine();
    engine.load();
    assertThat(engine.recovery()).singleElement().satisfies(entry ->
        assertThat(entry.error()).contains("Simulated journal failure"));
  }

  @Test
  void acceptingRecoveryRetainsWorldBlocksAndClearsTheOwnershipAfterRestart() throws Exception {
    doThrow(new IllegalStateException("Simulated entity failure"))
        .when(entityCodec).spawn(any(), any(), any(), any(), any(), any());
    assertThatThrownBy(() -> await(engine.deploy(model("first", true, true), anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(IllegalStateException.class);
    UUID id = engine.recovery().iterator().next().id();

    assertThat(engine.recoveryAccept(id)).isTrue();
    assertThat(engine.externalDeploymentState(id)).isEqualTo("RETAINED");
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:stone");
    engine = newEngine();
    engine.load();

    assertThat(engine.transactions()).isEmpty();
    assertThat(engine.externalDeploymentState(id)).isEqualTo("RETAINED");
    assertThat(await(engine.deploy(model("second", true, false), anchor, Rotation.NONE, null, null, false)).state())
        .isEqualTo(TransactionState.ACTIVE);
  }

  @Test
  void anotherRequestCannotClearAnOperationsBusyFlag() throws Exception {
    Decoration model = model("first", true, false);
    CompletableFuture<Deployment> first = engine.deploy(model, anchor, Rotation.NONE, null, null, false);

    assertThatThrownBy(() -> await(engine.deploy(model, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(IllegalStateException.class);
    assertThat(engine.isBusy(model.uuid())).isTrue();
    assertThat(await(first).state()).isEqualTo(TransactionState.ACTIVE);
    assertThat(engine.isBusy(model.uuid())).isFalse();
  }

  @Test
  void duplicateHomeReportsTheSameDeploymentsIdInsteadOfAnUnrelatedOverlap() throws Exception {
    Decoration model = model("first", true, false);
    Deployment first = await(engine.deploy(model, anchor, Rotation.NONE, null, null, false));

    assertThatThrownBy(() -> await(engine.deploy(model, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(DeploymentEngine.ActiveDeploymentException.class)
        .satisfies(error -> assertThat(((DeploymentEngine.ActiveDeploymentException) error.getCause()).ids())
            .containsExactly(first.id()));
    assertThat(engine.active()).containsExactly(first);
  }

  @Test
  void aProgressCleanupFailureCannotReopenACommittedRestore() throws Exception {
    Decoration model = model("first", true, false);
    Deployment deployed = await(engine.deploy(model, anchor, Rotation.NONE, null, null, false));
    Player actor = mock(Player.class);
    doThrow(new NullPointerException("Simulated progress cleanup failure"))
        .when(actor).hideBossBar(any());

    await(engine.restore(deployed, actor, true));

    assertThat(deployed.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(engine.transactions()).isEmpty();
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
    engine = newEngine();
    engine.load();
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void aProgressCleanupFailureCannotMarkAnActiveDeploymentAsFailed() throws Exception {
    Decoration model = model("first", true, false);
    Player actor = mock(Player.class);
    when(actor.getUniqueId()).thenReturn(UUID.randomUUID());
    doThrow(new NullPointerException("Simulated progress cleanup failure"))
        .when(actor).hideBossBar(any());

    Deployment deployed = await(engine.deploy(model, anchor, Rotation.NONE, actor, null, false));

    assertThat(engine.active()).containsExactly(deployed);
    assertThat(engine.recovery()).isEmpty();
    assertThat(deployed.state()).isEqualTo(TransactionState.ACTIVE);
    await(engine.restore(deployed, null, true));
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void failedOperationsStillCompleteWhenProgressCleanupThrowsTheSameException() throws Exception {
    Decoration model = model("first", true, false);
    Player actor = mock(Player.class);
    when(actor.getUniqueId()).thenReturn(UUID.randomUUID());
    NullPointerException failure = new NullPointerException("Simulated UI failure");
    when(language.component(eq(actor), eq("deploy.progress"), anyMap())).thenAnswer(call -> {
      Map<String, Object> values = call.getArgument(2);
      if (((Number) values.get("done")).intValue() > 0) throw failure;
      return Component.empty();
    });
    doThrow(failure).when(actor).hideBossBar(any());

    assertThatThrownBy(() -> await(engine.deploy(model, anchor, Rotation.NONE, actor, null, false)))
        .hasCause(failure);

    assertThat(engine.isBusy(model.uuid())).isFalse();
    assertThat(engine.recovery()).hasSize(1);
    await(engine.recoveryRollback(engine.recovery().iterator().next().id(), null));
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void forcedGroupPlacementReplacesAModelStillRecordedAtHome() throws Exception {
    Decoration model = model("first", true, false);
    Deployment old = await(engine.deploy(model, anchor, Rotation.NONE, null, null, false));
    DecorationRepository repository = mock(DecorationRepository.class);
    when(repository.find("first")).thenReturn(Optional.of(model));
    GroupService groups = new GroupService(repository, engine);

    List<Deployment> placed = await(groups.deploy(
        new DecorationGroup("party", "Party", List.of("first")), null, true));

    assertThat(placed).hasSize(1);
    assertThat(old.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(placed.getFirst().id()).isNotEqualTo(old.id());
    assertThat(engine.active()).containsExactly(placed.getFirst());
  }

  @Test
  void forcedRestoreAlsoClosesTheNewerDeploymentBlockingItsFootprint() throws Exception {
    Deployment first = await(engine.deploy(model("first", true, false), anchor, Rotation.NONE, null, null, false));
    Deployment second = await(engine.deploy(model("second", true, false), anchor, Rotation.NONE, null, null, true));

    await(engine.restore(first, null, true));

    assertThat(first.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(second.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(engine.transactions()).isEmpty();
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
  }

  @Test
  void forcedGroupPlacementKeepsItsOwnNewOverlappingMembers() throws Exception {
    Decoration first = model("first", true, false), second = model("second", true, false);
    DecorationRepository repository = mock(DecorationRepository.class);
    when(repository.find("first")).thenReturn(Optional.of(first));
    when(repository.find("second")).thenReturn(Optional.of(second));
    GroupService groups = new GroupService(repository, engine);
    DecorationGroup group = new DecorationGroup("party", "Party", List.of("first", "second"));

    List<Deployment> placed = await(groups.deploy(group, null, true));

    assertThat(placed).hasSize(2);
    assertThat(engine.active()).containsExactlyInAnyOrderElementsOf(placed);
    await(groups.restore(group, null, true));
    assertThat(engine.transactions()).isEmpty();
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
  }

  @Test
  void forcedGroupPlacementRecoversPendingAndOverlappingRecordsAfterRestart() throws Exception {
    BlockKey key = new BlockKey(worldId, 0, 64, 0);
    blocks.put(key, "minecraft:grass_block");
    Deployment outside = await(engine.deploy(model("outside", true, false), anchor, Rotation.NONE, null, null, false));
    Decoration member = model("member", true, false);
    failNextBlock.set(true);
    assertThatThrownBy(() -> await(engine.deploy(member, anchor, Rotation.NONE, null, null, true)))
        .hasCauseInstanceOf(IllegalStateException.class);
    UUID pendingId = engine.recovery().iterator().next().id();
    engine = newEngine();
    engine.load();
    DecorationRepository repository = mock(DecorationRepository.class);
    when(repository.find("member")).thenReturn(Optional.of(member));
    GroupService groups = new GroupService(repository, engine);
    DecorationGroup group = new DecorationGroup("party", "Party", List.of("member"));

    List<Deployment> placed = await(groups.deploy(group, null, true));

    assertThat(placed).hasSize(1);
    assertThat(engine.active()).containsExactly(placed.getFirst());
    assertThat(engine.recovery()).isEmpty();
    assertThat(engine.transactions()).noneMatch(entry -> entry.id().equals(outside.id()) || entry.id().equals(pendingId));
    await(groups.restore(group, null, true));
    assertThat(blocks.get(key)).isEqualTo("minecraft:grass_block");
    engine = newEngine();
    engine.load();
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void forcedRestoreFindsTransitiveBlockersOutsideTheOriginalFootprint() throws Exception {
    Deployment first = await(engine.deploy(modelBlocks("first", 0, 1), anchor, Rotation.NONE, null, null, false));
    Deployment second = await(engine.deploy(modelBlocks("second", 1, 2), anchor, Rotation.NONE, null, null, true));
    Deployment third = await(engine.deploy(modelBlocks("third", 2), anchor, Rotation.NONE, null, null, true));

    await(engine.restore(first, null, true));

    assertThat(first.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(second.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(third.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(engine.transactions()).isEmpty();
    for (int x = 0; x <= 2; x++)
      assertThat(blocks.get(new BlockKey(worldId, x, 64, 0))).isEqualTo("minecraft:air");
  }

  @Test
  void missingRollbackDataIsReportedBeforeRemovingOtherConflicts() throws Exception {
    Deployment first = await(engine.deploy(model("first", true, false), anchor, Rotation.NONE, null, null, false));
    Deployment second = await(engine.deploy(model("second", true, false), anchor, Rotation.NONE, null, null, true));
    Files.delete(snapshots.snapshotPath(first.id()));

    assertThatThrownBy(() -> await(engine.restoreAllForced(List.of(first), null)))
        .hasCauseInstanceOf(DeploymentEngine.ConflictResolutionException.class);

    assertThat(engine.active()).containsExactlyInAnyOrder(first, second);
    assertThat(first.state()).isEqualTo(TransactionState.ACTIVE);
    assertThat(second.state()).isEqualTo(TransactionState.ACTIVE);
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:stone");
  }

  @Test
  void applyingOwnersRemainInspectableAndCannotBeDiscardedAsOrphans() throws Exception {
    when(config.blocksPerTick()).thenReturn(1);
    Decoration first = modelBlocks("first", 0, 1);
    CompletableFuture<Deployment> running = engine.deploy(first, anchor, Rotation.NONE, null, null, false);
    Runnable prepared = scheduled.poll(2, TimeUnit.SECONDS);
    assertThat(prepared).isNotNull();
    prepared.run();
    assertThat(engine.transactions()).singleElement()
        .satisfies(entry -> assertThat(entry.state()).isEqualTo(TransactionState.APPLYING));
    Decoration replacement = model("replacement", true, false);

    assertThatThrownBy(() -> await(engine.resolveConflicts(
        List.of(new DeploymentEngine.Placement(replacement, anchor, Rotation.NONE)), null)))
        .hasCauseInstanceOf(IllegalStateException.class);

    assertThat(engine.isBusy(first.uuid())).isTrue();
    assertThat(running).isNotDone();
    Deployment completed = await(running);
    assertThat(engine.active()).containsExactly(completed);
    await(engine.resolveConflicts(
        List.of(new DeploymentEngine.Placement(replacement, anchor, Rotation.NONE)), null));
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void forcedGroupHideRecoversPendingMembersAndTheirNewerBlockers() throws Exception {
    Decoration member = model("member", true, false);
    failNextBlock.set(true);
    assertThatThrownBy(() -> await(engine.deploy(member, anchor, Rotation.NONE, null, null, false)))
        .hasCauseInstanceOf(IllegalStateException.class);
    Deployment outside = await(engine.deploy(model("outside", true, false), anchor, Rotation.NONE, null, null, true));
    DecorationRepository repository = mock(DecorationRepository.class);
    when(repository.find("member")).thenReturn(Optional.of(member));
    GroupService groups = new GroupService(repository, engine);

    await(groups.restore(new DecorationGroup("party", "Party", List.of("member")), null, true));

    assertThat(outside.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(engine.transactions()).isEmpty();
    assertThat(blocks.get(new BlockKey(worldId, 0, 64, 0))).isEqualTo("minecraft:air");
  }

  @Test
  void forcedPlacementRemovesTheWholeBlockingModelIncludingItsDistantEntities() throws Exception {
    Deployment outside = await(engine.deploy(model("outside", true, true), anchor, Rotation.NONE, null, null, false));
    assertThat(entities).hasSize(1);

    Deployment placed = await(engine.deployForced(model("replacement", true, false), anchor, Rotation.NONE, null, null));

    assertThat(outside.state()).isEqualTo(TransactionState.COMMITTED);
    assertThat(entities).isEmpty();
    assertThat(engine.active()).containsExactly(placed);
  }

  @Test
  void internalBlockConflictOverrideDoesNotRemoveOtherDeploymentsWithoutExplicitForceCleanup() throws Exception {
    Deployment first = await(engine.deploy(model("first", true, false), anchor, Rotation.NONE, null, null, false));
    Deployment second = await(engine.deploy(model("second", true, false), anchor, Rotation.NONE, null, null, true));

    assertThatThrownBy(() -> await(engine.restoreOnly(first, null, true)))
        .hasCauseInstanceOf(DeploymentEngine.OverlapException.class);

    assertThat(engine.active()).containsExactlyInAnyOrder(first, second);
    assertThat(first.state()).isEqualTo(TransactionState.ACTIVE);
    assertThat(second.state()).isEqualTo(TransactionState.ACTIVE);
  }

  @Test
  void forcedGroupRetryRestoresLegacyUnlockedBarrelSnapshotsAfterARestart() throws Exception {
    BlockKey key = new BlockKey(worldId, 0, 64, 0);
    String originalBarrel = "minecraft:barrel[facing=north,open=false]";
    blocks.put(key, originalBarrel);
    doAnswer(call -> {
      Block source = call.getArgument(0);
      Anchor target = call.getArgument(1);
      String data = value(source);
      return new BlockRecord(source.getX() - (int) target.x(), source.getY() - (int) target.y(),
          source.getZ() - (int) target.z(), data, new byte[0],
          data.startsWith("minecraft:barrel") ? Map.of("lock", "") : Map.of(), Map.of());
    }).when(blockCodec).capture(any(), any());
    Decoration member = model("arbolmarket", true, false);
    Deployment previous = await(engine.deploy(member, anchor, Rotation.NONE, null, null, false));
    failNextBlock.set(true);
    assertThatThrownBy(() -> await(engine.restore(previous, null, true)))
        .hasCauseInstanceOf(IllegalStateException.class);
    assertThat(engine.recovery()).hasSize(1);

    engine = newEngine();
    engine.load();
    BlockSerializerRegistry realCodec = new BlockSerializerRegistry(config, mock(Logger.class));
    Barrel barrel = mock(Barrel.class, RETURNS_DEEP_STUBS);
    AtomicReference<String> lock = new AtomicReference<>();
    doAnswer(call -> { lock.set(call.getArgument(0)); return null; }).when(barrel).setLock(any());
    when(barrel.update(true, false)).thenAnswer(call -> {
      if ("".equals(lock.get())) throw new NullPointerException("Empty CUSTOM_NAME lock predicate");
      return true;
    });
    BlockState plain = mock(BlockState.class);
    when(plain.update(true, false)).thenReturn(true);
    doAnswer(call -> {
      Block target = call.getArgument(0);
      doAnswer(change -> {
        blocks.put(key, change.getArgument(0, BlockData.class).getAsString());
        return null;
      }).when(target).setBlockData(any(BlockData.class), eq(false));
      when(target.getState()).thenAnswer(ignored -> value(target).startsWith("minecraft:barrel") ? barrel : plain);
      realCodec.apply(target, call.getArgument(1), call.getArgument(2));
      return null;
    }).when(blockCodec).apply(any(), any(), any());
    DecorationRepository repository = mock(DecorationRepository.class);
    when(repository.find(member.id())).thenReturn(Optional.of(member));
    GroupService groups = new GroupService(repository, engine);
    DecorationGroup group = new DecorationGroup("halloween", "Halloween", List.of(member.id()));

    List<Deployment> placed = await(groups.deploy(group, null, true));

    assertThat(placed).hasSize(1);
    assertThat(engine.active()).containsExactly(placed.getFirst());
    assertThat(engine.recovery()).isEmpty();
    assertThat(engine.transactions()).noneMatch(entry -> entry.id().equals(previous.id()));
    await(groups.restore(group, null, true));
    assertThat(blocks.get(key)).isEqualTo(originalBarrel);
    verify(barrel, times(2)).setLock(null);
    verify(barrel, times(2)).update(true, false);
    engine = newEngine();
    engine.load();
    assertThat(engine.transactions()).isEmpty();
  }

  @Test
  void regeneratedXmasLightsEntitiesRemainInTheJournalAcrossRestartAndRestore() throws Exception {
    Deployment deployed = await(engine.deploy(model("lights", false, true), anchor, Rotation.NONE, null, null, false));
    UUID old = deployed.spawnedEntities().get(0); entities.remove(old);
    for (int i=0;i<2;i++) {
      UUID id=UUID.randomUUID(); Entity part=mock(Entity.class); PersistentDataContainer data=mock(PersistentDataContainer.class);
      when(part.getUniqueId()).thenReturn(id); when(part.getPersistentDataContainer()).thenReturn(data);
      when(part.getLocation()).thenReturn(new Location(world,128+i,64,0));
      when(part.isValid()).thenAnswer(call->entities.containsKey(id));
      when(data.has(org.bukkit.NamespacedKey.fromString("xmaslights:string"))).thenReturn(true);
      when(data.get(DecoSwapPlugin.DEPLOYMENT_ID_KEY,PersistentDataType.STRING)).thenReturn(deployed.id().toString());
      final java.util.concurrent.atomic.AtomicReference<Integer> local=new java.util.concurrent.atomic.AtomicReference<>(i==0?0:null);
      when(data.get(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY,PersistentDataType.INTEGER)).thenAnswer(call->local.get());
      doAnswer(call->{local.set(call.getArgument(2));return null;}).when(data).set(eq(DecoSwapPlugin.LOCAL_ENTITY_ID_KEY),eq(PersistentDataType.INTEGER),anyInt());
      doAnswer(call->{entities.remove(id);return null;}).when(part).remove();entities.put(id,part);
    }
    assertThat(engine.syncExternalDeployment(deployed.id(),Set.of(0))).isTrue();
    assertThat(deployed.spawnedEntities()).hasSize(2).doesNotContainValue(old);
    assertThat(deployed.spawnedEntities()).containsKey(0);
    engine=newEngine();engine.load();Deployment reloaded=engine.active().iterator().next();
    assertThat(reloaded.spawnedEntities()).isEqualTo(deployed.spawnedEntities());assertThat(engine.isPhysicallyHidden(reloaded)).isFalse();
    assertThat(await(engine.restore(reloaded,null,true)).missingEntities()).isZero();assertThat(entities).isEmpty();
  }

  private Decoration modelBlocks(String name, int... positions) {
    Decoration model = model(name, false, false);
    List<BlockRecord> records = Arrays.stream(positions).mapToObj(x ->
        new BlockRecord(x, 0, 0, "minecraft:stone", new byte[0], Map.of(), Map.of())).toList();
    return new Decoration(model.uuid(), name, name, 1, model.creatorUuid(), model.creatorName(),
        model.createdAt(), model.modifiedAt(), "1.21.4", "test", anchor, Bounds.of(records, List.of()),
        "", Set.of(), Fingerprint.decoration(records, List.of()), records, List.of());
  }

  private DeploymentEngine newEngine() {
    return new DeploymentEngine(plugin, config, language, blockCodec, entityCodec, snapshots, journal);
  }

  private Decoration model(String name, boolean withBlock, boolean withEntity) {
    List<BlockRecord> records = withBlock
        ? List.of(new BlockRecord(0, 0, 0, "minecraft:stone", new byte[0], Map.of(), Map.of())) : List.of();
    List<EntityRecord> entities = withEntity
        ? List.of(new EntityRecord(0, "minecraft:item_display", 128, 0, 0, 0, 0,
            Map.of(), Map.of(), new byte[0], List.of(), List.of(), null)) : List.of();
    return new Decoration(UUID.randomUUID(), name, name, 1, UUID.randomUUID(), "Builder",
        Instant.now(), Instant.now(), "1.21.4", "test", anchor, Bounds.of(records, entities),
        "", Set.of(), Fingerprint.decoration(records, entities), records, entities);
  }

  private Block block(int x, int y, int z) {
    Block block = mock(Block.class);
    when(block.getX()).thenReturn(x);
    when(block.getY()).thenReturn(y);
    when(block.getZ()).thenReturn(z);
    when(block.getType()).thenAnswer(call -> {
      Material type = mock(Material.class);
      boolean empty = value(block).equals("minecraft:air");
      when(type.isAir()).thenReturn(empty);
      return type;
    });
    return block;
  }

  private String value(Block block) {
    return blocks.getOrDefault(new BlockKey(worldId, block.getX(), block.getY(), block.getZ()), "minecraft:air");
  }

  private Chunk chunk(int x, int z) {
    return chunks.computeIfAbsent(x + ":" + z, ignored -> mock(Chunk.class));
  }

  private BukkitTask task(int id) {
    BukkitTask task = mock(BukkitTask.class);
    when(task.getTaskId()).thenReturn(id);
    return task;
  }

  private <T> T await(CompletableFuture<T> future) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (!future.isDone() && System.nanoTime() < deadline) {
      Runnable next = scheduled.poll(50, TimeUnit.MILLISECONDS);
      if (next != null) {
        next.run();
        if (repeatingTasks.containsValue(next)) scheduled.add(next);
      }
    }
    assertThat(future.isDone()).as("operation must always complete").isTrue();
    return future.join();
  }
}
