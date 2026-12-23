package es.mrdino.decoswap.command;

import es.mrdino.decoswap.DecoSwapPlugin;
import es.mrdino.decoswap.compat.ServerCapabilities;
import es.mrdino.decoswap.compat.easyarmorstands.EasyArmorStandsHook;
import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.deployment.*;
import es.mrdino.decoswap.group.*;
import es.mrdino.decoswap.gui.GuiService;
import es.mrdino.decoswap.gui.GuideBookService;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.selection.*;
import es.mrdino.decoswap.storage.*;
import es.mrdino.decoswap.transaction.TransactionJournal;
import es.mrdino.decoswap.util.*;
import es.mrdino.decoswap.util.Rotation;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;

public final class DecoSwapCommand implements CommandExecutor, TabCompleter {
  private final DecoSwapPlugin plugin;
  private final LanguageService lang;
  private final SelectionManager selections;
  private final SelectorTool selector;
  private final DecorationService decorationService;
  private final DecorationRepository decorations;
  private final DeploymentEngine deployments;
  private final GroupRepository groups;
  private final GroupService groupService;
  private final GuiService gui;
  private final GuideBookService guide;
  private final ServerCapabilities capabilities;
  private final EasyArmorStandsHook easy;

  public DecoSwapCommand(
      DecoSwapPlugin plugin,
      LanguageService lang,
      SelectionManager selections,
      SelectorTool selector,
      DecorationService decorationService,
      DecorationRepository decorations,
      DeploymentEngine deployments,
      GroupRepository groups,
      GroupService groupService,
      GuiService gui,
      GuideBookService guide,
      ServerCapabilities capabilities,
      EasyArmorStandsHook easy) {
    this.plugin = plugin;
    this.lang = lang;
    this.selections = selections;
    this.selector = selector;
    this.decorationService = decorationService;
    this.decorations = decorations;
    this.deployments = deployments;
    this.groups = groups;
    this.groupService = groupService;
    this.gui = gui;
    this.guide = guide;
    this.capabilities = capabilities;
    this.easy = easy;
  }

