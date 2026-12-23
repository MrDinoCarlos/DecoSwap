package es.mrdino.decoswap.visual;

import es.mrdino.decoswap.util.BlockKey;
import java.util.*;

/** Builds exact axis-aligned cuboids from face-connected selected blocks. */
public final class BlockOutlineMesher {
  private static final Comparator<BlockKey> ORDER =
      Comparator.comparing(BlockKey::worldId)
          .thenComparingInt(BlockKey::y)
          .thenComparingInt(BlockKey::z)
          .thenComparingInt(BlockKey::x);

  private BlockOutlineMesher() {}

  public static List<Cuboid> mesh(Collection<BlockKey> blocks) {
    TreeSet<BlockKey> remaining = new TreeSet<>(ORDER);
    remaining.addAll(blocks);
    List<Cuboid> result = new ArrayList<>();
    while (!remaining.isEmpty()) {
      BlockKey seed = remaining.first();
      UUID world = seed.worldId();
      int minX = seed.x(), minY = seed.y(), minZ = seed.z();
      int maxX = minX;
      while (remaining.contains(new BlockKey(world, maxX + 1, minY, minZ))) maxX++;

      int maxZ = minZ;
      while (containsPlane(remaining, world, minX, maxX, minY, maxZ + 1)) maxZ++;

      int maxY = minY;
      while (containsLayer(remaining, world, minX, maxX, maxY + 1, minZ, maxZ)) maxY++;

      for (int y = minY; y <= maxY; y++)
        for (int z = minZ; z <= maxZ; z++)
          for (int x = minX; x <= maxX; x++)
            remaining.remove(new BlockKey(world, x, y, z));
      result.add(new Cuboid(world, minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1));
    }
    return List.copyOf(result);
  }

  private static boolean containsPlane(
      Set<BlockKey> blocks, UUID world, int minX, int maxX, int y, int z) {
    for (int x = minX; x <= maxX; x++)
      if (!blocks.contains(new BlockKey(world, x, y, z))) return false;
    return true;
  }

  private static boolean containsLayer(
      Set<BlockKey> blocks,
      UUID world,
      int minX,
      int maxX,
      int y,
      int minZ,
      int maxZ) {
    for (int z = minZ; z <= maxZ; z++)
      if (!containsPlane(blocks, world, minX, maxX, y, z)) return false;
    return true;
  }

  public record Cuboid(
      UUID worldId, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    public int volume() {
      return (maxX - minX) * (maxY - minY) * (maxZ - minZ);
    }

    public double distanceSquared(double x, double y, double z) {
      double cx = (minX + maxX) * .5;
      double cy = (minY + maxY) * .5;
      double cz = (minZ + maxZ) * .5;
      double dx = cx - x, dy = cy - y, dz = cz - z;
      return dx * dx + dy * dy + dz * dz;
    }
  }
}
