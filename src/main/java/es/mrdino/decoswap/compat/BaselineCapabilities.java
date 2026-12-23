package es.mrdino.decoswap.compat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;

public final class BaselineCapabilities implements ServerCapabilities {
  private static final Pattern VERSION = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?$");
  private final String version;
  private final String buildFamily;

  public BaselineCapabilities() {
    this(Bukkit.getMinecraftVersion(), readBuildFamily());
  }

  BaselineCapabilities(String version, String buildFamily) {
    this.version = version;
    this.buildFamily = buildFamily;
  }

  public String adapterName() {
    return switch (buildFamily) {
      case "paper121" -> "Paper 1.21.4-1.21.11 semantic adapter";
      case "paper261" -> "Paper 26.1.x semantic adapter";
      case "paper262" -> "Paper 26.2.x semantic adapter";
      case "paper263" -> "Paper 26.3.x semantic adapter";
      case "paper264" -> "Paper 26.4.x semantic adapter";
      default -> "Unknown Paper build target";
    };
  }

  public String minecraftVersion() {
    return version;
  }

  public boolean supportedVersion() {
    return buildFamily != null && buildFamily.equals(family(version));
  }

  private static String family(String version) {
    if (version == null) return null;
    Matcher match = VERSION.matcher(version);
    if (!match.matches()) return null;
    try {
      int major = Integer.parseInt(match.group(1));
      int minor = Integer.parseInt(match.group(2));
      int patch = match.group(3) == null ? 0 : Integer.parseInt(match.group(3));
      if (major == 1 && minor == 21 && patch >= 4 && patch <= 11) return "paper121";
      if (major == 26 && minor >= 1 && minor <= 4) return "paper26" + minor;
      return null;
    } catch (NumberFormatException invalid) {
      return null;
    }
  }

  private static String readBuildFamily() {
    try (InputStream input = BaselineCapabilities.class.getResourceAsStream("/decoswap-build.properties")) {
      if (input == null) return "paper121";
      Properties properties = new Properties();
      properties.load(input);
      return properties.getProperty("family", "unknown");
    } catch (IOException failure) {
      throw new IllegalStateException("Cannot read DecoSwap build target", failure);
    }
  }
}
