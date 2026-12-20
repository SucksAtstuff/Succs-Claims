package net.succ.succsclaims;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.succ.succsclaims.claim.ForceloadManager;
import net.succ.succsclaims.client.ClientSetup;
import net.succ.succsclaims.network.Network;
import org.slf4j.Logger;

@Mod(SuccsClaims.MODID)
public class SuccsClaims {
    public static final String MODID = "succsclaims";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SuccsClaims(IEventBus modBus, ModContainer container) {
        // SERVER config: synced to clients, only read on the server
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modBus.addListener(RegisterTicketControllersEvent.class, e -> e.register(ForceloadManager.CONTROLLER));
        modBus.addListener(Network::register);
        if (FMLEnvironment.dist == Dist.CLIENT) ClientSetup.init(modBus);
        modBus.addListener(ModConfigEvent.Reloading.class, e -> {
            // forceloadWhileOffline may have changed, so re-apply which forceloaded chunks are active
            var server = ServerLifecycleHooks.getCurrentServer();
            if (e.getConfig().getSpec() == Config.SPEC && server != null) {
                server.execute(() -> ForceloadManager.refreshAll(server));
            }
        });
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
