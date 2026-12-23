package es.mrdino.decoswap.serialization.block;

import static org.assertj.core.api.Assertions.assertThat;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import es.mrdino.decoswap.decoration.BlockRecord;
import es.mrdino.decoswap.storage.BinaryCodec;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Skull;
import org.junit.jupiter.api.Test;

class SkullProfileCodecTest {
  @Test
  void distinctSignedTexturesSurviveSnapshotAndRestoreEvenWithTheSameOwner() throws Exception {
    UUID owner = UUID.randomUUID();
    ProfileProperty firstTexture = new ProfileProperty("textures", "texture-one", "signature-one");
    ProfileProperty secondTexture = new ProfileProperty("textures", "texture-two", "signature-two");
    NamespacedKey sound = NamespacedKey.fromString("minecraft:entity.pig.ambient");
    List<BlockRecord> source =
        List.of(
            record(0, skull(profile(owner, "Builder", firstTexture), sound)),
            record(1, skull(profile(owner, "Builder", secondTexture), null)));
    BinaryCodec codec = new BinaryCodec();
    List<BlockRecord> stored = codec.decodeSnapshot(codec.encodeSnapshot(source));

    AtomicReference<PlayerProfile> firstRestored = new AtomicReference<>();
    AtomicReference<NamespacedKey> restoredSound = new AtomicReference<>();
    SkullProfileCodec.apply(
        skull(firstRestored, restoredSound),
        stored.get(0).properties(),
        (id, name) -> profile(id, name, secondTexture));
    AtomicReference<PlayerProfile> secondRestored = new AtomicReference<>();
    SkullProfileCodec.apply(
        skull(secondRestored, new AtomicReference<>()),
        stored.get(1).properties(),
        (id, name) -> profile(id, name, firstTexture));

    assertThat(firstRestored.get().getId()).isEqualTo(owner);
    assertThat(firstRestored.get().getName()).isEqualTo("Builder");
    assertThat(firstRestored.get().getProperties()).containsExactly(firstTexture);
    assertThat(secondRestored.get().getProperties()).containsExactly(secondTexture);
    assertThat(restoredSound.get()).isEqualTo(sound);
  }

  @Test
  void textureOnlyHeadsGetAStableProfileId() {
    ProfileProperty texture = new ProfileProperty("textures", "custom-texture");
    Map<String, String> saved = new LinkedHashMap<>();
    SkullProfileCodec.capture(skull(profile(null, null, texture), null), saved);
    UUID savedId = UUID.fromString(saved.get("skull.profile"));

    List<UUID> restoredIds = new ArrayList<>();
    for (int index = 0; index < 2; index++) {
      AtomicReference<PlayerProfile> restored = new AtomicReference<>();
      SkullProfileCodec.apply(
          skull(restored, new AtomicReference<>()),
          saved,
          (id, name) -> {
            restoredIds.add(id);
            return profile(id, name);
          });
      assertThat(restored.get().getProperties()).containsExactly(texture);
    }
    assertThat(restoredIds).containsExactly(savedId, savedId);
  }

  @Test
  void oldUuidOnlyRecordsStillUseTheAvailableCachedProfile() {
    UUID owner = UUID.randomUUID();
    ProfileProperty cachedTexture = new ProfileProperty("textures", "cached-texture");
    AtomicReference<PlayerProfile> restored = new AtomicReference<>();
    SkullProfileCodec.apply(
        skull(restored, new AtomicReference<>()),
        Map.of("skull.profile", owner.toString()),
        (id, name) -> profile(id, name, cachedTexture));
    assertThat(restored.get().getProperties()).containsExactly(cachedTexture);
  }

  private static BlockRecord record(int x, Skull source) {
    Map<String, String> properties = new LinkedHashMap<>();
    new CoreBlockStateSerializer().capture(source, properties, new LinkedHashMap<>());
    return new BlockRecord(
        x,
        0,
        0,
        "minecraft:player_head[rotation=0,waterlogged=false]",
        new byte[0],
        properties,
        Map.of());
  }

  private static Skull skull(PlayerProfile profile, NamespacedKey sound) {
    return skull(new AtomicReference<>(profile), new AtomicReference<>(sound));
  }

  private static Skull skull(
      AtomicReference<PlayerProfile> profile, AtomicReference<NamespacedKey> sound) {
    return (Skull)
        Proxy.newProxyInstance(
            Skull.class.getClassLoader(),
            new Class<?>[] {Skull.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "getPlayerProfile" -> profile.get();
                  case "setPlayerProfile" -> {
                    profile.set((PlayerProfile) args[0]);
                    yield null;
                  }
                  case "getNoteBlockSound" -> sound.get();
                  case "getRotation" -> BlockFace.NORTH;
                  case "customName" -> null;
                  case "setNoteBlockSound" -> {
                    sound.set((NamespacedKey) args[0]);
                    yield null;
                  }
                  default -> throw new UnsupportedOperationException(method.getName());
                });
  }

  private static PlayerProfile profile(UUID id, String name, ProfileProperty... initial) {
    Set<ProfileProperty> properties = new LinkedHashSet<>(List.of(initial));
    return (PlayerProfile)
        Proxy.newProxyInstance(
            PlayerProfile.class.getClassLoader(),
            new Class<?>[] {PlayerProfile.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "getId", "getUniqueId" -> id;
                  case "getName" -> name;
                  case "getProperties" -> properties;
                  case "clearProperties" -> {
                    properties.clear();
                    yield null;
                  }
                  case "setProperty" -> {
                    ProfileProperty value = (ProfileProperty) args[0];
                    properties.removeIf(old -> old.getName().equals(value.getName()));
                    properties.add(value);
                    yield null;
                  }
                  default -> throw new UnsupportedOperationException(method.getName());
                });
  }
}
