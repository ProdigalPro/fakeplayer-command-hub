package com.fakeplayermanager.api;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.model.FakePlayerProfile;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import com.fakeplayermanager.model.QuickActionEntry;
import com.fakeplayermanager.server.CarpetBridge;
import com.fakeplayermanager.server.FpmServerManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Public Extension API &amp; Plugin Registry for <b>假人综合管理中枢 (FakePlayer Command Hub)</b>.
 * <p>
 * Provides clean, stable integration ports so other fake-player / bot / automation Fabric mods can:
 * <ul>
 *   <li>Register custom {@link FakePlayerBackend} engines (alongside or above Carpet Mod)</li>
 *   <li>Register custom {@link HubActionProvider} Quick Actions &amp; handlers</li>
 *   <li>Subscribe to fake-player lifecycle events via {@link HubEventListener}</li>
 *   <li>Query saved profiles and live online fake players safely</li>
 * </ul>
 */
public final class FakePlayerHubApi {
   public static final int API_VERSION = 1;
   public static final String ENTRYPOINT_KEY = "fakeplayer-manager";

   private static final FakePlayerHubApi INSTANCE = new FakePlayerHubApi();
   private static final CopyOnWriteArrayList<FakePlayerBackend> BACKENDS = new CopyOnWriteArrayList<>();
   private static final CopyOnWriteArrayList<HubActionProvider> ACTION_PROVIDERS = new CopyOnWriteArrayList<>();
   private static final CopyOnWriteArrayList<HubEventListener> EVENT_LISTENERS = new CopyOnWriteArrayList<>();
   private static volatile boolean entrypointsLoaded = false;

   private FakePlayerHubApi() {
   }

   public static FakePlayerHubApi getInstance() {
      return INSTANCE;
   }

   /**
    * Registers the built-in Carpet backend and discovers all Fabric {@code "fakeplayer-manager"} entrypoints.
    * Called automatically during {@link FakePlayerManagerMod#onInitialize()}.
    */
   public static synchronized void initializeEntrypoints() {
      if (entrypointsLoaded) {
         return;
      }
      entrypointsLoaded = true;
      INSTANCE.registerBackend(CarpetBridge.createDefaultBackend());

      List<FakePlayerHubPlugin> plugins = FabricLoader.getInstance().getEntrypoints(ENTRYPOINT_KEY, FakePlayerHubPlugin.class);
      for (FakePlayerHubPlugin plugin : plugins) {
         try {
            plugin.onHubInitialize(INSTANCE);
            FakePlayerManagerMod.LOGGER.info("[FakePlayer Hub API] Loaded external plugin: {}", plugin.getClass().getName());
         } catch (Throwable t) {
            FakePlayerManagerMod.LOGGER.error("[FakePlayer Hub API] Failed to initialize plugin {}", plugin.getClass().getName(), t);
         }
      }
   }

   // ==================== Registration ====================

   public void registerBackend(FakePlayerBackend backend) {
      if (backend == null || backend.getId() == null || backend.getId().isBlank()) {
         return;
      }
      BACKENDS.removeIf(b -> backend.getId().equalsIgnoreCase(b.getId()));
      BACKENDS.add(backend);
      List<FakePlayerBackend> sorted = new ArrayList<>(BACKENDS);
      sorted.sort(Comparator.comparingInt(FakePlayerBackend::getPriority).reversed());
      BACKENDS.clear();
      BACKENDS.addAll(sorted);
   }

   public void registerActionProvider(HubActionProvider provider) {
      if (provider == null || provider.getProviderId() == null || provider.getProviderId().isBlank()) {
         return;
      }
      ACTION_PROVIDERS.removeIf(p -> provider.getProviderId().equalsIgnoreCase(p.getProviderId()));
      ACTION_PROVIDERS.add(provider);
   }

   public void registerEventListener(HubEventListener listener) {
      if (listener != null && !EVENT_LISTENERS.contains(listener)) {
         EVENT_LISTENERS.add(listener);
      }
   }

   public void unregisterEventListener(HubEventListener listener) {
      if (listener != null) {
         EVENT_LISTENERS.remove(listener);
      }
   }

   // ==================== Inspection ====================

   public List<FakePlayerBackend> getBackends() {
      return Collections.unmodifiableList(BACKENDS);
   }

   public List<FakePlayerBackend> getAvailableBackends() {
      List<FakePlayerBackend> out = new ArrayList<>();
      for (FakePlayerBackend b : BACKENDS) {
         if (b.isAvailable()) {
            out.add(b);
         }
      }
      return Collections.unmodifiableList(out);
   }

   public List<HubActionProvider> getActionProviders() {
      return Collections.unmodifiableList(ACTION_PROVIDERS);
   }

   public List<OnlineFakePlayerInfo> getOnlineFakePlayers(MinecraftServer server) {
      return FpmServerManager.collectOnlineFakePlayersPublic(server);
   }

