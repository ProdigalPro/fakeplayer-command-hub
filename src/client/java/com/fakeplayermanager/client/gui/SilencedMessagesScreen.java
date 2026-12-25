package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.SilencedMessageLog;
import com.fakeplayermanager.client.config.ThemeManager;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class SilencedMessagesScreen extends ResponsiveFpmScreen {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
   private final Screen parent;
   private EditBox searchBox;
   private String searchQuery = "";
   private int scrollOffset = 0;
   private String copiedNotice = "";

   public SilencedMessagesScreen(Screen parent) {
      super(Component.literal("已静默消息记录（保留 7 天）"), 520, 310, 660, 400);
      this.parent = parent;
   }

   @Override
   protected void initScaledWidgets() {
      this.searchBox = new EditBox(this.font, 14, 34, this.canvasW - 190, 18, Component.literal("搜索消息记录..."));
      this.searchBox.setHint(Component.literal("搜索关键词 / 分类 / 来源..."));
      this.searchBox.setValue(this.searchQuery);
      this.searchBox.setResponder(v -> {
         this.searchQuery = v;
         this.scrollOffset = 0;
      });
      this.addRenderableWidget(this.searchBox);
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme);
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);
      g.text(this.font, "被静默的消息记录（自动保留 7 天） · 今日已静默 " + SilencedMessageLog.countToday() + " 条", 14, 9, theme.text(), false);
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 58,
         4,
         48,
         18,
         "返回",
         theme.panelAlt(),
         theme.border(),
         theme.text(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 58, 4, 48, 18),
         false
      );
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 166,
         34,
         72,
         18,
         "复制全部",
         theme.panelAlt(),
         theme.accent(),
         theme.accent(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 166, 34, 72, 18),
         false
      );
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 86,
         34,
         72,
         18,
         "清空记录",
         theme.panelAlt(),
         theme.danger(),
         theme.danger(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 86, 34, 72, 18),
         false
      );
      int listX = 14;
      int listY = 60;
      int listW = this.canvasW - 28;
      int listH = this.canvasH - 80;
      UiHelper.drawPanel(g, listX, listY, listW, listH, theme.panel(), theme.border());
      List<SilencedMessageLog.Entry> entries = SilencedMessageLog.getEntries(this.searchQuery);
      int rowH = 22;
      int visibleRows = Math.max(1, listH / rowH);
      this.scrollOffset = Math.max(0, Math.min(this.scrollOffset, Math.max(0, entries.size() - visibleRows)));
      if (entries.isEmpty()) {
         g.centeredText(this.font, "暂无被静默的消息记录", listX + listW / 2, listY + listH / 2 - 4, theme.muted());
      } else {
         g.enableScissor(listX + 1, listY + 1, listX + listW - 1, listY + listH - 1);

         for (int i = this.scrollOffset; i < Math.min(entries.size(), this.scrollOffset + visibleRows + 1); i++) {
            SilencedMessageLog.Entry e = entries.get(i);
            int ry = listY + 2 + (i - this.scrollOffset) * rowH;
            boolean hov = mouseY >= listY + 1 && mouseY < listY + listH - 1 && UiHelper.hit((double)mouseX, (double)mouseY, listX + 2, ry, listW - 10, rowH - 2);
            if (hov) {
               g.fill(listX + 2, ry, listX + listW - 8, ry + rowH - 2, theme.panelAlt());
            }

            String time = TIME_FMT.format(Instant.ofEpochSecond(e.timestamp));
            g.text(this.font, time, listX + 6, ry + 6, theme.muted(), false);
            UiHelper.drawPill(g, this.font, listX + 86, ry + 3, SilencedMessageLog.categoryLabel(e.category), theme.panelAlt(), theme.accent());
            g.text(this.font, UiHelper.truncate(this.font, e.message, listW - 250), listX + 188, ry + 6, theme.text(), false);
            UiHelper.drawButton(
               g,
               this.font,
               listX + listW - 54,
               ry + 2,
               42,
               16,
               "复制",
               theme.panelAlt(),
               theme.border(),
               theme.text(),
               mouseY >= listY + 1 && mouseY < listY + listH - 1 && UiHelper.hit((double)mouseX, (double)mouseY, listX + listW - 54, ry + 2, 42, 16),
               false
            );
         }

         g.disableScissor();
         UiHelper.drawScrollbar(g, listX + listW - 6, listY + 2, listH - 4, this.scrollOffset, visibleRows, entries.size(), theme);
      }

      if (!this.copiedNotice.isEmpty()) {
         g.text(this.font, this.copiedNotice, 14, this.canvasH - 15, theme.accent(), false);
      }
   }

   @Override
   protected boolean onScaledMouseScrolled(double mx, double my, double sx, double sy) {
      this.scrollOffset = Math.max(0, this.scrollOffset - (int)Math.signum(sy));
      return true;
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      if (UiHelper.hit(mx, my, this.canvasW - 58, 4, 48, 18)) {
         this.onClose();
         return true;
      } else {
         List<SilencedMessageLog.Entry> entries = SilencedMessageLog.getEntries(this.searchQuery);
         if (!UiHelper.hit(mx, my, this.canvasW - 166, 34, 72, 18)) {
            if (UiHelper.hit(mx, my, this.canvasW - 86, 34, 72, 18)) {
               SilencedMessageLog.clearAll();
               this.copiedNotice = "已清空消息记录";
               return true;
            } else {
               int listX = 14;
               int listY = 60;
               int listW = this.canvasW - 28;
               int listH = this.canvasH - 80;
               int rowH = 22;
               int visibleRows = Math.max(1, listH / rowH);

               if (my >= listY + 1 && my < listY + listH - 1) {
                  for (int i = this.scrollOffset; i < Math.min(entries.size(), this.scrollOffset + visibleRows + 1); i++) {
                     int ry = listY + 2 + (i - this.scrollOffset) * rowH;
                     if (UiHelper.hit(mx, my, listX + listW - 54, ry + 2, 42, 16)) {
                        if (this.minecraft != null) {
                           this.minecraft.keyboardHandler.setClipboard(entries.get(i).message);
                        }

                        this.copiedNotice = "已复制该条消息到剪贴板";
                        return true;
                     }
                  }
               }

               return false;
            }
         } else {
            StringBuilder sb = new StringBuilder();

            for (SilencedMessageLog.Entry e : entries) {
               sb.append("[")
                  .append(TIME_FMT.format(Instant.ofEpochSecond(e.timestamp)))
                  .append("] [")
                  .append(SilencedMessageLog.categoryLabel(e.category))
                  .append("] ")
                  .append(e.message)
                  .append("\n");
            }

            if (this.minecraft != null) {
               this.minecraft.keyboardHandler.setClipboard(sb.toString());
            }

            this.copiedNotice = "已复制 " + entries.size() + " 条消息到剪贴板";
            return true;
         }
      }
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
