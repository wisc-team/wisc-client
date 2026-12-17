package com.wisc.client;

import com.wisc.client.bridge.LauncherBridgeClient;
import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import java.nio.file.Path;
import java.nio.file.Paths;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Yarn-mapped Fabric entrypoint for Minecraft 1.20 - 1.21.11.
 */
public final class WiscClientMod implements ClientModInitializer {
    public static final String MOD_ID = "wisc-client";
    private static final System.Logger LOGGER = System.getLogger(WiscClientMod.class.getName());
    private static final ModuleRegistry MODULES = new ModuleRegistry();
    private static WiscConfig config = new WiscConfig();
    private static Path configPath;

    @Override
    public void onInitializeClient() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("wisc-client.json");
        config = WiscConfig.load(configPath);
        MODULES.applyConfig(config);

        if (!config.isEnabled()) {
            return;
        }

        if (config.getBridgePort() > 0 && !config.getBridgeTokenFile().isEmpty()) {
            LauncherBridgeClient bridge = new LauncherBridgeClient(
                    config.getBridgePort(),
                    Paths.get(config.getBridgeTokenFile())
            );
            String modVersion = FabricLoader.getInstance()
                    .getModContainer(MOD_ID)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("0.1.0");
            bridge.notifyReadyAsync(modVersion);
        }

        if (FabricLoader.getInstance().isModLoaded("fabric-api")) {
            try {
                WiscHudOverlay.register(MODULES, config, configPath);
            } catch (RuntimeException | LinkageError ex) {
                LOGGER.log(System.Logger.Level.WARNING,
                        "Optional Wisc HUD hooks could not be registered ({0}).",
                        ex.getClass().getSimpleName());
            }
        }
    }

    public static ModuleRegistry modules() {
        return MODULES;
    }
}
