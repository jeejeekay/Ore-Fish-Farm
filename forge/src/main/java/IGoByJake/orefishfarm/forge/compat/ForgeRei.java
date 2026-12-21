package IGoByJake.orefishfarm.forge.compat;

import IGoByJake.orefishfarm.compat.rei.OreFishRei;
import me.shedaniel.rei.forge.REIPluginClient;

/** REI finds its plugins on Forge by this annotation (on Fabric by the rei_client entry point). */
@REIPluginClient
public class ForgeRei extends OreFishRei {
}
