package es.mrdino.decoswap.serialization.block;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.Anchor;
import es.mrdino.decoswap.decoration.BlockRecord;
import es.mrdino.decoswap.storage.BinaryCodec;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class ContainerLockSerializationTest {
  private final BlockSerializerRegistry registry =
      new BlockSerializerRegistry(mock(PluginConfig.class), mock(Logger.class));
  private final Anchor anchor = new Anchor(UUID.randomUUID(), "world", 0, 64, 0, 0, 0);

  @Test
  void anExistingUnlockedBarrelSnapshotCanBeRestoredOnPaper1214() throws Exception {
    Container state = container(Barrel.class);
    BlockRecord original = new BlockRecord(0, 0, 0, "minecraft:barrel", new byte[0],
        Map.of("lock", ""), Map.of());
    BinaryCodec codec = new BinaryCodec();
    BlockRecord saved = codec.decodeSnapshot(codec.encodeSnapshot(List.of(original))).getFirst();

    apply(state, saved);

    verify(state).update(true, false);
    verify(state).setLock(null);
  }

  @ParameterizedTest
  @MethodSource("containerTypes")
  void unlockedContainersSurviveCaptureSnapshotAndRestore(Class<? extends Container> type)
      throws Exception {
    Container state = container(type);
    BlockRecord captured = registry.capture(block(state), anchor);
    BinaryCodec codec = new BinaryCodec();
    BlockRecord saved = codec.decodeSnapshot(codec.encodeSnapshot(List.of(captured))).getFirst();

    apply(state, saved);

    assertThat(saved.properties().get("lock")).isEmpty();
    verify(state).setLock(null);
    verify(state).update(true, false);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"Halloween key", "   ", "§6Halloween"})
  void legacyAndNamedLocksKeepTheirMeaning(String lock) throws Exception {
    Container state = container(Barrel.class);
    BlockRecord saved = new BlockRecord(0, 0, 0, "minecraft:barrel", new byte[0],
        lock == null ? Map.of() : Map.of("lock", lock), Map.of());

    apply(state, saved);

    String expected = lock == null || lock.isEmpty() ? null : lock;
    verify(state).setLock(expected);
    verify(state).update(true, false);
  }

  private void apply(Container state, BlockRecord saved) throws Exception {
    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      bukkit.when(() -> Bukkit.createBlockData(saved.blockData())).thenReturn(mock(BlockData.class));
      registry.apply(block(state), saved, StructureRotation.NONE);
    }
  }

  private Block block(Container state) {
    Block block = mock(Block.class);
    when(block.getState()).thenReturn(state);
    when(block.getY()).thenReturn(64);
    BlockData data = mock(BlockData.class);
    when(data.getAsString()).thenReturn("minecraft:barrel");
    when(block.getBlockData()).thenReturn(data);
    return block;
  }

  private Container container(Class<? extends Container> type) throws java.io.IOException {
    Container state = mock(type, RETURNS_DEEP_STUBS);
    when(state.getInventory().getContents()).thenReturn(new ItemStack[0]);
    when(state.getPersistentDataContainer().serializeToBytes()).thenReturn(new byte[0]);
    when(state.getLock()).thenReturn("");
    doReturn(null).when(state).customName();
    AtomicReference<String> key = new AtomicReference<>();
    doAnswer(call -> { key.set(call.getArgument(0)); return null; }).when(state).setLock(any());
    when(state.update(true, false)).thenAnswer(call -> {
      if (key.get() != null) {
        // Paper 1.21.4-232, commit 12d8fe0: setLock("") builds a CUSTOM_NAME
        // predicate with a null value; its codec rejects null values on update.
        // Model that external constraint rather than accepting every setter call.
        Map<String, String> components = Collections.singletonMap(
            "minecraft:custom_name", key.get().isEmpty() ? null : key.get());
        components.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
      }
      return true;
    });
    return state;
  }

  private static Stream<Class<? extends Container>> containerTypes() {
    return Stream.of(Barrel.class, Chest.class, ShulkerBox.class, Hopper.class, Furnace.class,
        BlastFurnace.class, Smoker.class, BrewingStand.class, Dispenser.class, Dropper.class,
        Crafter.class);
  }
}
