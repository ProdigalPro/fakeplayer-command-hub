package com.fakeplayermanager;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class ModCompat {
   public static final String TARGET_MC_PREFIX = "26.2";

   private ModCompat() {
   }

   public static boolean isCarpetLoaded() {
      return FabricLoader.getInstance().isModLoaded("carpet");
   }

   public static boolean isOrgLoaded() {
      return isAnyLoaded("carpet-org-addition", "carpetorgaddition");
   }

   public static boolean isTisLoaded() {
      return isAnyLoaded("carpet-tis-addition", "carpettisaddition");
   }

   public static boolean isAmsLoaded() {
      return isAnyLoaded("carpet-ams-addition", "carpetamsaddition");
   }

   public static boolean isIgnyLoaded() {
      return isAnyLoaded("carpet-igny-addition", "igny", "carpetignyaddition");
   }

   public static boolean isFgaLoaded() {
      return isAnyLoaded("fga", "carpet-fga", "carpet-fga-addition");
   }

   public static boolean isGcaLoaded() {
      return isAnyLoaded("gca", "carpet-gca", "gugle-carpet-addition");
   }

   public static boolean isQuickShulkerLoaded() {
      return isAnyLoaded("quickshulker", "quick_shulker");
   }

   public static boolean isAnyLoaded(String... modIds) {
      FabricLoader loader = FabricLoader.getInstance();

      for (String id : modIds) {
         if (loader.isModLoaded(id)) {
            return true;
         }
      }

      return false;
   }

   public static Map<String, Boolean> collectDetectedMods() {
      Map<String, Boolean> map = new LinkedHashMap<>();
      map.put("Carpet", isCarpetLoaded());
      map.put("Org", isOrgLoaded());
      map.put("TIS", isTisLoaded());
      map.put("AMS", isAmsLoaded());
      map.put("IGNY", isIgnyLoaded());
      map.put("FGA", isFgaLoaded());
      map.put("GCA", isGcaLoaded());
      map.put("QuickShulker", isQuickShulkerLoaded());
      return map;
   }

   public static String getRunningMinecraftVersion() {
      return FabricLoader.getInstance().getModContainer("minecraft").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
   }

   public static String checkVersionMismatchMessage() {
      String mc = getRunningMinecraftVersion();
      return mc != null && !mc.equals("unknown") && !mc.startsWith("26.2") ? "这是 26.2 版，当前游戏版本为 " + mc + "，请下载对应版本" : null;
   }
}
