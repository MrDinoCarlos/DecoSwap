package es.mrdino.decoswap;

import static org.assertj.core.api.Assertions.*;

import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.deployment.*;
import es.mrdino.decoswap.group.DecorationGroup;
import es.mrdino.decoswap.language.LocaleResolver;
import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.serialization.entity.EntitySerializerRegistry;
import es.mrdino.decoswap.storage.BinaryCodec;
import es.mrdino.decoswap.util.*;
import es.mrdino.decoswap.visual.BlockOutlineMesher;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.bukkit.Location;

class CoreLogicTest {
  @Test
  void rotationsCoverAllQuarterTurns() {
    assertThat(Rotation.NONE.rotate(2, 3)).containsExactly(2, 3);
    assertThat(Rotation.CLOCKWISE_90.rotate(2, 3)).containsExactly(-3, 2);
    assertThat(Rotation.CLOCKWISE_180.rotate(2, 3)).containsExactly(-2, -3);
    assertThat(Rotation.COUNTERCLOCKWISE_90.rotate(2, 3)).containsExactly(3, -2);
  }

  @Test
  void anchorTransformsRelativeCoordinates() {
    Anchor a = new Anchor(UUID.randomUUID(), "world", 10, 20, 30, 0, 0);
    assertThat(a.transformRelative(2, 3, 4, Rotation.CLOCKWISE_90, a)).containsExactly(6, 23, 32);
  }

  @Test
  void namesAreNormalizedAndTraversalRejected() {
    assertThat(Names.normalize(" Árbol de Navidad ")).isEqualTo("arbol_de_navidad");
    assertThat(Names.normalize("../secrets")).isEmpty();
    assertThat(Names.normalize("CON")).isEmpty();
  }

  @Test
  void groupMembershipIsOrderedAndUnique() {
    DecorationGroup g = new DecorationGroup("winter", "Winter", List.of());
    assertThat(g.add("tree")).isTrue();
    assertThat(g.add("tree")).isFalse();
    assertThat(g.add("lights")).isTrue();
    assertThat(g.members()).containsExactly("tree", "lights");
  }

  @Test
  void groupIconTextureAcceptsOnlyMojangTextureReferences() {
    DecorationGroup g = new DecorationGroup("winter", "Winter", List.of());
    String url = "https://textures.minecraft.net/texture/0123456789abcdef0123456789abcdef";
    g.iconTexture(TextureReference.hash(url).orElseThrow());
    assertThat(g.iconTexture()).isEqualTo("0123456789abcdef0123456789abcdef");
    assertThat(TextureReference.hash(url.replace("https://", "http://")))
        .contains("0123456789abcdef0123456789abcdef");
    assertThat(TextureReference.hash("https://example.com/texture/abc")).isEmpty();
  }

  @Test
  void binaryStorageRoundTrips() throws Exception {
    Decoration source = sample(1);
    BinaryCodec codec = new BinaryCodec();
    Decoration read = codec.decodeDecoration(codec.encodeDecoration(source));
    assertThat(read.id()).isEqualTo(source.id());
    assertThat(read.blocks()).hasSize(1);
    assertThat(read.entities()).hasSize(1);
    assertThat(read.checksum()).isEqualTo(source.checksum());
    assertThat(read.blocks().getFirst().properties()).containsEntry("sign.front.0", "hello");
  }

  @Test
  void futureSchemaIsRejected() throws Exception {
    BinaryCodec codec = new BinaryCodec();
    byte[] bytes = codec.encodeDecoration(sample(BinaryCodec.SCHEMA_VERSION + 1));
    assertThatThrownBy(() -> codec.decodeDecoration(bytes))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("schema");
  }

  @Test
  void legacySchemaMigratesToCurrent() throws Exception {
    Decoration legacy = sample(0);
    Decoration migrated = new es.mrdino.decoswap.storage.DecorationMigrator().migrate(legacy);
    assertThat(migrated.schemaVersion()).isEqualTo(BinaryCodec.SCHEMA_VERSION);
    assertThat(migrated.checksum()).isEqualTo(legacy.checksum());
  }

  @Test
  void conflictDetectionFindsOnlyChangedAndMissingValues() {
    Map<String, String> expected = Map.of("a", "stone", "b", "dirt");
    assertThat(ConflictDetector.find(expected, Map.of("a", "stone", "b", "grass")))
        .containsExactly("b");
    assertThat(ConflictDetector.find(expected, Map.of("a", "stone"))).containsExactly("b");
  }

  @Test
  void transactionStatesContainRecoveryLifecycle() {
    assertThat(TransactionState.values())
        .containsExactly(
            TransactionState.PREPARED,
            TransactionState.APPLYING,
            TransactionState.ACTIVE,
            TransactionState.RESTORING,
            TransactionState.COMMITTED,
            TransactionState.FAILED,
            TransactionState.RECOVERY_REQUIRED);
  }

  @Test
  void localeResolutionUsesSpanishAndFallback() {
    Set<String> available = Set.of("en_US", "es_ES");
    assertThat(LocaleResolver.resolve(null, "es_MX", true, "en_US", "en_US", available))
        .isEqualTo("es_ES");
    assertThat(LocaleResolver.resolve(null, "de_DE", true, "missing", "en_US", available))
        .isEqualTo("en_US");
    assertThat(LocaleResolver.resolve("es_ES", "en_US", true, "en_US", "en_US", available))
        .isEqualTo("es_ES");
  }

