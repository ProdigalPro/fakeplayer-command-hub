package com.fakeplayermanager.client.state;

import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.model.FpmGson;
import com.google.common.collect.ImmutableMultimap;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Resolves and persistently caches real `PlayerSkin` entries for online, recalled, AND never-deployed fake players!
 * Priority:
 * 1. Live `ClientPacketListener` `PlayerInfo` (cached immediately + persisted to `skin_cache.json`)
 * 2. In-memory resolved `PlayerSkin` cache (`BY_UUID` / `BY_NAME`)
 * 3. Persisted `skin_cache.json` texture properties (hydrated via `SkinManager` with 0 network wait!)
 * 4. MC 26.2's official `PlayerSkinRenderCache` via `ResolvableProfile.createUnresolved(name/uuid)`,
 *    persisting resolved textures for instant display across restarts!
 */
public final class FakeSkinCache {
   private static final Map<String, PlayerSkin> BY_NAME = new ConcurrentHashMap<>();
   private static final Map<UUID, PlayerSkin> BY_UUID = new ConcurrentHashMap<>();
   private static final Map<String, SavedTexture> SAVED_TEXTURES = new ConcurrentHashMap<>();
   private static final Map<String, ResolvableProfile> RESOLVABLE_BY_KEY = new ConcurrentHashMap<>();
   private static final Set<String> HYDRATING = ConcurrentHashMap.newKeySet();
   private static final Set<String> LOOKUP_STARTED = ConcurrentHashMap.newKeySet();
   private static volatile boolean diskLoaded = false;

   private FakeSkinCache() {
   }

   public static final class SavedTexture {
      public String uuid;
      public String name;
      public String value;
      public String signature;

      public SavedTexture() {
      }

      public SavedTexture(String uuid, String name, String value, String signature) {
         this.uuid = uuid;
         this.name = name;
         this.value = value;
         this.signature = signature;
      }
   }

   private static Path cachePath() {
      return ClientConfig.configDir().resolve("skin_cache.json");
   }

   public static synchronized void ensureLoaded() {
      if (diskLoaded) {
         return;
      }
      diskLoaded = true;
      Path p = cachePath();
      if (Files.isRegularFile(p)) {
         try {
            String json = Files.readString(p, StandardCharsets.UTF_8);
            Type t = new TypeToken<Map<String, SavedTexture>>() {}.getType();
            Map<String, SavedTexture> loaded = FpmGson.GSON.fromJson(json, t);
            if (loaded != null) {
               SAVED_TEXTURES.putAll(loaded);
            }
         } catch (Exception ignored) {
         }
      }
   }

   private static synchronized void saveDisk() {
      try {
         Path p = cachePath();
         Files.createDirectories(p.getParent());
         Map<String, SavedTexture> snap = new LinkedHashMap<>(SAVED_TEXTURES);
         Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
         Files.writeString(tmp, FpmGson.GSON.toJson(snap), StandardCharsets.UTF_8);
         Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception ignored) {
      }
   }

   public static void remember(UUID uuid, String name, PlayerSkin skin) {
      if (skin == null) {
         return;
      }
      if (uuid != null) {
         BY_UUID.put(uuid, skin);
      }
      if (name != null && !name.isBlank()) {
         BY_NAME.put(name.toLowerCase(Locale.ROOT), skin);
      }
   }

   private static void persistProfileTextures(GameProfile profile, UUID fallbackUuid, String fallbackName) {
      if (profile == null || profile.properties() == null) {
         return;
      }
      Collection<Property> props = profile.properties().get("textures");
      if (props == null || props.isEmpty()) {
         return;
      }
      Property tex = props.iterator().next();
      if (tex == null || tex.value() == null || tex.value().isBlank()) {
         return;
      }
      String normName = (profile.name() != null && !profile.name().isBlank())
         ? profile.name().toLowerCase(Locale.ROOT)
         : (fallbackName != null && !fallbackName.isBlank() ? fallbackName.toLowerCase(Locale.ROOT) : null);
      if (normName == null) {
         return;
      }
      String uuidStr = profile.id() != null ? profile.id().toString() : (fallbackUuid != null ? fallbackUuid.toString() : "");
      SavedTexture prev = SAVED_TEXTURES.get(normName);
      if (prev != null && tex.value().equals(prev.value)) {
         return;
      }
      SAVED_TEXTURES.put(normName, new SavedTexture(uuidStr, profile.name() != null ? profile.name() : fallbackName, tex.value(), tex.signature()));
      saveDisk();
   }

