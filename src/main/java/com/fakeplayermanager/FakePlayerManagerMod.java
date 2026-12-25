package com.fakeplayermanager;

import com.fakeplayermanager.api.FakePlayerHubApi;
import com.fakeplayermanager.menu.FakePlayerMenus;
import com.fakeplayermanager.network.FpmPayloads;
import com.fakeplayermanager.server.FpmServerManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.Join;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FakePlayerManagerMod implements ModInitializer {
   public static final String MOD_ID = "fakeplayer-manager";
   public static final String MOD_VERSION = "1.0.0";
   public static final Logger LOGGER = LoggerFactory.getLogger("fakeplayer-manager");
   public static String versionMismatchMessage = null;

   public void onInitialize() {
      versionMismatchMessage = ModCompat.checkVersionMismatchMessage();
      if (versionMismatchMessage != null) {
         LOGGER.warn("[FakePlayer Manager] {}", versionMismatchMessage);
      }

      FakePlayerHubApi.initializeEntrypoints();
      FakePlayerMenus.init();
      FpmPayloads.registerPayloads();
      FpmServerManager.registerServerNetworkHandlers();
      ServerLifecycleEvents.SERVER_STARTED.register(FpmServerManager::onServerStarted);
      ServerLifecycleEvents.SERVER_STOPPING.register(FpmServerManager::onServerStopping);
      ServerTickEvents.END_SERVER_TICK.register(FpmServerManager::onServerTick);
      ServerPlayConnectionEvents.JOIN.register((Join)(handler, sender, server) -> FpmServerManager.onPlayerJoin(handler.getPlayer()));
      ServerPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, server) -> FpmServerManager.onPlayerDisconnect(handler.getPlayer()));
      LOGGER.info("FakePlayer Command Hub v{} initialized for Minecraft 26.2 (Carpet={}, API v{}, Backends={})",
         MOD_VERSION, ModCompat.isCarpetLoaded(), FakePlayerHubApi.API_VERSION, FakePlayerHubApi.getInstance().getBackends().size());
   }
}
