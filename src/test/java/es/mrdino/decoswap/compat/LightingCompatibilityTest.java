package es.mrdino.decoswap.compat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.deployment.DeploymentEngine;
import es.mrdino.decoswap.selection.SelectionManager;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.storage.DecorationRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class LightingCompatibilityTest {
  @ParameterizedTest
  @ValueSource(strings = {
      "trpserveredition:beam_display",
      "xmaslights:rgb_carrier",
      "strobelights:strobe_marker",
      "strobelights:offscreen_light_proxy",
      "strobelights:camera_flash_marker",
      "strobelights:throwable_flash_light",
      "strobelights:discovery_light_proxy",
      "strobelights:strobe_display"
  })
  void selectionSkipsLightingEffectsEvenWhenNonPersistentCaptureIsEnabled(String marker) {
    ItemDisplay effect = mock(ItemDisplay.class);
    PersistentDataContainer data = mock(PersistentDataContainer.class);
    when(effect.getPersistentDataContainer()).thenReturn(data);
    when(data.has(NamespacedKey.fromString(marker))).thenReturn(true);
    PluginConfig config = mock(PluginConfig.class);
    when(config.captureNonPersistent()).thenReturn(true);
    SelectionManager selections = new SelectionManager(null, null, config);

    boolean selectable = selections.isSelectableEntity(effect);

    assertThat(selectable).isFalse();
  }

  @Test
  void ordinaryNonPersistentDisplaysRemainSelectable() {
    ItemDisplay decoration = mock(ItemDisplay.class);
    when(decoration.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
    SelectionManager selections = new SelectionManager(null, null, mock(PluginConfig.class));

    assertThat(selections.isSelectableEntity(decoration)).isTrue();
  }

  @Test
  void editorHandlesAndUnrelatedPluginDataRemainSelectable() {
    for (String marker : List.of("strobelights:editor_handle", "other:beam_display")) {
      ItemDisplay entity = effect(marker);
      SelectionManager selections = new SelectionManager(null, null, mock(PluginConfig.class));

      assertThat(selections.isSelectableEntity(entity)).as(marker).isTrue();
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"trpserveredition:beam_display", "strobelights:strobe_marker"})
  void lightingTeleportsDoNotScheduleDecorationScans(String marker) {
    JavaPlugin plugin = mock(JavaPlugin.class);
    Server server = mock(Server.class);
    BukkitScheduler scheduler = mock(BukkitScheduler.class);
    when(plugin.getServer()).thenReturn(server);
    when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
    when(server.getScheduler()).thenReturn(scheduler);
    DecorationRepository decorations = mock(DecorationRepository.class);
    DeploymentEngine deployments = mock(DeploymentEngine.class);
    ChangeMonitor monitor =
        new ChangeMonitor(plugin, null, decorations, null, deployments, null);
    ArgumentCaptor<Runnable> flush = ArgumentCaptor.forClass(Runnable.class);
    verify(scheduler).runTaskTimer(eq(plugin), flush.capture(), eq(10L), eq(10L));
    ItemDisplay entity = effect(marker);
    when(entity.getLocation()).thenReturn(new Location(mock(World.class), 0, 64, 0));

    monitor.entityTeleport(
        new EntityTeleportEvent(entity, entity.getLocation(), entity.getLocation().add(1, 0, 0)));
    flush.getValue().run();

    verifyNoInteractions(decorations, deployments);
  }

  @Test
  void ordinaryEntityTeleportsStillCheckNearbyDecorations() {
    JavaPlugin plugin = mock(JavaPlugin.class);
    Server server = mock(Server.class);
    when(plugin.getServer()).thenReturn(server);
    when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
    when(server.getScheduler()).thenReturn(mock(BukkitScheduler.class));
    DecorationRepository decorations = mock(DecorationRepository.class);
    DeploymentEngine deployments = mock(DeploymentEngine.class);
    Decoration saved = mock(Decoration.class);
    World world = mock(World.class);
    UUID worldId = UUID.randomUUID();
    when(world.getUID()).thenReturn(worldId);
    when(saved.uuid()).thenReturn(UUID.randomUUID());
    when(saved.homeAnchor()).thenReturn(new Anchor(worldId, "world", 0, 64, 0, 0, 0));
    when(saved.blocks()).thenReturn(List.of(
        new BlockRecord(0, 0, 0, "minecraft:stone", new byte[0], Map.of(), Map.of())));
    when(decorations.all()).thenReturn(List.of(saved));
    when(deployments.isVisibleAtHome(saved)).thenReturn(true);
    ChangeMonitor monitor =
        new ChangeMonitor(plugin, null, decorations, null, deployments, null);
    ItemDisplay entity = effect(null);
    Location source = new Location(world, 0, 64, 0);
    when(entity.getLocation()).thenReturn(source);

    monitor.entityTeleport(new EntityTeleportEvent(entity, source, source.clone().add(1, 0, 0)));

    verify(decorations).all();
    verify(deployments).isBusy(saved.uuid());
  }

  @Test
  void serializerRejectsAnEffectFromAnOldSelection() {
    EntitySerializerRegistry serializer =
        new EntitySerializerRegistry(mock(JavaPlugin.class), mock(PluginConfig.class));

    assertThatThrownBy(() -> serializer.capture(effect("trpserveredition:beam_display"),
        new Anchor(UUID.randomUUID(), "world", 0, 64, 0, 0, 0), 0, Map.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static ItemDisplay effect(String marker) {
    ItemDisplay entity = mock(ItemDisplay.class);
    PersistentDataContainer data = mock(PersistentDataContainer.class);
    when(entity.getPersistentDataContainer()).thenReturn(data);
    if (marker != null) when(data.has(NamespacedKey.fromString(marker))).thenReturn(true);
    return entity;
  }
}
