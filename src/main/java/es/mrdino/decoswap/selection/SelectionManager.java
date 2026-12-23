package es.mrdino.decoswap.selection;

import es.mrdino.decoswap.config.PluginConfig;
import es.mrdino.decoswap.decoration.DecorationChanges;
import es.mrdino.decoswap.language.LanguageService;
import es.mrdino.decoswap.util.BlockKey;
import es.mrdino.decoswap.util.DecorationEntities;
import es.mrdino.decoswap.visual.VisualService;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class SelectionManager {
  private final JavaPlugin plugin;
  private final LanguageService lang;
  private PluginConfig config;
  private final Map<UUID, PlayerSelection> selections = new HashMap<>();
  private final Map<UUID, String> editTargets = new HashMap<>();
  private final Map<UUID, RegionScan> scans = new HashMap<>();
  private VisualService visuals;

  public SelectionManager(JavaPlugin plugin, LanguageService lang, PluginConfig config) {
    this.plugin = plugin;
    this.lang = lang;
    this.config = config;
  }

  public void visuals(VisualService visuals) {
    this.visuals = visuals;
  }

  public void config(PluginConfig c) {
    config = c;
  }

  public PlayerSelection get(Player player) {
    return selections.computeIfAbsent(player.getUniqueId(), id -> new PlayerSelection());
  }

  public Optional<PlayerSelection> find(UUID id) {
    return Optional.ofNullable(selections.get(id));
  }

  public void beginEdit(Player player, String decorationId) {
    editTargets.put(player.getUniqueId(), decorationId);
  }

  public Optional<String> editTarget(Player player) {
    return Optional.ofNullable(editTargets.get(player.getUniqueId()));
  }

  public boolean isEditing(Player player, String decorationId) {
    return Objects.equals(editTargets.get(player.getUniqueId()), decorationId);
  }

  public boolean finishEdit(Player player, String decorationId) {
    return editTargets.remove(player.getUniqueId(), decorationId);
  }

  public boolean cancelEdit(Player player) {
    return editTargets.remove(player.getUniqueId()) != null;
  }

  public void deselect(Player player) {
    cancelRegion(player);
    cancelEdit(player);
    get(player).deselect();
    if (visuals != null) visuals.clear(player.getUniqueId());
    showStatus(player);
  }

  public void changed(Player player) {
    if (visuals != null) visuals.rebuild(player, get(player));
    showStatus(player);
  }

  public boolean isScanning(Player player) {
    return scans.containsKey(player.getUniqueId());
  }

  /** Commits a completed region before leaving its editing mode, preserving exact selections. */
  public CompletableFuture<Void> changeMode(Player player, SelectionMode mode) {
    PlayerSelection selection = get(player);
    CompletableFuture<?> prepared;
    try {
      if (isScanning(player)) throw new IllegalStateException("busy");
      prepared = selection.mode() == SelectionMode.REGION
              && mode != SelectionMode.REGION && selection.hasPendingRegion()
          ? importRegion(player, "all")
          : CompletableFuture.completedFuture(null);
    } catch (RuntimeException error) {
      prepared = CompletableFuture.failedFuture(error);
    }
    return prepared.thenRun(() -> {
      selection.mode(mode);
      lang.send(player, "mode.changed", Map.of("mode", mode.name()));
      changed(player);
    }).whenComplete((ignored, error) -> {
      if (error != null) reportRegionFailure(player, error);
    });
  }

  private void reportRegionFailure(Player player, Throwable error) {
    while (error instanceof CompletionException && error.getCause() != null)
      error = error.getCause();
    String message = error.getMessage();
    if (error instanceof CancellationException) return;
    if (error instanceof SelectionLimitException limit)
      lang.send(player, "error.limit", Map.of("limit", limit.limit()));
    else if ("busy".equals(message)) lang.send(player, "error.busy");
    else if ("region-incomplete".equals(message)) lang.send(player, "error.region-incomplete");
    else if (message != null && message.startsWith("region-too-large:"))
      lang.send(player, "error.region-too-large",
          Map.of("volume", message.substring("region-too-large:".length()),
              "limit", config.maxRegionVolume()));
    else {
      plugin.getLogger().log(java.util.logging.Level.WARNING, "Region selection failed", error);
      lang.send(player, "error.operation",
          Map.of("reason", message == null ? error.getClass().getSimpleName() : message));
    }
  }

  public void showStatus(Player p) {
    PlayerSelection s = get(p);
    p.sendActionBar(
        lang.component(
            p,
            "selection.actionbar",
            Map.of(
                "mode",
                lang.component(p, "mode." + s.mode().name().toLowerCase()),
                "blocks",
                s.blocks().size(),
                "entities",
                s.entities().size())));
  }

  public void showChanges(Player player, DecorationChanges report) {
    if (visuals != null) visuals.showChanges(player, report);
  }

  public void clearChanges(Player player) {
    if (visuals != null) visuals.clearChanges(player);
  }

  public void clearChanges(Player player, String decorationId) {
    if (visuals != null) visuals.clearChanges(player, decorationId);
  }

  /** Returns whether an entity can be included in an exact decoration selection. */
  public boolean isSelectableEntity(Entity entity) {
    if (!DecorationEntities.isCapturable(entity)) return false;
    return config.captureNonPersistent()
        || entity.isPersistent()
        || entity instanceof org.bukkit.entity.Display
        || entity instanceof org.bukkit.entity.Interaction
        || entity instanceof org.bukkit.entity.ArmorStand
        || entity instanceof org.bukkit.entity.Hanging;
  }

  /**
   * Finds entities which cannot produce normal interaction events, such as marker armor stands and
   * display entities without a bounding box. The entity origin is the same stable pivot exposed by
   * editors such as EasyArmorStands.
   */
  public Entity findTargetEntity(Player player, double maxDistance) {
    Vector start = player.getEyeLocation().toVector();
    Vector direction = player.getEyeLocation().getDirection().normalize();
    var blockHit = player.rayTraceBlocks(maxDistance);
    double limit =
        blockHit == null
            ? maxDistance
            : Math.min(
                maxDistance,
                blockHit.getHitPosition().distance(start) + .35);
    Vector end = start.clone().add(direction.clone().multiply(limit));
    BoundingBox search =
        new BoundingBox(
                Math.min(start.getX(), end.getX()),
                Math.min(start.getY(), end.getY()),
                Math.min(start.getZ(), end.getZ()),
                Math.max(start.getX(), end.getX()),
                Math.max(start.getY(), end.getY()),
                Math.max(start.getZ(), end.getZ()))
            .expand(1.0);
    Entity best = null;
    double bestScore = Double.MAX_VALUE;
    for (Entity entity : player.getWorld().getNearbyEntities(search, this::isSelectableEntity)) {
      for (Vector point : targetPoints(entity)) {
        Vector delta = point.clone().subtract(start);
        double forward = delta.dot(direction);
        if (forward < 0 || forward > limit) continue;
        Vector closest = start.clone().add(direction.clone().multiply(forward));
        double perpendicular = point.distanceSquared(closest);
        double radius =
            entity instanceof org.bukkit.entity.Display
                    || entity instanceof org.bukkit.entity.ArmorStand
                ? .65
                : .4;
        if (perpendicular > radius * radius) continue;
        double score = forward + perpendicular * .2;
        if (score < bestScore) {
          best = entity;
          bestScore = score;
        }
      }
    }
    return best;
  }

  public BoundingBox selectionBounds(Entity entity) {
    BoundingBox box = entity.getBoundingBox();
    if (box.getWidthX() >= .1 || box.getHeight() >= .1 || box.getWidthZ() >= .1) return box;
    Location pivot = entity.getLocation();
    return new BoundingBox(
        pivot.getX() - .3,
        pivot.getY() - .3,
        pivot.getZ() - .3,
        pivot.getX() + .3,
        pivot.getY() + .3,
        pivot.getZ() + .3);
  }

  private List<Vector> targetPoints(Entity entity) {
    List<Vector> points = new ArrayList<>();
    points.add(entity.getLocation().toVector());
    BoundingBox box = entity.getBoundingBox();
    if (box.getWidthX() >= .1 || box.getHeight() >= .1 || box.getWidthZ() >= .1)
      points.add(box.getCenter());
    if (entity instanceof org.bukkit.entity.ArmorStand stand && !stand.isMarker())
      points.add(entity.getLocation().add(0, stand.isSmall() ? .5 : 1.0, 0).toVector());
    if (entity instanceof org.bukkit.entity.Display display) {
      var translation = display.getTransformation().getTranslation();
      points.add(
          entity
              .getLocation()
              .add(translation.x, translation.y, translation.z)
              .toVector());
    }
    return points;
  }

  public CompletableFuture<ImportResult> importRegion(Player player, String type) {
    PlayerSelection s = get(player);
    Location a = s.pos1(), b = s.pos2();
    if (a == null || b == null || a.getWorld() == null || a.getWorld() != b.getWorld())
      throw new IllegalStateException("region-incomplete");
    long sx = Math.abs(a.getBlockX() - b.getBlockX()) + 1L,
        sy = Math.abs(a.getBlockY() - b.getBlockY()) + 1L,
        sz = Math.abs(a.getBlockZ() - b.getBlockZ()) + 1L,
        volume = sx * sy * sz;
    if (volume > config.maxRegionVolume())
      throw new IllegalArgumentException("region-too-large:" + volume);
    if (scans.containsKey(player.getUniqueId())) throw new IllegalStateException("busy");
    RegionScan scan = new RegionScan(player, s, type, a, b, volume);
    scans.put(player.getUniqueId(), scan);
    try {
      scan.runTaskTimer(plugin, 1, 1);
    } catch (RuntimeException error) {
      scans.remove(player.getUniqueId(), scan);
      scan.future.completeExceptionally(error);
    }
    return scan.future;
  }

  public boolean cancelRegion(Player player) {
    RegionScan scan = scans.remove(player.getUniqueId());
    if (scan == null) return false;
    scan.cancel();
    scan.future.completeExceptionally(new CancellationException("Region scan cancelled"));
    return true;
  }

  public void remove(Player player) {
    cancelRegion(player);
    if (visuals != null) visuals.clear(player.getUniqueId());
    selections.remove(player.getUniqueId());
    editTargets.remove(player.getUniqueId());
  }

  public Collection<PlayerSelection> all() {
    return Collections.unmodifiableCollection(selections.values());
  }

  public record ImportResult(int blocks, int entities, long volume) {}

  public static final class SelectionLimitException extends IllegalStateException {
    private final int limit;

    private SelectionLimitException(int limit) {
      super("selection-limit:" + limit);
      this.limit = limit;
    }

    public int limit() {
      return limit;
    }
  }

  private final class RegionScan extends BukkitRunnable {
    private final Player player;
    private final PlayerSelection selection;
    private final String type;
    private final World world;
    private final int minX, minY, minZ, sizeX, sizeY, sizeZ;
    private final long volume;
    private final long regionRevision;
    private final Set<BlockKey> addedBlocks = new LinkedHashSet<>();
    private final Set<UUID> addedEntities = new LinkedHashSet<>();
    private final Set<Long> loadedChunks = new HashSet<>();
    private final CompletableFuture<ImportResult> future = new CompletableFuture<>();
    private long index;

    private RegionScan(
        Player player,
        PlayerSelection selection,
        String type,
        Location a,
        Location b,
        long volume) {
      this.player = player;
      this.selection = selection;
      this.type = type;
      this.world = a.getWorld();
      minX = Math.min(a.getBlockX(), b.getBlockX());
      minY = Math.min(a.getBlockY(), b.getBlockY());
      minZ = Math.min(a.getBlockZ(), b.getBlockZ());
      sizeX = Math.abs(a.getBlockX() - b.getBlockX()) + 1;
      sizeY = Math.abs(a.getBlockY() - b.getBlockY()) + 1;
      sizeZ = Math.abs(a.getBlockZ() - b.getBlockZ()) + 1;
      this.volume = volume;
      regionRevision = selection.regionRevision();
    }

    public void run() {
      if (scans.get(player.getUniqueId()) != this) return;
      try {
        int budget = config.blocksPerTick();
        while (index < volume && budget-- > 0) {
          long current = index++;
          int y = minY + (int) (current % sizeY);
          long column = current / sizeY;
          int z = minZ + (int) (column % sizeZ), x = minX + (int) (column / sizeZ);
          long chunkKey = ((long) (x >> 4) << 32) | ((z >> 4) & 0xffffffffL);
          if (loadedChunks.add(chunkKey)) world.getChunkAt(x >> 4, z >> 4).getEntities();
          if (type.equals("entities")) continue;
          var block = world.getBlockAt(x, y, z);
          BlockKey key = new BlockKey(world.getUID(), x, y, z);
          if (!block.getType().isAir() && !selection.blocks().contains(key)) addedBlocks.add(key);
          if (selection.blocks().size() + addedBlocks.size() > config.maxBlocks())
            throw new SelectionLimitException(config.maxBlocks());
        }
        if (index < volume) {
          int percent = (int) Math.min(100, index * 100 / volume);
          player.sendActionBar(
              lang.component(
                  player,
                  "selection.region-progress",
                  Map.of("percent", percent, "done", index, "total", volume)));
          return;
        }
        if (!type.equals("blocks")) {
          var box =
              new org.bukkit.util.BoundingBox(
                  minX,
                  minY,
                  minZ,
                  minX + sizeX,
                  minY + sizeY,
                  minZ + sizeZ);
          for (Entity e : world.getNearbyEntities(box)) {
            if (!isSelectableEntity(e)) continue;
            if (!selection.entities().contains(e.getUniqueId())) addedEntities.add(e.getUniqueId());
            if (selection.entities().size() + addedEntities.size() > config.maxEntities())
              throw new SelectionLimitException(config.maxEntities());
          }
        }
        selection.beginBulk();
        for (BlockKey key : addedBlocks) selection.add(key, config.maxBlocks());
        for (UUID id : addedEntities) selection.add(id, config.maxEntities());
        selection.regionImported(regionRevision);
        scans.remove(player.getUniqueId(), this);
        changed(player);
        future.complete(new ImportResult(addedBlocks.size(), addedEntities.size(), volume));
        cancel();
      } catch (Exception e) {
        scans.remove(player.getUniqueId(), this);
        future.completeExceptionally(e);
        cancel();
      }
    }
  }
}
