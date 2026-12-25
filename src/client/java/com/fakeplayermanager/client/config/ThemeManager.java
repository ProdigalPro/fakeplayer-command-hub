package com.fakeplayermanager.client.config;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Curated sharp-corner flat palette manager (8 refined palettes + custom JSON support, no blur/glass/rounding).
 */
public final class ThemeManager {
   private static final Set<String> ALLOWED_TOP_KEYS = Set.of("id", "name", "colors", "slotScale");
   private static final Set<String> ALLOWED_COLOR_KEYS = Set.of(
      "bg", "panel", "panelAlt", "border", "text", "muted", "accent", "danger", "gold"
   );
   private static final Map<String, Theme> THEMES = new LinkedHashMap<>();
   private static final List<RejectedTheme> REJECTED = new ArrayList<>();

   private ThemeManager() {
   }

   public static void reload() {
      THEMES.clear();
      REJECTED.clear();

      // 1. Ink Dark (Default)
      THEMES.put(
         "ink-dark",
         new Theme(
            "ink-dark", "墨韵深灰", "沉稳深灰 · 冰蓝点缀", true,
            0xF212151B, 0xFF191D25, 0xFF232833, 0xFF343C4B,
            0x7E080A0E,
            0xFFEEF2F7, 0xFF8C97AA, 0xFF5BA8E8, 0xFFE06C75, 0xFFE5B869,
            1.0F
         )
      );

      // 2. Nordic Mist
      THEMES.put(
         "nordic-mist",
         new Theme(
            "nordic-mist", "北欧雪雾", "柔雾浅灰 · 矢车菊蓝", true,
            0xF4EAEFF5, 0xFFF6F8FB, 0xFFE6ECF3, 0xFFC5CFDC,
            0x56101520,
            0xFF222A35, 0xFF667385, 0xFF3574CC, 0xFFC94A54, 0xFFB88022,
            1.0F
         )
      );

      // 3. Jade Celadon
      THEMES.put(
         "jade-celadon",
         new Theme(
            "jade-celadon", "青瓷松烟", "松烟深黛 · 翠玉青调", true,
            0xF2101817, 0xFF162220, 0xFF1F2F2C, 0xFF314944,
            0x7E070D0C,
            0xFFEDF6F3, 0xFF87A49D, 0xFF4AC49B, 0xFFE06B74, 0xFFE2BA68,
            1.0F
         )
      );

      // 4. Amber Noir
      THEMES.put(
         "amber-noir",
         new Theme(
            "amber-noir", "黑金琥珀", "深邃炭褐 · 琥珀鎏金", true,
            0xF2151311, 0xFF1E1B18, 0xFF2A2520, 0xFF443B31,
            0x800B0907,
            0xFFF6F1E9, 0xFFA3988A, 0xFFE0A548, 0xFFD9655E, 0xFFF0C674,
            1.0F
         )
      );

      // 5. Midnight Indigo
      THEMES.put(
         "midnight-indigo",
         new Theme(
            "midnight-indigo", "星夜靛蓝", "午夜深靛 · 星芒蓝调", true,
            0xF20F1320, 0xFF161C2E, 0xFF202840, 0xFF323E5E,
            0x82060812,
            0xFFEDF2FF, 0xFF8D9AB8, 0xFF6D9BFF, 0xFFE36B7E, 0xFFEBC06D,
            1.0F
         )
      );

      // 6. Rose Velvet
      THEMES.put(
         "rose-velvet",
         new Theme(
            "rose-velvet", "绯雾暮樱", "暗梅丝绒 · 暮樱柔粉", true,
            0xF2191318, 0xFF231A21, 0xFF30242D, 0xFF4A3745,
            0x800D080C,
            0xFFF8EFF4, 0xFFA994A2, 0xFFE27CA6, 0xFFEA6B78, 0xFFE6BA70,
            1.0F
         )
      );

      // 7. Warm Paper
      THEMES.put(
         "warm-paper",
         new Theme(
            "warm-paper", "羊皮暖白", "温润宣纸 · 浅棕赭金", true,
            0xF4EFEAE0, 0xFFF9F6EF, 0xFFEAE3D5, 0xFFCFC5B2,
            0x5616120C,
            0xFF2C251D, 0xFF746859, 0xFFB07228, 0xFFC04B44, 0xFF9F6E1A,
            1.0F
         )
      );

      // 8. Mono Obsidian
      THEMES.put(
         "mono-obsidian",
         new Theme(
            "mono-obsidian", "极简曜黑", "纯粹黑白 · 锐利高对比", true,
            0xF20D0D0D, 0xFF161616, 0xFF222222, 0xFF3E3E3E,
            0x88000000,
            0xFFF5F5F5, 0xFF969696, 0xFFEAEAEA, 0xFFD66A6A, 0xFFD9B468,
            1.0F
         )
      );

      Path themesDir = ClientConfig.configDir().resolve("themes");
      try {
         Files.createDirectories(themesDir);
         try (Stream<Path> stream = Files.list(themesDir)) {
            stream.filter(p -> p.toString().toLowerCase(Locale.ROOT).endsWith(".json")).sorted().forEach(ThemeManager::loadCustomTheme);
         }
      } catch (Exception e) {
         FakePlayerManagerMod.LOGGER.warn("Failed scanning custom themes dir: {}", e.getMessage());
      }
   }

