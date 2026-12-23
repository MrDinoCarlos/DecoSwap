package es.mrdino.decoswap.serialization.block;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Skull;

/** Preserves the profile properties stored in a placed head, including signed skin textures. */
final class SkullProfileCodec {
  private SkullProfileCodec() {}

  static void capture(Skull skull, Map<String, String> properties) {
    PlayerProfile profile = skull.getPlayerProfile();
    if (profile != null) {
      if (profile.getId() != null) properties.put("skull.profile", profile.getId().toString());
      if (profile.getName() != null) properties.put("skull.name", profile.getName());
      List<ProfileProperty> values =
          profile.getProperties().stream()
              .sorted(
                  Comparator.comparing(ProfileProperty::getName)
                      .thenComparing(ProfileProperty::getValue)
                      .thenComparing(value -> value.getSignature() == null ? "" : value.getSignature()))
              .toList();
      if (!values.isEmpty()) {
        properties.put("skull.properties.count", Integer.toString(values.size()));
        for (int index = 0; index < values.size(); index++) {
          ProfileProperty value = values.get(index);
          String prefix = "skull.property." + index + ".";
          properties.put(prefix + "name", value.getName());
          properties.put(prefix + "value", value.getValue());
          if (value.getSignature() != null)
            properties.put(prefix + "signature", value.getSignature());
        }
        if (profile.getId() == null && (profile.getName() == null || profile.getName().isBlank()))
          properties.put("skull.profile", syntheticId(properties, values.size()).toString());
      }
    }
    NamespacedKey sound = skull.getNoteBlockSound();
    if (sound != null) properties.put("skull.sound", sound.toString());
  }

  static void apply(
      Skull skull,
      Map<String, String> properties,
      BiFunction<UUID, String, PlayerProfile> createProfile) {
    if (properties.containsKey("skull.profile")
        || properties.containsKey("skull.name")
        || properties.containsKey("skull.properties.count")) {
      UUID id =
          properties.containsKey("skull.profile")
              ? UUID.fromString(properties.get("skull.profile"))
              : null;
      String name = properties.get("skull.name");
      int count = Integer.parseInt(properties.getOrDefault("skull.properties.count", "0"));
      if (count < 0 || count > 16) throw new IllegalArgumentException("Invalid skull property count");
      if (id == null && (name == null || name.isBlank())) {
        if (count == 0) throw new IllegalArgumentException("Skull profile has no identity");
        id = syntheticId(properties, count);
      }
      PlayerProfile profile = createProfile.apply(id, name);
      if (count > 0) {
        profile.clearProperties();
        for (int index = 0; index < count; index++) {
          String prefix = "skull.property." + index + ".";
          profile.setProperty(
              new ProfileProperty(
                  required(properties, prefix + "name"),
                  required(properties, prefix + "value"),
                  properties.get(prefix + "signature")));
        }
      }
      skull.setPlayerProfile(profile);
    }
    if (properties.containsKey("skull.sound")) {
      NamespacedKey sound = NamespacedKey.fromString(properties.get("skull.sound"));
      if (sound == null) throw new IllegalArgumentException("Invalid skull note block sound");
      skull.setNoteBlockSound(sound);
    }
  }

  private static String required(Map<String, String> properties, String key) {
    String value = properties.get(key);
    if (value == null) throw new IllegalArgumentException("Missing skull property " + key);
    return value;
  }

  private static UUID syntheticId(Map<String, String> properties, int count) {
    StringBuilder identity = new StringBuilder("decoswap:skull");
    for (int index = 0; index < count; index++) {
      String prefix = "skull.property." + index + ".";
      identity.append('\0').append(required(properties, prefix + "name"));
      identity.append('\0').append(required(properties, prefix + "value"));
      identity.append('\0').append(properties.get(prefix + "signature"));
    }
    return UUID.nameUUIDFromBytes(identity.toString().getBytes(StandardCharsets.UTF_8));
  }
}
