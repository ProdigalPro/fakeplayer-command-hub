package com.fakeplayermanager.client.config;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.model.FpmGson;
import com.fakeplayermanager.model.FpmSyncSnapshot;
import com.fakeplayermanager.model.QuickActionEntry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;

public class ClientConfig {
   public static final int CURRENT_CONFIG_VERSION = 10;
   private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "FPM-Config-IO");
      t.setDaemon(true);
      return t;
   });

   private static ClientConfig INSTANCE;
   public int version = CURRENT_CONFIG_VERSION;

   // Inventory takeover & general options
   public boolean interceptFakeInventory = true;
   public boolean mainButtonFollowsIntercept = true;
   public boolean rememberWindowState = true;
   public boolean pauseInSingleplayerOnOpen = false;
   public String defaultTab = "online";
   public String sortOrder = "default";

   // Page size (70..140%, default 100%) & width mode ("narrow" | "standard" | "wide")
   public int uiScalePercent = 100;
   public String uiWidthMode = "standard";

   // Ender chest drawer position ("right" | "left_below_quick") & default open states
   public String enderDrawerPosition = "right";
   public boolean defaultOpenFakeEnderChest = false;
   public boolean defaultOpenViewerEnderChest = false;
   public boolean defaultOpenQuickDrawer = false;

   // Refined sharp-corner palette ID
   public String themeId = "ink-dark";

   // Independently toggleable feature modules
   public boolean moduleControlPanel = true;
   public boolean moduleFakeInventory = true;
   public boolean moduleEnderChestDrawer = true;
   public boolean moduleQuickActions = true;
   public boolean module3dPreview = true;
   public boolean moduleAuditLog = true;
   public boolean moduleBatchBar = true;
   public boolean tabChineseNamesEnabled = true;
   public boolean tabShowVitals = true;

   public ClientConfig.SilenceConfig silence = new ClientConfig.SilenceConfig();
   public List<QuickActionEntry> localQuickActions = QuickActionEntry.createDefaults();
   public FpmSyncSnapshot cachedSnapshot = null;

   public static Path configDir() {
      return FabricLoader.getInstance().getConfigDir().resolve("fakeplayer-manager");
   }

   public static Path configPath() {
      return configDir().resolve("client_config.json");
   }

   public static ClientConfig get() {
      if (INSTANCE == null) {
         load();
      }
      return INSTANCE;
   }

   public static void load() {
      Path path = configPath();
      if (Files.exists(path)) {
         try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            ClientConfig loaded = FpmGson.GSON.fromJson(json, ClientConfig.class);
            if (loaded != null) {
               if (loaded.silence == null) {
                  loaded.silence = new ClientConfig.SilenceConfig();
               }
               if (loaded.silence.types == null) {
                  loaded.silence.types = ClientConfig.SilenceConfig.defaultTypes();
               }
               for (Entry<String, Boolean> entry : ClientConfig.SilenceConfig.defaultTypes().entrySet()) {
                  loaded.silence.types.putIfAbsent(entry.getKey(), entry.getValue());
               }
               loaded.silence.types.put("error", false);

               if (loaded.localQuickActions == null) {
                  loaded.localQuickActions = QuickActionEntry.createDefaults();
               } else {
                  for (QuickActionEntry qa : loaded.localQuickActions) {
                     qa.label = qa.getChineseLabel();
                     if (qa.noteAuto || qa.note == null || qa.note.isBlank()) {
                        qa.note = QuickActionEntry.generateAutoNote(qa.cmd, qa.mode, qa.ticks);
                     }
                  }
               }

               boolean migrated = false;
               if (loaded.version < CURRENT_CONFIG_VERSION) {
                  if (loaded.themeId == null || loaded.themeId.isBlank()
                     || "mono-dark".equals(loaded.themeId) || "dark-modern".equals(loaded.themeId)
                     || loaded.themeId.startsWith("liquid-") || loaded.themeId.startsWith("cozy-ui")) {
                     loaded.themeId = "ink-dark";
                  } else if ("mono-light".equals(loaded.themeId) || "light-modern".equals(loaded.themeId)) {
                     loaded.themeId = "nordic-mist";
                  }
                  if (loaded.uiScalePercent < 70 || loaded.uiScalePercent > 140) {
                     loaded.uiScalePercent = 100;
                  }
                  if (loaded.uiWidthMode == null || loaded.uiWidthMode.isBlank()) {
                     loaded.uiWidthMode = "standard";
                  }
                  if (loaded.enderDrawerPosition == null || loaded.enderDrawerPosition.isBlank()) {
                     loaded.enderDrawerPosition = "right";
                  }
                  loaded.pauseInSingleplayerOnOpen = false;
                  loaded.silence.types.put("openInventory", true);
                  loaded.silence.types.put("save", true);
                  loaded.version = CURRENT_CONFIG_VERSION;
                  migrated = true;
               } else {
                  loaded.uiScalePercent = Math.max(70, Math.min(140, loaded.uiScalePercent));
                  if (loaded.uiWidthMode == null || loaded.uiWidthMode.isBlank()) {
                     loaded.uiWidthMode = "standard";
                  }
                  if (loaded.enderDrawerPosition == null || loaded.enderDrawerPosition.isBlank()) {
                     loaded.enderDrawerPosition = "right";
                  }
               }

               INSTANCE = loaded;
               if (migrated) {
                  save();
               }
               return;
            }
         } catch (Exception e) {
            FakePlayerManagerMod.LOGGER.warn("Failed to load client_config.json: {}", e.getMessage());
         }
      }

      INSTANCE = new ClientConfig();
      save();
   }

   public static void save() {
      ClientConfig cfg = INSTANCE;
      if (cfg == null) {
         return;
      }
      cfg.silence.types.put("error", false);
      cfg.uiScalePercent = Math.max(70, Math.min(140, cfg.uiScalePercent));
      final String serialized = FpmGson.GSON.toJson(cfg);
      IO_EXECUTOR.execute(() -> writeAtomic(configPath(), serialized));
   }

   static void writeAtomic(Path target, String content) {
      try {
         Files.createDirectories(target.getParent());
         Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
         Files.writeString(tmp, content, StandardCharsets.UTF_8);
         Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         FakePlayerManagerMod.LOGGER.error("Failed to save {}: {}", target, e.getMessage());
      }
   }

   static void submitIo(Runnable task) {
      IO_EXECUTOR.execute(task);
   }

   public static class SilenceConfig {
      public boolean master = true;
      public Map<String, Boolean> types = defaultTypes();

      public static Map<String, Boolean> defaultTypes() {
         Map<String, Boolean> m = new LinkedHashMap<>();
         m.put("joinQuit", true);
         m.put("summon", true);
         m.put("kill", true);
         m.put("teleport", true);
         m.put("openInventory", true);
         m.put("save", true);
         m.put("error", false);
         return m;
      }

      public boolean isSilenced(String category) {
         if (!this.master) {
            return false;
         }
         return !"error".equals(category) && this.types.getOrDefault(category, false);
      }

      public void setCategory(String category, boolean value) {
         if ("error".equals(category)) {
            this.types.put("error", false);
         } else {
            this.types.put(category, value);
         }
      }

      public void silenceAll() {
         this.master = true;
         for (String key : defaultTypes().keySet()) {
            this.types.put(key, !"error".equals(key));
         }
      }

      public void resetDefaults() {
         this.master = true;
         this.types = defaultTypes();
      }
   }
}
