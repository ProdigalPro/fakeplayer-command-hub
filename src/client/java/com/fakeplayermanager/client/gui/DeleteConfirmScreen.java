package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.FakePlayerProfile;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class DeleteConfirmScreen extends ResponsiveFpmScreen {
   private final Screen parent;
   private final FakePlayerProfile profile;
   private boolean alsoKill = true;

   public DeleteConfirmScreen(Screen parent, FakePlayerProfile profile) {
      super(Component.literal("删除假人档案"), 350, 166, 390, 180);
      this.parent = parent;
      this.profile = profile;
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme, theme.danger());
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);
      g.text(this.font, "删除假人档案（二次确认）", 12, 9, theme.text(), false);
      g.text(this.font, "×", this.canvasW - 18, 9, theme.muted(), false);
      g.text(
         this.font, "档案: " + this.profile.getDisplayResolved() + "   游戏名: " + this.profile.id + "   #" + this.profile.numericId, 14, 38, theme.text(), false
      );
      g.text(this.font, "全服共享档案删除后不可撤销，且 ID 不会回收，操作将写入审计日志。", 14, 54, theme.muted(), false);
      int cbX = 14;
      int cbY = 78;
      UiHelper.drawCheckbox(g, cbX, cbY, this.alsoKill, false, theme);
      g.text(this.font, "同时召回该假人（移除在场的实体）", cbX + 18, cbY + 2, theme.text(), false);
      g.text(this.font, this.alsoKill ? "勾选时将一并召回世界中的该在场假人。" : "不勾选时只删除档案，在场假人继续留在世界中。", cbX + 18, cbY + 16, theme.muted(), false);
      int btnY = this.canvasH - 32;
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 166,
         btnY,
         72,
         22,
         "取消",
         theme.panelAlt(),
         theme.border(),
         theme.text(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 166, btnY, 72, 22),
         false
      );
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 86,
         btnY,
         74,
         22,
         "删除档案",
         theme.danger(),
         theme.danger(),
         UiHelper.contrastTextOn(theme.danger()),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 86, btnY, 74, 22),
         false
      );
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      if (UiHelper.hit(mx, my, this.canvasW - 24, 4, 20, 20)) {
         this.onClose();
         return true;
      } else if (UiHelper.hit(mx, my, 14, 74, this.canvasW - 28, 24)) {
         this.alsoKill = !this.alsoKill;
         return true;
      } else {
         int btnY = this.canvasH - 32;
         if (UiHelper.hit(mx, my, this.canvasW - 166, btnY, 72, 22)) {
            this.onClose();
            return true;
         } else if (UiHelper.hit(mx, my, this.canvasW - 86, btnY, 74, 22)) {
            ClientStateCache.deleteProfile(this.profile.id, this.alsoKill);
            this.onClose();
            return true;
         } else {
            return false;
         }
      }
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
