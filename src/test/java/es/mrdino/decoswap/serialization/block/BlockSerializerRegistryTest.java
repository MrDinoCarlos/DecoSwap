package es.mrdino.decoswap.serialization.block;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.Anchor;
import es.mrdino.decoswap.decoration.BlockRecord;
import es.mrdino.decoswap.storage.BinaryCodec;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.structure.StructureRotation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

class BlockSerializerRegistryTest {
    private final Anchor anchor = new Anchor(UUID.randomUUID(), "world", 10, 64, 20, 0, 0);
    private final PluginConfig config = mock(PluginConfig.class);
    private final BlockSerializerRegistry registry =
            new BlockSerializerRegistry(config, mock(Logger.class));

    @ParameterizedTest
    @MethodSource("waterloggedStates")
    void captureStoresEveryPropertyEvenWhenTheParsedFormOmitsDefaults(
            String complete, String compact) throws Exception {
        Waterlogged data = data(complete);
        when(data.getAsString(true)).thenReturn(compact);
        Block source = block(data);
        when(config.capturePdc()).thenReturn(true);
        when(config.captureInventories()).thenReturn(true);

        BlockRecord captured = registry.captureTemplate(source, anchor, true, true, true);
        BinaryCodec codec = new BinaryCodec();
        BlockRecord stored = codec.decodeSnapshot(codec.encodeSnapshot(List.of(captured))).getFirst();

        assertThat(captured.blockData()).isEqualTo(complete);
        assertThat(stored).isEqualTo(captured);
        assertThat(stored.x()).isEqualTo(2);
        assertThat(stored.y()).isEqualTo(1);
        assertThat(stored.z()).isEqualTo(-3);
    }

    @ParameterizedTest
    @MethodSource("waterloggedStates")
    void restoringASnapshotReplacesTheTargetsWaterloggedState(
            String complete, String compact) throws Exception {
        Waterlogged original = data(complete);
        // Live block data includes all properties; the saved state must also survive binary storage.
        when(original.getAsString(true)).thenReturn(complete);
        BlockRecord captured = registry.capture(block(original), anchor);
        BinaryCodec codec = new BinaryCodec();
        BlockRecord stored = codec.decodeSnapshot(codec.encodeSnapshot(List.of(captured))).getFirst();
        Waterlogged previous = data(complete.replace(
                "waterlogged=" + original.isWaterlogged(),
                "waterlogged=" + !original.isWaterlogged()));
        AtomicReference<BlockData> current = new AtomicReference<>(previous);
        Block target = target(current);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createBlockData(stored.blockData())).thenReturn(original);

            registry.apply(target, stored, StructureRotation.NONE);
        }

        assertThat(current.get().getAsString()).isEqualTo(complete);
        assertThat(((Waterlogged) current.get()).isWaterlogged()).isEqualTo(original.isWaterlogged());
    }

    @ParameterizedTest
    @EnumSource(StructureRotation.class)
    void applyingSavedDataKeepsWaterloggingAcrossRotations(StructureRotation rotation)
            throws Exception {
        String complete = "minecraft:oak_sign[rotation=0,waterlogged=true]";
        Waterlogged saved = data(complete);
        AtomicReference<BlockData> current = new AtomicReference<>(data(
                "minecraft:oak_sign[rotation=0,waterlogged=false]"));
        Block target = target(current);
        BlockRecord record = new BlockRecord(2, 1, -3, complete, null, Map.of(), Map.of());

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createBlockData(complete)).thenReturn(saved);

            registry.apply(target, record, rotation);
        }

        verify(saved).rotate(rotation);
        assertThat(((Waterlogged) current.get()).isWaterlogged()).isTrue();
        assertThat(current.get().getAsString()).isEqualTo(complete);
    }

    private Block block(BlockData data) {
        Block block = mock(Block.class);
        when(block.getX()).thenReturn(12);
        when(block.getY()).thenReturn(65);
        when(block.getZ()).thenReturn(17);
        when(block.getBlockData()).thenReturn(data);
        BlockState state = mock(BlockState.class);
        when(state.getBlockData()).thenReturn(data);
        when(block.getState()).thenReturn(state);
        return block;
    }

    private Block target(AtomicReference<BlockData> current) {
        Block block = mock(Block.class);
        doAnswer(invocation -> {
            current.set(invocation.getArgument(0));
            return null;
        }).when(block).setBlockData(any(BlockData.class), eq(false));
        when(block.getState()).thenAnswer(invocation -> {
            AtomicReference<BlockData> snapshot = new AtomicReference<>(current.get());
            BlockState state = mock(BlockState.class);
            when(state.getBlockData()).thenAnswer(call -> snapshot.get());
            doAnswer(call -> {
                snapshot.set(call.getArgument(0));
                return null;
            }).when(state).setBlockData(any(BlockData.class));
            when(state.update(true, false)).thenAnswer(call -> {
                current.set(snapshot.get());
                return true;
            });
            return state;
        });
        return block;
    }

    private static Waterlogged data(String complete) {
        Waterlogged data = mock(Waterlogged.class);
        when(data.getAsString()).thenReturn(complete);
        when(data.isWaterlogged()).thenReturn(complete.contains("waterlogged=true"));
        return data;
    }

    private static Stream<Arguments> waterloggedStates() {
        return Stream.of(
                Arguments.of("minecraft:oak_fence[east=false,north=false,south=false,waterlogged=true,west=false]",
                        "minecraft:oak_fence[east=false,north=false,south=false,waterlogged=true,west=false]"),
                Arguments.of("minecraft:oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]",
                        "minecraft:oak_fence"),
                Arguments.of("minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=true]",
                        "minecraft:oak_stairs[waterlogged=true]"),
                Arguments.of("minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]",
                        "minecraft:oak_stairs"),
                Arguments.of("minecraft:oak_slab[type=bottom,waterlogged=true]",
                        "minecraft:oak_slab[waterlogged=true]"),
                Arguments.of("minecraft:oak_slab[type=bottom,waterlogged=false]", "minecraft:oak_slab"),
                Arguments.of("minecraft:ladder[facing=north,waterlogged=true]",
                        "minecraft:ladder[waterlogged=true]"),
                Arguments.of("minecraft:ladder[facing=north,waterlogged=false]", "minecraft:ladder"),
                Arguments.of("minecraft:brain_coral[waterlogged=true]", "minecraft:brain_coral"),
                Arguments.of("minecraft:brain_coral[waterlogged=false]", "minecraft:brain_coral[waterlogged=false]"));
    }
}