  @Test
  void fingerprintsAreStableAndSensitiveToContent() {
    BlockRecord a = new BlockRecord(0, 0, 0, "minecraft:stone", new byte[0], Map.of(), Map.of());
    BlockRecord b = new BlockRecord(0, 0, 0, "minecraft:dirt", new byte[0], Map.of(), Map.of());
    assertThat(Fingerprint.decoration(List.of(a), List.of()))
        .isEqualTo(Fingerprint.decoration(List.of(a), List.of()));
    assertThat(Fingerprint.decoration(List.of(a), List.of()))
        .isNotEqualTo(Fingerprint.decoration(List.of(b), List.of()));
  }

  @Test
  void exactEntitySnapshotDoesNotCreateFalseChangeReports() {
    EntityRecord first =
        new EntityRecord(
            0,
            "minecraft:item_display",
            0,
            0,
            0,
            0,
            0,
            Map.of("display.viewRange", "1.0"),
            Map.of(EntitySerializerRegistry.SNAPSHOT_ITEM_KEY, new byte[] {1}),
            new byte[0],
            List.of(),
            List.of(),
            null);
    EntityRecord second =
        new EntityRecord(
            0,
            "minecraft:item_display",
            0,
            0,
            0,
            0,
            0,
            Map.of("display.viewRange", "1.0"),
            Map.of(EntitySerializerRegistry.SNAPSHOT_ITEM_KEY, new byte[] {2}),
            new byte[0],
            List.of(),
            List.of(),
            null);

    assertThat(Fingerprint.entity(first)).isEqualTo(Fingerprint.entity(second));
  }

  @Test
  void clearingSelectionAlsoClearsRegionAndAnchorState() {
    PlayerSelection selection = new PlayerSelection();
    selection.position(1, new Location(null, 1, 2, 3));
    selection.position(2, new Location(null, 4, 5, 6));
    selection.anchor(new Anchor(UUID.randomUUID(), "world", 1, 2, 3, 0, 0));

    selection.clear();

    assertThat(selection.blocks()).isEmpty();
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.pos1()).isNull();
    assertThat(selection.pos2()).isNull();
    assertThat(selection.anchor()).isNull();
  }

  @Test
  void deselectCannotRestoreStaleObjectsThroughUndo() {
    PlayerSelection selection = new PlayerSelection();
    selection.mode(es.mrdino.decoswap.selection.SelectionMode.REGION);
    selection.toggle(new BlockKey(UUID.randomUUID(), 1, 2, 3));
    selection.toggle(UUID.randomUUID());
    selection.position(1, new Location(null, 1, 2, 3));
    selection.anchor(new Anchor(UUID.randomUUID(), "world", 1, 2, 3, 0, 0));

    selection.deselect();

    assertThat(selection.blocks()).isEmpty();
    assertThat(selection.entities()).isEmpty();
    assertThat(selection.pos1()).isNull();
    assertThat(selection.anchor()).isNull();
    assertThat(selection.mode()).isEqualTo(es.mrdino.decoswap.selection.SelectionMode.OBJECT);
    assertThat(selection.undo()).isFalse();
  }

  @Test
  void adjacentSelectionBlocksCollapseIntoExactCuboids() {
    UUID world = UUID.randomUUID();
    List<BlockKey> plane =
        List.of(
            new BlockKey(world, 0, 0, 0),
            new BlockKey(world, 1, 0, 0),
            new BlockKey(world, 0, 1, 0),
            new BlockKey(world, 1, 1, 0));

    assertThat(BlockOutlineMesher.mesh(plane))
        .containsExactly(new BlockOutlineMesher.Cuboid(world, 0, 0, 0, 2, 2, 1));
  }

  @Test
  void diagonalSelectionBlocksKeepSeparateOutlines() {
    UUID world = UUID.randomUUID();
    List<BlockKey> diagonal =
        List.of(new BlockKey(world, 0, 0, 0), new BlockKey(world, 1, 1, 0));

    assertThat(BlockOutlineMesher.mesh(diagonal)).hasSize(2);
    assertThat(BlockOutlineMesher.mesh(diagonal).stream().mapToInt(c -> c.volume()).sum())
        .isEqualTo(diagonal.size());
  }

  @Test
  void irregularSelectionMeshNeverIncludesUnselectedBlocks() {
    UUID world = UUID.randomUUID();
    List<BlockKey> shape =
        List.of(
            new BlockKey(world, 0, 0, 0),
            new BlockKey(world, 1, 0, 0),
            new BlockKey(world, 0, 1, 0));

    assertThat(BlockOutlineMesher.mesh(shape).stream().mapToInt(c -> c.volume()).sum())
        .isEqualTo(shape.size());
  }

  private Decoration sample(int schema) {
    UUID world = UUID.randomUUID();
    BlockRecord block =
        new BlockRecord(
            1,
            2,
            3,
            "minecraft:oak_sign[rotation=0,waterlogged=false]",
            new byte[] {1, 2},
            Map.of("sign.front.0", "hello"),
            Map.of());
    EntityRecord entity =
        new EntityRecord(
            0,
            "minecraft:armor_stand",
            .5,
            1,
            .5,
            0,
            0,
            Map.of("small", "true"),
            Map.of(),
            new byte[0],
            List.of("tag"),
            List.of(),
            null);
    List<BlockRecord> blocks = List.of(block);
    List<EntityRecord> entities = List.of(entity);
    return new Decoration(
        UUID.randomUUID(),
        "winter_tree",
        "Winter Tree",
        schema,
        UUID.randomUUID(),
        "Builder",
        Instant.ofEpochMilli(1),
        Instant.ofEpochMilli(2),
        "1.21.4",
        "0.1.10",
        new Anchor(world, "world", 10, 64, 20, 0, 0),
        Bounds.of(blocks, entities),
        "",
        Set.of("winter"),
        Fingerprint.decoration(blocks, entities),
        blocks,
        entities);
  }
}
