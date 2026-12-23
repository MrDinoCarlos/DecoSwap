package es.mrdino.decoswap.compat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import es.mrdino.decoswap.decoration.*;
import es.mrdino.decoswap.selection.PlayerSelection;
import es.mrdino.decoswap.util.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;

class XmasLightsIntegrationTest {
  public static abstract class Host extends JavaPlugin { public abstract Api decoSwap(); }
  public static class Api {
    Set<UUID> selection = Set.of(); int captures;
    public int protocolVersion(){return 1;}
    public Set<UUID> expandSelection(Collection<UUID> ids, Player actor){return selection;}
    public Map<String,String> capture(Entity entity,Location anchor){captures++;return Map.of("state","{\"protocol\":1}","content","logical-colours-and-mode");}
    public String originalBlock(Block block){return "minecraft:air";}
  }
  MockedStatic<Bukkit> bukkit;
  Host host; Api api; PluginManager plugins;
  final UUID worldId=UUID.randomUUID(); final World world=mock(World.class);
  @BeforeEach void start(){
    host=mock(Host.class);api=new Api();plugins=mock(PluginManager.class);
    when(host.isEnabled()).thenReturn(true);when(host.decoSwap()).thenReturn(api);when(plugins.getPlugin("XmasLights")).thenReturn(host);
    bukkit=mockStatic(Bukkit.class);bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);bukkit.when(()->Bukkit.getWorld(worldId)).thenReturn(world);
  }
  @AfterEach void stop(){bukkit.close();}
  Entity part(UUID id){
    ItemDisplay part=mock(ItemDisplay.class);var data=mock(PersistentDataContainer.class);
    when(part.getPersistentDataContainer()).thenReturn(data);when(data.has(NamespacedKey.fromString("xmaslights:string"))).thenReturn(true);
    when(part.getUniqueId()).thenReturn(id);bukkit.when(()->Bukkit.getEntity(id)).thenReturn(part);return part;
  }
  @Test void expansionPreservesSelectedBlocksAndAppliesTheEntityLimitAtomically(){
    UUID a=UUID.randomUUID(),b=UUID.randomUUID();part(a);part(b);api.selection=new LinkedHashSet<>(List.of(a,b));
    var selection=new PlayerSelection();var block=new BlockKey(worldId,1,70,2);selection.add(block,10);selection.add(a,10);
    assertThatThrownBy(()->XmasLightsIntegration.expand(selection,null,1)).hasMessage("selection-limit");assertThat(selection.entities()).containsExactly(a);
    XmasLightsIntegration.expand(selection,null,2);assertThat(selection.entities()).containsExactly(a,b);assertThat(selection.blocks()).containsExactly(block);
  }
  @Test void captureStoresLogicalStateThroughThePublicProtocol(){
    var props=new HashMap<String,String>();var items=new HashMap<String,byte[]>();
    XmasLightsIntegration.capture(part(UUID.randomUUID()),new Anchor(worldId,"world",0,64,0,0,0),props,items);
    assertThat(props).containsEntry(XmasLightsIntegration.CONTENT,"logical-colours-and-mode");
    assertThat(new String(items.get(XmasLightsIntegration.STATE),StandardCharsets.UTF_8)).isEqualTo("{\"protocol\":1}");assertThat(api.captures).isEqualTo(1);
  }
  @Test void missingOrDisabledXmasLightsCannotBeCapturedAsStaticDisplays(){
    var part=part(UUID.randomUUID());when(host.isEnabled()).thenReturn(false);
    assertThatThrownBy(()->XmasLightsIntegration.capture(part,new Anchor(worldId,"world",0,64,0,0,0),new HashMap<>(),new HashMap<>())).hasMessage("xmaslights-required");
  }
  @Test void nativeLightNormalizationOnlyConsultsTheHostForLightBlocks(){
    var light=mock(Block.class);when(light.getType()).thenReturn(Material.LIGHT);assertThat(XmasLightsIntegration.originalBlock(light)).isEqualTo("minecraft:air");
    var stone=mock(Block.class);when(stone.getType()).thenReturn(Material.STONE);assertThat(XmasLightsIntegration.originalBlock(stone)).isNull();
  }
  EntityRecord record(String content,String brightness,byte pdc){
    return new EntityRecord(4,"minecraft:item_display",1,2,3,0,0,Map.of(XmasLightsIntegration.CONTENT,content,"display.blockLight",brightness),
        Map.of(XmasLightsIntegration.STATE,new byte[]{pdc},"itemDisplay.item",new byte[]{pdc}),new byte[]{pdc},List.of(),List.of(),null);
  }
  @Test void animationAndRuntimeIdsDoNotReportFalseDecorationChanges(){
    var a=record("palette:red;mode:chase;on:true","15",(byte)1);var b=record("palette:red;mode:chase;on:true","2",(byte)9);
    assertThat(Fingerprint.entity(a)).isEqualTo(Fingerprint.entity(b));assertThat(Fingerprint.decoration(List.of(),List.of(a))).isEqualTo(Fingerprint.decoration(List.of(),List.of(b)));
  }
  @Test void logicalColourAndModeChangesRemainDetectable(){
    assertThat(Fingerprint.entity(record("red;steady","15",(byte)1))).isNotEqualTo(Fingerprint.entity(record("blue;blink","15",(byte)1)));
  }
  @Test void changingBetweenPackedAndVanillaDisplaysKeepsTheLogicalFingerprint(){
    var packed=record("type:wall-warm;role:bulb:0","15",(byte)1);
    var vanilla=new EntityRecord(packed.localId(),"minecraft:block_display",packed.x(),packed.y(),packed.z(),90,0,
        packed.properties(),packed.items(),packed.pdc(),packed.scoreboardTags(),packed.passengers(),packed.leashHolder());
    assertThat(Fingerprint.entity(packed)).isEqualTo(Fingerprint.entity(vanilla));
  }
  @Test void homeMatchingUsesThePartRoleAcrossRendererChanges(){
    var entity=part(UUID.randomUUID());var data=entity.getPersistentDataContainer();
    when(data.get(NamespacedKey.fromString("xmaslights:part"),org.bukkit.persistence.PersistentDataType.STRING)).thenReturn("body:0");
    var expected=new EntityRecord(0,"minecraft:item_display",0,0,0,0,0,Map.of(XmasLightsIntegration.ROLE,"body:0"),Map.of(),new byte[0],List.of(),List.of(),null);
    assertThat(XmasLightsIntegration.matches(expected,entity,EntityType.BLOCK_DISPLAY)).isTrue();
    when(data.get(NamespacedKey.fromString("xmaslights:part"),org.bukkit.persistence.PersistentDataType.STRING)).thenReturn("bulb:0");
    assertThat(XmasLightsIntegration.matches(expected,entity,EntityType.ITEM_DISPLAY)).isFalse();
  }
}
