package es.mrdino.decoswap.language;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import es.mrdino.decoswap.config.PluginConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LanguageServiceTest {
  @TempDir Path directory;

  @Test
  void transactionIdsCanBeCopiedFromBothLanguageBundles() throws Exception {
    JavaPlugin plugin = mock(JavaPlugin.class);
    when(plugin.getDataFolder()).thenReturn(directory.toFile());
    when(plugin.getLogger()).thenReturn(mock(Logger.class));
    when(plugin.getResource(anyString())).thenAnswer(call ->
        Files.newInputStream(Path.of("src/main/resources").resolve(call.getArgument(0, String.class))));
    PluginConfig config = mock(PluginConfig.class);
    when(config.defaultLanguage()).thenReturn("en_US");
    when(config.fallbackLanguage()).thenReturn("en_US");
    LanguageService language = new LanguageService(plugin, config);
    UUID id = UUID.randomUUID();
    Map<String, Object> values = Map.of("name", "Festival", "id", id);

    assertThat(hasCopyAction(language.component(mock(ConsoleCommandSender.class), "deploy.success", values), id))
        .isTrue();
    assertThat(hasCopyAction(language.raw("es_ES", "deployment.inspect", values), id)).isTrue();
  }

  private boolean hasCopyAction(Component component, UUID id) {
    ClickEvent click = component.clickEvent();
    if (click != null && click.equals(ClickEvent.copyToClipboard(id.toString()))) return true;
    return component.children().stream().anyMatch(child -> hasCopyAction(child, id));
  }
}
