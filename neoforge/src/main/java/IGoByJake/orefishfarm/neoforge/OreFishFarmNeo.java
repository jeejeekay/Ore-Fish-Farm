package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.Network;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.VoidBucket;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.fishing.FishingEvents;
import IGoByJake.orefishfarm.pipe.PipeNetworks;
import IGoByJake.orefishfarm.tackle.TackleEvents;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Ore Fish Farming and Pipes on NeoForge: registers everything through {@link OreFishFarm#init()} and hooks NeoForge's events
 * up to the shared handlers.
 */
@Mod(OreFishFarm.MODID)
public class OreFishFarmNeo {
    public OreFishFarmNeo(IEventBus modBus) {
        NeoPlatform.modBus = modBus;
        OreFishFarm.init();

        // The loot modifiers (data/orefishfarm/loot_modifiers): fish in ordinary fishing, tackle, live catches.
        DeferredRegister<MapCodec<? extends IGlobalLootModifier>> loot = NeoPlatform.registerFor(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS);
        loot.register("add_fish", AddFishModifier.CODEC);
        loot.register("tackle", TackleModifier.CODEC);
        loot.register("live_catch", LiveCatchModifier.CODEC);

        // The orefishfarm:fish recipe ingredient (a live fish, by species and genes).
        DeferredRegister<IngredientType<?>> ingredients = NeoPlatform.registerFor(NeoForgeRegistries.Keys.INGREDIENT_TYPES);
        NeoFishIngredient.TYPE = ingredients.register("fish", () -> new IngredientType<>(NeoFishIngredient.CODEC));

        modBus.addListener(NeoPlatform::registerPayloads);
        // Inventories and power: what pipes, hoppers and other mods see on a tank.
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.Item.BLOCK, Registry.FISH_TANK_BE.get(), (be, side) -> NeoItems.expose(be.automation()));
            e.registerBlockEntity(Capabilities.Energy.BLOCK, Registry.FISH_TANK_BE.get(),
                    (be, side) -> be.givesEnergy() ? new NeoTankBlockEntity.Energy(be) : null);
        });
        // With Create: aquariums warmed by heat fish count as boiler heaters.
        modBus.addListener((FMLCommonSetupEvent e) ->
                e.enqueueWork(() -> IGoByJake.orefishfarm.compat.CreateHeat.registerBoilerHeater(Registry.FISH_TANK.get())));

        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((AddServerReloadListenersEvent e) -> FishData.reloadListeners(e::addListener));
        bus.addListener((net.neoforged.neoforge.event.DefaultDataComponentsBoundEvent e) -> IGoByJake.orefishfarm.data.JsonReload.ready());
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
        bus.addListener((LevelTickEvent.Pre e) -> {
            if (e.getLevel() instanceof ServerLevel sl) IGoByJake.orefishfarm.fishing.LiveCatch.tick(sl);
        });
        bus.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel sl) PipeNetworks.levelTick(sl);
        });

        if (FMLEnvironment.getDist() == Dist.CLIENT) IGoByJake.orefishfarm.neoforge.client.NeoClient.init(modBus);
    }
}