   public static PlayerSkin resolveSkin(UUID uuid, String name) {
      ensureLoaded();
      Minecraft mc = Minecraft.getInstance();
      ClientPacketListener conn = mc.getConnection();
      if (conn != null) {
         PlayerInfo info = null;
         if (uuid != null) {
            info = conn.getPlayerInfo(uuid);
         }
         if (info == null && name != null && !name.isBlank()) {
            info = conn.getPlayerInfoIgnoreCase(name);
         }
         if (info != null && info.getSkin() != null) {
            PlayerSkin liveSkin = info.getSkin();
            remember(info.getProfile().id(), info.getProfile().name(), liveSkin);
            remember(uuid, name, liveSkin);
            persistProfileTextures(info.getProfile(), uuid, name);
            return liveSkin;
         }
      }

      if (uuid != null) {
         PlayerSkin cached = BY_UUID.get(uuid);
         if (cached != null) {
            return cached;
         }
      }
      String normName = (name != null && !name.isBlank()) ? name.toLowerCase(Locale.ROOT) : null;
      if (normName != null) {
         PlayerSkin cached = BY_NAME.get(normName);
         if (cached != null) {
            return cached;
         }
      }

      // 3. Hydrate from persisted `skin_cache.json` (0 network latency, works even offline!)
      if (normName != null) {
         SavedTexture saved = SAVED_TEXTURES.get(normName);
         if (saved != null && saved.value != null && !saved.value.isBlank()) {
            if (HYDRATING.add(normName)) {
               try {
                  UUID profUuid = uuid;
                  if (profUuid == null && saved.uuid != null && !saved.uuid.isBlank()) {
                     profUuid = UUID.fromString(saved.uuid);
                  }
                  if (profUuid == null) {
                     profUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
                  }
                  Property prop = saved.signature != null && !saved.signature.isBlank()
                     ? new Property("textures", saved.value, saved.signature)
                     : new Property("textures", saved.value);
                  GameProfile gp = new GameProfile(profUuid, saved.name != null ? saved.name : name, new PropertyMap(ImmutableMultimap.of("textures", prop)));
                  mc.getSkinManager().get(gp).thenAccept(optSkin -> {
                     optSkin.ifPresent(skin -> remember(uuid, name, skin));
                  });
               } catch (Exception ignored) {
               }
            }
         }
      }

      // 4. Official MC 26.2 PlayerSkinRenderCache for never-deployed fake players!
      try {
         PlayerSkinRenderCache skinCache = mc.playerSkinRenderCache();
         if (skinCache != null) {
            ResolvableProfile rp = getOrCreateResolvable(uuid, name, normName);
            if (rp != null) {
               String lookupKey = normName != null ? "n:" + normName : "u:" + uuid;
               if (LOOKUP_STARTED.add(lookupKey)) {
                  skinCache.lookup(rp).thenAccept(optInfo -> {
                     optInfo.ifPresent(renderInfo -> {
                        if (renderInfo.playerSkin() != null) {
                           remember(renderInfo.gameProfile().id(), renderInfo.gameProfile().name(), renderInfo.playerSkin());
                           remember(uuid, name, renderInfo.playerSkin());
                           persistProfileTextures(renderInfo.gameProfile(), uuid, name);
                        }
                     });
                  });
               }
               PlayerSkinRenderCache.RenderInfo renderInfo = skinCache.getOrDefault(rp);
               if (renderInfo != null && renderInfo.playerSkin() != null) {
                  return renderInfo.playerSkin();
               }
            }
         }
      } catch (Throwable ignored) {
      }

      UUID effective = uuid != null
         ? uuid
         : UUID.nameUUIDFromBytes(("OfflinePlayer:" + (name == null ? "Steve" : name)).getBytes(StandardCharsets.UTF_8));
      return DefaultPlayerSkin.get(effective);
   }

   private static ResolvableProfile getOrCreateResolvable(UUID uuid, String name, String normName) {
      if (uuid != null && uuid.version() == 4) {
         String key = "u4:" + uuid;
         return RESOLVABLE_BY_KEY.computeIfAbsent(key, k -> ResolvableProfile.createUnresolved(uuid));
      }
      if (normName != null && name != null && !name.isBlank()) {
         String key = "n:" + normName;
         return RESOLVABLE_BY_KEY.computeIfAbsent(key, k -> ResolvableProfile.createUnresolved(name.trim()));
      }
      if (uuid != null) {
         String key = "u:" + uuid;
         return RESOLVABLE_BY_KEY.computeIfAbsent(key, k -> ResolvableProfile.createUnresolved(uuid));
      }
      return null;
   }
}
