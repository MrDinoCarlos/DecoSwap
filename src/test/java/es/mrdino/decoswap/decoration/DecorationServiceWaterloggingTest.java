package es.mrdino.decoswap.decoration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.serialization.block.BlockSerializerRegistry;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.storage.BinaryCodec;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.util.BlockKey;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class DecorationServiceWaterloggingTest {
    @ParameterizedTest
    @CsvSource({"OAK_FENCE,true", "OAK_FENCE,false", "OAK_STAIRS,true", "OAK_STAIRS,false"})
    void saveAndUpdateRetainWaterloggingAndDetectWaterOnlyChanges(Material material, boolean wet)
            throws Exception {
        UUID worldId = UUID.randomUUID();
        Anchor anchor = new Anchor(worldId, "world", 10, 64, 20, 0, 0);
        BlockKey key = new BlockKey(worldId, 12, 65, 17);
        World world = mock(World.class);
        when(world.getUID()).thenReturn(worldId);
        Block block = mock(Block.class);
        when(world.getBlockAt(12, 65, 17)).thenReturn(block);
        when(block.getType()).thenReturn(material);
        when(block.getX()).thenReturn(12);
        when(block.getY()).thenReturn(65);
        when(block.getZ()).thenReturn(17);
        when(block.getState()).thenReturn(mock(BlockState.class));
        AtomicReference<Waterlogged> current = new AtomicReference<>(data(material, wet, true));
        when(block.getBlockData()).thenAnswer(invocation -> current.get());
        PlayerSelection selection = new PlayerSelection();
        selection.anchor(anchor);
        selection.add(key, 10);
        JavaPlugin plugin = mock(JavaPlugin.class, RETURNS_DEEP_STUBS);
        when(plugin.getPluginMeta().getVersion()).thenReturn("test");
        when(plugin.getConfig().getBoolean("operations.save-async", true)).thenReturn(false);
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Builder");
        DecorationRepository repository = mock(DecorationRepository.class);
        when(repository.find("water-test")).thenReturn(Optional.empty());
        BlockSerializerRegistry blocks =
                new BlockSerializerRegistry(mock(PluginConfig.class), mock(Logger.class));
        DecorationService service = new DecorationService(
                plugin, repository, blocks, mock(EntitySerializerRegistry.class));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
            bukkit.when(Bukkit::getMinecraftVersion).thenReturn("1.21.4");

            Decoration saved = service.save(player, "water-test", selection, false).join();
            BinaryCodec codec = new BinaryCodec();
            Decoration stored = codec.decodeDecoration(codec.encodeDecoration(saved));
            assertThat(stored.blocks().getFirst().blockData()).contains("waterlogged=" + wet);
            verify(repository).save(saved, false);

            // Reading the same state back from the world must not report a change in defaults.
            current.set(data(material, wet, false));
            assertThat(service.detectChanges(player, stored, selection).isEmpty()).isTrue();

            current.set(data(material, !wet, false));
            assertThat(service.detectChanges(player, stored, selection).changedBlocks()).containsExactly(key);
            when(repository.find("water-test")).thenReturn(Optional.of(stored));
            Decoration updated = service.save(player, "water-test", selection, true).join();

            assertThat(updated.blocks().getFirst().blockData()).contains("waterlogged=" + !wet);
            assertThat(service.detectChanges(player, updated, selection).isEmpty()).isTrue();
            assertThat(updated.checksum()).isNotEqualTo(stored.checksum());
            verify(repository).save(updated, true);
        }
    }

    private static Waterlogged data(Material material, boolean wet, boolean compact) {
        String type = "minecraft:" + material.name().toLowerCase(java.util.Locale.ROOT);
        String properties = material == Material.OAK_FENCE
                ? "east=false,north=false,south=false,waterlogged=" + wet + ",west=false"
                : "facing=north,half=bottom,shape=straight,waterlogged=" + wet;
        String complete = type + "[" + properties + "]";
        Waterlogged data = mock(Waterlogged.class);
        when(data.getAsString()).thenReturn(complete);
        when(data.getAsString(true)).thenReturn(
                compact ? wet ? type + "[waterlogged=true]" : type : complete);
        when(data.isWaterlogged()).thenReturn(wet);
        return data;
    }
}
