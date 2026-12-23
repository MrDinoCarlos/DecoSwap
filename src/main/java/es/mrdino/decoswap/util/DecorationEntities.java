package es.mrdino.decoswap.util;

import es.mrdino.decoswap.DecoSwapPlugin;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;

/** Keeps plugin-owned light effects out of decoration selection, matching and capture. */
public final class DecorationEntities {
  private static final List<NamespacedKey> LIGHT_EFFECT_KEYS =
      List.of(
          NamespacedKey.fromString("trpserveredition:beam_display"),
          NamespacedKey.fromString("xmaslights:rgb_carrier"),
          NamespacedKey.fromString("strobelights:strobe_marker"),
          NamespacedKey.fromString("strobelights:offscreen_light_proxy"),
          NamespacedKey.fromString("strobelights:camera_flash_marker"),
          NamespacedKey.fromString("strobelights:throwable_flash_light"),
          NamespacedKey.fromString("strobelights:discovery_light_proxy"),
          NamespacedKey.fromString("strobelights:strobe_display"));

  private DecorationEntities() {}

  public static boolean isCapturable(Entity entity) {
    if (entity == null || entity instanceof Player) return false;
    PersistentDataContainer data = entity.getPersistentDataContainer();
    if (data.has(DecoSwapPlugin.VISUAL_KEY)) return false;
    // Check the exact markers, not persistence or the whole plugin namespace: ordinary
    // non-persistent displays and editor handles must remain selectable.
    for (NamespacedKey key : LIGHT_EFFECT_KEYS) if (data.has(key)) return false;
    return true;
  }
}
