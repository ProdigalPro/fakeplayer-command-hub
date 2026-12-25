package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class FakePlayerDisambiguateScreen extends ResponsiveFpmScreen {
   private final List<OnlineFakePlayerInfo> candidates;
   private final Consumer<OnlineFakePlayerInfo> onSelect;
   private final Runnable onFallbackVanilla;

   public FakePlayerDisambiguateScreen(List<OnlineFakePlayerInfo> candidates, Consumer<OnlineFakePlayerInfo> onSelect, Runnable onFallbackVanilla) {
      super(Component.literal("选择要打开的假人"), 340, Math.min(280, 95 + candidates.size() * 34), 380, Math.min(300, 105 + candidates.size() * 34));
      this.candidates = candidates;
      this.onSelect = onSelect;
      this.onFallbackVanilla = onFallbackVanilla;
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme, theme.accent());
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);
      g.text(this.font, "检测到多个同名假人 — 请手动选择", 12, 9, theme.text(), false);
      g.text(this.font, "为避免打开错误的假人背包，请明确选择目标假人：", 12, 34, theme.muted(), false);
      int y = 50;

      for (OnlineFakePlayerInfo info : this.candidates) {
         if (y + 30 > this.canvasH - 34) {
            break;
         }

         boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, 12, y, this.canvasW - 24, 30);
         UiHelper.drawCard(g, 12, y, this.canvasW - 24, 30, false, hov, theme);
         UiHelper.drawPlayerHead(g, UiHelper.parseUuidOrNull(info.uuid), info.id, 18, y + 7, 16);
         g.text(this.font, info.getDisplayResolved() + " (" + info.id + ")", 40, y + 5, theme.text(), false);
         g.text(this.font, info.formatCoords(), 40, y + 17, theme.muted(), false);
         y += 34;
      }

      int btnY = this.canvasH - 28;
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 134,
         btnY,
         122,
         20,
         "使用原版背包界面",
         theme.panelAlt(),
         theme.border(),
         theme.text(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 134, btnY, 122, 20),
         false
      );
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      int y = 50;

      for (OnlineFakePlayerInfo info : this.candidates) {
         if (y + 30 > this.canvasH - 34) {
            break;
         }

         if (UiHelper.hit(mx, my, 12, y, this.canvasW - 24, 30)) {
            ClientStateCache.beginInventoryVerification(UiHelper.parseUuidOrNull(info.uuid));
            this.onSelect.accept(info);
            return true;
         }

         y += 34;
      }

      int btnY = this.canvasH - 28;
      if (UiHelper.hit(mx, my, this.canvasW - 134, btnY, 122, 20)) {
         this.onFallbackVanilla.run();
         return true;
      } else {
         return false;
      }
   }
}
