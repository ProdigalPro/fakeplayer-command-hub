package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.FakePlayerProfile;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class OverwriteConfirmScreen extends ResponsiveFpmScreen {
   private final Screen parent;
   private final FakePlayerProfile profile;
   private final FakePlayerProfile existing;
   private String selectedMode = "full";

   public OverwriteConfirmScreen(Screen parent, FakePlayerProfile profile, FakePlayerProfile existing) {
      super(Component.literal("已存在同名假人档案"), 360, 228, 400, 240);
      this.parent = parent;
      this.profile = profile;
      this.existing = existing;
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme);
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);
      g.text(this.font, "已存在同名假人档案", 12, 9, theme.text(), false);
      g.text(this.font, "×", this.canvasW - 18, 9, theme.muted(), false);
      int y = 34;
      g.text(
         this.font, "档案: " + this.existing.getDisplayResolved() + "   ID: " + this.existing.id + "   #" + this.existing.numericId, 14, y, theme.text(), false
      );
      y += 18;
      g.text(this.font, "请选择保存方式（覆盖后不可撤销，并写入审计日志）：", 14, y, theme.muted(), false);
      y += 16;
      this.drawOption(g, 14, y, this.canvasW - 28, 36, "full", "完整覆盖（推荐）", "档案与在场假人的显示名、维度、坐标、朝向、动作与备注全部同步覆盖", mouseX, mouseY, theme);
      y += 42;
      this.drawOption(g, 14, y, this.canvasW - 28, 32, "profile_only", "仅覆盖档案", "仅更新已存档的配置，不改动当前在场假人状态", mouseX, mouseY, theme);
      y += 38;
      this.drawOption(
         g,
         14,
         y,
         this.canvasW - 28,
         32,
         "save_as_new",
         "另存为新档案",
         "保留原档案，自动分配新 ID (#" + ClientStateCache.getNextNumericId() + ") 创建独立档案",
         mouseX,
         mouseY,
         theme
      );
      int btnY = this.canvasH - 30;
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 168,
         btnY,
         72,
         22,
         "取消",
         theme.panelAlt(),
         theme.border(),
         theme.text(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 168, btnY, 72, 22),
         false
      );
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 88,
         btnY,
         76,
         22,
         "确认保存",
         theme.accent(),
         theme.accent(),
         UiHelper.contrastTextOn(theme.accent()),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 88, btnY, 76, 22),
         false
      );
   }

   private void drawOption(GuiGraphicsExtractor g, int x, int y, int w, int h, String mode, String title, String desc, int mx, int my, ThemeManager.Theme theme) {
      boolean sel = this.selectedMode.equals(mode);
      boolean hov = UiHelper.hit((double)mx, (double)my, x, y, w, h);
      UiHelper.drawCard(g, x, y, w, h, sel, hov, theme);
      int rx = x + 10;
      int ry = y + 9;
      g.fill(rx, ry, rx + 10, ry + 10, theme.panelAlt());
      g.outline(rx, ry, 10, 10, sel ? theme.accent() : theme.border());
      if (sel) {
         g.fill(rx + 3, ry + 3, rx + 7, ry + 7, theme.accent());
      }

      g.text(this.font, title, x + 26, y + 6, sel ? theme.accent() : theme.text(), false);
      g.text(this.font, UiHelper.truncate(this.font, desc, w - 34), x + 26, y + 18, theme.muted(), false);
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      if (UiHelper.hit(mx, my, this.canvasW - 24, 4, 20, 20)) {
         this.onClose();
         return true;
      } else {
         int y = 68;
         if (UiHelper.hit(mx, my, 14, y, this.canvasW - 28, 36)) {
            this.selectedMode = "full";
            return true;
         } else {
            y += 42;
            if (UiHelper.hit(mx, my, 14, y, this.canvasW - 28, 32)) {
               this.selectedMode = "profile_only";
               return true;
            } else {
               y += 38;
               if (UiHelper.hit(mx, my, 14, y, this.canvasW - 28, 32)) {
                  this.selectedMode = "save_as_new";
                  return true;
               } else {
                  int btnY = this.canvasH - 30;
                  if (UiHelper.hit(mx, my, this.canvasW - 168, btnY, 72, 22)) {
                     this.onClose();
                     return true;
                  } else if (UiHelper.hit(mx, my, this.canvasW - 88, btnY, 76, 22)) {
                     ClientStateCache.saveProfile(this.profile, this.selectedMode);
                     this.onClose();
                     return true;
                  } else {
                     return false;
                  }
               }
            }
         }
      }
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
