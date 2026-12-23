package es.mrdino.decoswap.group;

import es.mrdino.decoswap.api.event.*;
import es.mrdino.decoswap.decoration.Decoration;
import es.mrdino.decoswap.deployment.*;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.util.Rotation;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class GroupService {
  private final DecorationRepository decorations;
  private final DeploymentEngine engine;

  public GroupService(DecorationRepository decorations, DeploymentEngine engine) {
    this.decorations = decorations;
    this.engine = engine;
  }

  public CompletableFuture<List<Deployment>> deploy(DecorationGroup group, Player actor) {
    return deploy(group, actor, false);
  }

  public CompletableFuture<List<Deployment>> deploy(
      DecorationGroup group, Player actor, boolean forceOverlap) {
    if (forceOverlap) {
      try {
        List<DeploymentEngine.Placement> placements = group.members().stream().map(id -> {
          Decoration decoration = decorations.find(id)
              .orElseThrow(() -> new IllegalArgumentException("Missing decoration " + id));
          return new DeploymentEngine.Placement(decoration, decoration.homeAnchor(), Rotation.NONE);
        }).toList();
        return engine.resolveConflicts(placements, actor)
            .thenCompose(ignored -> deployMembers(group, actor, true));
      } catch (Exception error) {
        return CompletableFuture.failedFuture(error);
      }
    }
    return deployMembers(group, actor, false);
  }

  private CompletableFuture<List<Deployment>> deployMembers(
      DecorationGroup group, Player actor, boolean forceOverlap) {
    List<Deployment> done = new ArrayList<>();
    CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
    for (String id : group.members()) {
      chain =
          chain.thenCompose(
              v -> {
                Decoration d =
                    decorations
                        .find(id)
                        .orElseThrow(
                            () -> new IllegalArgumentException("Missing decoration " + id));
                List<Deployment> home = engine.homeDeployments(d);
                List<UUID> pending = pending(d);
                if (!pending.isEmpty())
                  return CompletableFuture.failedFuture(
                      new DeploymentEngine.RecoveryRequiredException(d.id(), pending));
                if (home.isEmpty())
                  return engine
                      .deploy(d, d.homeAnchor(), Rotation.NONE, actor, group.id(), forceOverlap)
                      .thenAccept(done::add);
                if (home.stream().anyMatch(active -> !engine.isPhysicallyHidden(active)))
                  return CompletableFuture.completedFuture(null);
                CompletableFuture<Void> cleanup = CompletableFuture.completedFuture(null);
                List<Deployment> reverse =
                    home.stream()
                        .sorted(Comparator.comparing(Deployment::createdAt).reversed())
                        .toList();
                for (Deployment hidden : reverse)
                  cleanup =
                      cleanup.thenCompose(
                          ignored -> engine.restoreOnly(hidden, actor, true).thenAccept(result -> {}));
                return cleanup.thenCompose(
                    ignored ->
                        engine
                            .deploy(d, d.homeAnchor(), Rotation.NONE, actor, group.id(), forceOverlap)
                            .thenAccept(done::add));
              });
    }
    CompletableFuture<List<Deployment>> result =
        chain.thenApply(
            v -> {
              Bukkit.getPluginManager().callEvent(new GroupDeployEvent(group));
              return List.copyOf(done);
            });
    return result.exceptionallyCompose(
        error ->
            rollback(done, actor)
                .handle(
                    (v, rollbackError) -> {
                      Throwable cause = unwrap(error);
                      if (rollbackError != null && unwrap(rollbackError) != cause)
                        cause.addSuppressed(unwrap(rollbackError));
                      throw new CompletionException(cause);
                    }));
  }

  private CompletableFuture<Void> rollback(List<Deployment> done, Player actor) {
    CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
    List<Deployment> reverse = new ArrayList<>(done);
    Collections.reverse(reverse);
    for (Deployment d : reverse)
      chain = chain.thenCompose(v -> engine.restoreOnly(d, actor, true).thenAccept(r -> {}));
    return chain;
  }

  public CompletableFuture<Void> restore(DecorationGroup group, Player actor) {
    return restore(group, actor, false);
  }

  public CompletableFuture<Void> restore(DecorationGroup group, Player actor, boolean force) {
    List<Deployment> targets = new ArrayList<>();
    for (String id : group.members()) {
      Decoration decoration = decorations.find(id).orElse(null);
      if (decoration == null) continue;
      List<UUID> pending = pending(decoration);
      if (!force && !pending.isEmpty())
        return CompletableFuture.failedFuture(
            new DeploymentEngine.RecoveryRequiredException(decoration.id(), pending));
      targets.addAll(engine.homeDeployments(decoration));
      if (force) engine.recovery().stream().map(entry -> entry.deployment())
          .filter(deployment -> deployment.decorationId().equals(decoration.uuid()))
          .forEach(targets::add);
    }
    if (force) return engine.restoreAllForced(targets, actor)
        .thenRun(() -> Bukkit.getPluginManager().callEvent(new GroupRestoreEvent(group)));
    targets.sort(Comparator.comparing(Deployment::createdAt).reversed());
    CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
    for (Deployment d : targets)
      chain =
          chain.thenCompose(
              v -> engine.restoreOnly(d, actor, engine.isPhysicallyHidden(d)).thenAccept(r -> {}));
    return chain.thenRun(() -> Bukkit.getPluginManager().callEvent(new GroupRestoreEvent(group)));
  }

  private List<UUID> pending(Decoration decoration) {
    return engine.recovery().stream()
        .filter(entry -> entry.deployment().decorationId().equals(decoration.uuid()))
        .map(es.mrdino.decoswap.transaction.TransactionJournal.Entry::id).toList();
  }

  private Throwable unwrap(Throwable error) {
    while ((error instanceof CompletionException || error instanceof ExecutionException)
        && error.getCause() != null) error = error.getCause();
    return error;
  }
}