   public List<FakePlayerProfile> getSavedProfiles() {
      return FpmServerManager.getSavedProfilesPublic();
   }

   public FakePlayerProfile findProfileById(String id) {
      return FpmServerManager.findProfileByIdPublic(id);
   }

   // ==================== Internal Dispatch Helpers ====================

   public static boolean isAnyFakePlayer(ServerPlayer player) {
      if (player == null) {
         return false;
      }
      for (FakePlayerBackend backend : BACKENDS) {
         try {
            if (backend.isAvailable() && backend.isFakePlayer(player)) {
               return true;
            }
         } catch (Throwable ignored) {
         }
      }
      return CarpetBridge.isCarpetFakePlayer(player);
   }

   public static boolean canAnyOperate(MinecraftServer server, ServerPlayer actor) {
      if (server == null || actor == null) {
         return false;
      }
      for (FakePlayerBackend backend : BACKENDS) {
         try {
            if (backend.isAvailable() && backend.canOperate(server, actor)) {
               return true;
            }
         } catch (Throwable ignored) {
         }
      }
      return CarpetBridge.canUseCarpetPlayerCommand(server, actor);
   }

   public static boolean dispatchSummon(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
      for (FakePlayerBackend backend : BACKENDS) {
         try {
            if (backend.isAvailable() && backend.summon(server, actor, profile)) {
               return true;
            }
         } catch (Throwable t) {
            FakePlayerManagerMod.LOGGER.warn("[FakePlayer Hub API] Backend {} summon failed: {}", backend.getId(), t.getMessage());
         }
      }
      return false;
   }

   public static boolean dispatchRecall(MinecraftServer server, ServerPlayer actor, String targetId) {
      for (FakePlayerBackend backend : BACKENDS) {
         try {
            if (backend.isAvailable() && backend.recall(server, actor, targetId)) {
               return true;
            }
         } catch (Throwable t) {
            FakePlayerManagerMod.LOGGER.warn("[FakePlayer Hub API] Backend {} recall failed: {}", backend.getId(), t.getMessage());
         }
      }
      return false;
   }

   public static boolean dispatchStop(MinecraftServer server, ServerPlayer actor, String targetId) {
      for (FakePlayerBackend backend : BACKENDS) {
         try {
            if (backend.isAvailable() && backend.stopActions(server, actor, targetId)) {
               return true;
            }
         } catch (Throwable t) {
            FakePlayerManagerMod.LOGGER.warn("[FakePlayer Hub API] Backend {} stop failed: {}", backend.getId(), t.getMessage());
         }
      }
      return false;
   }

   public static boolean dispatchCustomAction(MinecraftServer server, ServerPlayer actor, ServerPlayer target, QuickActionEntry action) {
      if (action == null || action.cmd == null) {
         return false;
      }
      for (HubActionProvider provider : ACTION_PROVIDERS) {
         try {
            if (provider.canHandleAction(action.cmd) && provider.executeAction(server, actor, target, action)) {
               return true;
            }
         } catch (Throwable t) {
            FakePlayerManagerMod.LOGGER.warn("[FakePlayer Hub API] ActionProvider {} failed: {}", provider.getProviderId(), t.getMessage());
         }
      }
      return false;
   }

   // ==================== Lifecycle Event Firing ====================

   public static void fireSummoned(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
      for (HubEventListener l : EVENT_LISTENERS) {
         try {
            l.onFakePlayerSummoned(server, actor, profile);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void fireRecalled(MinecraftServer server, ServerPlayer actor, String targetId) {
      for (HubEventListener l : EVENT_LISTENERS) {
         try {
            l.onFakePlayerRecalled(server, actor, targetId);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void fireProfileSaved(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile, String overwriteMode) {
      for (HubEventListener l : EVENT_LISTENERS) {
         try {
            l.onProfileSaved(server, actor, profile, overwriteMode);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void fireProfileDeleted(MinecraftServer server, ServerPlayer actor, FakePlayerProfile removed, boolean alsoRecalled) {
      for (HubEventListener l : EVENT_LISTENERS) {
         try {
            l.onProfileDeleted(server, actor, removed, alsoRecalled);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void fireInventoryOpened(MinecraftServer server, ServerPlayer viewer, UUID targetUuid, String targetId, boolean offline) {
      for (HubEventListener l : EVENT_LISTENERS) {
         try {
            l.onInventoryOpened(server, viewer, targetUuid, targetId, offline);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void fireQuickActionExecuted(MinecraftServer server, ServerPlayer actor, String targetId, QuickActionEntry action) {
      for (HubEventListener l : EVENT_LISTENERS) {
         try {
            l.onQuickActionExecuted(server, actor, targetId, action);
         } catch (Throwable ignored) {
         }
      }
   }
}
