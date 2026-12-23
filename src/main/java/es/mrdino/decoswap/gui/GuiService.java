package es.mrdino.decoswap.gui;

import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.api.event.DecorationPackEvent;
import es.mrdino.decoswap.deployment.*;
import es.mrdino.decoswap.group.*;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.selection.SelectionManager;
import es.mrdino.decoswap.selection.SelectorTool;
import es.mrdino.decoswap.storage.DecorationRepository;
import es.mrdino.decoswap.util.Rotation;
import es.mrdino.decoswap.util.TextureReference;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class GuiService implements Listener {
  private static final int PAGE_SIZE = 45;
  private static final String HEAD_DECORATION =
      "143e0f73d8f447a573f33226fe4f9683b64dda42e7142c130b5b33c29f160183";
  private static final String HEAD_GROUP =
      "1f575bb54a2e9133aaa1310a14642f78a014fcc9360774171663d34db236ccc4";
  private static final String HEAD_ACTIVE =
      "505f7080eb7ad15a68ae161322cd2ba25da5d24cda452d0e88c8e496ebc6b7a0";
  private static final String HEAD_SELECTION =
      "73c3a9bdc8c40c42d841daeb71ea9e7d1c54ab31a23a2d926591d55514117e5d";
  private static final String HEAD_HELP =
      "46ba63344f49dd1c4f5488e926bf3d9e2b29916a6c50d610bb40a5273dc8c82";
  private static final String HEAD_BACK =
      "37aee9a75bf0df7897183015cca0b2a7d755c63388ff01752d5f4419fc645";
  private static final String HEAD_NEXT =
      "682ad1b9cb4dd21259c0d75aa315ff389c3cef752be3949338164bac84a96e";
  private static final String HEAD_CONFIRM =
      "a79a5c95ee17abfef45c8dc224189964944d560f19a44f19f8a46aef3fee4756";
  private static final String HEAD_CANCEL =
      "58f88f8c75f56d6de7f79b1afe1e5ba4e85190824c51cf1bd1c139eba5882001";
  private static final String ICON_CUSTOM = "__custom__";
  private static final String ICON_DEFAULT = "__default__";
  private static final List<GroupIcon> GROUP_ICONS =
      List.of(
          new GroupIcon(
              "gui.group-icon.christmas", "f0393a331ae7a2bda670736ff271ecf122f37bb81b56c27883a41444db9329dc"),
          new GroupIcon(
              "gui.group-icon.cap", "dd06f605114f78caaf282f9d1798cd7ccd6f2ed25b3a20510fee9d23ca3950c9"),
          new GroupIcon(
              "gui.group-icon.snowglobe", "186156d7f2132669c367ab89523c2e1b9866e40b2b891393744657f1c355"),
          new GroupIcon(
              "gui.group-icon.halloween", "c8622a3d53ccc78436c0f66004cb4b7729c466ea10065e839a06b6288bfda986"),
          new GroupIcon(
              "gui.group-icon.lantern", "55a96da10e9a1d00fd2ab72ed21fba75455b1085607858d2081455a25ddb3da0"));

  private final JavaPlugin plugin;
  private final LanguageService lang;
  private final GuideBookService guide;
  private final DecorationService decorationService;
  private final DecorationRepository decorations;
  private final GroupRepository groups;
  private final GroupService groupService;
  private final DeploymentEngine deployments;
  private final SelectionManager selections;
  private final SelectorTool selector;
  private final CustomHeadFactory heads;
  private final Map<UUID, String> iconPrompts = new HashMap<>();
  private final Set<UUID> pendingHides = new HashSet<>();

  public GuiService(
      JavaPlugin plugin,
      LanguageService lang,
      GuideBookService guide,
      DecorationService decorationService,
      DecorationRepository decorations,
      GroupRepository groups,
      GroupService groupService,
      DeploymentEngine deployments,
      SelectionManager selections,
      SelectorTool selector) {
    this.plugin = plugin;
    this.lang = lang;
    this.guide = guide;
    this.decorationService = decorationService;
    this.decorations = decorations;
    this.groups = groups;
    this.groupService = groupService;
    this.deployments = deployments;
    this.selections = selections;
    this.selector = selector;
    this.heads = new CustomHeadFactory(plugin);
  }

  public void openMain(Player p) {
    MenuHolder h = new MenuHolder(Menu.MAIN);
    Inventory inv = Bukkit.createInventory(h, 27, lang.component(p, "gui.main-title"));
    h.inventory = inv;
    inv.setItem(11, head(HEAD_DECORATION, lang.component(p, "gui.decorations")));
    inv.setItem(13, head(HEAD_GROUP, lang.component(p, "gui.groups")));
    inv.setItem(15, head(HEAD_ACTIVE, lang.component(p, "gui.active")));
    inv.setItem(20, head(HEAD_SELECTION, lang.component(p, "gui.selection")));
    inv.setItem(
        21,
        headLines(
            HEAD_CANCEL,
            lang.component(p, "gui.deselect"),
            lang.lines(p, "gui.deselect-lore")));
    inv.setItem(22, selectorIcon(p));
    inv.setItem(24, head(HEAD_HELP, lang.component(p, "gui.help")));
    p.openInventory(inv);
  }

  private void openDecorations(Player p) {
    openDecorations(p, 0);
  }

  private void openDecorations(Player p, int requestedPage) {
    List<Decoration> entries = List.copyOf(decorations.all());
    int page = validPage(requestedPage, entries.size());
    MenuHolder h = new MenuHolder(Menu.DECORATIONS);
    h.page = page;
    Inventory inv = Bukkit.createInventory(h, 54, lang.component(p, "gui.decoration-title"));
    h.inventory = inv;
    int slot = 0;
    for (Decoration d : page(entries, page)) {
      boolean tracked = deployments.isActiveAtHome(d);
      boolean visible = tracked && deployments.isVisibleAtHome(d);
      ItemStack icon =
          headLines(
              decorationTexture(d.id()),
              Component.text(d.displayName()),
              lang.lines(
                  p,
                  "gui.decoration-lore",
                  Map.of(
                      "blocks",
                      d.blockCount(),
                      "entities",
                      d.entityCount(),
                      "world",
                      d.homeAnchor().worldName(),
                       "state",
                       lang.component(
                           p,
                           tracked
                               ? visible
                                   ? "gui.decoration-state.visible"
                                   : "gui.decoration-state.hidden"
                               : "gui.decoration-state.saved"),
                       "right_action",
                       lang.component(
                           p,
                           tracked
                               ? "gui.decoration-right.restore"
                               : "gui.decoration-right.save-hide"),
                       "updated",
                      date(d.modifiedAt()))));
      inv.setItem(slot, icon);
      h.ids.put(slot, d.id());
      slot++;
    }
    navigation(inv, p, page, entries.size());
    p.openInventory(inv);
  }

  private void openGroups(Player p) {
    openGroups(p, 0);
  }

  private void openGroups(Player p, int requestedPage) {
    List<DecorationGroup> entries =
        groups.all().stream()
            .sorted(
                Comparator.comparing(DecorationGroup::displayName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    int page = validPage(requestedPage, entries.size());
    MenuHolder h = new MenuHolder(Menu.GROUPS);
    h.page = page;
    Inventory inv = Bukkit.createInventory(h, 54, lang.component(p, "gui.group-title"));
    h.inventory = inv;
    int slot = 0;
    for (DecorationGroup g : page(entries, page)) {
      inv.setItem(
          slot,
          headLines(
              g.iconTexture() == null ? HEAD_GROUP : g.iconTexture(),
              Component.text(g.displayName()),
              lang.lines(p, "gui.group-lore", Map.of("count", g.members().size()))));
      h.ids.put(slot, g.id());
      slot++;
    }
    navigation(inv, p, page, entries.size());
    p.openInventory(inv);
  }

  private void openGroupIcons(Player p, DecorationGroup group) {
    MenuHolder h = new MenuHolder(Menu.GROUP_ICONS);
    h.context = group.id();
    Inventory inv = Bukkit.createInventory(h, 27, lang.component(p, "gui.group-icon-title"));
    h.inventory = inv;
    int slot = 10;
    for (GroupIcon choice : GROUP_ICONS) {
      inv.setItem(
          slot,
        headLines(
            choice.texture(),
            lang.component(p, choice.labelKey()),
            lang.lines(p, "gui.group-icon-select")));
      h.ids.put(slot, choice.texture());
      slot++;
    }
    inv.setItem(
        16,
        headLines(
            group.iconTexture() == null ? HEAD_GROUP : group.iconTexture(),
            lang.component(p, "gui.group-icon-custom"),
            lang.lines(p, "gui.group-icon-custom-lore")));
    h.ids.put(16, ICON_CUSTOM);
    inv.setItem(
        17,
        headLines(
            HEAD_GROUP,
            lang.component(p, "gui.group-icon-default"),
            lang.lines(p, "gui.group-icon-default-lore")));
    h.ids.put(17, ICON_DEFAULT);
    inv.setItem(22, head(HEAD_BACK, lang.component(p, "gui.back")));
    p.openInventory(inv);
  }

  private void openActive(Player p) {
    openActive(p, 0);
  }

  private void openActive(Player p, int requestedPage) {
    List<Deployment> entries =
        deployments.active().stream()
            .sorted(Comparator.comparing(Deployment::createdAt).reversed())
            .toList();
    int page = validPage(requestedPage, entries.size());
    MenuHolder h = new MenuHolder(Menu.ACTIVE);
    h.page = page;
    Inventory inv = Bukkit.createInventory(h, 54, lang.component(p, "gui.active-title"));
    h.inventory = inv;
    int slot = 0;
    for (Deployment d : page(entries, page)) {
      Decoration decoration = decorations.findByUuid(d.decorationId()).orElse(null);
      inv.setItem(
          slot,
          headLines(
              decoration == null ? HEAD_ACTIVE : decorationTexture(decoration.id()),
              Component.text(d.decorationName()),
              lang.lines(
                  p,
                  "gui.active-lore",
                  Map.of(
                      "world",
                      d.target().worldName(),
                      "state",
                      d.state(),
                      "time",
                      date(d.createdAt())))));
      h.ids.put(slot, d.id().toString());
      slot++;
    }
    navigation(inv, p, page, entries.size());
    p.openInventory(inv);
  }

  private void confirmDelete(Player p, String id, int returnPage) {
    MenuHolder h = new MenuHolder(Menu.CONFIRM);
    h.context = id;
    h.page = returnPage;
    Inventory inv = Bukkit.createInventory(h, 27, lang.component(p, "gui.confirm-title"));
    h.inventory = inv;
    inv.setItem(11, head(HEAD_CONFIRM, lang.component(p, "gui.confirm")));
    inv.setItem(15, head(HEAD_CANCEL, lang.component(p, "gui.cancel")));
    p.openInventory(inv);
  }

  @EventHandler
  public void click(InventoryClickEvent e) {
    if (!(e.getInventory().getHolder(false) instanceof MenuHolder h)
        || !(e.getWhoClicked() instanceof Player p)) return;
    e.setCancelled(true);
    int slot = e.getRawSlot();
    if (slot < 0 || slot >= e.getInventory().getSize()) return;
    if (h.menu != Menu.CONFIRM && slot == 49) {
      openMain(p);
      return;
    }
    if (h.menu != Menu.CONFIRM && (slot == 45 || slot == 53)) {
      int page = h.page + (slot == 45 ? -1 : 1);
      switch (h.menu) {
        case DECORATIONS -> openDecorations(p, page);
        case GROUPS -> openGroups(p, page);
        case ACTIVE -> openActive(p, page);
        default -> {
          return;
        }
      }
      return;
    }
    if (h.menu == Menu.MAIN) {
      switch (slot) {
        case 11 -> openDecorations(p);
        case 13 -> openGroups(p);
        case 15 -> openActive(p);
        case 20 -> {
          var s = selections.get(p);
          lang.send(
              p,
              "selection.info",
              Map.of("blocks", s.blocks().size(), "entities", s.entities().size()));
          p.closeInventory();
        }
        case 21 -> {
          if (!has(p, "decoswap.select")) return;
          selections.deselect(p);
          lang.send(p, "selection.deselected");
          p.closeInventory();
        }
        case 22 -> {
          if (!has(p, "decoswap.wand")) return;
          p.getInventory()
              .addItem(selector.create(p))
              .values()
              .forEach(item -> p.getWorld().dropItemNaturally(p.getLocation(), item));
          lang.send(p, "wand.received");
          p.closeInventory();
        }
        case 24 -> {
          p.closeInventory();
          guide.open(p);
        }
      }
      return;
    }
    if (h.menu == Menu.GROUP_ICONS) {
      if (slot == 22 && h.context != null) {
        openGroups(p);
        return;
      }
      String texture = h.ids.get(slot);
      if (texture == null || h.context == null || !has(p, "decoswap.group.edit")) return;
      if (ICON_CUSTOM.equals(texture)) {
        iconPrompts.put(p.getUniqueId(), h.context);
        p.closeInventory();
        lang.send(p, "gui.group-icon-prompt");
      } else {
        saveGroupIcon(p, h.context, ICON_DEFAULT.equals(texture) ? null : texture);
      }
      return;
    }
    String id = h.ids.get(slot);
    if (h.menu == Menu.DECORATIONS && id != null) {
      Decoration d = decorations.find(id).orElse(null);
      if (d == null) return;
      if (e.isShiftClick() && e.isRightClick()) {
        if (!has(p, "decoswap.decoration.delete")) return;
        confirmDelete(p, id, h.page);
      } else if (e.getClick() == ClickType.MIDDLE) {
        if (!has(p, "decoswap.decoration.changes")) return;
        if (!deployments.isVisibleAtHome(d)) {
          lang.send(p, "error.not-active");
          return;
        }
        try {
          DecorationChanges report = decorationService.detectChanges(p, d, new PlayerSelection());
          selections.showChanges(p, report);
          if (report.isEmpty()) lang.send(p, "changes.none", Map.of("name", d.displayName()));
          else
            lang.send(
                p,
                "changes.found",
                Map.of(
                    "name", d.displayName(),
                    "total", report.totalChanges(),
                    "blocks", report.changedBlocks().size(),
                    "entities", report.changedEntities().size(),
                    "missing", report.missingEntities(),
                    "additional", report.additionalEntities()));
        } catch (Exception x) {
          error(p, x);
        }
      } else if (e.isShiftClick() && e.isLeftClick()) {
        if (!has(p, "decoswap.decoration.info")) return;
        lang.send(p, "decoration.info", info(d));
      } else if (e.isRightClick()) {
        hideDecoration(p, d);
      } else if (e.getClick() == ClickType.LEFT) placeDecoration(p, d);
    } else if (h.menu == Menu.GROUPS && id != null) {
      DecorationGroup g = groups.find(id).orElse(null);
      if (g == null) return;
      if (e.isShiftClick() && e.isLeftClick()) {
        if (!has(p, "decoswap.group.edit")) return;
        openGroupIcons(p, g);
        return;
      }
      p.closeInventory();
      if (e.isRightClick()) {
        if (!has(p, "decoswap.group.restore")) return;
        groupService
            .restore(g, p)
            .whenComplete(
                (v, x) -> message(p, x, "group.restore-success", Map.of("name", g.displayName())));
      } else {
        if (!has(p, "decoswap.group.deploy")) return;
        groupService
            .deploy(g, p)
            .whenComplete(
                (v, x) -> message(p, x, "group.deploy-success", Map.of("name", g.displayName())));
      }
    } else if (h.menu == Menu.ACTIVE && id != null) {
      if (!has(p, "decoswap.decoration.restore")) return;
      try {
        Deployment d =
            deployments.active().stream()
                .filter(x -> x.id().equals(UUID.fromString(id)))
                .findFirst()
                .orElse(null);
        p.closeInventory();
        if (d != null)
          deployments.restore(d, p, false).whenComplete((v, x) -> messageRestore(p, null, v, x));
      } catch (Exception ignored) {
      }
    } else if (h.menu == Menu.CONFIRM) {
      if (slot == 11 && h.context != null) {
        if (!has(p, "decoswap.decoration.delete")) return;
        try {
          Decoration d = decorations.find(h.context).orElse(null);
          if (d != null) {
            deployments.detachDecoration(d);
            for (DecorationGroup group : groups.all()) group.remove(d.id());
            groups.save();
            for (Player online : Bukkit.getOnlinePlayers()) {
              selections.finishEdit(online, d.id());
              selections.clearChanges(online, d.id());
            }
          }
          decorations.delete(h.context);
          lang.send(
              p,
              "delete.success",
              Map.of("name", d == null ? h.context : d.displayName()));
          p.closeInventory();
        } catch (Exception x) {
          error(p, x);
        }
      } else if (slot == 15) openDecorations(p, h.page);
    }
  }

  @EventHandler
  public void iconChat(AsyncPlayerChatEvent e) {
    String groupId = iconPrompts.remove(e.getPlayer().getUniqueId());
    if (groupId == null) return;
    e.setCancelled(true);
    String message = e.getMessage().trim();
    Bukkit.getScheduler()
        .runTask(plugin, () -> applyIconInput(e.getPlayer(), groupId, message));
  }

  @EventHandler
  public void iconQuit(PlayerQuitEvent e) {
    iconPrompts.remove(e.getPlayer().getUniqueId());
  }

  private void applyIconInput(Player player, String groupId, String input) {
    if (input.equalsIgnoreCase("cancel")) {
      lang.send(player, "gui.group-icon-cancelled");
      openGroups(player);
      return;
    }
    String hash = TextureReference.hash(input).orElse(null);
    if (hash == null) {
      lang.send(player, "gui.group-icon-invalid");
      openGroups(player);
      return;
    }
    saveGroupIcon(player, groupId, hash);
  }

  private void saveGroupIcon(Player player, String groupId, String texture) {
    DecorationGroup group = groups.find(groupId).orElse(null);
    if (group == null) return;
    group.iconTexture(texture);
    try {
      groups.save();
      lang.send(player, "gui.group-icon-saved", Map.of("name", group.displayName()));
      openGroups(player);
    } catch (Exception error) {
      error(player, error);
    }
  }

  private void placeDecoration(Player player, Decoration decoration) {
    if (!has(player, "decoswap.decoration.deploy")) return;
    if (reportRecovery(player, decoration)) return;
    if (pendingHides.contains(decoration.uuid()) || deployments.isBusy(decoration.uuid())) {
      lang.send(player, "error.busy");
      return;
    }
    if (deployments.isVisibleAtHome(decoration)) {
      lang.send(player, "error.active");
      for (Deployment deployment : deployments.homeDeployments(decoration))
        lang.send(player, "deployment.inspect", Map.of("id", deployment.id()));
      return;
    }
    player.closeInventory();
    deployments
        .deploy(decoration, decoration.homeAnchor(), Rotation.NONE, player, null, false)
        .whenComplete((result, error) -> messageDeploy(player, decoration, result, error));
  }

  private void hideDecoration(Player player, Decoration decoration) {
    if (reportRecovery(player, decoration)) return;
    if (pendingHides.contains(decoration.uuid()) || deployments.isBusy(decoration.uuid())) {
      lang.send(player, "error.busy");
      return;
    }
    List<Deployment> home = new ArrayList<>(deployments.homeDeployments(decoration));
    if (home.isEmpty()) {
      if (!has(player, "decoswap.decoration.pack")) return;
      player.closeInventory();
      hideSavedOriginal(player, decoration, 0);
      return;
    }
    if (!has(player, "decoswap.decoration.restore")) return;
    player.closeInventory();
    home.sort(Comparator.comparing(Deployment::createdAt).reversed());
    CompletableFuture<Integer> restored = CompletableFuture.completedFuture(0);
    for (Deployment deployment : home)
      restored =
          restored.thenCompose(
              missing ->
                  deployments
                      .restoreOnly(deployment, player, deployments.isPhysicallyHidden(deployment))
                      .thenApply(result -> missing + result.missingEntities()));
    restored.whenComplete(
        (missing, error) ->
            Bukkit.getScheduler()
                .runTask(
                    plugin,
                    () -> {
                      if (error != null) error(player, error);
                      else hideSavedOriginal(player, decoration, missing);
                    }));
  }

  private void hideSavedOriginal(Player player, Decoration decoration, int missingEntities) {
    try {
      PlayerSelection selected = decorationService.homeSelectionForHide(decoration);
      if (selected.blocks().isEmpty() && selected.entities().isEmpty()) {
        if (missingEntities > 0)
          lang.send(
              player,
              "restore.success",
              Map.of("name", decoration.displayName(), "missing", missingEntities));
        else lang.send(player, "gui.decoration-hidden", Map.of("name", decoration.displayName()));
        return;
      }
      if (!has(player, "decoswap.decoration.pack")) return;
      if (!pendingHides.add(decoration.uuid())) {
        lang.send(player, "error.busy");
        return;
      }
      decorationService
          .save(player, decoration.displayName(), selected, true, false)
          .whenComplete(
              (saved, failure) ->
                  Bukkit.getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            try {
                              if (failure != null) {
                                error(player, failure);
                                return;
                              }
                              if (deployments.isActiveAtHome(saved)
                                  || deployments.isBusy(saved.uuid()))
                                throw new IllegalStateException("busy");
                              PlayerSelection current = decorationService.homeSelectionForHide(saved);
                              if (!current.blocks().equals(selected.blocks())
                                  || !current.entities().equals(selected.entities()))
                                throw new IllegalStateException("incomplete-home-decoration");
                              decorationService.removeSelected(
                                  Set.copyOf(selected.blocks()), Set.copyOf(selected.entities()));
                              Bukkit.getPluginManager()
                                  .callEvent(new DecorationPackEvent(saved, player));
                              for (Player online : Bukkit.getOnlinePlayers())
                                selections.clearChanges(online, saved.id());
                              selections.deselect(player);
                              lang.send(player, "pack.success", Map.of("name", saved.displayName()));
                            } catch (Exception failureDuringHide) {
                              error(player, failureDuringHide);
                            } finally {
                              pendingHides.remove(decoration.uuid());
                            }
                          }));
    } catch (IllegalStateException error) {
      if ("incomplete-home-decoration".equals(error.getMessage()))
        lang.send(player, "gui.decoration-incomplete");
      else error(player, error);
    } catch (Exception error) {
      error(player, error);
    }
  }

  private void messageDeploy(Player p, Decoration d, Deployment v, Throwable x) {
    Bukkit.getScheduler()
        .runTask(
            plugin,
            () -> {
              if (x != null) error(p, x);
              else
                lang.send(
                    p, "deploy.success", Map.of("name", d.displayName(), "id", v.id()));
            });
  }

  private void messageRestore(
      Player p, Decoration d, DeploymentEngine.RestoreResult v, Throwable x) {
    Bukkit.getScheduler()
        .runTask(
            plugin,
            () -> {
              if (x != null) error(p, x);
              else
                lang.send(
                    p,
                    "restore.success",
                    Map.of(
                        "name", v.deployment().decorationName(), "missing", v.missingEntities()));
            });
  }

  private void message(Player p, Throwable x, String key, Map<String, ?> values) {
    Bukkit.getScheduler()
        .runTask(
            plugin,
            () -> {
              if (x != null) error(p, x);
              else lang.send(p, key, values);
            });
  }

  private void error(Player p, Throwable t) {
    Throwable x = t;
    while ((x instanceof java.util.concurrent.CompletionException
            || x instanceof java.util.concurrent.ExecutionException)
        && x.getCause() != null) x = x.getCause();
    if (x instanceof IllegalStateException
        && "incomplete-home-decoration".equals(x.getMessage()))
      lang.send(p, "gui.decoration-incomplete");
    else if (x instanceof DeploymentEngine.OverlapException o) {
      lang.send(p, "error.overlap", Map.of("count", o.count()));
      for (UUID id : o.blockers()) lang.send(p, "deployment.inspect", Map.of("id", id));
    } else if (x instanceof DeploymentEngine.ActiveDeploymentException e) {
      lang.send(p, "error.active");
      for (UUID id : e.ids()) lang.send(p, "deployment.inspect", Map.of("id", id));
    } else if (x instanceof DeploymentEngine.RecoveryRequiredException e)
      lang.send(p, "error.recovery-required", Map.of("name", e.decoration(), "id", e.ids().getFirst()));
    else if (x instanceof DeploymentEngine.ConflictException c)
      lang.send(p, "error.conflicts", Map.of("count", c.count(), "id", c.deploymentId()));
    else {
      plugin.getLogger().log(
          java.util.logging.Level.WARNING,
          "Decoration GUI operation failed for " + p.getName(),
          x);
      lang.send(
          p,
          "error.operation",
          Map.of("reason", x.getMessage() == null ? x.getClass().getSimpleName() : x.getMessage()));
    }
  }

  private boolean has(Player player, String permission) {
    if (player.hasPermission(permission) || player.hasPermission("decoswap.admin")) return true;
    lang.send(player, "error.no-permission");
    return false;
  }

  private boolean reportRecovery(Player player, Decoration decoration) {
    List<UUID> pending = deployments.recovery().stream()
        .filter(entry -> entry.deployment().decorationId().equals(decoration.uuid()))
        .map(es.mrdino.decoswap.transaction.TransactionJournal.Entry::id).toList();
    if (pending.isEmpty()) return false;
    lang.send(player, "error.recovery-required", Map.of("name", decoration.id(), "id", pending.getFirst()));
    return true;
  }

  private Map<String, Object> info(Decoration d) {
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

  private String date(java.time.Instant i) {
    return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(i);
  }

  private ItemStack head(String texture, Component name, Component... lore) {
    return heads.create(texture, name, lore);
  }

  private ItemStack headLines(String texture, Component name, List<Component> lore) {
    return heads.create(texture, name, lore.toArray(Component[]::new));
  }

  private ItemStack selectorIcon(Player player) {
    ItemStack icon = selector.create(player);
    icon.editMeta(
        meta -> {
          meta.displayName(lang.component(player, "gui.selector"));
          meta.lore(lang.lines(player, "gui.selector-lore"));
        });
    return icon;
  }

  private String decorationTexture(String decorationId) {
    return groups.all().stream()
        .filter(group -> group.members().contains(decorationId))
        .sorted(Comparator.comparing(DecorationGroup::id, String.CASE_INSENSITIVE_ORDER))
        .map(group -> group.iconTexture() == null ? HEAD_GROUP : group.iconTexture())
        .findFirst()
        .orElse(HEAD_DECORATION);
  }

  private void navigation(Inventory inventory, Player player, int page, int entryCount) {
    int pages = Math.max(1, (entryCount + PAGE_SIZE - 1) / PAGE_SIZE);
    if (page > 0)
      inventory.setItem(
          45,
          head(
              HEAD_BACK,
              lang.component(player, "gui.previous-page"),
              lang.component(player, "gui.page", Map.of("page", page, "pages", pages))));
    inventory.setItem(49, head(HEAD_BACK, lang.component(player, "gui.back")));
    if (page + 1 < pages)
      inventory.setItem(
          53,
          head(
              HEAD_NEXT,
              lang.component(player, "gui.next-page"),
              lang.component(player, "gui.page", Map.of("page", page + 2, "pages", pages))));
  }

  private int validPage(int requested, int entryCount) {
    int last = Math.max(0, (entryCount - 1) / PAGE_SIZE);
    return Math.max(0, Math.min(requested, last));
  }

  private <T> List<T> page(List<T> entries, int page) {
    int from = Math.min(page * PAGE_SIZE, entries.size());
    int to = Math.min(from + PAGE_SIZE, entries.size());
    return entries.subList(from, to);
  }

  private enum Menu {
    MAIN,
    DECORATIONS,
    GROUPS,
    GROUP_ICONS,
    ACTIVE,
    CONFIRM
  }

  private record GroupIcon(String labelKey, String texture) {}

  private static final class MenuHolder implements InventoryHolder {
    private final Menu menu;
    private final Map<Integer, String> ids = new HashMap<>();
    private String context;
    private int page;
    private Inventory inventory;

    private MenuHolder(Menu menu) {
      this.menu = menu;
    }

    public Inventory getInventory() {
      return inventory;
    }
  }
}
