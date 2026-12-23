package es.mrdino.decoswap.selection;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.DecoSwapPlugin;
import es.mrdino.decoswap.command.DecoSwapCommand;
import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.deployment.DeploymentEngine;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.listener.SelectionListener;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.util.BlockKey;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import java.nio.file.Path;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class SelectionModeTest {
  @TempDir Path directory;
  private final DecoSwapPlugin plugin = mock(DecoSwapPlugin.class, RETURNS_DEEP_STUBS);
  private final PluginConfig config = mock(PluginConfig.class);
  private final LanguageService lang = mock(LanguageService.class);
  private final Player player = mock(Player.class);
  private final World world = mock(World.class);
  private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
  private final Map<Integer, Runnable> scans = new LinkedHashMap<>();
  private final UUID worldId = UUID.randomUUID();
  private final UUID displayId = UUID.randomUUID();
  private SelectionManager selections;
  private DecoSwapCommand command;
  private MockedStatic<Bukkit> bukkit;

  @BeforeEach
  void setup() {
    when(plugin.getLogger()).thenReturn(mock(Logger.class));
    when(plugin.settings()).thenReturn(config);
    when(config.maxBlocks()).thenReturn(100);
    when(config.maxEntities()).thenReturn(100);
    when(config.maxRegionVolume()).thenReturn(1000);
    when(config.blocksPerTick()).thenReturn(1);
    when(lang.component(any(), anyString())).thenReturn(Component.empty());
    when(lang.component(any(), anyString(), anyMap())).thenReturn(Component.empty());
    when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    when(player.getWorld()).thenReturn(world);
    when(player.hasPermission(anyString())).thenReturn(true);
    when(world.getUID()).thenReturn(worldId);
    when(world.getName()).thenReturn("world");
    when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0));
    Chunk chunk = mock(Chunk.class);
    when(world.getChunkAt(anyInt(), anyInt())).thenReturn(chunk);
    when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
      int x = call.getArgument(0), y = call.getArgument(1), z = call.getArgument(2);
      Block block = mock(Block.class);
      Material material = mock(Material.class);
      when(material.isAir()).thenReturn(false);
      when(block.getType()).thenReturn(material);
      when(block.getX()).thenReturn(x);
      when(block.getY()).thenReturn(y);
      when(block.getZ()).thenReturn(z);
      when(block.getLocation()).thenReturn(new Location(world, x, y, z));
      return block;
    });
    ItemDisplay display = mock(ItemDisplay.class);
    when(display.getUniqueId()).thenReturn(displayId);
    when(display.getWorld()).thenReturn(world);
    when(display.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
    when(world.getNearbyEntities(any(org.bukkit.util.BoundingBox.class))).thenReturn(List.of(display));
    when(scheduler.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong()))
        .thenAnswer(call -> {
          int id = scans.size() + 1;
          scans.put(id, call.getArgument(1));
          BukkitTask task = mock(BukkitTask.class);
          when(task.getTaskId()).thenReturn(id);
          return task;
        });
    doAnswer(call -> { scans.remove(call.getArgument(0, Integer.class)); return null; })
        .when(scheduler).cancelTask(anyInt());
    when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(call -> {
      call.getArgument(1, Runnable.class).run();
      return mock(BukkitTask.class);
    });
    bukkit = mockStatic(Bukkit.class);
    bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
    bukkit.when(() -> Bukkit.getEntity(displayId)).thenReturn(display);
    selections = new SelectionManager(plugin, lang, config);
    command = new DecoSwapCommand(plugin, lang, selections, null, null, null, null,
        null, null, null, null, null, null);
  }

  @AfterEach
  void cleanup() {
    bukkit.close();
  }

  @Test
  void changingModeImportsTheRegionAndKeepsIndividualObjects() {
    PlayerSelection selection = region();
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    UUID extraEntity = UUID.randomUUID();
    selection.toggle(extra);
    selection.toggle(extraEntity);

    run("mode object");
    finishScan();

    assertThat(selection.mode()).isEqualTo(SelectionMode.OBJECT);
    assertThat(selection.blocks()).containsExactlyInAnyOrder(extra,
        new BlockKey(worldId, 0, 64, 0), new BlockKey(worldId, 1, 64, 0));
    assertThat(selection.entities()).containsExactlyInAnyOrder(extraEntity, displayId);
    assertThat(selection.pos1()).isEqualTo(new Location(world, 0, 64, 0));
    assertThat(selection.pos2()).isEqualTo(new Location(world, 1, 64, 0));
  }

  @Test
  void shiftSwapPreservesTheRegionThroughAnchorAndObjectModes() {
    PlayerSelection selection = region();
    SelectorTool tool = mock(SelectorTool.class);
    ItemStack wand = mock(ItemStack.class);
    PlayerInventory inventory = mock(PlayerInventory.class);
    when(player.getInventory()).thenReturn(inventory);
    when(inventory.getItemInMainHand()).thenReturn(wand);
    when(tool.isSelector(wand)).thenReturn(true);
    when(player.isSneaking()).thenReturn(true);
    SelectionListener listener = new SelectionListener(plugin, config, selections, tool, null, lang);
    PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, wand, null);

    listener.swap(event);
    assertThat(event.isCancelled()).isTrue();
    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    finishScan();
    assertThat(selection.mode()).isEqualTo(SelectionMode.ANCHOR);
    listener.swap(event);

    assertThat(selection.mode()).isEqualTo(SelectionMode.OBJECT);
    assertThat(selection.blocks()).hasSize(2);
    assertThat(selection.entities()).containsExactly(displayId);
    assertThat(scans).isEmpty();
  }

  @Test
  void returningToRegionDoesNotReselectObjectsRemovedIndividually() {
    PlayerSelection selection = region();
    run("mode object");
    finishScan();
    selection.toggle(new BlockKey(worldId, 0, 64, 0));
    selection.toggle(displayId);
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    selection.toggle(extra);

    run("mode region");
    run("mode object");
    finishScan();

    assertThat(selection.blocks()).containsExactlyInAnyOrder(extra, new BlockKey(worldId, 1, 64, 0));
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.hasPendingRegion()).isFalse();
  }

  @Test
  void markingAnotherRegionAddsToThePreviousRegionAndIndividualObjects() {
    PlayerSelection selection = region();
    run("mode object");
    finishScan();
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    selection.toggle(extra);
    run("mode region");
    selection.position(1, new Location(world, 1, 64, 0));
    selection.position(2, new Location(world, 2, 64, 0));
    run("mode object");
    finishScan();

    assertThat(selection.blocks()).containsExactlyInAnyOrder(extra,
        new BlockKey(worldId, 0, 64, 0), new BlockKey(worldId, 1, 64, 0),
        new BlockKey(worldId, 2, 64, 0));
    assertThat(selection.entities()).containsExactly(displayId);
  }

  @Test
  void cancellationKeepsTheModeCornersAndEntirePreviousSelection() {
    PlayerSelection selection = region();
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    selection.toggle(extra);
    CompletableFuture<Void> change = selections.changeMode(player, SelectionMode.OBJECT);
    scans.values().iterator().next().run();
    assertThat(selection.blocks()).containsExactly(extra);

    assertThat(selections.cancelRegion(player)).isTrue();
    finishScan();

    assertThat(change).isCompletedExceptionally();
    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    assertThat(selection.blocks()).containsExactly(extra);
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.hasPendingRegion()).isTrue();
    verify(lang, never()).send(eq(player), eq("mode.changed"), anyMap());
  }

  @Test
  void blockLimitDoesNotTruncateTheRegionOrChangeTheMode() {
    PlayerSelection selection = region();
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    selection.toggle(extra);
    when(config.maxBlocks()).thenReturn(2);
    CompletableFuture<Void> change = selections.changeMode(player, SelectionMode.OBJECT);
    finishScan();

    assertThat(change).isCompletedExceptionally();
    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    assertThat(selection.blocks()).containsExactly(extra);
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.hasPendingRegion()).isTrue();
    verify(lang).send(player, "error.limit", Map.of("limit", 2));
  }

  @Test
  void entityLimitDoesNotLeaveImportedBlocksBehind() {
    PlayerSelection selection = region();
    UUID extra = UUID.randomUUID();
    selection.toggle(extra);
    when(config.maxEntities()).thenReturn(1);
    run("mode object");
    finishScan();

    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    assertThat(selection.blocks()).isEmpty();
    assertThat(selection.entities()).containsExactly(extra);
    verify(lang).send(player, "error.limit", Map.of("limit", 1));
  }

  @Test
  void scanFailureDoesNotLeaveAPartialRegionOrABusySelection() {
    PlayerSelection selection = region();
    doThrow(new IllegalStateException("chunk unavailable")).when(world).getBlockAt(1, 64, 0);
    run("mode object");
    finishScan();

    assertThat(selection.blocks()).isEmpty();
    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    assertThat(selections.isScanning(player)).isFalse();
    verify(lang).send(player, "error.operation", Map.of("reason", "chunk unavailable"));
  }

  @Test
  void failureToScheduleAScanDoesNotLeaveTheSelectionBusy() {
    PlayerSelection selection = region();
    doThrow(new IllegalStateException("scheduler stopped")).when(scheduler)
        .runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong());
    run("mode object");

    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    assertThat(selection.blocks()).isEmpty();
    assertThat(selections.isScanning(player)).isFalse();
    verify(lang).send(player, "error.operation", Map.of("reason", "scheduler stopped"));
  }

  @Test
  void anIncompleteRegionCanChangeModeWithoutLosingItsFirstCornerOrObjects() {
    PlayerSelection selection = selections.get(player);
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    selection.toggle(extra);
    run("mode region");
    selection.position(1, new Location(world, 0, 64, 0));
    run("mode object");

    assertThat(selection.blocks()).containsExactly(extra);
    assertThat(selection.pos1()).isEqualTo(new Location(world, 0, 64, 0));
    assertThat(selection.mode()).isEqualTo(SelectionMode.OBJECT);
    assertThat(scans).isEmpty();
  }

  @Test
  void anExplicitBlocksImportKeepsItsFilterWhenChangingMode() {
    PlayerSelection selection = region();
    CompletableFuture<SelectionManager.ImportResult> imported = selections.importRegion(player, "blocks");
    finishScan();
    run("mode object");

    assertThat(imported.join().blocks()).isEqualTo(2);
    assertThat(selection.blocks()).hasSize(2);
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.hasPendingRegion()).isFalse();
  }

  @Test
  void theWholeRegionImportCanBeUndoneInOneStep() {
    PlayerSelection selection = region();
    BlockKey extra = new BlockKey(worldId, 10, 64, 0);
    selection.toggle(extra);
    run("mode object");
    finishScan();

    run("undo");

    assertThat(selection.blocks()).containsExactly(extra);
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.hasPendingRegion()).isTrue();
  }

  @Test
  void saveWritesTheCombinedSelectionWithoutReselectingRemovedRegionBlocks() throws Exception {
    when(plugin.getDataFolder()).thenReturn(directory.toFile());
    when(plugin.getPluginMeta().getVersion()).thenReturn("test");
    YamlConfiguration settings = new YamlConfiguration();
    settings.set("operations.save-async", false);
    when(plugin.getConfig()).thenReturn(settings);
    DecorationRepository repository = new DecorationRepository(plugin, config);
    BlockSerializerRegistry blockCodec = mock(BlockSerializerRegistry.class);
    when(blockCodec.captureTemplate(any(), any(), anyBoolean(), anyBoolean(), anyBoolean()))
        .thenAnswer(call -> {
          Block block = call.getArgument(0);
          return new BlockRecord(block.getX(), block.getY() - 64, block.getZ(),
              "minecraft:stone", new byte[0], Map.of(), Map.of());
        });
    EntitySerializerRegistry entityCodec = mock(EntitySerializerRegistry.class);
    when(entityCodec.capture(any(), any(), anyInt(), anyMap())).thenReturn(
        new EntityRecord(0, "minecraft:item_display", .5, 0, .5, 0, 0,
            Map.of(), Map.of(), new byte[0], List.of(), List.of(), null));
    DecorationService service = new DecorationService(plugin, repository, blockCodec, entityCodec);
    command = new DecoSwapCommand(plugin, lang, selections, null, service, repository,
        mock(DeploymentEngine.class), null, null, null, null, null, null);
    bukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
    bukkit.when(Bukkit::getMinecraftVersion).thenReturn("1.21.4");
    bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
    when(player.getName()).thenReturn("Builder");
    PlayerSelection selection = region();
    run("mode object");
    finishScan();
    selection.toggle(new BlockKey(worldId, 10, 64, 0));
    selection.toggle(new BlockKey(worldId, 0, 64, 0));
    run("mode region");

    run("save combined");
    repository.load();
    Decoration saved = repository.find("combined").orElseThrow();

    assertThat(saved.blockCount()).isEqualTo(2);
    assertThat(saved.blocks()).extracting(BlockRecord::x).containsExactlyInAnyOrder(1, 10);
    assertThat(saved.entityCount()).isEqualTo(1);
    verify(lang).send(eq(player), eq("save.success"), anyMap());
    assertThat(scans).isEmpty();
  }

  @Test
  void savingOrSwitchingAgainWhileTheRegionIsScanningReportsBusy() {
    PlayerSelection selection = region();
    run("mode object");
    run("save combined");
    run("mode anchor");

    assertThat(selection.mode()).isEqualTo(SelectionMode.REGION);
    assertThat(selection.blocks()).isEmpty();
    verify(lang).send(player, "error.busy");
    verify(lang).send(player, "error.busy", Map.of());
    finishScan();
    assertThat(selection.mode()).isEqualTo(SelectionMode.OBJECT);
  }

  private PlayerSelection region() {
    PlayerSelection selection = selections.get(player);
    selection.mode(SelectionMode.REGION);
    selection.position(1, new Location(world, 0, 64, 0));
    selection.position(2, new Location(world, 1, 64, 0));
    return selection;
  }

  private void finishScan() {
    for (int tick = 0; tick < 10 && !scans.isEmpty(); tick++) scans.values().iterator().next().run();
    assertThat(scans).isEmpty();
  }

  private void run(String input) {
    command.onCommand(player, null, "ds", input.split(" "));
  }
}