  @Override
  public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
    if (!sender.hasPermission("decoswap.use") && !sender.hasPermission("decoswap.admin")) {
      lang.send(sender, "error.no-permission");
      return true;
    }
    try {
      if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
        help(sender);
        return true;
      }
      String root = args[0].toLowerCase(Locale.ROOT);
      switch (root) {
        case "wand" -> wand(sender);
        case "mode" -> mode(sender, args);
        case "select" -> select(sender, args);
        case "clear" -> clear(sender);
        case "deselect" -> deselect(sender);
        case "undo" -> undo(sender);
        case "anchor" -> anchor(sender, args);
        case "save" -> save(sender, args, false, false);
        case "update" -> save(sender, args, false, true);
        case "edit" -> edit(sender, args);
        case "pack" -> save(sender, args, true, true);
        case "delete" -> {
          usage(args, 2, "/ds delete <name>");
          delete(sender, args[1]);
        }
        case "info" -> {
          usage(args, 2, "/ds info <name>");
          info(sender, args[1]);
        }
        case "list" -> listDecorations(sender);
        case "changes", "check", "scan" -> changes(sender, args);
        case "decoration" -> decoration(sender, args);
        case "deploy", "place", "show" -> deploy(sender, args);
        case "restore", "remove", "hide" -> restore(sender, args);
        case "group" -> group(sender, args);
        case "active" -> active(sender);
        case "status" -> status(sender, args);
        case "recovery" -> recovery(sender, args);
        case "inspect" -> inspect(sender, args);
        case "language" -> language(sender, args);
        case "gui" -> {
          Player p = player(sender);
          if (allowed(sender, "decoswap.use")) gui.openMain(p);
        }
        case "guide", "book" -> guide.open(player(sender));
        case "reload" -> {
          if (allowed(sender, "decoswap.reload")) {
            plugin.reloadDecoSwap();
            lang.send(sender, "reload.success");
          }
        }
        case "version" -> version(sender);
        default -> lang.send(sender, "error.unknown-command");
      }
    } catch (CommandProblem p) {
      if (!p.key.isEmpty()) lang.send(sender, p.key, p.values);
    } catch (Exception e) {
      plugin
          .getLogger()
          .log(java.util.logging.Level.WARNING, "Command failed for " + sender.getName(), e);
      lang.send(
          sender,
          "error.operation",
          Map.of("reason", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
    }
    return true;
  }

  private void wand(CommandSender sender) {
    require(sender, "decoswap.wand");
    Player p = player(sender);
    p.getInventory().addItem(selector.create(p));
    lang.send(p, "wand.received");
  }

  private void mode(CommandSender sender, String[] a) {
    require(sender, "decoswap.select");
    Player p = player(sender);
    usage(a, 2, "/ds mode <object|region|anchor>");
    try {
      SelectionMode mode = SelectionMode.valueOf(a[1].toUpperCase(Locale.ROOT));
      selections.changeMode(p, mode);
    } catch (IllegalArgumentException e) {
      throw usage("/ds mode <object|region|anchor>");
    }
  }

  private void select(CommandSender sender, String[] a) {
    require(sender, "decoswap.select");
    Player p = player(sender);
    PlayerSelection s = selections.get(p);
    String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "info";
    if (selections.isScanning(p) && !Set.of("info", "cancel", "clear").contains(sub))
      throw problem("error.busy");
    switch (sub) {
      case "info" ->
          lang.send(
              p,
              "selection.info",
              Map.of("blocks", s.blocks().size(), "entities", s.entities().size()));
      case "clear" -> {
        clearSelection(p);
      }
      case "blocks" -> {
        int n = s.clearEntities();
        selections.changed(p);
        lang.send(p, "selection.filtered", Map.of("count", n));
      }
      case "entities" -> {
        int n = s.clearBlocks();
        selections.changed(p);
        lang.send(p, "selection.filtered", Map.of("count", n));
      }
      case "region" -> {
        String type = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "all";
        if (!Set.of("all", "blocks", "entities").contains(type))
          throw usage("/ds select region [blocks|entities|all]");
        try {
          selections
              .importRegion(p, type)
              .whenComplete(
                  (r, error) ->
                      Bukkit.getScheduler()
                          .runTask(
                              plugin,
                              () -> {
                                if (error != null) {
                                  if (!(unwrap(error)
                                      instanceof java.util.concurrent.CancellationException))
                                    handle(p, unwrap(error));
                                } else
                                  lang.send(
                                      p,
                                      "selection.region-imported",
                                      Map.of("blocks", r.blocks(), "entities", r.entities()));
                              }));
        } catch (IllegalStateException e) {
          throw problem(e.getMessage().equals("busy") ? "error.busy" : "error.region-incomplete");
        } catch (IllegalArgumentException e) {
          String[] bits = e.getMessage().split(":");
          throw problem(
              "error.region-too-large",
              Map.of(
                  "volume",
                  bits.length > 1 ? bits[1] : "?",
                  "limit",
                  plugin.settings().maxRegionVolume()));
        }
      }
      case "cancel" -> {
        lang.send(p, selections.cancelRegion(p) ? "selection.cancelled" : "selection.no-operation");
      }
      case "remove", "filter" -> {
        usage(a, 3, "/ds select remove <material|entity-type>");
        String value = a[2].toUpperCase(Locale.ROOT);
        Material m = Material.matchMaterial(value);
        int removed = 0;
        if (m != null)
          removed +=
              s.removeBlocks(
                  k -> {
                    World w = Bukkit.getWorld(k.worldId());
                    return w != null && w.getBlockAt(k.x(), k.y(), k.z()).getType() == m;
                  });
        EntityType type;
        try {
          type = EntityType.valueOf(value);
        } catch (Exception e) {
          type = null;
        }
        if (type != null) {
          EntityType finalType = type;
          removed +=
              s.removeEntitiesByType(
                  id -> {
                    Entity e = Bukkit.getEntity(id);
                    return e == null || e.getType() == finalType;
                  });
        }
        selections.changed(p);
        lang.send(p, "selection.filtered", Map.of("count", removed));
      }
      case "invert" -> invert(p, s);
      default ->
          throw usage("/ds select <info|clear|region|blocks|entities|invert|remove|filter|cancel>");
    }
  }

  private void clear(CommandSender sender) {
    require(sender, "decoswap.select");
    clearSelection(player(sender));
  }

  private void deselect(CommandSender sender) {
    require(sender, "decoswap.select");
    Player player = player(sender);
    selections.deselect(player);
    lang.send(player, "selection.deselected");
  }

  private void clearSelection(Player player) {
    selections.cancelRegion(player);
    selections.get(player).clear();
    selections.changed(player);
    lang.send(player, "selection.clear");
  }

  private void invert(Player p, PlayerSelection s) {
    Location a = s.pos1(), b = s.pos2();
    if (a == null || b == null || a.getWorld() != b.getWorld())
      throw problem("error.region-incomplete");
    long volume =
        (Math.abs(a.getBlockX() - b.getBlockX()) + 1L)
            * (Math.abs(a.getBlockY() - b.getBlockY()) + 1L)
            * (Math.abs(a.getBlockZ() - b.getBlockZ()) + 1L);
    if (volume > plugin.settings().maxRegionVolume())
      throw problem(
          "error.region-too-large",
          Map.of("volume", volume, "limit", plugin.settings().maxRegionVolume()));
    List<BlockKey> keys = new ArrayList<>();
    for (int x = Math.min(a.getBlockX(), b.getBlockX());
        x <= Math.max(a.getBlockX(), b.getBlockX());
        x++)
      for (int y = Math.min(a.getBlockY(), b.getBlockY());
          y <= Math.max(a.getBlockY(), b.getBlockY());
          y++)
        for (int z = Math.min(a.getBlockZ(), b.getBlockZ());
            z <= Math.max(a.getBlockZ(), b.getBlockZ());
            z++)
          if (!a.getWorld().getBlockAt(x, y, z).getType().isAir())
            keys.add(new BlockKey(a.getWorld().getUID(), x, y, z));
    s.invertBlocks(keys, plugin.settings().maxBlocks());
    selections.changed(p);
  }

  private void undo(CommandSender sender) {
    require(sender, "decoswap.select");
    Player p = player(sender);
    if (selections.isScanning(p)) throw problem("error.busy");
    boolean ok = selections.get(p).undo();
    if (ok) selections.changed(p);
    lang.send(p, ok ? "selection.undo" : "selection.undo-empty");
  }

  private void anchor(CommandSender sender, String[] a) {
    require(sender, "decoswap.anchor");
    Player p = player(sender);
    String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "info";
    PlayerSelection s = selections.get(p);
    if (sub.equals("set")) {
      s.anchor(Anchor.from(p.getLocation()));
      selections.changed(p);
      Anchor n = s.anchor();
      lang.send(
          p,
          "anchor.set",
          Map.of("x", fmt(n.x()), "y", fmt(n.y()), "z", fmt(n.z()), "facing", n.cardinal().name()));
    } else if (sub.equals("info")) {
      Anchor n = s.anchor();
      if (n == null) throw problem("error.no-anchor");
      lang.send(
          p,
          "anchor.info",
          Map.of(
              "world",
              n.worldName(),
              "x",
              fmt(n.x()),
              "y",
              fmt(n.y()),
              "z",
              fmt(n.z()),
              "yaw",
              fmt(n.yaw()),
              "pitch",
              fmt(n.pitch())));
    } else if (sub.equals("clear")) {
      s.clearAnchor();
      selections.changed(p);
      lang.send(p, "anchor.cleared");
    } else throw usage("/ds anchor <set|info|clear>");
  }

  private void decoration(CommandSender sender, String[] a) throws Exception {
    usage(a, 2, "/ds decoration <create|save|update|edit|delete|info|list|pack|deploy|restore>");
    String sub = a[1].toLowerCase(Locale.ROOT);
    if (sub.equals("list")) {
      listDecorations(sender);
      return;
    }
    usage(a, 3, "/ds decoration " + sub + " <name>");
    String[] alias = new String[a.length - 2];
    alias[0] = a[2];
    if (a.length > 3) System.arraycopy(a, 3, alias, 1, a.length - 3);
    switch (sub) {
      case "create" -> {
        require(sender, "decoswap.decoration.create");
        save(sender, prepend("create", alias), false, false);
      }
      case "save" -> save(sender, prepend("save", alias), false, false);
      case "update" -> save(sender, prepend("save", alias), false, true);
      case "edit" -> edit(sender, prepend("edit", alias));
      case "pack" -> save(sender, prepend("pack", alias), true, true);
      case "deploy" -> deploy(sender, prepend("deploy", alias));
      case "restore" -> restore(sender, prepend("restore", alias));
      case "delete" -> delete(sender, a[2]);
      case "info" -> info(sender, a[2]);
      default ->
          throw usage("/ds decoration <create|save|update|edit|delete|info|list|pack|deploy|restore>");
    }
  }

  private void edit(CommandSender sender, String[] a) {
    require(sender, "decoswap.decoration.update");
    require(sender, "decoswap.select");
    Player player = player(sender);
    if (selections.isScanning(player)) throw problem("error.busy");
    usage(a, 2, "/ds edit <name|cancel>");
    if (a[1].equalsIgnoreCase("cancel")) {
      if (!selections.cancelEdit(player)) {
        lang.send(player, "edit.none");
        return;
      }
      selections.get(player).clear();
      selections.changed(player);
      lang.send(player, "edit.cancelled");
      return;
    }
    Decoration decoration = find(a[1]);
    if (deployments.isBusy(decoration.uuid())) throw problem("error.busy");
    PlayerSelection loaded =
        decorationService.resolveExistingSelection(decoration, new PlayerSelection());
    if (loaded.blocks().isEmpty() && loaded.entities().isEmpty())
      throw problem("error.edit-inactive");
    PlayerSelection selection = selections.get(player);
    selection.replace(loaded.blocks(), loaded.entities(), decoration.homeAnchor());
    selections.beginEdit(player, decoration.id());
    selections.clearChanges(player, decoration.id());
    selections.changed(player);
    lang.send(
        player,
        "edit.started",
        Map.of(
            "name",
            decoration.displayName(),
            "blocks",
            selection.blocks().size(),
            "entities",
            selection.entities().size()));
  }

  private void save(CommandSender sender, String[] a, boolean pack, boolean update) {
    boolean hideAfterSave = contains(a, "--hide") || contains(a, "hide");
    boolean removeAfterSave = pack || hideAfterSave;
    update = update || hideAfterSave;
    require(
        sender,
        removeAfterSave
            ? "decoswap.decoration.pack"
            : update
                ? "decoswap.decoration.update"
                : a[0].equalsIgnoreCase("create")
                    ? "decoswap.decoration.create"
                    : "decoswap.decoration.save");
    Player p = player(sender);
    usage(a, 2, "/ds " + (removeAfterSave ? "pack" : "save") + " <name> [--hide]");
    boolean requestedUpdate = update;
    PlayerSelection selection = selections.get(p);
    if (selections.isScanning(p)) throw problem("error.busy");
    if (selection.mode() == SelectionMode.REGION) {
      if (!selection.hasCompleteRegion())
        throw problem("error.region-incomplete");
      if (!selection.hasPendingRegion()) {
        savePrepared(p, a, removeAfterSave, requestedUpdate);
        return;
      }
      try {
        selections
            .importRegion(p, "all")
            .whenComplete(
                (result, error) ->
                    Bukkit.getScheduler()
                        .runTask(
                            plugin,
                            () -> {
                              if (error != null) {
                                if (!(unwrap(error)
                                    instanceof java.util.concurrent.CancellationException))
                                  handle(p, unwrap(error));
                                return;
                              }
                              lang.send(
                                  p,
                                  "selection.region-imported",
                                  Map.of(
                                      "blocks", result.blocks(), "entities", result.entities()));
                              try {
                                savePrepared(p, a, removeAfterSave, requestedUpdate);
                              } catch (CommandProblem problem) {
                                if (!problem.key.isEmpty())
                                  lang.send(p, problem.key, problem.values);
                              } catch (Exception saveError) {
                                handle(p, saveError);
                              }
                            }));
      } catch (IllegalStateException e) {
        throw problem(e.getMessage().equals("busy") ? "error.busy" : "error.region-incomplete");
      } catch (IllegalArgumentException e) {
        String[] bits = e.getMessage().split(":");
        throw problem(
            "error.region-too-large",
            Map.of(
                "volume",
                bits.length > 1 ? bits[1] : "?",
                "limit",
                plugin.settings().maxRegionVolume()));
      }
      return;
    }
    savePrepared(p, a, removeAfterSave, requestedUpdate);
  }

  private void savePrepared(
      Player p, String[] a, boolean removeAfterSave, boolean update) {
    if (!update
        && !a[0].equalsIgnoreCase("create")
        && decorations.find(a[1]).isPresent()
        && !contains(a, "--new")) update = true;
    boolean overwrite = update || contains(a, "--overwrite") || contains(a, "--force");
    boolean keep = contains(a, "--keep-world");
    PlayerSelection selection = selections.get(p);
    Decoration existing = decorations.find(a[1]).orElse(null);
    boolean editing = existing != null && selections.isEditing(p, existing.id());
    List<Deployment> homeDeployments =
        existing == null ? List.of() : deployments.homeDeployments(existing);
    boolean activeHome = existing != null && deployments.isVisibleAtHome(existing);
    if (activeHome
        && editing
        && selection.anchor() != null
        && !sameAnchor(selection.anchor(), existing.homeAnchor()))
      throw problem("error.anchor-active");
    boolean mergeExisting = existing != null && !editing && !activeHome;
    PlayerSelection effectiveSelection =
        existing != null && activeHome && !editing
            ? decorationService.resolveExistingSelection(existing, selection)
            : selection;
    Set<BlockKey> packedBlocks = Set.copyOf(effectiveSelection.blocks());
    Set<UUID> packedEntities = Set.copyOf(effectiveSelection.entities());
    List<UUID> capturedEntities =
        effectiveSelection.entities().stream()
            .filter(id -> DecorationEntities.isCapturable(Bukkit.getEntity(id)))
            .toList();
    if (effectiveSelection.blocks().isEmpty() && effectiveSelection.entities().isEmpty())
      throw problem("error.no-selection");
    decorationService
        .save(p, a[1], effectiveSelection, overwrite, mergeExisting)
        .whenComplete(
            (d, error) ->
                Bukkit.getScheduler()
                    .runTask(
                        plugin,
                        () -> {
                          if (error != null) {
                            Throwable x = unwrap(error);
                            if (x instanceof java.nio.file.FileAlreadyExistsException)
                              lang.send(p, "save.exists", Map.of("name", a[1]));
                            else handle(p, x);
                            return;
                          }
                          CompletableFuture<Void> synchronizedDeployment =
                              !activeHome
                                  ? CompletableFuture.completedFuture(null)
                                  : deployments.synchronizeHomeDeployments(
                                      d,
                                      homeDeployments,
                                      capturedEntities);
                          synchronizedDeployment.whenComplete(
                              (unused, syncError) ->
                                  Bukkit.getScheduler()
                                      .runTask(
                                          plugin,
                                          () -> {
                                            if (syncError != null) {
                                              handle(p, unwrap(syncError));
                                              return;
                                            }
                                            finishSavedDecoration(
                                                p,
                                                d,
                                                selection,
                                                packedBlocks,
                                                packedEntities,
                                                homeDeployments,
                                                removeAfterSave,
                                                keep,
                                                false);
                                          }));
                        }));
  }

  private void finishSavedDecoration(
      Player player,
      Decoration decoration,
      PlayerSelection selection,
      Set<BlockKey> savedBlocks,
      Set<UUID> savedEntities,
      List<Deployment> homeDeployments,
      boolean removeAfterSave,
      boolean keepWorld,
      boolean worldHandled) {
    if (removeAfterSave
        && !keepWorld
        && !worldHandled
        && !homeDeployments.isEmpty()) {
      restoreAll(homeDeployments, player)
          .whenComplete(
              (unused, error) ->
                  Bukkit.getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            if (error != null) {
                              handle(player, unwrap(error));
                              return;
                            }
                            finishSavedDecoration(
                                player,
                                decoration,
                                selection,
                                savedBlocks,
                                savedEntities,
                                homeDeployments,
                                true,
                                false,
                                true);
                          }));
      return;
    }
    if (removeAfterSave && !keepWorld && !worldHandled && homeDeployments.isEmpty())
      decorationService.removeSelected(savedBlocks, savedEntities);

    Bukkit.getPluginManager()
        .callEvent(
            removeAfterSave
                ? new es.mrdino.decoswap.api.event.DecorationPackEvent(decoration, player)
                : new es.mrdino.decoswap.api.event.DecorationSaveEvent(decoration, player));
    for (Player online : Bukkit.getOnlinePlayers())
      selections.clearChanges(online, decoration.id());
    selections.finishEdit(player, decoration.id());
    if (removeAfterSave && !keepWorld) {
      selection.clear();
      selections.changed(player);
      if (homeDeployments.isEmpty()) lang.send(player, "pack.warning");
      lang.send(player, "pack.success", Map.of("name", decoration.displayName()));
      return;
    }
    selections.clearChanges(player);
    lang.send(
        player,
        "save.success",
        Map.of(
            "name",
            decoration.displayName(),
            "blocks",
            decoration.blockCount(),
            "entities",
            decoration.entityCount()));
  }

  private CompletableFuture<Void> restoreAll(List<Deployment> deploymentsToRestore, Player actor) {
    List<Deployment> ordered = new ArrayList<>(deploymentsToRestore);
    ordered.sort(Comparator.comparing(Deployment::createdAt).reversed());
    CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
    for (Deployment deployment : ordered)
      chain =
          chain.thenCompose(
              unused -> this.deployments.restoreOnly(deployment, actor, true).thenAccept(result -> {}));
    return chain;
  }

  private void delete(CommandSender sender, String name) throws Exception {
    require(sender, "decoswap.decoration.delete");
    Decoration d = find(name);
    deployments.detachDecoration(d);
    decorations.delete(d.id());
    for (DecorationGroup g : groups.all()) g.remove(d.id());
    groups.save();
    for (Player online : Bukkit.getOnlinePlayers()) {
      selections.finishEdit(online, d.id());
      selections.clearChanges(online, d.id());
    }
    lang.send(sender, "delete.success", Map.of("name", d.displayName()));
  }

  private void changes(CommandSender sender, String[] a) {
    require(sender, "decoswap.decoration.changes");
    Player p = player(sender);
    usage(a, 2, "/ds changes <name>");
    Decoration d = find(a[1]);
    if (!deployments.isVisibleAtHome(d)) throw problem("error.not-active");
    try {
      DecorationChanges report = decorationService.detectChanges(p, d, new PlayerSelection());
      selections.showChanges(p, report);
      if (report.isEmpty()) {
        lang.send(p, "changes.none", Map.of("name", d.displayName()));
        return;
      }
      lang.send(
          p,
          "changes.found",
          Map.of(
              "name",
              d.displayName(),
              "total",
              report.totalChanges(),
              "blocks",
              report.changedBlocks().size(),
              "entities",
              report.changedEntities().size(),
              "missing",
              report.missingEntities(),
              "additional",
              report.additionalEntities()));
      report.changedBlocks().stream()
          .limit(12)
          .forEach(
              key ->
                  lang.send(
                      p,
                      "changes.block",
                      Map.of(
                          "world",
                          Optional.ofNullable(Bukkit.getWorld(key.worldId()))
                              .map(World::getName)
                              .orElse("unknown"),
                          "x",
                          key.x(),
                          "y",
                          key.y(),
                          "z",
                          key.z())));
      report.entityDetails().stream()
          .limit(12)
          .forEach(
              change ->
                  lang.send(
                      p,
                      "changes.entity",
                      Map.of(
                          "name", change.name(),
                          "type", change.type(),
                          "world",
                          Optional.ofNullable(Bukkit.getWorld(change.location().worldId()))
                              .map(World::getName)
                              .orElse("unknown"),
                          "x", change.location().x(),
                          "y", change.location().y(),
                          "z", change.location().z(),
                          "status",
                          lang.component(
                              p,
                              "changes.status."
                                  + (change.missing()
                                      ? "missing"
                                      : change.additional() ? "additional" : "changed")))));
      lang.send(p, "changes.apply", Map.of("name", d.displayName(), "id", d.id()));
    } catch (Exception x) {
      handle(p, x);
    }
  }

  private void info(CommandSender sender, String name) {
    require(sender, "decoswap.decoration.info");
    Decoration d = find(name);
    lang.send(sender, "decoration.info", infoMap(d));
  }

  private void listDecorations(CommandSender sender) {
    require(sender, "decoswap.decoration.info");
    lang.send(sender, "decoration.list-header", Map.of("count", decorations.all().size()));
    for (Decoration d : decorations.all())
      lang.send(
          sender,
          "decoration.list-entry",
          Map.of(
              "name",
              d.displayName(),
              "blocks",
              d.blockCount(),
              "entities",
              d.entityCount(),
              "state",
              lang.component(
                  sender,
                  deployments.forDecoration(d.uuid()).isEmpty()
                      ? "state.inactive"
                      : "state.active")));
  }

  private void deploy(CommandSender sender, String[] a) {
    Player p = sender instanceof Player player ? player : null;
    usage(
        a,
        2,
        "/ds "
            + (a[0].equalsIgnoreCase("place") ? "place" : "deploy")
            + " <name> [home|here] [--rotation 0|90|180|270] [--force]");
    Decoration d = decorations.find(a[1]).orElse(null);
    if (d == null) {
      DecorationGroup group = groups.find(a[1]).orElse(null);
      if (group == null) throw problem("error.not-found", Map.of("name", a[1]));
      require(sender, "decoswap.group.deploy");
      groupService
          .deploy(group, p, forceArg(sender, a, "decoswap.deploy.force"))
          .whenComplete(
              (v, x) ->
                  Bukkit.getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            if (x != null) handle(sender, unwrap(x));
                            else
                              lang.send(
                                  sender, "group.deploy-success", Map.of("name", group.displayName()));
                          }));
      return;
    }
    require(sender, "decoswap.decoration.deploy");
    boolean here = contains(a, "here");
    int degrees = rotationArg(a, Integer.MIN_VALUE);
    Anchor target;
    Rotation rotation;
    if (here) {
      Location l = player(sender).getLocation();
      int desired = Math.floorMod(Math.round(l.getYaw() / 90f) * 90, 360);
      int home = Math.floorMod(Math.round(d.homeAnchor().yaw() / 90f) * 90, 360);
      int relative = degrees == Integer.MIN_VALUE ? Math.floorMod(desired - home, 360) : degrees;
      rotation = Rotation.ofDegrees(relative);
      target =
          new Anchor(
              l.getWorld().getUID(),
              l.getWorld().getName(),
              l.getX(),
              l.getY(),
              l.getZ(),
              d.homeAnchor().yaw(),
              d.homeAnchor().pitch());
    } else {
      rotation = Rotation.ofDegrees(degrees == Integer.MIN_VALUE ? 0 : degrees);
      target = d.homeAnchor();
    }
    boolean force = forceArg(sender, a, "decoswap.deploy.force");
    (force ? deployments.deployForced(d, target, rotation, p, null)
        : deployments.deploy(d, target, rotation, p, null, false))
        .whenComplete(
            (v, x) ->
                Bukkit.getScheduler()
                    .runTask(
                        plugin,
                        () -> {
                          if (x != null) handle(sender, unwrap(x));
                          else {
                            lang.send(
                                sender, "deploy.success", Map.of("name", d.displayName(), "id", v.id()));
                            sound(p, Sound.ENTITY_PLAYER_LEVELUP);
                          }
                        }));
  }

  private void restore(CommandSender sender, String[] a) {
    Player p = sender instanceof Player player ? player : null;
    usage(
        a,
        2,
        "/ds "
            + (a[0].equalsIgnoreCase("remove") ? "remove" : "restore")
            + " <name> [deployment-id] [--force]");
    Decoration d = decorations.find(a[1]).orElse(null);
    if (d == null) {
      DecorationGroup group = groups.find(a[1]).orElse(null);
      if (group == null) throw problem("error.not-found", Map.of("name", a[1]));
      require(sender, "decoswap.group.restore");
      groupService
          .restore(group, p, forceArg(sender, a, "decoswap.restore.force"))
          .whenComplete(
              (v, x) ->
                  Bukkit.getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            if (x != null) handle(sender, unwrap(x));
                            else
                              lang.send(
                                  sender, "group.restore-success", Map.of("name", group.displayName()));
                          }));
      return;
    }
    require(sender, "decoswap.decoration.restore");
    boolean force = forceArg(sender, a, "decoswap.restore.force");
    List<Deployment> matches = new ArrayList<>(deployments.forDecoration(d.uuid()));
    if (force) deployments.recovery().stream().map(TransactionJournal.Entry::deployment)
        .filter(deployment -> deployment.decorationId().equals(d.uuid()))
        .forEach(matches::add);
    if (matches.isEmpty()) {
      Optional<TransactionJournal.Entry> pending = deployments.recovery().stream()
          .filter(entry -> entry.deployment().decorationId().equals(d.uuid())).findFirst();
      if (pending.isPresent())
        throw problem("error.recovery-required", Map.of("name", d.id(), "id", pending.get().id()));
    }
    Deployment target = null;
    if (a.length > 2 && !a[2].startsWith("--")) {
      String reference = a[2].replace("-", "").toLowerCase(Locale.ROOT);
      List<Deployment> matchingIds = reference.length() < 4 ? List.of() : matches.stream()
          .filter(instance -> instance.id().toString().replace("-", "").startsWith(reference)).toList();
      if (matchingIds.isEmpty())
        throw problem("error.transaction-not-found", Map.of("reference", a[2]));
      if (matchingIds.size() > 1)
        throw problem("error.transaction-ambiguous", Map.of("reference", a[2]));
      target = matchingIds.getFirst();
    }
    if (target == null) {
      if (matches.isEmpty()) throw problem("error.not-active");
      if (matches.size() > 1) throw problem("error.ambiguous");
      target = matches.getFirst();
    }
    deployments
        .restore(target, p, force)
        .whenComplete(
            (v, x) ->
                Bukkit.getScheduler()
                    .runTask(
                        plugin,
                        () -> {
                          if (x != null) handle(sender, unwrap(x));
                          else {
                            lang.send(
                                sender,
                                "restore.success",
                                Map.of(
                                    "name",
                                    v.deployment().decorationName(),
                                    "missing",
                                    v.missingEntities()));
                            sound(p, Sound.ENTITY_PLAYER_LEVELUP);
                          }
                        }));
  }

  private void group(CommandSender sender, String[] a) throws Exception {
    usage(a, 2, "/ds group <create|delete|add|remove|info|list|deploy|restore|enable|disable>");
    String sub = a[1].toLowerCase(Locale.ROOT);
    if (sub.equals("list")) {
      require(sender, "decoswap.group.edit");
      lang.send(sender, "group.list-header", Map.of("count", groups.all().size()));
      for (DecorationGroup g : groups.all())
        lang.send(
            sender,
            "group.list-entry",
            Map.of("name", g.displayName(), "count", g.members().size()));
      return;
    }
    usage(a, 3, "/ds group " + sub + " <name>");
    switch (sub) {
      case "create" -> {
        require(sender, "decoswap.group.create");
        DecorationGroup g = groups.create(a[2]);
        lang.send(sender, "group.created", Map.of("name", g.displayName()));
      }
      case "delete" -> {
        require(sender, "decoswap.group.delete");
        DecorationGroup g = findGroup(a[2]);
        groups.delete(g.id());
        lang.send(sender, "group.deleted", Map.of("name", g.displayName()));
      }
      case "add", "remove" -> {
        require(sender, "decoswap.group.edit");
        usage(a, 4, "/ds group " + sub + " <group> <decoration>");
        DecorationGroup g = findGroup(a[2]);
        Decoration d = find(a[3]);
        boolean changed = sub.equals("add") ? g.add(d.id()) : g.remove(d.id());
        if (!changed)
          throw problem(
              sub.equals("add") ? "error.group-already-member" : "error.group-not-member",
              Map.of("group", g.displayName(), "decoration", d.displayName()));
        groups.save();
        lang.send(
            sender,
            sub.equals("add") ? "group.added" : "group.removed",
            Map.of("group", g.displayName(), "decoration", d.displayName()));
      }
      case "info" -> {
        require(sender, "decoswap.group.edit");
        DecorationGroup g = findGroup(a[2]);
        lang.send(
            sender,
            "group.info",
            Map.of(
                "name",
                g.displayName(),
                "count",
                g.members().size(),
                "members",
                String.join(", ", g.members())));
      }
      case "deploy", "place", "show", "enable" -> {
        require(sender, "decoswap.group.deploy");
        Player p = sender instanceof Player player ? player : null;
        DecorationGroup g = findGroup(a[2]);
        groupService
            .deploy(g, p, forceArg(sender, a, "decoswap.deploy.force"))
            .whenComplete(
                (v, x) ->
                    Bukkit.getScheduler()
                        .runTask(
                            plugin,
                            () -> {
                              if (x != null) handle(sender, unwrap(x));
                              else
                                lang.send(
                                    sender, "group.deploy-success", Map.of("name", g.displayName()));
                            }));
      }
      case "restore", "hide", "disable" -> {
        require(sender, "decoswap.group.restore");
        Player p = sender instanceof Player player ? player : null;
        DecorationGroup g = findGroup(a[2]);
        groupService
            .restore(g, p, forceArg(sender, a, "decoswap.restore.force"))
            .whenComplete(
                (v, x) ->
                    Bukkit.getScheduler()
                        .runTask(
                            plugin,
                            () -> {
                              if (x != null) handle(sender, unwrap(x));
                              else
                                lang.send(
                                    sender, "group.restore-success", Map.of("name", g.displayName()));
                            }));
      }
      default -> throw usage("/ds group <create|delete|add|remove|info|list|deploy|restore>");
    }
  }

  private void active(CommandSender sender) {
    require(sender, "decoswap.decoration.info");
    lang.send(sender, "active.header", Map.of("count", deployments.active().size()));
    for (Deployment d : deployments.active())
      lang.send(
          sender,
          deployments.isPhysicallyHidden(d) ? "active.hidden-entry" : "active.entry",
          Map.of(
              "name",
              d.decorationName(),
              "id",
              d.id(),
              "world",
              d.target().worldName(),
              "state",
              d.state(),
              "time",
              date(d.createdAt())));
  }

  private void status(CommandSender sender, String[] a) {
    usage(a, 2, "/ds status <decoration>");
    Decoration d = find(a[1]);
    List<UUID> pending = deployments.recovery().stream()
        .filter(e -> e.deployment().decorationId().equals(d.uuid()))
        .map(TransactionJournal.Entry::id).toList();
    if (!pending.isEmpty()) {
      lang.send(sender, "error.recovery-required", Map.of("name", d.displayName(), "id", pending.getFirst()));
      return;
    }
    List<Deployment> registered = deployments.forDecoration(d.uuid());
    long hidden = registered.stream().filter(deployments::isPhysicallyHidden).count();
    int visible = registered.size() - (int) hidden;
    if (visible > 0 || registered.isEmpty())
      lang.send(sender, visible == 0 ? "status.inactive" : "status.active",
          Map.of("name", d.displayName(), "count", visible));
    if (hidden > 0)
      lang.send(sender, "status.hidden", Map.of("name", d.displayName(), "count", hidden));
  }

  private void recovery(CommandSender sender, String[] a) {
    require(sender, "decoswap.recovery");
    String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "list";
    if (sub.equals("list")) {
      if (deployments.recovery().isEmpty()) {
        lang.send(sender, "recovery.none");
        return;
      }
      lang.send(sender, "recovery.header", Map.of("count", deployments.recovery().size()));
      for (TransactionJournal.Entry e : deployments.recovery())
        lang.send(
            sender,
            "recovery.entry",
            Map.of(
                "id",
                e.id(),
                "type",
                e.type(),
                "state",
                e.state(),
                "decoration",
                e.deployment().decorationName()));
      return;
    }
    if (!Set.of("inspect", "rollback", "accept").contains(sub))
      throw usage("/ds recovery <list|inspect|rollback|accept>");
    usage(a, 3, "/ds recovery <inspect|rollback|accept> <name|id-prefix|id>");
    TransactionJournal.Entry entry = resolveTransaction(a[2],
        sub.equals("inspect") ? deployments.transactions() : deployments.recovery());
    UUID id = entry.id();
    if (sub.equals("inspect")) {
      lang.send(
          sender,
          "recovery.info",
          Map.of(
              "id",
              id,
              "type",
              entry.type(),
              "state",
              entry.state(),
              "decoration",
              entry.deployment().decorationName(),
              "deployment",
              entry.deployment().id(),
              "updated",
              entry.updated(),
              "error",
              entry.error()));
    } else if (sub.equals("accept")) {
      if (deployments.recoveryAccept(id)) lang.send(sender, "recovery.accepted", Map.of("id", id));
      else throw problem("error.operation", Map.of("reason", "Could not archive recovery data"));
    } else if (sub.equals("rollback")) {
      Player p = sender instanceof Player player ? player : null;
      deployments
          .recoveryRollback(id, p)
          .whenComplete(
              (v, x) ->
                  Bukkit.getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            if (x != null) handle(sender, unwrap(x));
                            else
                              lang.send(
                                  sender,
                                  "restore.success",
                                  Map.of(
                                      "name",
                                      v.deployment().decorationName(),
                                      "missing",
                                      v.missingEntities()));
                          }));
      lang.send(sender, "recovery.rollback-started", Map.of("id", id));
    } else throw usage("/ds recovery <list|inspect|rollback|accept>");
  }

  private void inspect(CommandSender sender, String[] args) {
    String[] expanded = new String[args.length + 1];
    expanded[0] = "recovery";
    expanded[1] = "inspect";
    System.arraycopy(args, 1, expanded, 2, args.length - 1);
    recovery(sender, expanded);
  }

  private TransactionJournal.Entry resolveTransaction(
      String reference, Collection<TransactionJournal.Entry> entries) {
    Optional<TransactionJournal.Entry> exact = entries.stream()
        .filter(entry -> entry.id().toString().equalsIgnoreCase(reference)).findFirst();
    if (exact.isPresent()) return exact.get();
    String name = Names.normalize(reference);
    List<TransactionJournal.Entry> matches = entries.stream()
        .filter(entry -> !name.isBlank()
            && name.equals(Names.normalize(entry.deployment().decorationName()))).toList();
    if (matches.isEmpty() && reference.length() >= 4) {
      String prefix = reference.replace("-", "").toLowerCase(Locale.ROOT);
      matches = entries.stream().filter(entry ->
          entry.id().toString().replace("-", "").startsWith(prefix)).toList();
    }
    if (matches.isEmpty())
      throw problem("error.transaction-not-found", Map.of("reference", reference));
    if (matches.size() > 1)
      throw problem("error.transaction-ambiguous", Map.of("reference", reference));
    return matches.getFirst();
  }

  private List<String> transactionSuggestions(Collection<TransactionJournal.Entry> entries) {
    List<String> suggestions = new ArrayList<>();
    for (TransactionJournal.Entry entry : entries) {
      suggestions.add(entry.id().toString());
      suggestions.add(Names.normalize(entry.deployment().decorationName()));
    }
    return suggestions.stream().distinct().toList();
  }

  private void language(CommandSender sender, String[] a) {
    Player p = player(sender);
    usage(a, 2, "/ds language <auto|en_US|es_ES>");
    if (a[1].equalsIgnoreCase("auto")) {
      lang.set(p, null);
      lang.send(p, "language.auto");
    } else {
      String locale =
          lang.available().stream().filter(x -> x.equalsIgnoreCase(a[1])).findFirst().orElse(null);
      if (locale == null) throw usage("/ds language <auto|en_US|es_ES>");
      lang.set(p, locale);
      lang.send(p, "language.changed", Map.of("language", locale));
    }
  }

  private void version(CommandSender s) {
    lang.send(
        s,
        "version.info",
        Map.of(
            "plugin",
            plugin.getPluginMeta().getVersion(),
            "minecraft",
            capabilities.minecraftVersion(),
            "paper",
            Bukkit.getVersion(),
            "adapter",
            capabilities.adapterName(),
            "easy",
            easy.enabled()
                ? lang.component(s, "value.enabled")
                    .append(
                        net.kyori.adventure.text.Component.text(
                            " (" + easy.detectedVersion() + ")"))
                : lang.component(s, "value.disabled"),
            "schema",
            BinaryCodec.SCHEMA_VERSION));
  }

  private void help(CommandSender s) {
    require(s, "decoswap.help");
    lang.send(s, "help.header");
    for (int i = 1; i <= 8; i++) s.sendMessage(lang.component(s, "help.line." + i));
  }

  private void handle(CommandSender sender, Throwable x) {
    if (x instanceof DeploymentEngine.ConflictResolutionException e) {
      plugin.getLogger().log(java.util.logging.Level.WARNING, e.getMessage(), e);
      lang.send(sender, "error.force-resolution", Map.of("name", e.decoration(), "id", e.id(),
          "reason", e.getCause() == null ? e.getMessage() : String.valueOf(e.getCause().getMessage())));
    } else if (x instanceof DeploymentEngine.OverlapException e) {
      lang.send(sender, "error.overlap", Map.of("count", e.count()));
      for (UUID id : e.blockers()) lang.send(sender, "deployment.inspect", Map.of("id", id));
    } else if (x instanceof DeploymentEngine.ActiveDeploymentException e) {
      lang.send(sender, "error.active");
      for (UUID id : e.ids()) lang.send(sender, "deployment.inspect", Map.of("id", id));
    } else if (x instanceof SelectionManager.SelectionLimitException e)
      lang.send(sender, "error.limit", Map.of("limit", e.limit()));
    else if (x instanceof DeploymentEngine.RecoveryRequiredException e)
      lang.send(sender, "error.recovery-required", Map.of("name", e.decoration(), "id", e.ids().getFirst()));
    else if (x instanceof DeploymentEngine.ConflictException e)
      lang.send(sender, "error.conflicts", Map.of("count", e.count(), "id", e.deploymentId()));
    else {
      String message = x.getMessage();
      if (message != null
          && Set.of("busy", "active", "not-active", "no-selection", "no-anchor", "selection-world", "xmaslights-required", "xmaslights-resave", "xmaslights-invalid", "selection-limit")
              .contains(message)) lang.send(sender, "error." + message);
      else if (message != null && message.startsWith("world-missing:"))
        lang.send(sender, "error.world-missing", Map.of("world", message.substring(14)));
      else {
        plugin.getLogger().log(
            java.util.logging.Level.WARNING,
            "Decoration operation failed for " + sender.getName(),
            x);
        lang.send(
            sender,
            "error.operation",
            Map.of("reason", message == null ? x.getClass().getSimpleName() : message));
      }
    }
  }

  private Decoration find(String n) {
    return decorations.find(n).orElseThrow(() -> problem("error.not-found", Map.of("name", n)));
  }

  private DecorationGroup findGroup(String n) {
    return groups.find(n).orElseThrow(() -> problem("error.group-not-found", Map.of("name", n)));
  }

  private Player player(CommandSender s) {
    if (s instanceof Player p) return p;
    throw problem("error.player-only");
  }

  private boolean allowed(CommandSender s, String p) {
    if (s.hasPermission(p) || s.hasPermission("decoswap.admin")) return true;
    lang.send(s, "error.no-permission");
    return false;
  }

  private void require(CommandSender s, String p) {
    if (!allowed(s, p)) throw new SilentProblem();
  }

  private void usage(String[] a, int n, String text) {
    if (a.length < n) throw usage(text);
  }

  private CommandProblem usage(String text) {
    return problem("error.usage", Map.of("usage", text));
  }

  private CommandProblem problem(String key) {
    return new CommandProblem(key, Map.of());
  }

  private CommandProblem problem(String key, Map<String, ?> v) {
    return new CommandProblem(key, v);
  }

  private boolean contains(String[] a, String v) {
    return Arrays.stream(a).filter(Objects::nonNull).anyMatch(x -> x.equalsIgnoreCase(v));
  }

  private boolean forceArg(CommandSender sender, String[] args, String permission) {
    boolean force = contains(args, "--force");
    if (force && !sender.hasPermission(permission)) throw problem("error.no-permission");
    return force;
  }

  private int rotationArg(String[] a, int fallback) {
    for (int i = 0; i < a.length - 1; i++)
      if (a[i].equalsIgnoreCase("--rotation"))
        try {
          return Integer.parseInt(a[i + 1]);
        } catch (Exception e) {
          throw problem("error.invalid-number", Map.of("value", a[i + 1]));
        }
    return fallback;
  }

  private boolean sameAnchor(Anchor first, Anchor second) {
    return first.worldId().equals(second.worldId())
        && Math.abs(first.x() - second.x()) < .01
        && Math.abs(first.y() - second.y()) < .01
        && Math.abs(first.z() - second.z()) < .01
        && Math.abs(first.yaw() - second.yaw()) < .01
        && Math.abs(first.pitch() - second.pitch()) < .01;
  }

  private String[] prepend(String first, String[] rest) {
    String[] r = new String[rest.length + 1];
    r[0] = first;
    System.arraycopy(rest, 0, r, 1, rest.length);
    return r;
  }

  private Throwable unwrap(Throwable t) {
    Throwable current = t;
    while ((current instanceof CompletionException
            || current instanceof java.util.concurrent.ExecutionException)
        && current.getCause() != null) current = current.getCause();
    return current;
  }

  private String fmt(double v) {
    return String.format(Locale.ROOT, "%.2f", v);
  }

  private String date(java.time.Instant i) {
    return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(i);
  }

  private void sound(Player p, Sound s) {
    if (p != null && plugin.settings().sounds()) p.playSound(p.getLocation(), s, .5f, 1.2f);
  }

  private Map<String, Object> infoMap(Decoration d) {
    return Map.of(
        "name",
        d.displayName(),
        "id",
        d.id(),
        "blocks",
        d.blockCount(),
        "entities",
        d.entityCount(),
        "world",
        d.homeAnchor().worldName(),
        "created",
        date(d.createdAt()),
        "updated",
        date(d.modifiedAt()),
        "checksum",
        d.checksum().substring(0, 12));
  }

  @Override
  public List<String> onTabComplete(
      CommandSender sender, Command command, String alias, String[] a) {
    if (a.length == 1)
      return match(
          a[0],
          List.of(
              "help",
              "guide",
              "book",
              "gui",
              "reload",
              "wand",
              "mode",
              "select",
              "clear",
              "deselect",
              "undo",
              "anchor",
              "save",
              "update",
              "edit",
              "pack",
              "delete",
              "info",
              "list",
              "changes",
              "check",
              "scan",
              "deploy",
              "place",
              "show",
              "restore",
              "remove",
              "hide",
              "group",
              "active",
              "status",
              "recovery",
              "inspect",
              "language",
              "version"));
    if (a.length == 2)
      return switch (a[0].toLowerCase(Locale.ROOT)) {
        case "mode" -> match(a[1], List.of("object", "region", "anchor"));
        case "select" ->
            match(
                a[1],
                List.of(
                    "info",
                    "clear",
                    "region",
                    "blocks",
                    "entities",
                    "invert",
                    "remove",
                    "filter",
                    "cancel"));
        case "anchor" -> match(a[1], List.of("set", "info", "clear"));
        case "save", "update", "pack" -> match(a[1], saveSuggestions(sender));
        case "decoration" ->
            match(
                a[1],
                List.of(
                    "create", "save", "update", "edit", "delete", "info", "list", "pack", "deploy",
                    "restore"));
        case "deploy",
            "place",
            "show",
            "restore",
            "remove",
            "hide",
            "changes",
            "check",
            "scan",
            "status",
            "info",
             "delete" ->
            match(a[1], decorations.all().stream().map(Decoration::id).toList());
        case "edit" -> {
          List<String> values =
              new ArrayList<>(decorations.all().stream().map(Decoration::id).toList());
          values.add("cancel");
          yield match(a[1], values);
        }
        case "group" ->
            match(
                a[1],
                List.of(
                    "create", "delete", "add", "remove", "info", "list", "deploy", "restore",
                    "place", "show", "enable", "disable", "hide"));
        case "recovery" -> match(a[1], List.of("list", "inspect", "rollback", "accept"));
        case "inspect" -> match(a[1], transactionSuggestions(deployments.transactions()));
        case "language" -> match(a[1], List.of("auto", "en_US", "es_ES"));
        default -> List.of();
      };
    if (a.length == 3 && a[0].equalsIgnoreCase("recovery")
        && Set.of("inspect", "rollback", "accept").contains(a[1].toLowerCase(Locale.ROOT)))
      return match(a[2], transactionSuggestions(a[1].equalsIgnoreCase("inspect")
          ? deployments.transactions() : deployments.recovery()));
    if (a.length == 3 && a[0].equalsIgnoreCase("group") && !a[1].equalsIgnoreCase("create"))
      return match(a[2], groups.all().stream().map(DecorationGroup::id).toList());
    if (a.length == 3
        && a[0].equalsIgnoreCase("decoration")
        && Set.of("save", "update", "pack").contains(a[1].toLowerCase(Locale.ROOT)))
      return match(a[2], saveSuggestions(sender));
    if (a.length == 4
        && a[0].equalsIgnoreCase("group")
        && (a[1].equalsIgnoreCase("add") || a[1].equalsIgnoreCase("remove"))) {
      DecorationGroup group = groups.find(a[2]).orElse(null);
      if (group == null) return List.of();
      Collection<String> values =
          a[1].equalsIgnoreCase("add")
              ? decorations.all().stream()
                  .map(Decoration::id)
                  .filter(id -> !group.members().contains(id))
                  .toList()
              : group.members();
      return match(a[3], values);
    }
    if (a.length == 3 && a[0].equalsIgnoreCase("select") && a[1].equalsIgnoreCase("region"))
      return match(a[2], List.of("all", "blocks", "entities"));
    return List.of();
  }

  private List<String> match(String prefix, Collection<String> values) {
    String p = prefix.toLowerCase(Locale.ROOT);
    return values.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(p)).sorted().toList();
  }

  private Collection<String> saveSuggestions(CommandSender sender) {
    if (sender instanceof Player player) {
      Optional<String> target = selections.editTarget(player);
      if (target.isPresent()) return List.of(target.get());
    }
    return decorations.all().stream().map(Decoration::id).toList();
  }

  private static class CommandProblem extends RuntimeException {
    final String key;
    final Map<String, ?> values;

    CommandProblem(String key, Map<String, ?> values) {
      this.key = key;
      this.values = values;
    }
  }

  private static final class SilentProblem extends CommandProblem {
    SilentProblem() {
      super("", Map.of());
    }
  }
}