   private static void loadCustomTheme(Path file) {
      String fileName = file.getFileName().toString();
      try {
         String raw = Files.readString(file, StandardCharsets.UTF_8);
         JsonElement rootEl = JsonParser.parseString(raw);
         if (!rootEl.isJsonObject()) {
            REJECTED.add(new RejectedTheme(fileName, "根节点必须是 JSON 对象"));
            return;
         }

         JsonObject obj = rootEl.getAsJsonObject();
         for (String key : obj.keySet()) {
            if (!ALLOWED_TOP_KEYS.contains(key)) {
               REJECTED.add(new RejectedTheme(fileName, "包含不支持字段 \"" + key + "\""));
               return;
            }
         }

         if (!obj.has("id") || !obj.get("id").isJsonPrimitive() || obj.get("id").getAsString().isBlank()) {
            REJECTED.add(new RejectedTheme(fileName, "缺少有效的 id 字段"));
            return;
         }

         String id = obj.get("id").getAsString().trim();
         if (THEMES.containsKey(id)) {
            REJECTED.add(new RejectedTheme(fileName, "主题 id 冲突: " + id));
            return;
         }

         if (!obj.has("colors") || !obj.get("colors").isJsonObject()) {
            REJECTED.add(new RejectedTheme(fileName, "缺少 colors 对象"));
            return;
         }

         JsonObject colors = obj.getAsJsonObject("colors");
         for (String cKey : colors.keySet()) {
            if (!ALLOWED_COLOR_KEYS.contains(cKey)) {
               REJECTED.add(new RejectedTheme(fileName, "colors 中包含不支持字段 \"" + cKey + "\""));
               return;
            }
         }

         Theme base = THEMES.get("ink-dark");
         int bg = parseHexColor(colors, "bg", base.bg, 0xF2);
         int panel = parseHexColor(colors, "panel", base.panel, 0xFF);
         int panelAlt = parseHexColor(colors, "panelAlt", shiftBrightness(panel, 10), 0xFF);
         int border = parseHexColor(colors, "border", base.border, 0xFF);
         int text = parseHexColor(colors, "text", base.text, 0xFF);
         int muted = parseHexColor(colors, "muted", base.muted, 0xFF);
         int accent = parseHexColor(colors, "accent", base.accent, 0xFF);
         int danger = parseHexColor(colors, "danger", base.danger, 0xFF);
         int gold = parseHexColor(colors, "gold", base.gold, 0xFF);
         float slotScale = obj.has("slotScale") ? Math.max(0.75F, Math.min(1.5F, obj.get("slotScale").getAsFloat())) : 1.0F;
         String displayName = obj.has("name") && obj.get("name").isJsonPrimitive() && !obj.get("name").getAsString().isBlank()
            ? obj.get("name").getAsString().trim()
            : "自定义: " + id;
         THEMES.put(id, new Theme(id, displayName, "自定义配色", false, bg, panel, panelAlt, border, base.backdrop, text, muted, accent, danger, gold, slotScale));
      } catch (IllegalArgumentException e) {
         REJECTED.add(new RejectedTheme(fileName, e.getMessage()));
      } catch (Exception e) {
         REJECTED.add(new RejectedTheme(fileName, "JSON 解析失败: " + e.getMessage()));
      }
   }

   private static int parseHexColor(JsonObject colors, String key, int fallback, int defaultAlpha) {
      if (!colors.has(key)) {
         return fallback;
      }
      JsonElement el = colors.get(key);
      if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
         String hex = el.getAsString().trim();
         if (hex.startsWith("#")) {
            hex = hex.substring(1);
         }
         if (hex.length() == 6) {
            return (defaultAlpha & 0xFF) << 24 | (Integer.parseInt(hex, 16) & 0xFFFFFF);
         } else if (hex.length() == 8) {
            return (int)Long.parseLong(hex, 16);
         } else {
            throw new IllegalArgumentException("colors." + key + " 格式无效: " + el.getAsString());
         }
      }
      throw new IllegalArgumentException("colors." + key + " 必须是 #RRGGBB 或 #AARRGGBB 字符串");
   }

   private static int shiftBrightness(int argb, int delta) {
      int a = argb >>> 24 & 0xFF;
      int r = Math.max(0, Math.min(255, (argb >>> 16 & 0xFF) + delta));
      int g = Math.max(0, Math.min(255, (argb >>> 8 & 0xFF) + delta));
      int b = Math.max(0, Math.min(255, (argb & 0xFF) + delta));
      return a << 24 | r << 16 | g << 8 | b;
   }

   public static Theme current() {
      if (THEMES.isEmpty()) {
         reload();
      }
      String id = ClientConfig.get().themeId;
      return THEMES.getOrDefault(id, THEMES.get("ink-dark"));
   }

   public static Collection<Theme> allThemes() {
      if (THEMES.isEmpty()) {
         reload();
      }
      return THEMES.values();
   }

   public static List<RejectedTheme> rejectedThemes() {
      return Collections.unmodifiableList(REJECTED);
   }

   public static int parseColorHex(String hex, int fallback) {
      if (hex == null || hex.isBlank()) {
         return fallback;
      }
      try {
         String s = hex.trim();
         if (s.startsWith("#")) {
            s = s.substring(1);
         }
         if (s.length() == 6) {
            return 0xFF000000 | Integer.parseInt(s, 16);
         }
         if (s.length() == 8) {
            return (int)Long.parseLong(s, 16);
         }
      } catch (Exception ignored) {
      }
      return fallback;
   }

   public record RejectedTheme(String fileName, String reason) {
   }

   public record Theme(
      String id,
      String displayName,
      String subtitle,
      boolean builtIn,
      int bg,
      int panel,
      int panelAlt,
      int border,
      int backdrop,
      int text,
      int muted,
      int accent,
      int danger,
      int gold,
      float slotScale
   ) {
      public boolean isLightTheme() {
         int r = (this.panel >>> 16) & 0xFF;
         int g = (this.panel >>> 8) & 0xFF;
         int b = this.panel & 0xFF;
         return (r * 299 + g * 587 + b * 114) / 1000 > 150;
      }
   }
}
