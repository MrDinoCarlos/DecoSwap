package es.mrdino.decoswap.decoration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class DecorationServiceLightingTest {
  private final JavaPlugin plugin = mock(JavaPlugin.class, RETURNS_DEEP_STUBS);
  private final World world = mock(World.class);
  private final Player player = mock(Player.class);
  private final UUID worldId = UUID.randomUUID();
  private final Anchor anchor = new Anchor(worldId, "world", 0, 64, 0, 0, 0);
  private final Decoration saved = mock(Decoration.class);
  private final EntitySerializerRegistry serializer = mock(EntitySerializerRegistry.class);
  private final DecorationService service =
      new DecorationService(plugin, null, mock(BlockSerializerRegistry.class), serializer);
  private final PlayerSelection selection = new PlayerSelection();
  private MockedStatic<Bukkit> bukkit;

  @BeforeEach
  void setup() {
    bukkit = mockStatic(Bukkit.class);
    bukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
    bukkit.when(Bukkit::getMinecraftVersion).thenReturn("1.21.4");
    when(world.getUID()).thenReturn(worldId);
    when(saved.homeAnchor()).thenReturn(anchor);
    when(saved.uuid()).thenReturn(UUID.randomUUID());
    when(saved.id()).thenReturn("stage");
    when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    when(player.getName()).thenReturn("Builder");
    when(plugin.getPluginMeta().getVersion()).thenReturn("test");
    selection.anchor(anchor);
  }

  @AfterEach
  void cleanup() {
    bukkit.close();
  }

  @Test
  void selectedLightEffectsDoNotAppearAsAdditionalChanges() throws Exception {
    select("trpserveredition:beam_display");
    select("strobelights:offscreen_light_proxy");

    DecorationChanges changes = service.detectChanges(player, saved, selection);

    assertThat(changes.isEmpty()).isTrue();
    assertThat(changes.additionalEntities()).isZero();
    verifyNoInteractions(serializer);
  }

  @Test
  void normalAdditionalEntitiesAreStillReportedAlongsideEffects() throws Exception {
    select("trpserveredition:beam_display");
    ItemDisplay decoration = select(null);

    DecorationChanges changes = service.detectChanges(player, saved, selection);

    assertThat(changes.changedEntities()).containsExactly(decoration.getUniqueId());
    assertThat(changes.additionalEntities()).isOne();
  }

  @Test
  void updatingASelectionDoesNotAdoptEffects() {
    select("trpserveredition:beam_display");
    ItemDisplay decoration = select(null);

    PlayerSelection resolved = service.resolveExistingSelection(saved, selection);

    assertThat(resolved.entities()).containsExactly(decoration.getUniqueId());
  }

  @Test
  void captureKeepsNormalEntitiesAndTheirLocalIdsWhileIgnoringStaleEffects() throws Exception {
    select("trpserveredition:beam_display");
    ItemDisplay decoration = select(null);
    select("strobelights:strobe_marker");
    EntityRecord record = new EntityRecord(0, "minecraft:item_display", 0, 0, 0, 0, 0,
        Map.of(), Map.of(), new byte[0], List.of(), List.of(), null);
    Map<UUID, Integer> localIds = Map.of(decoration.getUniqueId(), 0);
    when(serializer.capture(decoration, anchor, 0, localIds)).thenReturn(record);

    Decoration captured = service.capture(player, "stage", selection, null);

    assertThat(captured.entities()).containsExactly(record);
    verify(serializer).capture(decoration, anchor, 0, localIds);
    verifyNoMoreInteractions(serializer);
  }

  @Test
  void packingAStaleSelectionLeavesLightEffectsAlive() {
    ItemDisplay beam = select("trpserveredition:beam_display");
    ItemDisplay strobe = select("strobelights:strobe_marker");
    ItemDisplay decoration = select(null);

    service.removeSelected(player, selection);

    verify(beam, never()).remove();
    verify(strobe, never()).remove();
    verify(decoration).remove();
  }

  @Test
  void packingSavedSelectionIdsAlsoLeavesLightEffectsAlive() {
    ItemDisplay beam = select("trpserveredition:beam_display");
    ItemDisplay decoration = select(null);

    service.removeSelected(Set.of(), selection.entities());

    verify(beam, never()).remove();
    verify(decoration).remove();
  }

  @ParameterizedTest
  @ValueSource(strings = {"trpserveredition:beam_display", "strobelights:strobe_marker", "xmaslights:rgb_carrier"})
  void nearbyLightingCannotReplaceAMissingSavedDisplay(String marker) throws Exception {
    try (MockedStatic<NamespacedKey> keys = withoutServerRegistry()) {
      EntityRecord expected = savedDisplay();
      ItemDisplay beam = select(marker);
      when(saved.entities()).thenReturn(List.of(expected));
      when(world.getNearbyEntities(any(Location.class), eq(4.0), eq(4.0), eq(4.0)))
          .thenReturn(List.of(beam));

      DecorationChanges changes = service.detectChanges(player, saved, new PlayerSelection());
      PlayerSelection resolved = service.resolveExistingSelection(saved, new PlayerSelection());

      assertThat(changes.missingEntities()).isOne();
      assertThat(changes.changedEntities()).isEmpty();
      assertThat(resolved.entities()).isEmpty();
      verifyNoInteractions(serializer);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"trpserveredition:beam_display", "strobelights:strobe_marker", "xmaslights:rgb_carrier"})
  void nearbyLightingIsIgnoredEvenWhenCloserThanTheSavedDisplay(String marker) throws Exception {
    try (MockedStatic<NamespacedKey> keys = withoutServerRegistry()) {
      EntityRecord expected = savedDisplay();
      ItemDisplay beam = select(marker);
      ItemDisplay decoration = select(null);
      when(decoration.getLocation()).thenReturn(new Location(world, .1, 64, 0));
      when(saved.entities()).thenReturn(List.of(expected));
      when(world.getNearbyEntities(any(Location.class), eq(4.0), eq(4.0), eq(4.0)))
          .thenReturn(List.of(beam, decoration));
      when(serializer.capture(eq(decoration), eq(anchor), eq(0), anyMap())).thenReturn(expected);

      DecorationChanges changes = service.detectChanges(player, saved, new PlayerSelection());
      PlayerSelection resolved = service.resolveExistingSelection(saved, new PlayerSelection());

      assertThat(changes.isEmpty()).isTrue();
      assertThat(resolved.entities()).containsExactly(decoration.getUniqueId());
      verify(serializer).capture(eq(decoration), eq(anchor), eq(0), anyMap());
      verifyNoMoreInteractions(serializer);
    }
  }

  @Test
  void realSavedDisplayChangesAreStillReportedWhenLightingIsPresent() throws Exception {
    try (MockedStatic<NamespacedKey> keys = withoutServerRegistry()) {
      EntityRecord expected = savedDisplay();
      EntityRecord changed = new EntityRecord(0, expected.type(), 0, 0, 0, 0, 0,
          Map.of("display.scale.x", "2.0"), Map.of(), new byte[0], List.of(), List.of(), null);
      ItemDisplay beam = select("trpserveredition:beam_display");
      ItemDisplay decoration = select(null);
      when(saved.entities()).thenReturn(List.of(expected));
      when(world.getNearbyEntities(any(Location.class), eq(4.0), eq(4.0), eq(4.0)))
          .thenReturn(List.of(beam, decoration));
      when(serializer.capture(eq(decoration), eq(anchor), eq(0), anyMap())).thenReturn(changed);

      DecorationChanges changes = service.detectChanges(player, saved, new PlayerSelection());

      assertThat(changes.changedEntities()).containsExactly(decoration.getUniqueId());
      assertThat(changes.missingEntities()).isZero();
    }
  }

  private static EntityRecord savedDisplay() {
    return new EntityRecord(0, "minecraft:item_display", 0, 0, 0, 0, 0,
        Map.of(), Map.of(), new byte[0], List.of(), List.of(), null);
  }

  private static MockedStatic<NamespacedKey> withoutServerRegistry() {
    // All candidates here are ItemDisplays. Bypass only their type lookup to test
    // matching without initializing Paper's global registries outside a server.
    MockedStatic<NamespacedKey> keys = mockStatic(NamespacedKey.class, CALLS_REAL_METHODS);
    keys.when(() -> NamespacedKey.fromString("minecraft:item_display")).thenReturn(null);
    return keys;
  }

  private ItemDisplay select(String marker) {
    ItemDisplay entity = mock(ItemDisplay.class);
    UUID id = UUID.randomUUID();
    when(entity.getUniqueId()).thenReturn(id);
    when(entity.getType()).thenReturn(EntityType.ITEM_DISPLAY);
    when(entity.getWorld()).thenReturn(world);
    when(entity.getLocation()).thenReturn(new Location(world, 0, 64, 0));
    PersistentDataContainer data = mock(PersistentDataContainer.class);
    when(entity.getPersistentDataContainer()).thenReturn(data);
    if (marker != null) when(data.has(NamespacedKey.fromString(marker))).thenReturn(true);
    bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(entity);
    selection.add(id, Integer.MAX_VALUE);
    return entity;
  }
}
