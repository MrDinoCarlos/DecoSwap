package es.mrdino.decoswap.serialization.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ArmorStandEntitySerializerTest {
  private final ArmorStandEntitySerializer serializer = new ArmorStandEntitySerializer();
  private final ArmorStand stand = mock(ArmorStand.class);
  private final EntityEquipment equipment = mock(EntityEquipment.class);

  @Test
  void captureOnlyReadsSlotsSupportedByTheStand() {
    prepareStand();
    Map<String, String> properties = new LinkedHashMap<>();
    Map<String, byte[]> items = new LinkedHashMap<>();
    ItemStack helmet = mock(ItemStack.class);
    byte[] helmetData = {1, 2, 3};
    when(helmet.serializeAsBytes()).thenReturn(helmetData);
    when(equipment.getItem(EquipmentSlot.HEAD)).thenReturn(helmet);
    when(stand.hasEquipmentLock(EquipmentSlot.HEAD, ArmorStand.LockType.REMOVING_OR_CHANGING))
        .thenReturn(true);

    serializer.capture(stand, properties, items);

    assertThat(items).containsEntry("equipment.HEAD", helmetData);
    assertThat(properties)
        .containsEntry("pose.head", "0.1,0.2,0.3")
        .containsEntry("lock.HEAD.REMOVING_OR_CHANGING", "true")
        .doesNotContainKey("lock.BODY.REMOVING_OR_CHANGING");
    verify(equipment, never()).getItem(EquipmentSlot.BODY);
    verify(equipment, never()).getDropChance(EquipmentSlot.BODY);
    verify(stand, never()).hasEquipmentLock(eq(EquipmentSlot.BODY), any());
  }

  @Test
  void restoreKeepsEquipmentPosesAndLocksWithoutSettingMobDropChances() {
    prepareStand();
    // EntityEquipment documents this operation as unsupported for non-Mob entities.
    doThrow(new UnsupportedOperationException("Cannot set drop chance for non-Mob entity"))
        .when(equipment).setDropChance(any(), anyFloat());
    ItemStack helmet = mock(ItemStack.class);
    byte[] helmetData = {1, 2, 3};
    Map<String, String> properties = Map.of(
        "small", "true",
        "marker", "true",
        "pose.head", "0.1,0.2,0.3",
        "drop.HEAD", "1.0",
        "lock.HEAD.REMOVING_OR_CHANGING", "true",
        // Old templates can contain keys for slots the stand cannot use.
        "lock.BODY.REMOVING_OR_CHANGING", "true");

    try (MockedStatic<ItemStack> stacks = mockStatic(ItemStack.class)) {
      stacks.when(() -> ItemStack.deserializeBytes(helmetData)).thenReturn(helmet);

      serializer.apply(stand, properties, Map.of("equipment.HEAD", helmetData));
    }

    verify(equipment).setItem(EquipmentSlot.HEAD, helmet, true);
    verify(equipment, never()).setDropChance(any(), anyFloat());
    verify(stand).setSmall(true);
    verify(stand).setMarker(true);
    verify(stand).setHeadPose(new EulerAngle(0.1, 0.2, 0.3));
    verify(stand).addEquipmentLock(EquipmentSlot.HEAD, ArmorStand.LockType.REMOVING_OR_CHANGING);
    verify(stand, never()).addEquipmentLock(eq(EquipmentSlot.BODY), any());
  }

  @Test
  void restoreSkipsEquipmentForUnsupportedSlotsInOldTemplates() {
    prepareStand();
    byte[] unsupported = {4, 5, 6};

    try (MockedStatic<ItemStack> stacks = mockStatic(ItemStack.class)) {
      serializer.apply(stand, Map.of(), Map.of("equipment.BODY", unsupported));

      stacks.verifyNoInteractions();
    }

    verify(equipment, never()).setItem(eq(EquipmentSlot.BODY), any(), anyBoolean());
    verify(equipment, never()).setDropChance(any(), anyFloat());
  }

  @Test
  void mobEquipmentAndDropChancesStillRoundTrip() {
    Mob mob = mock(Mob.class);
    when(mob.getEquipment()).thenReturn(equipment);
    when(equipment.getHolder()).thenReturn(mob);
    when(mob.canUseEquipmentSlot(any())).thenReturn(true);
    when(equipment.getDropChance(any())).thenReturn(0.25f);
    ItemStack helmet = mock(ItemStack.class);
    byte[] helmetData = {7, 8, 9};
    when(helmet.serializeAsBytes()).thenReturn(helmetData);
    when(equipment.getItem(EquipmentSlot.HEAD)).thenReturn(helmet);
    Map<String, byte[]> items = new LinkedHashMap<>();
    Map<String, String> properties = new LinkedHashMap<>();

    LivingEntitySerializer.captureEquipment(mob, items, properties);
    try (MockedStatic<ItemStack> stacks = mockStatic(ItemStack.class)) {
      stacks.when(() -> ItemStack.deserializeBytes(helmetData)).thenReturn(helmet);

      LivingEntitySerializer.applyEquipment(mob, items, properties);
    }

    assertThat(items).containsEntry("equipment.HEAD", helmetData);
    for (EquipmentSlot slot : EquipmentSlot.values()) {
      assertThat(properties).containsEntry("drop." + slot.name(), "0.25");
      verify(equipment).setDropChance(slot, 0.25f);
    }
    verify(equipment).setItem(EquipmentSlot.HEAD, helmet, true);
  }

  private void prepareStand() {
    when(stand.getEquipment()).thenReturn(equipment);
    when(equipment.getHolder()).thenReturn(stand);
    when(stand.canUseEquipmentSlot(any())).thenAnswer(
        invocation -> invocation.getArgument(0) != EquipmentSlot.BODY);
    when(stand.getVelocity()).thenReturn(new Vector());
    when(stand.getHeadPose()).thenReturn(new EulerAngle(0.1, 0.2, 0.3));
    when(stand.getBodyPose()).thenReturn(EulerAngle.ZERO);
    when(stand.getLeftArmPose()).thenReturn(EulerAngle.ZERO);
    when(stand.getRightArmPose()).thenReturn(EulerAngle.ZERO);
    when(stand.getLeftLegPose()).thenReturn(EulerAngle.ZERO);
    when(stand.getRightLegPose()).thenReturn(EulerAngle.ZERO);
  }
}
