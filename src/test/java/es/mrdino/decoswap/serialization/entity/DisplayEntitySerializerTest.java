package es.mrdino.decoswap.serialization.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.Anchor;
import es.mrdino.decoswap.decoration.Decoration;
import es.mrdino.decoswap.decoration.DecorationService;
import es.mrdino.decoswap.decoration.EntityRecord;
import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.storage.DecorationRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

class DisplayEntitySerializerTest {
  @TempDir Path directory;
  private final DisplayEntitySerializer serializer = new DisplayEntitySerializer();

  @Test
  void captureTreatsAMissingItemAsAnEmptyDisplay() {
    ItemDisplay display = display();
    when(display.getItemStack()).thenReturn(null);
    Map<String, String> properties = new LinkedHashMap<>();
    Map<String, byte[]> items = new LinkedHashMap<>();

    serializer.capture(display, properties, items);

    assertThat(items).isEmpty();
    assertThat(properties).containsEntry("itemDisplay.transform", "FIXED");
  }

  @Test
  void restoringAnEmptyDisplayClearsItsPreviousItem() {
    ItemDisplay target = mock(ItemDisplay.class);

    serializer.apply(target, Map.of("itemDisplay.transform", "FIXED"), Map.of());

    verify(target).setItemStack(null);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void itemDisplaysCanBeSavedReloadedAndRestoredWithTheirMetadata(boolean hasItem) throws Exception {
    JavaPlugin plugin = mock(JavaPlugin.class, RETURNS_DEEP_STUBS);
    PluginConfig config = mock(PluginConfig.class);
    when(config.captureScoreboardTags()).thenReturn(true);
    when(plugin.getDataFolder()).thenReturn(directory.toFile());
    when(plugin.getPluginMeta().getVersion()).thenReturn("test");
    YamlConfiguration settings = new YamlConfiguration();
    settings.set("operations.save-async", false);
    when(plugin.getConfig()).thenReturn(settings);
    DecorationRepository repository = new DecorationRepository(plugin, config);
    EntitySerializerRegistry registry = new EntitySerializerRegistry(plugin, config);
    DecorationService service = new DecorationService(
        plugin, repository, mock(BlockSerializerRegistry.class), registry);
    World world = mock(World.class);
    UUID worldId = UUID.randomUUID();
    when(world.getUID()).thenReturn(worldId);
    Anchor anchor = new Anchor(worldId, "world", 10, 64, 20, 0, 0);
    ItemDisplay source = display();
    UUID entityId = UUID.randomUUID();
    when(source.getUniqueId()).thenReturn(entityId);
    when(source.getType()).thenReturn(EntityType.ITEM_DISPLAY);
    when(source.getWorld()).thenReturn(world);
    when(source.getLocation()).thenReturn(new Location(world, 12, 65, 17));
    when(source.getPassengers()).thenReturn(List.of());
    when(source.getScoreboardTags()).thenReturn(Set.of("eas-model"));
    when(source.customName()).thenReturn(Component.text("Display model"));
    ItemStack item = mock(ItemStack.class);
    byte[] itemData = {1, 2, 3};
    when(item.isEmpty()).thenReturn(!hasItem);
    when(item.serializeAsBytes()).thenReturn(itemData);
    when(source.getItemStack()).thenReturn(item);
    PersistentDataContainer pdc = mock(PersistentDataContainer.class, RETURNS_DEEP_STUBS);
    PersistentDataContainer clean = mock(PersistentDataContainer.class);
    when(source.getPersistentDataContainer()).thenReturn(pdc);
    when(pdc.getAdapterContext().newPersistentDataContainer()).thenReturn(clean);
    byte[] pdcData = {4, 5, 6};
    when(clean.serializeToBytes()).thenReturn(pdcData);
    EntitySnapshot snapshot = mock(EntitySnapshot.class);
    String snapshotText = "{id:\"minecraft:item_display\"}";
    when(snapshot.getAsString()).thenReturn(snapshotText);
    when(source.createSnapshot()).thenReturn(snapshot);
    Player player = mock(Player.class);
    when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    when(player.getName()).thenReturn("Builder");
    PlayerSelection selection = new PlayerSelection();
    selection.anchor(anchor);
    selection.add(entityId, 10);

    EntityRecord stored;
    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      bukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
      bukkit.when(() -> Bukkit.getEntity(entityId)).thenReturn(source);
      bukkit.when(Bukkit::getMinecraftVersion).thenReturn("1.21.4");

      Decoration saved = service.save(player, "display-model", selection, false).join();
      repository.load();
      Decoration reloaded = repository.find("display-model").orElseThrow();
      stored = reloaded.entities().getFirst();

      assertThat(reloaded.checksum()).isEqualTo(saved.checksum());
      assertThat(reloaded.blockCount()).isZero();
      assertThat(reloaded.entityCount()).isEqualTo(1);
    }

    assertThat(stored.type()).isEqualTo("minecraft:item_display");
    assertThat(stored.pdc()).isEqualTo(pdcData);
    assertThat(stored.scoreboardTags()).containsExactly("eas-model");
    assertThat(stored.items().get(EntitySerializerRegistry.SNAPSHOT_ITEM_KEY))
        .isEqualTo(snapshotText.getBytes(StandardCharsets.UTF_8));
    assertThat(stored.x()).isEqualTo(2);
    assertThat(stored.y()).isEqualTo(1);
    assertThat(stored.z()).isEqualTo(-3);
    verify(pdc).copyTo(clean, true);
    ItemDisplay target = mock(ItemDisplay.class);
    try (MockedStatic<ItemStack> stacks = mockStatic(ItemStack.class)) {
      stacks.when(() -> ItemStack.deserializeBytes(itemData)).thenReturn(item);

      serializer.apply(target, stored.properties(), stored.items());
    }
    if (hasItem) {
      assertThat(stored.items().get("itemDisplay.item")).isEqualTo(itemData);
      verify(target).setItemStack(item);
    } else {
      assertThat(stored.items()).doesNotContainKey("itemDisplay.item");
      verify(target).setItemStack(null);
    }
    verify(target).customName(Component.text("Display model"));
    verify(target).setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
    ArgumentCaptor<Transformation> restored = ArgumentCaptor.forClass(Transformation.class);
    verify(target).setTransformation(restored.capture());
    assertThat(restored.getValue().getTranslation()).isEqualTo(new Vector3f(1, 2, 3));
    assertThat(restored.getValue().getScale()).isEqualTo(new Vector3f(2, 3, 4));
  }

  private ItemDisplay display() {
    ItemDisplay display = mock(ItemDisplay.class);
    when(display.getVelocity()).thenReturn(new Vector());
    when(display.getTransformation()).thenReturn(new Transformation(
        new Vector3f(1, 2, 3), new Quaternionf(), new Vector3f(2, 3, 4), new Quaternionf()));
    when(display.getBillboard()).thenReturn(Display.Billboard.FIXED);
    when(display.getItemDisplayTransform()).thenReturn(ItemDisplay.ItemDisplayTransform.FIXED);
    return display;
  }
}
