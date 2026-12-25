package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.FakeSkinCache;
import com.fakeplayermanager.model.QuickActionEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Refined sharp-corner flat 2D UI toolkit (no rounded corners, no glass, no blur)
 * with high-pixel animated hub emblem renderer.
 */
public final class UiHelper {
   public static final Identifier HUB_ANIM_ICON = Identifier.fromNamespaceAndPath("fakeplayer-manager", "textures/gui/hub_icon_anim.png");
   private static final int HUB_ANIM_FRAMES = 8;
   private static final int HUB_FRAME_PX = 256;

   private UiHelper() {
   }

   /**
    * Renders the 8-frame high-pixel animated emblem for 「假人综合管理中枢」.
    */
   public static void drawAnimatedHubIcon(GuiGraphicsExtractor g, int x, int y, int size) {
      int frame = (int)((System.currentTimeMillis() / 180L) % HUB_ANIM_FRAMES);
      float v = (float)(frame * HUB_FRAME_PX);
      g.blit(RenderPipelines.GUI_TEXTURED, HUB_ANIM_ICON, x, y, 0.0F, v, size, size, HUB_FRAME_PX, HUB_FRAME_PX, HUB_FRAME_PX, HUB_FRAME_PX * HUB_ANIM_FRAMES);
   }

   public static void drawBackdrop(GuiGraphicsExtractor g, int width, int height, ThemeManager.Theme theme) {
      g.fill(0, 0, width, height, theme.backdrop());
   }

   public static void drawWindow(GuiGraphicsExtractor g, int x, int y, int w, int h, ThemeManager.Theme theme) {
      drawWindow(g, x, y, w, h, theme, theme.border());
   }

   public static void drawWindow(GuiGraphicsExtractor g, int x, int y, int w, int h, ThemeManager.Theme theme, int borderColor) {
      // Subtle crisp outer drop shadow (2px right/bottom) for clear separation against game world
      g.fill(x + 2, y + h, x + w + 2, y + h + 2, 0x44000000);
      g.fill(x + w, y + 2, x + w + 2, y + h + 2, 0x44000000);
      g.fill(x, y, x + w, y + h, theme.bg());
      g.outline(x, y, w, h, borderColor);
      // Subtle 1px inner top sheen for crisp structural definition
      if (w > 4 && h > 4) {
         g.fill(x + 1, y + 1, x + w - 1, y + 2, withAlpha(theme.isLightTheme() ? 0xFFFFFFFF : theme.accent(), theme.isLightTheme() ? 110 : 38));
      }
   }

   public static void drawHeader(GuiGraphicsExtractor g, int x, int y, int w, int h, ThemeManager.Theme theme) {
      g.fill(x, y, x + w, y + h, theme.panel());
      g.fill(x, y, x + 2, y + h - 1, theme.accent());
      g.fill(x, y + h - 1, x + w, y + h, theme.border());
   }

