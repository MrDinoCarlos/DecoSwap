package es.mrdino.decoswap.compat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.DecoSwapPlugin;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class PaperVersionCompatibilityTest {
  @Test
  void unsupportedExportsStopBeforeReadingOrChangingServerData() {
    DecoSwapPlugin plugin = mock(DecoSwapPlugin.class, RETURNS_DEEP_STUBS);
    when(plugin.getLogger()).thenReturn(mock(Logger.class));
    doCallRealMethod().when(plugin).onEnable();
    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      bukkit.when(Bukkit::getMinecraftVersion).thenReturn("27.1");
      bukkit.when(Bukkit::getName).thenReturn("Paper");

      plugin.onEnable();

      verify(plugin.getServer().getPluginManager()).disablePlugin(plugin);
      verify(plugin, never()).saveDefaultConfig();
    }
  }

  @ParameterizedTest
  @CsvSource({
      "paper121,1.21.4", "paper121,1.21.5", "paper121,1.21.6", "paper121,1.21.7",
      "paper121,1.21.8", "paper121,1.21.9", "paper121,1.21.10", "paper121,1.21.11",
      "paper261,26.1", "paper261,26.1.1", "paper261,26.1.2", "paper261,26.1.99",
      "paper262,26.2", "paper262,26.2.1", "paper262,26.2.99",
      "paper263,26.3", "paper263,26.3.1", "paper263,26.3.99",
      "paper264,26.4", "paper264,26.4.1", "paper264,26.4.99"
  })
  void acceptsTheRequestedVersionsOnlyInTheirOwnExport(String family, String version) {
    assertThat(new BaselineCapabilities(version, family).supportedVersion()).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
      "paper121,26.1.2", "paper121,26.2", "paper121,26.3",
      "paper261,1.21.4", "paper261,26.2", "paper261,26.3",
      "paper262,1.21.11", "paper262,26.1.2", "paper262,26.3",
      "paper263,1.21.11", "paper263,26.1.2", "paper263,26.2",
      "paper121,26.4", "paper261,26.4.1", "paper262,26.4", "paper263,26.4.1",
      "paper264,1.21.11", "paper264,26.1.2", "paper264,26.2", "paper264,26.3",
      "unknown,1.21.4", "unknown,26.3", "unknown,26.4"
  })
  void rejectsMismatchedExports(String family, String version) {
    assertThat(new BaselineCapabilities(version, family).supportedVersion()).isFalse();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"1.21", "1.21.3", "1.21.12", "1.22.1", "2.0", "25.1",
      "26.0", "26.5", "27.1", "26.3-pre1", "26.3.0.1", "26.3.-1", "invalid",
      "26.4-pre1", "26.4.0.1", "26.4.-1",
      "999999999999999999999999.1"})
  void rejectsUnsupportedOrMalformedVersionStrings(String version) {
    for (String family : new String[] {"paper121", "paper261", "paper262", "paper263", "paper264"})
      assertThat(new BaselineCapabilities(version, family).supportedVersion()).isFalse();
  }
}
