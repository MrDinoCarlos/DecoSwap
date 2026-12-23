package es.mrdino.decoswap.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.Anchor;
import es.mrdino.decoswap.util.BlockKey;
import es.mrdino.decoswap.util.Rotation;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class DeploymentEngineVisibilityTest {
  private final UUID worldId = UUID.randomUUID();
  private final Anchor anchor = new Anchor(worldId, "world", 0, 64, 0, 0, 0);
  private final World world = mock(World.class);
  private final Map<Integer, Material> materials = new HashMap<>();
  private final Material air = mock(Material.class);
  private final Material solid = mock(Material.class);
  private final DeploymentEngine engine = new DeploymentEngine(
      mock(JavaPlugin.class), mock(PluginConfig.class), null, null, null, null, null);
  private MockedStatic<Bukkit> bukkit;

  @BeforeEach
  void setup() {
    when(air.isAir()).thenReturn(true);
    bukkit = mockStatic(Bukkit.class);
    bukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
    when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
      int x = call.getArgument(0);
      Block block = mock(Block.class);
      when(block.getType()).thenAnswer(ignored -> materials.getOrDefault(x, air));
      return block;
    });
  }

  @AfterEach
  void cleanup() {
    bukkit.close();
  }

  @Test
  void aPreviouslyMissingDecorationCanBecomeVisibleAgain() {
    Deployment deployment = deployment();
    deployment.expect(new BlockKey(worldId, 0, 64, 0), "expected");
    assertThat(engine.isPhysicallyHidden(deployment)).isTrue();

    materials.put(0, solid);

    assertThat(engine.isPhysicallyHidden(deployment)).isFalse();
  }

  @Test
  void aRemainingBlockKeepsAPartiallyRemovedDecorationVisible() {
    Deployment deployment = deployment();
    for (int x = 0; x < 3; x++)
      deployment.expect(new BlockKey(worldId, x, 64, 0), "expected");
    materials.put(2, solid);

    assertThat(engine.isPhysicallyHidden(deployment)).isFalse();
  }

  @Test
  void emptyDeploymentsDoNotStayVisibleForever() {
    assertThat(engine.isPhysicallyHidden(deployment())).isTrue();
  }

  @Test
  void aBlockBeyondTheOldSampleLimitStillKeepsTheDecorationVisible() {
    Deployment deployment = deployment();
    for (int x = 0; x < 129; x++)
      deployment.expect(new BlockKey(worldId, x, 64, 0), "expected");
    materials.put(128, solid);

    assertThat(engine.isPhysicallyHidden(deployment)).isFalse();
  }

  private Deployment deployment() {
    return new Deployment(UUID.randomUUID(), UUID.randomUUID(), "Model", null, null,
        Instant.now(), anchor, Rotation.NONE, TransactionState.ACTIVE);
  }
}
