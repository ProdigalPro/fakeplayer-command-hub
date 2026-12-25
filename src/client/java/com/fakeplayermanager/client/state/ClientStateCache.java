package com.fakeplayermanager.client.state;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.ModCompat;
import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.config.SilencedMessageLog;
import com.fakeplayermanager.model.AuditEntry;
import com.fakeplayermanager.model.FakePlayerProfile;
import com.fakeplayermanager.model.FpmGson;
import com.fakeplayermanager.model.FpmSyncSnapshot;
import com.fakeplayermanager.model.NameMappingEntry;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import com.fakeplayermanager.model.QuickActionEntry;
import com.fakeplayermanager.model.ServerSettingsData;
import com.fakeplayermanager.network.FpmPayloads;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class ClientStateCache {
   private static boolean serverComponentPresent = false;
   private static FpmSyncSnapshot liveSnapshot = new FpmSyncSnapshot();
   private static final Map<UUID, String> lastKnownPosCache = new HashMap<>();
   private static String lastBannerMessage = "";
   private static boolean lastBannerError = false;
   private static long lastBannerUntilMs = 0L;
   private static UUID pendingVerifyUuid = null;
   private static long pendingVerifyDeadlineMs = 0L;
   private static String lastVerifyStatus = "";
   private static boolean lastVerifyFailed = false;

   private ClientStateCache() {
   }

   public static void resetOnDisconnect() {
      serverComponentPresent = false;
      liveSnapshot = new FpmSyncSnapshot();
      pendingVerifyUuid = null;
      lastVerifyStatus = "";
      lastVerifyFailed = false;
   }

   public static void onFullSync(String snapshotJson) {
      try {
         FpmSyncSnapshot snap = FpmGson.COMPACT.fromJson(snapshotJson, FpmSyncSnapshot.class);
         if (snap != null) {
            if (snap.quickActions != null) {
               for (QuickActionEntry qa : snap.quickActions) {
                  qa.label = qa.getChineseLabel();
               }
            }
            liveSnapshot = snap;
            serverComponentPresent = true;
            warmSkinCache(snap.online);
            ClientConfig cfg = ClientConfig.get();
            cfg.cachedSnapshot = snap;
            if (snap.quickActions != null && !snap.quickActions.isEmpty()) {
               cfg.localQuickActions = snap.quickActions;
            }
            ClientConfig.save();
         }
      } catch (Exception ignored) {
      }
   }

   public static void onDeltaOnline(String onlineJson, long revision) {
      try {
         Type t = new TypeToken<List<OnlineFakePlayerInfo>>() {}.getType();
         List<OnlineFakePlayerInfo> list = FpmGson.COMPACT.fromJson(onlineJson, t);
         if (list != null) {
            liveSnapshot.online = list;
            liveSnapshot.revision = revision;
            warmSkinCache(list);
            for (OnlineFakePlayerInfo o : list) {
               try {
                  lastKnownPosCache.put(UUID.fromString(o.uuid), FakePlayerProfile.formatDimensionName(o.dimension) + " " + o.formatCoords());
               } catch (Exception ignored) {
               }
            }
         }
      } catch (Exception ignored) {
      }
   }

   private static void warmSkinCache(List<OnlineFakePlayerInfo> onlineList) {
      if (onlineList == null) {
         return;
      }
      for (OnlineFakePlayerInfo info : onlineList) {
         UUID u = null;
         if (info.uuid != null && !info.uuid.isBlank()) {
            try {
               u = UUID.fromString(info.uuid);
            } catch (Exception ignored) {
            }
         }
         FakeSkinCache.resolveSkin(u, info.id);
      }
   }

   public static void onFeedback(String category, boolean success, String message) {
      setBanner(message, !success);
      if (SilencedMessageLog.shouldAllowFeedback(category, success, message)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            String prefix = success ? "§f[假人综合管理中枢] §r" : "§c[假人综合管理中枢] §r";
            mc.gui.chatListener().handleSystemMessage(Component.literal(prefix + message), false);
         }
      }
   }

   public static void setBanner(String message, boolean error) {
      lastBannerMessage = message == null ? "" : message;
      lastBannerError = error;
      lastBannerUntilMs = System.currentTimeMillis() + 5000L;
   }

   public static String getActiveBannerMessage() {
      return System.currentTimeMillis() < lastBannerUntilMs ? lastBannerMessage : "";
   }

   public static boolean isActiveBannerError() {
      return lastBannerError;
   }

   public static void beginInventoryVerification(UUID targetUuid) {
      pendingVerifyUuid = targetUuid;
      pendingVerifyDeadlineMs = System.currentTimeMillis() + 250L;
      lastVerifyStatus = "正在校验...";
      lastVerifyFailed = false;
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.VerifyInventoryC2SPayload.TYPE)) {
         ClientPlayNetworking.send(new FpmPayloads.VerifyInventoryC2SPayload(targetUuid));
      } else {
         Minecraft mc = Minecraft.getInstance();
         ClientPacketListener conn = mc.getConnection();
         PlayerInfo info = conn != null ? conn.getPlayerInfo(targetUuid) : null;
         if (info != null) {
            pendingVerifyUuid = null;
            lastVerifyStatus = "校验通过";
            lastVerifyFailed = false;
         } else {
            pendingVerifyUuid = null;
            lastVerifyStatus = "假人未在场";
            lastVerifyFailed = true;
         }
      }
   }

   public static void onVerifyInventoryResult(FpmPayloads.VerifyInventoryResultS2CPayload payload) {
      if (pendingVerifyUuid != null && pendingVerifyUuid.equals(payload.targetUuid())) {
         pendingVerifyUuid = null;
      }
      if (payload.valid()) {
         lastVerifyStatus = "已锁定 · " + FakePlayerProfile.formatDimensionName(payload.dimension());
         lastVerifyFailed = false;
      } else {
         lastVerifyStatus = "校验失败: " + payload.reason();
         lastVerifyFailed = true;
         setBanner("假人背包校验失败: " + payload.reason(), true);
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.closeContainer();
         }
      }
   }

   public static void tickVerification() {
      if (pendingVerifyUuid != null && System.currentTimeMillis() > pendingVerifyDeadlineMs) {
         pendingVerifyUuid = null;
         lastVerifyStatus = "UUID 已锁定";
      }
   }

   public static String getLastVerifyStatus() {
      return lastVerifyStatus;
   }

   public static boolean isLastVerifyFailed() {
      return lastVerifyFailed;
   }

   public static boolean isServerComponentPresent() {
      return serverComponentPresent;
   }

   public static boolean isCarpetPresent() {
      return serverComponentPresent ? liveSnapshot.carpetInstalled : ModCompat.isCarpetLoaded();
   }

   public static Map<String, Boolean> getDetectedMods() {
      return serverComponentPresent && liveSnapshot.detectedMods != null && !liveSnapshot.detectedMods.isEmpty()
         ? liveSnapshot.detectedMods
         : ModCompat.collectDetectedMods();
   }

   public static FpmSyncSnapshot effectiveSnapshot() {
      if (serverComponentPresent) {
         return liveSnapshot;
      }
      FpmSyncSnapshot cached = ClientConfig.get().cachedSnapshot;
      return cached != null ? cached : liveSnapshot;
   }

   public static int getNextNumericId() {
      return Math.max(1, effectiveSnapshot().nextNumericId);
   }

   public static ServerSettingsData getServerSettings() {
      ServerSettingsData s = effectiveSnapshot().settings;
      return s != null ? s : new ServerSettingsData();
   }

   public static int getViewerPermissionLevel() {
      if (serverComponentPresent) {
         return liveSnapshot.viewerPermissionLevel;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && (mc.hasSingleplayerServer() || (mc.player != null && mc.player.isCreative()))) {
         return 4;
      }
      return 2;
   }

   /**
    * True whenever the player is permitted to operate Carpet fake players (OP, Creative/Cheats, or Carpet commandPlayer=true).
    */
   public static boolean canOperateFakePlayers() {
      if (!isCarpetPresent()) {
         return false;
      }
      if (serverComponentPresent) {
         return liveSnapshot.canUsePlayerCommand || liveSnapshot.viewerPermissionLevel >= 2;
      }
      return true;
   }

   public static List<String> getDimensions() {
      List<String> dims = effectiveSnapshot().dimensions;
      return dims != null && !dims.isEmpty() ? dims : List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");
   }

   public static List<FakePlayerProfile> getProfiles() {
      List<FakePlayerProfile> list = effectiveSnapshot().profiles;
      return list != null ? list : List.of();
   }

   public static FakePlayerProfile findProfileById(String id) {
      if (id == null) {
         return null;
      }
      for (FakePlayerProfile p : getProfiles()) {
         if (p.id != null && p.id.equalsIgnoreCase(id)) {
            return p;
         }
      }
      return null;
   }

   public static List<AuditEntry> getRecentAudit() {
      List<AuditEntry> list = effectiveSnapshot().recentAudit;
      return list != null ? list : List.of();
   }

   public static List<QuickActionEntry> getQuickActions() {
      return serverComponentPresent && liveSnapshot.quickActions != null
         ? liveSnapshot.quickActions
         : (ClientConfig.get().localQuickActions != null ? ClientConfig.get().localQuickActions : List.of());
   }

   public static List<OnlineFakePlayerInfo> getOnlineFakePlayers() {
      if (serverComponentPresent) {
         return liveSnapshot.online != null ? liveSnapshot.online : List.of();
      }
      Minecraft mc = Minecraft.getInstance();
      ClientPacketListener conn = mc.getConnection();
      ClientLevel level = mc.level;
      if (conn == null) {
         return List.of();
      }
      List<OnlineFakePlayerInfo> result = new ArrayList<>();
      Set<String> knownFakeIds = new HashSet<>();
      for (FakePlayerProfile p : getProfiles()) {
         if (p.id != null) {
            knownFakeIds.add(p.id.toLowerCase(Locale.ROOT));
         }
      }
      for (PlayerInfo pi : conn.getOnlinePlayers()) {
         UUID uuid = pi.getProfile().id();
         String name = pi.getProfile().name();
         if (mc.player != null && mc.player.getUUID().equals(uuid)) {
            continue;
         }
         FakePlayerProfile prof = findProfileById(name);
         NameMappingEntry mapped = effectiveSnapshot().names != null ? effectiveSnapshot().names.get(uuid.toString()) : null;
         if (prof != null || mapped != null || knownFakeIds.contains(name.toLowerCase(Locale.ROOT))) {
            OnlineFakePlayerInfo info = new OnlineFakePlayerInfo();
            info.uuid = uuid.toString();
            info.id = name;
            if (prof != null) {
               info.numericId = prof.numericId;
               info.display = prof.display;
               info.dimension = prof.dimension;
            } else if (mapped != null) {
               info.display = mapped.display;
            }
            Player loaded = level != null ? level.getPlayerByUUID(uuid) : null;
            if (loaded != null) {
               info.x = loaded.getX();
               info.y = loaded.getY();
               info.z = loaded.getZ();
               info.yaw = loaded.getYRot();
               info.pitch = loaded.getXRot();
               info.health = loaded.getHealth();
               info.maxHealth = loaded.getMaxHealth();
               info.dimension = level.dimension().identifier().toString();
               info.positionKnown = true;
               lastKnownPosCache.put(uuid, FakePlayerProfile.formatDimensionName(info.dimension) + " " + info.formatCoords());
            } else {
               info.positionKnown = false;
               info.lastKnownSummary = lastKnownPosCache.getOrDefault(uuid, "");
            }
            info.gameMode = pi.getGameMode() != null ? pi.getGameMode().getSerializedName() : "survival";
            result.add(info);
         }
      }
      return result;
   }

   public static OnlineFakePlayerInfo getOnlineInfoForTab(UUID uuid, String gameName) {
      for (OnlineFakePlayerInfo info : getOnlineFakePlayers()) {
         if ((uuid != null && uuid.toString().equalsIgnoreCase(info.uuid)) || (gameName != null && gameName.equalsIgnoreCase(info.id))) {
            return info;
         }
      }
      return null;
   }

   public static String getFakeDisplayNameForTab(UUID uuid, String gameName) {
      FpmSyncSnapshot snap = effectiveSnapshot();
      if (snap.names != null && uuid != null) {
         NameMappingEntry entry = snap.names.get(uuid.toString());
         if (entry != null && entry.display != null && !entry.display.isBlank()) {
            return entry.display;
         }
      }
      for (OnlineFakePlayerInfo info : getOnlineFakePlayers()) {
         if ((uuid != null && uuid.toString().equalsIgnoreCase(info.uuid)) || (gameName != null && gameName.equalsIgnoreCase(info.id))) {
            return info.getDisplayResolved();
         }
      }
      return null;
   }

   public static boolean mentionsKnownFakePlayer(String text) {
      if (text == null || text.isBlank()) {
         return false;
      }
      for (OnlineFakePlayerInfo info : getOnlineFakePlayers()) {
         if (info.id != null && !info.id.isBlank() && text.contains(info.id)) {
            return true;
         }
         if (info.display != null && !info.display.isBlank() && text.contains(info.display)) {
            return true;
         }
      }
      for (FakePlayerProfile p : getProfiles()) {
         if (p.id != null && !p.id.isBlank() && text.contains(p.id)) {
            return true;
         }
         if (p.display != null && !p.display.isBlank() && text.contains(p.display)) {
            return true;
         }
      }
      return false;
   }

   public static void sendHello() {
      if (ClientPlayNetworking.canSend(FpmPayloads.HelloC2SPayload.TYPE)) {
         ClientConfig cfg = ClientConfig.get();
         ClientPlayNetworking.send(new FpmPayloads.HelloC2SPayload(
            FakePlayerManagerMod.MOD_VERSION,
            effectiveSnapshot().revision,
            cfg.moduleFakeInventory && cfg.interceptFakeInventory,
            cfg.moduleEnderChestDrawer && cfg.defaultOpenFakeEnderChest,
            cfg.moduleEnderChestDrawer && cfg.defaultOpenViewerEnderChest
         ));
      }
   }

   public static void syncInterceptPref() {
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.ClientPrefsSyncC2SPayload.TYPE)) {
         ClientConfig cfg = ClientConfig.get();
         ClientPlayNetworking.send(new FpmPayloads.ClientPrefsSyncC2SPayload(
            cfg.moduleFakeInventory && cfg.interceptFakeInventory,
            cfg.moduleEnderChestDrawer && cfg.defaultOpenFakeEnderChest,
            cfg.moduleEnderChestDrawer && cfg.defaultOpenViewerEnderChest
         ));
      }
   }

   public static void saveProfile(FakePlayerProfile profile, String overwriteMode) {
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.ProfileSaveC2SPayload.TYPE)) {
         ClientPlayNetworking.send(new FpmPayloads.ProfileSaveC2SPayload(FpmGson.COMPACT.toJson(profile), overwriteMode));
      } else {
         setBanner("服务端未安装假人综合管理中枢：档案与同步不可用", true);
      }
   }

   public static void deleteProfile(String profileId, boolean alsoKill) {
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.ProfileDeleteC2SPayload.TYPE)) {
         ClientPlayNetworking.send(new FpmPayloads.ProfileDeleteC2SPayload(profileId, alsoKill));
      } else {
         setBanner("服务端未安装假人综合管理中枢：档案与同步不可用", true);
      }
   }

   public static void sendPlayerAction(String actionType, String targetId, String extraJson) {
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.FakePlayerActionC2SPayload.TYPE)) {
         ClientPlayNetworking.send(new FpmPayloads.FakePlayerActionC2SPayload(actionType, targetId == null ? "" : targetId, extraJson == null ? "" : extraJson));
      } else {
         Minecraft mc = Minecraft.getInstance();
         ClientPacketListener conn = mc.getConnection();
         if (conn == null) {
            return;
         }
         switch (actionType) {
            case "summon" -> {
               FakePlayerProfile prof = findProfileById(targetId);
               if (prof != null) {
                  conn.sendCommand(String.format(
                     Locale.ROOT,
                     "player %s spawn at %.3f %.3f %.3f facing %.3f %.3f in %s in %s",
                     prof.id, prof.x(), prof.y(), prof.z(), prof.yaw, prof.pitch, prof.dimension, prof.gameMode
                  ));
               }
            }
            case "tp_here" -> conn.sendCommand("tp " + targetId + " " + (mc.player != null ? mc.player.getGameProfile().name() : "@s"));
            case "tp_to_fake" -> conn.sendCommand("tp " + (mc.player != null ? mc.player.getGameProfile().name() : "@s") + " " + targetId);
            case "kill" -> conn.sendCommand("player " + targetId + " kill");
            case "stop" -> conn.sendCommand("player " + targetId + " stop");
            case "open_inventory" -> conn.sendCommand("player " + targetId + " inventory");
            case "quick_cmd" -> {
               QuickActionEntry qa = FpmGson.COMPACT.fromJson(extraJson, QuickActionEntry.class);
               if (qa != null) {
                  String cmd = mc.player != null
                     ? qa.buildCommand(targetId, mc.player.getGameProfile().name(), mc.player.getX(), mc.player.getEyeY(), mc.player.getZ())
                     : qa.buildCommand(targetId, "@s");
                  if (!cmd.isBlank()) {
                     conn.sendCommand(cmd);
                  }
               }
            }
            case "kill_all" -> {
               for (OnlineFakePlayerInfo o : getOnlineFakePlayers()) {
                  conn.sendCommand("player " + o.id + " kill");
               }
            }
            case "stop_all" -> {
               for (OnlineFakePlayerInfo o : getOnlineFakePlayers()) {
                  conn.sendCommand("player " + o.id + " stop");
               }
            }
         }
      }
   }

   public static void saveQuickActions(List<QuickActionEntry> list) {
      ClientConfig.get().localQuickActions = list;
      ClientConfig.save();
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.QuickActionsSaveC2SPayload.TYPE)) {
         ClientPlayNetworking.send(new FpmPayloads.QuickActionsSaveC2SPayload(FpmGson.COMPACT.toJson(list)));
      } else {
         liveSnapshot.quickActions = list;
         setBanner("已保存在本地快捷指令栏", false);
      }
   }

   public static void updateServerSettings(boolean allowCreative, boolean allowOp) {
      if (serverComponentPresent && ClientPlayNetworking.canSend(FpmPayloads.ServerSettingsUpdateC2SPayload.TYPE)) {
         ClientPlayNetworking.send(new FpmPayloads.ServerSettingsUpdateC2SPayload(allowCreative, allowOp));
      } else {
         setBanner("服务端未安装假人综合管理中枢：全局开关不可用", true);
      }
   }
}
