package es.mrdino.decoswap.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.DecoSwapPlugin;
import es.mrdino.decoswap.decoration.Anchor;
import es.mrdino.decoswap.decoration.Decoration;
import es.mrdino.decoswap.deployment.Deployment;
import es.mrdino.decoswap.deployment.DeploymentEngine;
import es.mrdino.decoswap.group.DecorationGroup;
import es.mrdino.decoswap.group.GroupRepository;
import es.mrdino.decoswap.group.GroupService;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.transaction.TransactionJournal;
import es.mrdino.decoswap.util.Rotation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class DecoSwapCommandTest {
  private final DecoSwapPlugin plugin = mock(DecoSwapPlugin.class);
  private final LanguageService lang = mock(LanguageService.class);
  private final DecorationRepository decorations = mock(DecorationRepository.class);
  private final DeploymentEngine engine = mock(DeploymentEngine.class);
  private final GroupRepository groups = mock(GroupRepository.class);
  private final GroupService groupService = mock(GroupService.class);
  private final Decoration decoration = mock(Decoration.class);
  private final Deployment deployment = mock(Deployment.class);
  private final Anchor home = new Anchor(UUID.randomUUID(), "world", 10, 64, 20, 0, 0);
  private final DecorationGroup group = new DecorationGroup("party", "Party", List.of("festival"));
  private final CommandSender sender = mock(BlockCommandSender.class);
  private final DecoSwapCommand command =
      new DecoSwapCommand(
          plugin, lang, null, null, null, decorations, engine, groups, groupService,
          null, null, null, null);
  private MockedStatic<Bukkit> bukkit;

  @BeforeEach
  void setup() {
    when(sender.hasPermission(anyString())).thenReturn(true);
    when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
    when(decorations.find("festival")).thenReturn(Optional.of(decoration));
    when(decorations.find("party")).thenReturn(Optional.empty());
    when(groups.find("party")).thenReturn(Optional.of(group));
    when(decoration.uuid()).thenReturn(UUID.randomUUID());
    when(decoration.id()).thenReturn("festival");
    when(decoration.displayName()).thenReturn("Festival");
    when(decoration.homeAnchor()).thenReturn(home);
    when(deployment.id()).thenReturn(UUID.randomUUID());
    when(deployment.decorationName()).thenReturn("Festival");
    when(engine.forDecoration(decoration.uuid())).thenReturn(List.of(deployment));
    BukkitScheduler scheduler = mock(BukkitScheduler.class);
    doAnswer(invocation -> {
      invocation.getArgument(1, Runnable.class).run();
      return null;
    }).when(scheduler).runTask(eq(plugin), any(Runnable.class));
    bukkit = mockStatic(Bukkit.class);
    bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
  }

  @AfterEach
  void cleanup() {
    if (bukkit != null) bukkit.close();
  }

  @ParameterizedTest
  @ValueSource(strings = {"deploy", "place", "show", "decoration deploy"})
  void commandBlockDeploysAtHomeAndReceivesCompletion(String prefix) {
    CompletableFuture<Deployment> result = new CompletableFuture<>();
    when(engine.deploy(decoration, home, Rotation.NONE, null, null, false)).thenReturn(result);

    run(sender, prefix + " festival");
    verify(engine).deploy(decoration, home, Rotation.NONE, null, null, false);
    verifyNoInteractions(lang);

    result.complete(deployment);
    verify(lang).send(eq(sender), eq("deploy.success"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {"restore", "remove", "hide", "decoration restore"})
  void commandBlockRestoresAndReceivesCompletion(String prefix) {
    when(engine.restore(deployment, null, false)).thenReturn(
        CompletableFuture.completedFuture(new DeploymentEngine.RestoreResult(deployment, 0, 0)));

    run(sender, prefix + " festival");

    verify(engine).restore(deployment, null, false);
    verify(lang).send(eq(sender), eq("restore.success"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "deploy", "place", "show", "group deploy", "group place", "group show", "group enable"
  })
  void commandBlockDeploysGroups(String prefix) {
    when(groupService.deploy(group, null, false)).thenReturn(CompletableFuture.completedFuture(List.of()));

    run(sender, prefix + " party");

    verify(groupService).deploy(group, null, false);
    verify(lang).send(eq(sender), eq("group.deploy-success"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "restore", "remove", "hide", "group restore", "group hide", "group disable"
  })
  void commandBlockRestoresGroups(String prefix) {
    when(groupService.restore(group, null, false)).thenReturn(CompletableFuture.completedFuture(null));

    run(sender, prefix + " party");

    verify(groupService).restore(group, null, false);
    verify(lang).send(eq(sender), eq("group.restore-success"), anyMap());
  }

  @Test
  void consoleCanDeployWithExplicitHomeAndRotation() {
    ConsoleCommandSender console = mock(ConsoleCommandSender.class);
    when(console.hasPermission(anyString())).thenReturn(true);
    Rotation rotation = Rotation.ofDegrees(90);
    when(engine.deploy(decoration, home, rotation, null, null, false)).thenReturn(
        CompletableFuture.completedFuture(deployment));

    run(console, "place festival home --rotation 90");

    verify(engine).deploy(decoration, home, rotation, null, null, false);
    verify(lang).send(eq(console), eq("deploy.success"), anyMap());
  }

  @Test
  void deploymentFailureReturnsToTheCommandBlock() {
    when(engine.deploy(decoration, home, Rotation.NONE, null, null, false)).thenReturn(
        CompletableFuture.failedFuture(new IllegalStateException("busy")));

    run(sender, "deploy festival");

    verify(lang).send(sender, "error.busy");
  }

  @Test
  void unexpectedDeploymentFailureIsLoggedWithItsCauseAndReported() {
    Logger logger = mock(Logger.class);
    when(plugin.getLogger()).thenReturn(logger);
    NullPointerException failure = new NullPointerException();
    when(engine.deploy(decoration, home, Rotation.NONE, null, null, false)).thenReturn(
        CompletableFuture.failedFuture(failure));

    run(sender, "deploy festival");

    verify(logger).log(eq(java.util.logging.Level.WARNING), anyString(), same(failure));
    verify(lang).send(sender, "error.operation", java.util.Map.of("reason", "NullPointerException"));
  }

  @Test
  void commandBlockCanRollbackRecovery() {
    UUID id = UUID.randomUUID();
    TransactionJournal.Entry entry = mock(TransactionJournal.Entry.class);
    when(entry.id()).thenReturn(id);
    when(engine.recovery()).thenReturn(List.of(entry));
    when(engine.recoveryRollback(id, null)).thenReturn(
        CompletableFuture.completedFuture(new DeploymentEngine.RestoreResult(deployment, 0, 0)));

    run(sender, "recovery rollback " + id);

    verify(engine).recoveryRollback(id, null);
    verify(lang).send(eq(sender), eq("restore.success"), anyMap());
  }

  @Test
  void hereStillRequiresAPlayerLocation() {
    run(sender, "deploy festival here");

    verify(lang).send(eq(sender), eq("error.player-only"), anyMap());
    verify(engine, never()).deploy(any(), any(), any(), any(), any(), anyBoolean());
  }

  @Test
  void playerIsStillPassedAsTheOperationActor() {
    Player player = mock(Player.class);
    when(player.hasPermission(anyString())).thenReturn(true);
    when(engine.deploy(decoration, home, Rotation.NONE, player, null, false)).thenReturn(
        new CompletableFuture<>());

    run(player, "deploy festival");

    verify(engine).deploy(decoration, home, Rotation.NONE, player, null, false);
  }

  @Test
  void commandBlockStillNeedsDeploymentPermission() {
    when(sender.hasPermission("decoswap.decoration.deploy")).thenReturn(false);
    when(sender.hasPermission("decoswap.admin")).thenReturn(false);

    run(sender, "deploy festival");

    verify(lang).send(sender, "error.no-permission");
    verifyNoInteractions(engine);
  }

  @Test
  void forceRestoreStillNeedsItsPermission() {
    when(sender.hasPermission("decoswap.restore.force")).thenReturn(false);

    run(sender, "restore festival --force");

    verify(lang).send(eq(sender), eq("error.no-permission"), anyMap());
    verify(engine, never()).restore(any(), any(), anyBoolean());
  }

  @ParameterizedTest
  @ValueSource(strings = {"deploy", "place", "show", "decoration deploy"})
  void forceDeployStillNeedsItsPermission(String prefix) {
    when(sender.hasPermission("decoswap.deploy.force")).thenReturn(false);
    when(engine.deploy(decoration, home, Rotation.NONE, null, null, false)).thenReturn(
        CompletableFuture.completedFuture(deployment));

    run(sender, prefix + " festival --force");

    verify(lang).send(eq(sender), eq("error.no-permission"), anyMap());
    verify(engine, never()).deploy(any(), any(), any(), any(), any(), anyBoolean());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "deploy", "place", "show", "group deploy", "group place", "group show", "group enable"
  })
  void forcedGroupDeployPassesForceToTheGroupService(String prefix) {
    when(groupService.deploy(group, null, true)).thenReturn(CompletableFuture.completedFuture(List.of()));

    run(sender, prefix + " party --force");

    verify(groupService).deploy(group, null, true);
    verify(lang).send(eq(sender), eq("group.deploy-success"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "restore", "remove", "hide", "group restore", "group hide", "group disable"
  })
  void forcedGroupRestorePassesForceToTheGroupService(String prefix) {
    when(groupService.restore(group, null, true)).thenReturn(CompletableFuture.completedFuture(null));

    run(sender, prefix + " party --force");

    verify(groupService).restore(group, null, true);
    verify(lang).send(eq(sender), eq("group.restore-success"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "deploy", "place", "show", "group deploy", "group place", "group show", "group enable"
  })
  void forcedGroupDeployStillNeedsItsPermission(String prefix) {
    when(sender.hasPermission("decoswap.deploy.force")).thenReturn(false);

    run(sender, prefix + " party --force");

    verify(lang).send(eq(sender), eq("error.no-permission"), anyMap());
    verifyNoInteractions(groupService);
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "restore", "remove", "hide", "group restore", "group hide", "group disable"
  })
  void forcedGroupRestoreStillNeedsItsPermission(String prefix) {
    when(sender.hasPermission("decoswap.restore.force")).thenReturn(false);

    run(sender, prefix + " party --force");

    verify(lang).send(eq(sender), eq("error.no-permission"), anyMap());
    verifyNoInteractions(groupService);
  }

  @ParameterizedTest
  @ValueSource(strings = {"deploy", "place", "show", "decoration deploy"})
  void forcedDeployResolvesExistingConflictsBeforePlacement(String prefix) {
    when(engine.deployForced(decoration, home, Rotation.NONE, null, null)).thenReturn(
        CompletableFuture.completedFuture(deployment));

    run(sender, prefix + " festival --force");

    verify(engine).deployForced(decoration, home, Rotation.NONE, null, null);
    verify(lang).send(eq(sender), eq("deploy.success"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {"restore", "remove", "hide", "decoration restore"})
  void forcedRestorePassesForceToTheEngine(String prefix) {
    when(engine.restore(deployment, null, true)).thenReturn(
        CompletableFuture.completedFuture(new DeploymentEngine.RestoreResult(deployment, 0, 0)));

    run(sender, prefix + " festival --force");

    verify(engine).restore(deployment, null, true);
    verify(lang).send(eq(sender), eq("restore.success"), anyMap());
  }

  private void run(CommandSender source, String args) {
    assertThat(command.onCommand(source, null, "ds", args.split(" "))).isTrue();
  }

  @Test
  void recoveryInspectionAlsoFindsAnActiveDeployment() {
    doReturn(List.of(activeTransaction())).when(engine).transactions();

    run(sender, "recovery inspect " + deployment.id());

    verify(lang).send(eq(sender), eq("recovery.info"), anyMap());
    verify(lang, never()).send(eq(sender), eq("error.not-active"), anyMap());
  }

  @ParameterizedTest
  @ValueSource(strings = {"inspect", "recovery inspect"})
  void inspectionAcceptsDecorationNames(String prefix) {
    doReturn(List.of(activeTransaction())).when(engine).transactions();

    run(sender, prefix + " festival");

    verify(lang).send(eq(sender), eq("recovery.info"), anyMap());
  }

  @Test
  void inspectionAcceptsAnUnambiguousIdPrefix() {
    doReturn(List.of(activeTransaction())).when(engine).transactions();

    run(sender, "inspect " + deployment.id().toString().substring(0, 8));

    verify(lang).send(eq(sender), eq("recovery.info"), anyMap());
  }

  @Test
  void ambiguousInspectionNamesDoNotChooseAnArbitraryDeployment() {
    TransactionJournal.Entry other = new TransactionJournal.Entry(UUID.randomUUID(), "DEPLOY",
        es.mrdino.decoswap.deployment.TransactionState.ACTIVE, deployment, "today", "");
    doReturn(List.of(activeTransaction(), other)).when(engine).transactions();

    run(sender, "inspect festival");

    verify(lang).send(eq(sender), eq("error.transaction-ambiguous"), anyMap());
    verify(lang, never()).send(eq(sender), eq("recovery.info"), anyMap());
  }

  @Test
  void inspectionTabCompletionIncludesActiveIdsAndDecorationNames() {
    doReturn(List.of(activeTransaction())).when(engine).transactions();

    assertThat(command.onTabComplete(sender, null, "ds", new String[] {"recovery", "inspect", ""}))
        .contains(deployment.id().toString(), "festival");
    assertThat(command.onTabComplete(sender, null, "ds", new String[] {"inspect", "fest"}))
        .containsExactly("festival");
    assertThat(command.onTabComplete(sender, null, "ds", new String[] {"recovery", "rollback", ""}))
        .isEmpty();
  }

  @Test
  void recoveryRollbackAcceptsADecorationName() {
    doReturn(List.of(activeTransaction())).when(engine).recovery();
    when(engine.recoveryRollback(deployment.id(), null)).thenReturn(
        CompletableFuture.completedFuture(new DeploymentEngine.RestoreResult(deployment, 0, 0)));

    run(sender, "recovery rollback festival");

    verify(engine).recoveryRollback(deployment.id(), null);
    verify(lang).send(eq(sender), eq("restore.success"), anyMap());
  }

  @Test
  void anIncorrectExplicitRestoreIdNeverFallsBackToAnotherActiveDeployment() {
    run(sender, "restore festival " + UUID.randomUUID());

    verify(lang).send(eq(sender), eq("error.transaction-not-found"), anyMap());
    verify(engine, never()).restore(any(), any(), anyBoolean());
  }

  @Test
  void statusDistinguishesMissingObjectsFromVisibleDeployments() {
    when(engine.isPhysicallyHidden(deployment)).thenReturn(true);

    run(sender, "status festival");

    verify(lang).send(sender, "status.hidden", java.util.Map.of("name", "Festival", "count", 1L));
    verify(lang, never()).send(eq(sender), eq("status.active"), anyMap());
    verify(lang, never()).send(eq(sender), eq("status.inactive"), anyMap());
  }

  @Test
  void statusReportsIncompleteTransactionsInsteadOfClaimingTheModelIsInactive() {
    UUID decorationId = decoration.uuid();
    when(deployment.decorationId()).thenReturn(decorationId);
    when(engine.forDecoration(decorationId)).thenReturn(List.of());
    doReturn(List.of(activeTransaction())).when(engine).recovery();

    run(sender, "status festival");

    verify(lang).send(eq(sender), eq("error.recovery-required"), anyMap());
    verify(lang, never()).send(eq(sender), eq("status.inactive"), anyMap());
  }

  private TransactionJournal.Entry activeTransaction() {
    return new TransactionJournal.Entry(deployment.id(), "DEPLOY",
        es.mrdino.decoswap.deployment.TransactionState.ACTIVE, deployment,
        java.time.Instant.EPOCH.toString(), "");
  }

  @ParameterizedTest
  @ValueSource(strings = {"restore", "remove", "hide", "decoration restore"})
  void forcedRestoreCanResolveAnIncompleteDeploymentByName(String prefix) {
    UUID decorationId = decoration.uuid();
    when(deployment.decorationId()).thenReturn(decorationId);
    when(engine.forDecoration(decorationId)).thenReturn(List.of());
    doReturn(List.of(activeTransaction())).when(engine).recovery();
    when(engine.restore(deployment, null, true)).thenReturn(
        CompletableFuture.completedFuture(new DeploymentEngine.RestoreResult(deployment, 0, 0)));

    run(sender, prefix + " festival --force");

    verify(engine).restore(deployment, null, true);
    verify(lang).send(eq(sender), eq("restore.success"), anyMap());
  }
}