   public static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int fillColor, int borderColor) {
      g.fill(x, y, x + w, y + h, fillColor);
      g.outline(x, y, w, h, borderColor);
   }

   public static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, boolean hovered, ThemeManager.Theme theme) {
      int bg = selected
         ? blend(theme.panelAlt(), theme.accent(), theme.isLightTheme() ? 0.14F : 0.18F)
         : (hovered ? theme.panelAlt() : theme.panel());
      int border = selected
         ? theme.accent()
         : (hovered ? blend(theme.border(), theme.accent(), 0.55F) : theme.border());
      g.fill(x, y, x + w, y + h, bg);
      g.outline(x, y, w, h, border);
      if (selected) {
         g.fill(x + 1, y + 1, x + 3, y + h - 1, theme.accent());
      } else if (hovered) {
         g.fill(x + 1, y + 2, x + 2, y + h - 2, withAlpha(theme.accent(), 160));
      }
   }

   public static void drawTaggedButton(
      GuiGraphicsExtractor g,
      Font font,
      int x,
      int y,
      int w,
      int h,
      String label,
      int tagColor,
      boolean showTag,
      boolean hovered,
      boolean disabled
   ) {
      ThemeManager.Theme theme = ThemeManager.current();
      drawButton(g, font, x, y, w, h, label, theme.panelAlt(), theme.border(), theme.text(), hovered, disabled);
      if (showTag && !disabled && h > 4) {
         g.fill(x + 1, y + 2, x + 3, y + h - 2, tagColor);
      }
   }

   public static void drawButton(
      GuiGraphicsExtractor g,
      Font font,
      int x,
      int y,
      int w,
      int h,
      String label,
      int bgColor,
      int borderColor,
      int textColor,
      boolean hovered,
      boolean disabled
   ) {
      ThemeManager.Theme theme = ThemeManager.current();
      boolean isSolidAccent = (bgColor == theme.accent() || bgColor == theme.danger() || bgColor == theme.gold());
      int fill;
      int bdr;
      int txt;

      if (disabled) {
         fill = blend(theme.panel(), theme.bg(), 0.45F);
         bdr = withAlpha(theme.border(), 120);
         txt = withAlpha(theme.muted(), 135);
      } else {
         int delta = theme.isLightTheme() ? -10 : 14;
         fill = hovered ? brighten(bgColor, isSolidAccent ? (theme.isLightTheme() ? 14 : -14) : delta) : bgColor;
         bdr = hovered ? blend(borderColor, theme.accent(), 0.70F) : borderColor;
         txt = isSolidAccent ? contrastTextOn(fill) : textColor;
      }

      g.fill(x, y, x + w, y + h, fill);
      g.outline(x, y, w, h, bdr);

      String clipped = truncate(font, label, Math.max(8, w - 6));
      int tw = font.width(clipped);
      g.text(font, clipped, x + (w - tw) / 2, y + (h - 8) / 2, txt, false);
   }

   public static void drawPill(GuiGraphicsExtractor g, Font font, int x, int y, String text, int bgColor, int textColor) {
      ThemeManager.Theme theme = ThemeManager.current();
      int w = font.width(text) + 10;
      int h = 13;
      g.fill(x, y, x + w, y + h, bgColor);
      g.outline(x, y, w, h, blend(theme.border(), textColor, 0.25F));
      g.text(font, text, x + 5, y + 3, textColor, false);
   }

   public static void drawToggle(GuiGraphicsExtractor g, int x, int y, boolean on, boolean disabled, ThemeManager.Theme theme) {
      int w = 28;
      int h = 14;
      int track = disabled
         ? blend(theme.panel(), theme.bg(), 0.5F)
         : (on ? theme.accent() : theme.panelAlt());
      int bdr = disabled ? withAlpha(theme.border(), 110) : (on ? theme.accent() : theme.border());
      g.fill(x, y, x + w, y + h, track);
      g.outline(x, y, w, h, bdr);
      int knobX = on ? x + w - 12 : x + 2;
      int knobCol = disabled ? theme.muted() : (on ? contrastTextOn(theme.accent()) : theme.text());
      g.fill(knobX, y + 2, knobX + 10, y + h - 2, knobCol);
   }

   public static void drawCheckbox(GuiGraphicsExtractor g, int x, int y, boolean checked, boolean disabled, ThemeManager.Theme theme) {
      int s = 12;
      int bg = disabled ? blend(theme.panel(), theme.bg(), 0.5F) : (checked ? theme.accent() : theme.panelAlt());
      int bdr = checked ? theme.accent() : theme.border();
      g.fill(x, y, x + s, y + s, bg);
      g.outline(x, y, s, s, bdr);
      if (checked) {
         int mark = contrastTextOn(theme.accent());
         g.fill(x + 3, y + 3, x + s - 3, y + s - 3, mark);
      }
   }

   public static void drawProgressBar(GuiGraphicsExtractor g, int x, int y, int w, int h, float ratio, int fillColor, ThemeManager.Theme theme) {
      float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
      g.fill(x, y, x + w, y + h, theme.bg());
      g.outline(x, y, w, h, theme.border());
      int innerW = Math.max(0, w - 2);
      int fw = Math.round(innerW * clamped);
      if (fw > 0 && h > 2) {
         g.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, fillColor);
         if (h >= 4) {
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, brighten(fillColor, 26));
         }
      }
   }

   public static void drawScrollbar(
      GuiGraphicsExtractor g, int x, int y, int h, int scrollOffset, int visibleCount, int totalCount, ThemeManager.Theme theme
   ) {
      if (totalCount <= visibleCount || h < 16) {
         return;
      }
      int trackW = 4;
      g.fill(x, y, x + trackW, y + h, blend(theme.bg(), theme.panel(), 0.5F));
      int maxScroll = Math.max(1, totalCount - visibleCount);
      int thumbH = Math.max(14, Math.round((float)visibleCount / totalCount * h));
      int thumbY = y + Math.round((float)scrollOffset / maxScroll * (h - thumbH));
      g.fill(x, thumbY, x + trackW, thumbY + thumbH, theme.accent());
      g.fill(x, thumbY, x + 1, thumbY + thumbH, brighten(theme.accent(), 28));
   }

   public static void drawSlot(GuiGraphicsExtractor g, int x, int y, boolean highlighted, ThemeManager.Theme theme) {
      int fill = highlighted
         ? blend(theme.bg(), theme.accent(), 0.24F)
         : (theme.isLightTheme() ? blend(theme.bg(), theme.panel(), 0.35F) : blend(theme.bg(), 0xFF000000, 0.28F));
      int bdr = highlighted ? theme.accent() : theme.border();
      g.fill(x, y, x + 18, y + 18, fill);
      // Subtle crisp 1px inner recessed edge so slots feel tactile without blur or rounded corners
      if (!highlighted) {
         int inset = theme.isLightTheme() ? 0x16000000 : 0x26000000;
         g.fill(x + 1, y + 1, x + 17, y + 2, inset);
         g.fill(x + 1, y + 1, x + 2, y + 17, inset);
      }
      g.outline(x, y, 18, 18, bdr);
   }

   public static List<Component> buildQuickActionTooltip(
      QuickActionEntry qa, String fakeId, String executorName, double lookX, double lookY, double lookZ, boolean canRun
   ) {
      List<Component> lines = new ArrayList<>();
      String title = qa.getChineseLabel();
      if (QuickActionEntry.supportsMode(qa.cmd)) {
         title = title + " · " + QuickActionEntry.modeDisplayName(qa.mode);
         if ("interval".equals(qa.mode)) {
            title = title + " (" + Math.max(1, qa.ticks) + " 刻)";
         }
      }
      lines.add(Component.literal(title).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
      String sampleTarget = (fakeId != null && !fakeId.isBlank()) ? fakeId : "<假人名>";
      String cmd = qa.buildCommand(sampleTarget, executorName, lookX, lookY, lookZ);
      if (cmd != null && !cmd.isBlank()) {
         lines.add(Component.literal("完整指令: /" + cmd).withStyle(ChatFormatting.GRAY));
      }
      lines.add(Component.literal("作用: " + qa.getEffectiveNote()).withStyle(ChatFormatting.WHITE));
      lines.add(Component.literal(canRun ? "左键立即执行 · 右键编辑或删除" : "请先派遣并选中在场假人 · 右键可编辑或删除").withStyle(ChatFormatting.DARK_GRAY));
      return lines;
   }

   public static List<Component> buildCommandTooltip(String title, String fullCommand, String description) {
      List<Component> lines = new ArrayList<>();
      lines.add(Component.literal(title).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
      if (fullCommand != null && !fullCommand.isBlank()) {
         lines.add(Component.literal("完整指令: " + fullCommand).withStyle(ChatFormatting.GRAY));
      }
      if (description != null && !description.isBlank()) {
         lines.add(Component.literal("作用: " + description).withStyle(ChatFormatting.WHITE));
      }
      return lines;
   }

   public static void drawPlayerHead(GuiGraphicsExtractor g, UUID uuid, String fallbackName, int x, int y, int size) {
      Identifier tex = resolveSkinTexture(uuid, fallbackName);
      g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 8.0F, 8.0F, size, size, 8, 8, 64, 64);
      g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 40.0F, 8.0F, size, size, 8, 8, 64, 64);
   }

   public static Identifier resolveSkinTexture(UUID uuid, String name) {
      return FakeSkinCache.resolveSkin(uuid, name).body().texturePath();
   }

   public static boolean hit(double mx, double my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   public static String truncate(Font font, String s, int maxWidth) {
      if (s == null) {
         return "";
      }
      if (font.width(s) <= maxWidth) {
         return s;
      }
      String ellipsis = "...";
      int ew = font.width(ellipsis);
      if (maxWidth <= ew) {
         return "";
      }
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < s.length(); i++) {
         sb.append(s.charAt(i));
         if (font.width(sb.toString()) + ew > maxWidth) {
            sb.setLength(Math.max(0, sb.length() - 1));
            break;
         }
      }
      return sb + ellipsis;
   }

   public static int contrastTextOn(int bgColor) {
      int r = (bgColor >>> 16) & 0xFF;
      int g = (bgColor >>> 8) & 0xFF;
      int b = bgColor & 0xFF;
      int lum = (r * 299 + g * 587 + b * 114) / 1000;
      return lum > 145 ? 0xFF14181F : 0xFFF8FAFF;
   }

   public static int withAlpha(int argb, int alpha) {
      return ((alpha & 0xFF) << 24) | (argb & 0xFFFFFF);
   }

   public static int brighten(int argb, int delta) {
      int a = argb >>> 24 & 0xFF;
      int r = Math.min(255, Math.max(0, (argb >>> 16 & 0xFF) + delta));
      int g = Math.min(255, Math.max(0, (argb >>> 8 & 0xFF) + delta));
      int b = Math.min(255, Math.max(0, (argb & 0xFF) + delta));
      return a << 24 | r << 16 | g << 8 | b;
   }

   public static int blend(int c1, int c2, float t) {
      float cl = Math.max(0.0F, Math.min(1.0F, t));
      int a1 = c1 >>> 24 & 0xFF;
      int r1 = c1 >>> 16 & 0xFF;
      int g1 = c1 >>> 8 & 0xFF;
      int b1 = c1 & 0xFF;
      int a2 = c2 >>> 24 & 0xFF;
      int r2 = c2 >>> 16 & 0xFF;
      int g2 = c2 >>> 8 & 0xFF;
      int b2 = c2 & 0xFF;
      int a = (int)(a1 + (a2 - a1) * cl);
      int r = (int)(r1 + (r2 - r1) * cl);
      int g = (int)(g1 + (g2 - g1) * cl);
      int b = (int)(b1 + (b2 - b1) * cl);
      return a << 24 | r << 16 | g << 8 | b;
   }

   public static UUID parseUuidOrNull(String s) {
      if (s != null && !s.isBlank()) {
         try {
            return UUID.fromString(s);
         } catch (Exception ignored) {
         }
      }
      return null;
   }
}
