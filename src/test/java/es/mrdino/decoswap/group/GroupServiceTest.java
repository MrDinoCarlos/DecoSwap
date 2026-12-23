package es.mrdino.decoswap.group;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.decoration.Anchor;
import es.mrdino.decoswap.decoration.Decoration;
import es.mrdino.decoswap.deployment.Deployment;
import es.mrdino.decoswap.deployment.DeploymentEngine;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.util.Rotation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class GroupServiceTest {
  private final DecorationRepository decorations = mock(DecorationRepository.class);
  private final DeploymentEngine engine = mock(DeploymentEngine.class);
  private final GroupService service = new GroupService(decorations, engine);
  private final DecorationGroup group = new DecorationGroup("party", "Party", List.of("model"));
  private final Decoration decoration = mock(Decoration.class);
  private final Deployment deployment = mock(Deployment.class);
  private final Anchor home = new Anchor(UUID.randomUUID(), "world", 0, 64, 0, 0, 0);

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void deployPassesTheRequestedForceModeToEachMember(boolean force) {
    when(decorations.find("model")).thenReturn(Optional.of(decoration));
    when(decoration.homeAnchor()).thenReturn(home);
    when(engine.resolveConflicts(anyCollection(), isNull())).thenReturn(
        CompletableFuture.completedFuture(List.of()));
    when(engine.deploy(decoration, home, Rotation.NONE, null, "party", force)).thenReturn(
        CompletableFuture.completedFuture(deployment));

    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

      assertThat(service.deploy(group, null, force).join()).containsExactly(deployment);
    }

    verify(engine).deploy(decoration, home, Rotation.NONE, null, "party", force);
    if (force) verify(engine).resolveConflicts(anyCollection(), isNull());
  }

  @ParameterizedTest
  @CsvSource({"false,false,false", "true,false,true", "false,true,true", "true,true,true"})
  void restorePassesForceAndPreservesHiddenMemberCleanup(
      boolean force, boolean hidden, boolean effectiveForce) {
    when(decorations.find("model")).thenReturn(Optional.of(decoration));
    when(engine.homeDeployments(decoration)).thenReturn(List.of(deployment));
    when(engine.isPhysicallyHidden(deployment)).thenReturn(hidden);
    when(engine.restoreOnly(deployment, null, effectiveForce)).thenReturn(
        CompletableFuture.completedFuture(new DeploymentEngine.RestoreResult(deployment, 0, 0)));
    when(engine.restoreAllForced(anyCollection(), isNull())).thenReturn(
        CompletableFuture.completedFuture(List.of()));

    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

      service.restore(group, null, force).join();
    }

    if (force) verify(engine).restoreAllForced(eq(List.of(deployment)), isNull());
    else verify(engine).restoreOnly(deployment, null, effectiveForce);
  }

  @ParameterizedTest
  @ValueSource(strings = {"deploy", "restore"})
  void incompleteMembersAreReportedInsteadOfBeingSilentlySkipped(String operation) {
    UUID decorationId = UUID.randomUUID();
    when(decoration.uuid()).thenReturn(decorationId);
    when(decoration.id()).thenReturn("model");
    when(deployment.decorationId()).thenReturn(decorationId);
    when(decorations.find("model")).thenReturn(Optional.of(decoration));
    es.mrdino.decoswap.transaction.TransactionJournal.Entry pending =
        new es.mrdino.decoswap.transaction.TransactionJournal.Entry(UUID.randomUUID(), "DEPLOY",
            es.mrdino.decoswap.deployment.TransactionState.RECOVERY_REQUIRED, deployment, "today", "failure");
    when(engine.recovery()).thenReturn(List.of(pending));

    assertThatThrownBy(() -> (operation.equals("deploy")
        ? service.deploy(group, null, false) : service.restore(group, null, false)).join())
        .hasCauseInstanceOf(DeploymentEngine.RecoveryRequiredException.class);
    verify(engine, never()).deploy(any(), any(), any(), any(), any(), anyBoolean());
    verify(engine, never()).restore(any(), any(), anyBoolean());
  }
}
