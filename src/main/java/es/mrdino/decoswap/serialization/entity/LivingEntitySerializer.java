package es.mrdino.decoswap.serialization.entity;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

class LivingEntitySerializer extends GenericEntitySerializer {
  @Override
  public boolean supports(org.bukkit.entity.Entity entity) {
    return entity instanceof LivingEntity && !(entity instanceof ArmorStand);
  }

  @Override
  public void capture(
      org.bukkit.entity.Entity raw, Map<String, String> p, Map<String, byte[]> items) {
    super.capture(raw, p, items);
    LivingEntity e = (LivingEntity) raw;
    p.put("ai", Boolean.toString(e.hasAI()));
    p.put("collidable", Boolean.toString(e.isCollidable()));
    p.put("canPickup", Boolean.toString(e.getCanPickupItems()));
    p.put("removeWhenFar", Boolean.toString(e.getRemoveWhenFarAway()));
    p.put("health", Double.toString(e.getHealth()));
    p.put("pose", e.getPose().name());
    List<PotionEffect> effects =
        e.getActivePotionEffects().stream()
            .sorted(Comparator.comparing(effect -> effect.getType().getKey().toString()))
            .toList();
    p.put("effects.count", Integer.toString(effects.size()));
    for (int index = 0; index < effects.size(); index++) {
      PotionEffect effect = effects.get(index);
      String prefix = "effect." + index + ".";
      p.put(prefix + "type", effect.getType().getKey().toString());
      p.put(prefix + "duration", Integer.toString(effect.getDuration()));
      p.put(prefix + "amplifier", Integer.toString(effect.getAmplifier()));
      p.put(prefix + "ambient", Boolean.toString(effect.isAmbient()));
      p.put(prefix + "particles", Boolean.toString(effect.hasParticles()));
      p.put(prefix + "icon", Boolean.toString(effect.hasIcon()));
    }
    for (Attribute attribute : Registry.ATTRIBUTE) {
      var instance = e.getAttribute(attribute);
      if (instance != null)
        p.put(
            "attribute." + Registry.ATTRIBUTE.getKeyOrThrow(attribute),
            Double.toString(instance.getBaseValue()));
    }
    captureEquipment(e, items, p);
    if (e instanceof Ageable a) {
      p.put("age", Integer.toString(a.getAge()));
      p.put("ageLock", Boolean.toString(a.getAgeLock()));
    }
    if (e instanceof Tameable t) {
      p.put("tamed", Boolean.toString(t.isTamed()));
      if (t.getOwnerUniqueId() != null) p.put("owner", t.getOwnerUniqueId().toString());
    }
    if (e instanceof Villager v) {
      p.put(
          "villager.profession",
          Registry.VILLAGER_PROFESSION.getKeyOrThrow(v.getProfession()).toString());
      p.put("villager.type", Registry.VILLAGER_TYPE.getKeyOrThrow(v.getVillagerType()).toString());
      p.put("villager.level", Integer.toString(v.getVillagerLevel()));
    }
  }

  @Override
  public void apply(
      org.bukkit.entity.Entity raw, Map<String, String> p, Map<String, byte[]> items) {
    super.apply(raw, p, items);
    LivingEntity e = (LivingEntity) raw;
    e.setAI(bool(p, "ai", true));
    e.setCollidable(bool(p, "collidable", true));
    e.setCanPickupItems(bool(p, "canPickup", false));
    e.setRemoveWhenFarAway(bool(p, "removeWhenFar", false));
    e.clearActivePotionEffects();
    int effectCount = integer(p, "effects.count", 0);
    for (int index = 0; index < effectCount; index++) {
      String prefix = "effect." + index + ".";
      NamespacedKey key = NamespacedKey.fromString(p.get(prefix + "type"));
      PotionEffectType type = key == null ? null : Registry.MOB_EFFECT.get(key);
      if (type != null)
        e.addPotionEffect(
            new PotionEffect(
                type,
                integer(p, prefix + "duration", 0),
                integer(p, prefix + "amplifier", 0),
                bool(p, prefix + "ambient", false),
                bool(p, prefix + "particles", true),
                bool(p, prefix + "icon", true)));
    }
    p.forEach(
        (key, value) -> {
          if (key.startsWith("attribute.")) {
            NamespacedKey id = NamespacedKey.fromString(key.substring(10));
            Attribute attribute = id == null ? null : Registry.ATTRIBUTE.get(id);
            if (attribute != null && e.getAttribute(attribute) != null)
              try {
                e.getAttribute(attribute).setBaseValue(Double.parseDouble(value));
              } catch (Exception ignored) {
              }
          }
        });
    double max =
        e.getAttribute(Attribute.MAX_HEALTH) == null
            ? e.getHealth()
            : e.getAttribute(Attribute.MAX_HEALTH).getValue();
    try {
      e.setHealth(
          Math.max(
              0.01,
              Math.min(max, Double.parseDouble(p.getOrDefault("health", Double.toString(max))))));
    } catch (Exception ignored) {
    }
    applyEquipment(e, items, p);
    if (e instanceof Ageable a) {
      a.setAge(integer(p, "age", 0));
      a.setAgeLock(bool(p, "ageLock", false));
    }
    if (e instanceof Tameable t) {
      t.setTamed(bool(p, "tamed", false));
      if (p.containsKey("owner"))
        try {
          t.setOwner(Bukkit.getOfflinePlayer(java.util.UUID.fromString(p.get("owner"))));
        } catch (Exception ignored) {
        }
    }
    if (e instanceof Villager v) {
      try {
        NamespacedKey profession = NamespacedKey.fromString(p.get("villager.profession"));
        if (profession != null && Registry.VILLAGER_PROFESSION.get(profession) != null)
          v.setProfession(Registry.VILLAGER_PROFESSION.get(profession));
      } catch (Exception ignored) {
      }
      try {
        NamespacedKey type = NamespacedKey.fromString(p.get("villager.type"));
        if (type != null && Registry.VILLAGER_TYPE.get(type) != null)
          v.setVillagerType(Registry.VILLAGER_TYPE.get(type));
      } catch (Exception ignored) {
      }
      v.setVillagerLevel(Math.max(1, Math.min(5, integer(p, "villager.level", 1))));
    }
  }

  static void captureEquipment(
      LivingEntity entity, Map<String, byte[]> items, Map<String, String> p) {
    EntityEquipment eq = entity.getEquipment();
    if (eq == null) return;
    for (EquipmentSlot slot : EquipmentSlot.values()) {
      if (!entity.canUseEquipmentSlot(slot)) continue;
      try {
        ItemStack item = eq.getItem(slot);
        if (item != null && !item.isEmpty())
          items.put("equipment." + slot.name(), item.serializeAsBytes());
        // Non-Mob equipment always drops; its drop chance cannot be changed through the API.
        p.put("drop." + slot.name(), Float.toString(entity instanceof Mob ? eq.getDropChance(slot) : 1));
      } catch (IllegalArgumentException ignored) {
      }
    }
  }

  static void applyEquipment(
      LivingEntity entity, Map<String, byte[]> items, Map<String, String> p) {
    EntityEquipment eq = entity.getEquipment();
    if (eq == null) return;
    for (EquipmentSlot slot : EquipmentSlot.values()) {
      if (!entity.canUseEquipmentSlot(slot)) continue;
      try {
        byte[] data = items.get("equipment." + slot.name());
        if (data != null) eq.setItem(slot, ItemStack.deserializeBytes(data), true);
        if (entity instanceof Mob) eq.setDropChance(slot, decimal(p, "drop." + slot.name(), 0));
      } catch (IllegalArgumentException ignored) {
      }
    }
  }
}
