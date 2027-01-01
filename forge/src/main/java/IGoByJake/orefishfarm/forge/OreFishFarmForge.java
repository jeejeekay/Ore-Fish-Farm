package IGoByJake.orefishfarm.forge;

import IGoByJake.orefishfarm.Network;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.data.FishMatch;
import IGoByJake.orefishfarm.fishing.FishingEvents;
import IGoByJake.orefishfarm.pipe.PipeNetworks;
import IGoByJake.orefishfarm.tackle.TackleEvents;
import IGoByJake.orefishfarm.VoidBucket;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Ore Fish Farming and Pipes on Forge: registers everything through {@link OreFishFarm#init()} and hooks Forge's events up
 * to the shared handlers.
 */
@Mod(OreFishFarm.MODID)
public class OreFishFarmForge {
    public OreFishFarmForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ForgePlatform.modBus = modBus;
        OreFishFarm.init();

        // The loot modifiers (data/orefishfarm/loot_modifiers): fish in ordinary fishing, tackle, live catches.
        DeferredRegister<Codec<? extends IGlobalLootModifier>> loot = ForgePlatform.registerFor(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS);
        loot.register("add_fish", AddFishModifier.CODEC);
        loot.register("tackle", TackleModifier.CODEC);
        loot.register("live_catch", LiveCatchModifier.CODEC);

        // The orefishfarm:fish recipe ingredient (a live fish, by species and genes).
        modBus.addListener((RegisterEvent e) -> {
            if (e.getRegistryKey().equals(ForgeRegistries.Keys.RECIPE_SERIALIZERS))
                CraftingHelper.register(FishMatch.ID, ForgeFishIngredient.SERIALIZER);
        });
        // With Create: aquariums warmed by heat fish count as boiler heaters.
        modBus.addListener((FMLCommonSetupEvent e) ->
                e.enqueueWork(() -> IGoByJake.orefishfarm.compat.CreateHeat.registerBoilerHeater(Registry.FISH_TANK.get())));

        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener((AddReloadListenerEvent e) -> FishData.reloadListeners((id, listener) -> e.addListener(listener)));
        bus.addListener((OnDatapackSyncEvent e) -> Network.datapackSync(e.getPlayerList().getServer(), e.getPlayer()));
        bus.addListener((EntityJoinLevelEvent e) -> {
            if (IGoByJake.orefishfarm.fishing.LiveCatch.replaceItem(e.getEntity())) {
                e.setCanceled(true);
                return;
            }
            var hook = FishingEvents.replaceHook(e.getEntity());
            if (hook != null) {
                e.setCanceled(true);
                e.getLevel().addFreshEntity(hook);
            }
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            InteractionResult r = TackleEvents.useItem(e.getEntity(), e.getHand());
            if (r == null) r = VoidBucket.useItem(e.getEntity(), e.getLevel(), e.getHand());
            if (r != null) {
                e.setCanceled(true);
                e.setCancellationResult(r);
            }
        });
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> {
            InteractionResult r = IGoByJake.orefishfarm.entity.Stranded.interact(e.getEntity(), e.getTarget(), e.getHand());
            if (r != null) {
                e.setCanceled(true);
                e.setCancellationResult(r);
            }
        });
        bus.addListener((ItemFishedEvent e) -> TackleEvents.fished(e.getHookEntity()));
        bus.addListener((EntityLeaveLevelEvent e) -> TackleEvents.entityLeft(e.getEntity()));
        bus.addListener((TickEvent.LevelTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel sl) PipeNetworks.levelTick(sl);
            if (e.phase == TickEvent.Phase.START && e.level instanceof ServerLevel sl) IGoByJake.orefishfarm.fishing.LiveCatch.tick(sl);
        });

        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> IGoByJake.orefishfarm.forge.client.ForgeClient.init(modBus));
    }
}
