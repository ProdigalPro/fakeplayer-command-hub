package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.config.ThemeManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public abstract class ResponsiveFpmScreen extends Screen {
   protected final int minCanvasW;
   protected final int minCanvasH;
   protected final int maxCanvasW;
   protected final int maxCanvasH;
   protected int canvasW;
   protected int canvasH;
   protected float uiScale = 1.0F;
   protected int offsetX = 0;
   protected int offsetY = 0;

   protected ResponsiveFpmScreen(Component title, int minCanvasW, int minCanvasH, int maxCanvasW, int maxCanvasH) {
      super(title);
      this.minCanvasW = minCanvasW;
      this.minCanvasH = minCanvasH;
      this.maxCanvasW = Math.max(minCanvasW, maxCanvasW);
      this.maxCanvasH = Math.max(minCanvasH, maxCanvasH);
   }

   protected int getPreferredMinCanvasW() {
      return this.minCanvasW;
   }

   protected int getPreferredMaxCanvasW() {
      return this.maxCanvasW;
   }

   protected int getPreferredMinCanvasH() {
      return this.minCanvasH;
   }

   protected int getPreferredMaxCanvasH() {
      return this.maxCanvasH;
   }

   /**
    * Override to return an explicit target width (used by width presets so Narrow/Standard/Wide
    * genuinely produce visibly different screen widths on EVERY monitor resolution!).
    */
   protected int getTargetCanvasW(int availW, float userScale) {
      int minW = this.getPreferredMinCanvasW();
      int maxW = Math.max(minW, this.getPreferredMaxCanvasW());
      return Math.max(minW, Math.min(maxW, Math.round(availW / userScale)));
   }

   @Override
   public boolean isPauseScreen() {
      return ClientConfig.get().pauseInSingleplayerOnOpen;
   }

   protected final void computeResponsiveLayout() {
      int margin = 12;
      int availW = Math.max(200, this.width - margin);
      int availH = Math.max(140, this.height - margin);
      float userScale = Math.max(0.70F, Math.min(1.40F, ClientConfig.get().uiScalePercent / 100.0F));

      int minH = this.getPreferredMinCanvasH();
      int maxH = Math.max(minH, this.getPreferredMaxCanvasH());

      this.canvasW = Math.max(260, this.getTargetCanvasW(availW, userScale));
      this.canvasH = Math.max(minH, Math.min(maxH, Math.round(availH / userScale)));

      float maxFitScale = Math.min((float)availW / (float)this.canvasW, (float)availH / (float)this.canvasH);
      this.uiScale = Math.max(0.35F, Math.min(userScale, maxFitScale));

      int drawnW = Math.round((float)this.canvasW * this.uiScale);
      int drawnH = Math.round((float)this.canvasH * this.uiScale);
      this.offsetX = Math.max(0, (this.width - drawnW) / 2);
      this.offsetY = Math.max(0, (this.height - drawnH) / 2);
   }

   @Override
   protected void init() {
      this.computeResponsiveLayout();
      this.initScaledWidgets();
   }

   protected void initScaledWidgets() {
   }

   protected double toVirtualX(double screenX) {
      return (screenX - (double)this.offsetX) / (double)this.uiScale;
   }

   protected double toVirtualY(double screenY) {
      return (screenY - (double)this.offsetY) / (double)this.uiScale;
   }

   protected int toScreenX(double virtualX) {
      return this.offsetX + (int)Math.round(virtualX * (double)this.uiScale);
   }

   protected int toScreenY(double virtualY) {
      return this.offsetY + (int)Math.round(virtualY * (double)this.uiScale);
   }

   public int getGuiScreenLeft() {
      return this.offsetX;
   }

   public int getGuiScreenTop() {
      return this.offsetY;
   }

   public int getGuiScreenWidth() {
      return Math.max(1, Math.round((float)this.canvasW * this.uiScale));
   }

   public int getGuiScreenHeight() {
      return Math.max(1, Math.round((float)this.canvasH * this.uiScale));
   }

   private MouseButtonEvent toVirtualEvent(MouseButtonEvent event) {
      return new MouseButtonEvent(this.toVirtualX(event.x()), this.toVirtualY(event.y()), event.buttonInfo());
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      UiHelper.drawBackdrop(g, this.width, this.height, ThemeManager.current());
   }

   @Override
   public final void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      int vmx = (int)Math.round(this.toVirtualX((double)mouseX));
      int vmy = (int)Math.round(this.toVirtualY((double)mouseY));
      g.pose().pushMatrix();
      g.pose().translate((float)this.offsetX, (float)this.offsetY);
      if (this.uiScale != 1.0F) {
         g.pose().scale(this.uiScale, this.uiScale);
      }

      this.renderScaled(g, vmx, vmy, delta);
      super.extractRenderState(g, vmx, vmy, delta);
      this.renderScaledForeground(g, vmx, vmy, delta);
      g.pose().popMatrix();
      this.renderUnscaledOverlay(g, mouseX, mouseY, delta);
   }

   protected abstract void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta);

   protected void renderScaledForeground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
   }

   protected void renderUnscaledOverlay(GuiGraphicsExtractor g, int screenMouseX, int screenMouseY, float delta) {
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (super.keyPressed(event)) {
         return true;
      }
      if (this.minecraft != null && this.minecraft.options.keyInventory.matches(event)) {
         if (!(this.getFocused() instanceof EditBox editBox && editBox.canConsumeInput())) {
            this.onClose();
            return true;
         }
      }
      return false;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
      MouseButtonEvent vEvent = this.toVirtualEvent(event);
      if (this.onScaledMouseClicked(vEvent, doubled)) {
         if (this.getFocused() instanceof EditBox) {
            this.setFocused(null);
         }
         return true;
      }
      boolean handled = super.mouseClicked(vEvent, doubled);
      if (!handled && this.getFocused() instanceof EditBox) {
         this.setFocused(null);
      }
      return handled;
   }

   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      return false;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      MouseButtonEvent vEvent = this.toVirtualEvent(event);
      return this.onScaledMouseReleased(vEvent) || super.mouseReleased(vEvent);
   }

   protected boolean onScaledMouseReleased(MouseButtonEvent event) {
      return false;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      MouseButtonEvent vEvent = this.toVirtualEvent(event);
      double vdx = dx / (double)this.uiScale;
      double vdy = dy / (double)this.uiScale;
      return this.onScaledMouseDragged(vEvent, vdx, vdy) || super.mouseDragged(vEvent, vdx, vdy);
   }

   protected boolean onScaledMouseDragged(MouseButtonEvent event, double dx, double dy) {
      return false;
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double sx, double sy) {
      double vmx = this.toVirtualX(mx);
      double vmy = this.toVirtualY(my);
      return this.onScaledMouseScrolled(vmx, vmy, sx, sy) || super.mouseScrolled(vmx, vmy, sx, sy);
   }

   protected boolean onScaledMouseScrolled(double mx, double my, double sx, double sy) {
      return false;
   }
}
