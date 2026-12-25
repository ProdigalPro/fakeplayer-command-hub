package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.menu.FakeInventoryMenu;
import com.fakeplayermanager.menu.FakeInventoryOpenData;
import com.fakeplayermanager.model.FpmGson;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import com.fakeplayermanager.model.QuickActionEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Compact 1:1 native GCA-aligned fake player inventory screen.
 * Supports configurable floating Ender Chest drawer placement (`right` vs `left_below_quick`),
 * configurable default-open states, scrollable Quick Actions drawer, JEI exclusion areas,
 * IPN-clear header, and smart return-to-manager navigation.
 */
public class FakeInventoryScreen extends AbstractContainerScreen<FakeInventoryMenu> {
   private static final int TAB_W = 76;
   private static final int TAB_H = 19;
   private static final int QUICK_DRAWER_W = 136;
   private static final int QUICK_DRAWER_H = 170;

   private boolean verificationTriggered = false;
   private boolean defaultsApplied = false;
   private boolean quickDrawerOpen = false;
   private int quickScrollRow = 0;
   private List<Component> pendingTooltip = null;

   public FakeInventoryScreen(FakeInventoryMenu menu, Inventory viewerInventory, Component title) {
      super(menu, viewerInventory, title, FakeInventoryMenu.GUI_WIDTH, FakeInventoryMenu.GUI_HEIGHT);
   }

   private boolean openedFromManager() {
      String src = this.menu.getOpenData().sourceLabel();
      return src != null && src.startsWith("管理器");
   }

   @Override
   protected void init() {
      super.init();
      this.leftPos = Math.max(4, (this.width - this.imageWidth) / 2);
      this.topPos = Math.max(4, (this.height - this.imageHeight) / 2);

      if (!this.verificationTriggered) {
         this.verificationTriggered = true;
         if (!this.menu.isOfflineMode()) {
            ClientStateCache.beginInventoryVerification(this.menu.getOpenData().targetUuid());
         }
      }

      if (!this.defaultsApplied) {
         this.defaultsApplied = true;
         ClientConfig cfg = ClientConfig.get();
         boolean anyLeftEnderDefault = this.menu.isEnderDrawerOnLeft()
            && cfg.moduleEnderChestDrawer
            && (cfg.defaultOpenFakeEnderChest || cfg.defaultOpenViewerEnderChest);

         if (cfg.moduleQuickActions && !this.menu.isOfflineMode() && cfg.defaultOpenQuickDrawer && !anyLeftEnderDefault) {
            this.quickDrawerOpen = true;
         }
         if (cfg.moduleEnderChestDrawer) {
            if (cfg.defaultOpenFakeEnderChest) {
               this.menu.setFakeEnderChestOpen(true);
               this.sendMenuButton(FakeInventoryMenu.BTN_OPEN_FAKE_ENDER);
            }
            if (cfg.defaultOpenViewerEnderChest) {
               this.menu.setViewerEnderChestOpen(true);
               this.sendMenuButton(FakeInventoryMenu.BTN_OPEN_VIEWER_ENDER);
            }
         }
      }
   }

   private int enderTabX(int baseLeft) {
      return this.menu.isEnderDrawerOnLeft()
         ? baseLeft - 6 - TAB_W
         : baseLeft + FakeInventoryMenu.DRAWER_RIGHT_X;
   }

   private int enderDrawerX(int baseLeft) {
      return baseLeft + this.menu.getEnderDrawerX();
   }

   private int fakeEnderY(int baseTop) {
      return baseTop + this.menu.getFakeEnderDrawerY();
   }

   private int viewerEnderY(int baseTop) {
      return baseTop + this.menu.getViewerEnderDrawerY();
   }

   private boolean hideLeftEnderTabsBecauseQuickOpen() {
      return this.menu.isEnderDrawerOnLeft() && this.quickDrawerOpen;
   }

   /**
    * Reports exact 1:1 screen-space bounds of ALL visible floating drawers & tabs to JEI.
    */
   public List<Rect2i> getJeiExtraAreas() {
      List<Rect2i> areas = new ArrayList<>();
      ClientConfig cfg = ClientConfig.get();
      int x = this.leftPos;
      int y = this.topPos;

      if (cfg.moduleEnderChestDrawer && !this.hideLeftEnderTabsBecauseQuickOpen()) {
         int fy = this.fakeEnderY(y);
         int fx = this.menu.isFakeEnderChestOpen() ? this.enderDrawerX(x) : this.enderTabX(x);
         int fw = this.menu.isFakeEnderChestOpen() ? FakeInventoryMenu.DRAWER_W : TAB_W;
         int fh = this.menu.isFakeEnderChestOpen() ? FakeInventoryMenu.DRAWER_H : TAB_H;
         if (fx + fw > 0) {
            areas.add(new Rect2i(Math.max(0, fx - 3), Math.max(0, fy - 3), fw + 6, fh + 6));
         }

         int vy = this.viewerEnderY(y);
         int vx = this.menu.isViewerEnderChestOpen() ? this.enderDrawerX(x) : this.enderTabX(x);
         int vw = this.menu.isViewerEnderChestOpen() ? FakeInventoryMenu.DRAWER_W : TAB_W;
         int vh = this.menu.isViewerEnderChestOpen() ? FakeInventoryMenu.DRAWER_H : TAB_H;
         if (vx + vw > 0) {
            areas.add(new Rect2i(Math.max(0, vx - 3), Math.max(0, vy - 3), vw + 6, vh + 6));
         }
      }

      if (cfg.moduleQuickActions && !this.menu.isOfflineMode()) {
         int qy = y + 26;
         if (this.quickDrawerOpen) {
            int qx = x - 6 - QUICK_DRAWER_W;
            areas.add(new Rect2i(Math.max(0, qx - 3), Math.max(0, qy - 3), QUICK_DRAWER_W + 6, QUICK_DRAWER_H + 6));
         } else {
            int qx = x - 6 - TAB_W;
            if (qx >= 2) {
               areas.add(new Rect2i(Math.max(0, qx - 3), Math.max(0, qy - 3), TAB_W + 6, TAB_H + 6));
            }
         }
      }

      return areas;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      UiHelper.drawBackdrop(g, this.width, this.height, ThemeManager.current());
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      this.pendingTooltip = null;
      this.drawLayout(g, mouseX, mouseY);
      this.extractContents(g, mouseX, mouseY, delta);
      this.extractCarriedItem(g, mouseX, mouseY);

      if (this.pendingTooltip != null && this.hoveredSlot == null) {
         g.setComponentTooltipForNextFrame(this.font, this.pendingTooltip, mouseX, mouseY);
      } else {
         this.extractTooltip(g, mouseX, mouseY);
      }
   }

   private void drawLayout(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      ThemeManager.Theme theme = ThemeManager.current();
      ClientConfig cfg = ClientConfig.get();
      FakeInventoryOpenData data = this.menu.getOpenData();
      boolean offline = this.menu.isOfflineMode();
      boolean onLeft = this.menu.isEnderDrawerOnLeft();
      int x = this.leftPos;
      int y = this.topPos;
      int w = this.imageWidth;
      int h = this.imageHeight;

      // ==================== CENTER MAIN PANEL (COMPACT GCA-ALIGNED) ====================
      UiHelper.drawWindow(g, x, y, w, h, theme);
      UiHelper.drawHeader(g, x + 1, y + 1, w - 2, 21, theme);

      UiHelper.drawPlayerHead(g, data.targetUuid(), data.targetName(), x + 7, y + 5, 12);
      g.text(this.font, UiHelper.truncate(this.font, data.displayName(), w - 92), x + 23, y + 7, theme.text(), false);

      // Equipment row (4 armor + offhand) + live HP/Food or Offline tag
      for (int i = 0; i < 4; i++) {
         UiHelper.drawSlot(g, x + FakeInventoryMenu.GRID_X + i * 18 - 1, y + FakeInventoryMenu.FAKE_EQUIP_Y - 1, false, theme);
      }
      UiHelper.drawSlot(g, x + FakeInventoryMenu.GRID_X + 5 * 18 - 1, y + FakeInventoryMenu.FAKE_EQUIP_Y - 1, false, theme);

      int statX = x + FakeInventoryMenu.GRID_X + 6 * 18 + 2;
      if (offline) {
         UiHelper.drawPill(g, this.font, statX, y + FakeInventoryMenu.FAKE_EQUIP_Y + 2, "休眠存档", UiHelper.blend(theme.panelAlt(), theme.gold(), 0.22F), theme.gold());
      } else {
         OnlineFakePlayerInfo live = findOnlineByUuid(data.targetUuid().toString(), data.targetName());
         if (live != null) {
            g.text(this.font, String.format(Locale.ROOT, "生命 %.0f", live.health), statX, y + FakeInventoryMenu.FAKE_EQUIP_Y, theme.text(), false);
            g.text(this.font, "饱食 " + live.food, statX, y + FakeInventoryMenu.FAKE_EQUIP_Y + 9, theme.muted(), false);
         } else {
            g.text(this.font, UiHelper.truncate(this.font, data.targetName(), 52), statX, y + FakeInventoryMenu.FAKE_EQUIP_Y + 4, theme.muted(), false);
         }
      }

      // Fake Player 9x3 main inventory + 9x1 hotbar
      int selectedSlot = this.menu.getFakeSelectedHotbar();
      this.drawSlotGrid(g, x + FakeInventoryMenu.GRID_X, y + FakeInventoryMenu.FAKE_INV_Y, 9, 3, -1, theme);
      this.drawSlotGrid(g, x + FakeInventoryMenu.GRID_X, y + FakeInventoryMenu.FAKE_HOTBAR_Y, 9, 1, selectedSlot, theme);

      // 1..9 active hand selector strip
      int selY = y + FakeInventoryMenu.FAKE_SELECTOR_Y;
      for (int col = 0; col < 9; col++) {
         int bx = x + FakeInventoryMenu.GRID_X + col * 18;
         boolean active = col == selectedSlot;
         boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, bx, selY, 16, 11);
         UiHelper.drawButton(
            g, this.font, bx, selY, 16, 11, String.valueOf(col + 1),
            active ? theme.accent() : theme.panelAlt(),
            active ? theme.accent() : theme.border(),
            active ? UiHelper.contrastTextOn(theme.accent()) : theme.muted(),
            hov, false
         );
         if (hov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("切换假人主手", "快捷栏第 " + (col + 1) + " 格", "点击立即将假人主手切换到该快捷栏格");
         }
      }

      // Divider between Fake Inventory & My Inventory
      g.fill(x + 8, y + 137, x + w - 8, y + 138, theme.border());
      g.text(this.font, "我的背包", x + FakeInventoryMenu.GRID_X, y + 141, theme.muted(), false);
      String statusTag = offline ? "离线编辑 · 关闭自动保存" : ClientStateCache.getLastVerifyStatus();
      if (!statusTag.isEmpty()) {
         String clipped = UiHelper.truncate(this.font, statusTag, 116);
         int tagColor = offline ? theme.gold() : theme.accent();
         g.text(this.font, clipped, x + w - FakeInventoryMenu.GRID_X - this.font.width(clipped), y + 141, tagColor, false);
      }

      // Viewer 9x3 main inventory + 9x1 hotbar
      this.drawSlotGrid(g, x + FakeInventoryMenu.GRID_X, y + FakeInventoryMenu.VIEWER_INV_Y, 9, 3, -1, theme);
      this.drawSlotGrid(g, x + FakeInventoryMenu.GRID_X, y + FakeInventoryMenu.VIEWER_HOTBAR_Y, 9, 1, -1, theme);

      // Bottom footer (with quick Ender Chest side-swap button!)
      g.text(this.font, cfg.moduleEnderChestDrawer ? "Shift+点击转移" : "Shift+点击快捷转移", x + FakeInventoryMenu.GRID_X, y + h - 14, theme.muted(), false);
      int mgrBtnW = 48;
      int mgrBtnX = x + w - FakeInventoryMenu.GRID_X - mgrBtnW;
      int mgrBtnY = y + h - 18;
      if (cfg.moduleEnderChestDrawer) {
         int swapBtnW = 40;
         int swapBtnX = mgrBtnX - 4 - swapBtnW;
         boolean swapHov = UiHelper.hit((double)mouseX, (double)mouseY, swapBtnX, mgrBtnY, swapBtnW, 14);
         UiHelper.drawButton(
            g, this.font, swapBtnX, mgrBtnY, swapBtnW, 14, "⇄ 换边",
            theme.panelAlt(), swapHov ? theme.accent() : theme.border(), theme.text(), swapHov, false
         );
         if (swapHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip(
               onLeft ? "末影箱移至右侧悬浮" : "末影箱移至快捷指令下方",
               "当前位置：" + (onLeft ? "左侧 · 快捷指令下方" : "右侧悬浮"),
               "点击立即切换假人与我的末影箱悬浮开关停靠位置"
            );
         }
      }
      boolean mgrHov = UiHelper.hit((double)mouseX, (double)mouseY, mgrBtnX, mgrBtnY, mgrBtnW, 14);
      UiHelper.drawButton(
         g, this.font, mgrBtnX, mgrBtnY, mgrBtnW, 14, this.openedFromManager() ? "返回主页" : "管理中枢",
         theme.panelAlt(), mgrHov ? theme.accent() : theme.border(), theme.text(), mgrHov, false
      );
      if (mgrHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip(
            this.openedFromManager() ? "返回假人综合管理中枢" : "打开假人综合管理中枢",
            "快捷键 E / Esc / F7",
            this.openedFromManager() ? "保存并关闭背包，返回管理中枢主页" : "关闭背包并打开假人综合管理中枢主界面"
         );
      }

      // ==================== FLOATING ENDER CHEST SWITCHES & DRAWERS (RIGHT OR LEFT-BELOW-QUICK) ====================
      if (cfg.moduleEnderChestDrawer && !this.hideLeftEnderTabsBecauseQuickOpen()) {
         int tabX = this.enderTabX(x);
         int drwX = this.enderDrawerX(x);
         String fakeArrow = onLeft ? "◂ 假人末影箱" : "假人末影箱 ▸";
         String myArrow = onLeft ? "◂ 我的末影箱" : "我的末影箱 ▸";

         // 1. Fake Ender Chest floating switch / drawer
         int fy = this.fakeEnderY(y);
         if (!this.menu.isFakeEnderChestOpen()) {
            boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, tabX, fy, TAB_W, TAB_H);
            UiHelper.drawButton(
               g, this.font, tabX, fy, TAB_W, TAB_H, fakeArrow,
               theme.panel(), theme.border(), theme.text(), hov, false
            );
            if (hov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("展开假人末影箱", "", "展开该假人的 27 格末影箱（可在设置中调整左右位置与默认展开）");
            }
         } else {
            UiHelper.drawWindow(g, drwX, fy, FakeInventoryMenu.DRAWER_W, FakeInventoryMenu.DRAWER_H, theme, theme.accent());
            UiHelper.drawHeader(g, drwX + 1, fy + 1, FakeInventoryMenu.DRAWER_W - 2, 15, theme);
            g.text(this.font, "假人末影箱 (27)", drwX + 7, fy + 4, theme.accent(), false);
            boolean closeHov = UiHelper.hit((double)mouseX, (double)mouseY, drwX + FakeInventoryMenu.DRAWER_W - 34, fy + 2, 30, 12);
            UiHelper.drawButton(
               g, this.font, drwX + FakeInventoryMenu.DRAWER_W - 34, fy + 2, 30, 12, "收起",
               theme.panelAlt(), theme.border(), theme.text(), closeHov, false
            );
            if (closeHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("收起假人末影箱", "", "折叠假人末影箱面板");
            }
            this.drawSlotGrid(g, drwX + 8, fy + 18, 9, 3, -1, theme);
         }

         // 2. Viewer Ender Chest floating switch / drawer
         int vy = this.viewerEnderY(y);
         if (!this.menu.isViewerEnderChestOpen()) {
            boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, tabX, vy, TAB_W, TAB_H);
            UiHelper.drawButton(
               g, this.font, tabX, vy, TAB_W, TAB_H, myArrow,
               theme.panel(), theme.border(), theme.text(), hov, false
            );
            if (hov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("展开我的末影箱", "", "展开你的 27 格末影箱，支持直接互传（可在设置中调整位置与默认展开）");
            }
         } else {
            UiHelper.drawWindow(g, drwX, vy, FakeInventoryMenu.DRAWER_W, FakeInventoryMenu.DRAWER_H, theme, theme.accent());
            UiHelper.drawHeader(g, drwX + 1, vy + 1, FakeInventoryMenu.DRAWER_W - 2, 15, theme);
            g.text(this.font, "我的末影箱 (27)", drwX + 7, vy + 4, theme.accent(), false);
            boolean closeHov = UiHelper.hit((double)mouseX, (double)mouseY, drwX + FakeInventoryMenu.DRAWER_W - 34, vy + 2, 30, 12);
            UiHelper.drawButton(
               g, this.font, drwX + FakeInventoryMenu.DRAWER_W - 34, vy + 2, 30, 12, "收起",
               theme.panelAlt(), theme.border(), theme.text(), closeHov, false
            );
            if (closeHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("收起我的末影箱", "", "折叠我的末影箱面板");
            }
            this.drawSlotGrid(g, drwX + 8, vy + 18, 9, 3, -1, theme);
         }
      }

      // ==================== FLOATING LEFT-SIDE QUICK ACTIONS DRAWER ====================
      if (cfg.moduleQuickActions && !offline) {
         int qy = y + 26;
         if (!this.quickDrawerOpen) {
            int qx = x - 6 - TAB_W;
            if (qx >= 2) {
               boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, qx, qy, TAB_W, TAB_H);
               UiHelper.drawButton(
                  g, this.font, qx, qy, TAB_W, TAB_H, "◂ 快捷指令",
                  theme.panel(), theme.border(), theme.text(), hov, false
               );
               if (hov) {
                  this.pendingTooltip = UiHelper.buildCommandTooltip("展开快捷指令", "", "在左侧悬浮展开快捷指令栏（滚轮翻页 · 悬停查看指令 · 右键编辑/删除）");
               }
            }
         } else {
            int qx = x - 6 - QUICK_DRAWER_W;
            UiHelper.drawWindow(g, qx, qy, QUICK_DRAWER_W, QUICK_DRAWER_H, theme);
            UiHelper.drawHeader(g, qx + 1, qy + 1, QUICK_DRAWER_W - 2, 15, theme);
            g.text(this.font, "快捷指令", qx + 6, qy + 4, theme.accent(), false);

            boolean addHov = UiHelper.hit((double)mouseX, (double)mouseY, qx + QUICK_DRAWER_W - 52, qy + 2, 18, 12);
            UiHelper.drawButton(
               g, this.font, qx + QUICK_DRAWER_W - 52, qy + 2, 18, 12, "+",
               theme.panelAlt(), addHov ? theme.accent() : theme.border(), theme.text(), addHov, false
            );
            if (addHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("添加快捷指令", "", "点击自由新增一条自定义中文快捷指令");
            }

            boolean closeHov = UiHelper.hit((double)mouseX, (double)mouseY, qx + QUICK_DRAWER_W - 32, qy + 2, 28, 12);
            UiHelper.drawButton(
               g, this.font, qx + QUICK_DRAWER_W - 32, qy + 2, 28, 12, "收起",
               theme.panelAlt(), theme.border(), theme.text(), closeHov, false
            );

            List<QuickActionEntry> actions = ClientStateCache.getQuickActions();
            int totalRows = (actions.size() + 1) / 2;
            int visibleRows = 6;
            this.quickScrollRow = Math.max(0, Math.min(this.quickScrollRow, Math.max(0, totalRows - visibleRows)));

            String execName = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getGameProfile().name() : "@s";
            double lx = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getX() : Double.NaN;
            double ly = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getEyeY() : Double.NaN;
            double lz = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getZ() : Double.NaN;

            int startIdx = this.quickScrollRow * 2;
            int endIdx = Math.min(actions.size(), startIdx + visibleRows * 2);
            for (int i = startIdx; i < endIdx; i++) {
               QuickActionEntry qa = actions.get(i);
               int rel = i - startIdx;
               int col = rel % 2;
               int row = rel / 2;
               int bx = qx + 6 + col * 62;
               int by = qy + 20 + row * 24;
               boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, bx, by, 58, 20);
               UiHelper.drawButton(
                  g, this.font, bx, by, 58, 20, qa.getChineseLabel(),
                  theme.panelAlt(), theme.border(), theme.text(), hov, false
               );
               if (hov) {
                  this.pendingTooltip = UiHelper.buildQuickActionTooltip(qa, data.targetName(), execName, lx, ly, lz, true);
               }
            }
            UiHelper.drawScrollbar(g, qx + QUICK_DRAWER_W - 6, qy + 20, visibleRows * 24 - 4, this.quickScrollRow, visibleRows, totalRows, theme);
         }
      }
   }

   private static OnlineFakePlayerInfo findOnlineByUuid(String uuid, String name) {
      for (OnlineFakePlayerInfo info : ClientStateCache.getOnlineFakePlayers()) {
         if ((uuid != null && uuid.equalsIgnoreCase(info.uuid)) || (name != null && name.equalsIgnoreCase(info.id))) {
            return info;
         }
      }
      return null;
   }

   private void drawSlotGrid(GuiGraphicsExtractor g, int startX, int startY, int cols, int rows, int highlightCol, ThemeManager.Theme theme) {
      for (int r = 0; r < rows; r++) {
         for (int c = 0; c < cols; c++) {
            UiHelper.drawSlot(g, startX + c * 18 - 1, startY + r * 18 - 1, c == highlightCol, theme);
         }
      }
   }

   @Override
   protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
   }

   @Override
   protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
      if (slot.isActive()) {
         super.extractSlot(g, slot, mouseX, mouseY);
      }
   }

   @Override
   protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
      boolean outsideMain = super.hasClickedOutside(mouseX, mouseY, left, top);
      if (!outsideMain) {
         return false;
      }
      ClientConfig cfg = ClientConfig.get();
      if (cfg.moduleEnderChestDrawer && !this.hideLeftEnderTabsBecauseQuickOpen()) {
         int fy = this.fakeEnderY(top);
         int fx = this.menu.isFakeEnderChestOpen() ? this.enderDrawerX(left) : this.enderTabX(left);
         int fw = this.menu.isFakeEnderChestOpen() ? FakeInventoryMenu.DRAWER_W : TAB_W;
         int fh = this.menu.isFakeEnderChestOpen() ? FakeInventoryMenu.DRAWER_H : TAB_H;
         if (UiHelper.hit(mouseX, mouseY, fx, fy, fw, fh)) {
            return false;
         }
         int vy = this.viewerEnderY(top);
         int vx = this.menu.isViewerEnderChestOpen() ? this.enderDrawerX(left) : this.enderTabX(left);
         int vw = this.menu.isViewerEnderChestOpen() ? FakeInventoryMenu.DRAWER_W : TAB_W;
         int vh = this.menu.isViewerEnderChestOpen() ? FakeInventoryMenu.DRAWER_H : TAB_H;
         if (UiHelper.hit(mouseX, mouseY, vx, vy, vw, vh)) {
            return false;
         }
      }
      if (cfg.moduleQuickActions && !this.menu.isOfflineMode()) {
         int qy = top + 26;
         if (!this.quickDrawerOpen) {
            if (UiHelper.hit(mouseX, mouseY, left - 6 - TAB_W, qy, TAB_W, TAB_H)) {
               return false;
            }
         } else if (UiHelper.hit(mouseX, mouseY, left - 6 - QUICK_DRAWER_W, qy, QUICK_DRAWER_W, QUICK_DRAWER_H)) {
            return false;
         }
      }
      return true;
   }

   private void sendMenuButton(int buttonId) {
      if (this.minecraft != null && this.minecraft.gameMode != null) {
         this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
      }
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double sx, double sy) {
      if (this.quickDrawerOpen && !this.menu.isOfflineMode()) {
         int qx = this.leftPos - 6 - QUICK_DRAWER_W;
         int qy = this.topPos + 26;
         if (UiHelper.hit(mx, my, qx, qy, QUICK_DRAWER_W, QUICK_DRAWER_H)) {
            this.quickScrollRow = Math.max(0, this.quickScrollRow - (int)Math.signum(sy));
            return true;
         }
      }
      return super.mouseScrolled(mx, my, sx, sy);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      int button = event.button();
      int x = this.leftPos;
      int y = this.topPos;
      int w = this.imageWidth;
      int h = this.imageHeight;
      ClientConfig cfg = ClientConfig.get();

      // Footer "⇄ 换边" & "返回主页 / 管理中枢" buttons
      int mgrBtnW = 48;
      int mgrBtnX = x + w - FakeInventoryMenu.GRID_X - mgrBtnW;
      int mgrBtnY = y + h - 18;
      if (button == 0 && cfg.moduleEnderChestDrawer) {
         int swapBtnW = 40;
         int swapBtnX = mgrBtnX - 4 - swapBtnW;
         if (UiHelper.hit(mx, my, swapBtnX, mgrBtnY, swapBtnW, 14)) {
            cfg.enderDrawerPosition = this.menu.isEnderDrawerOnLeft() ? "right" : "left_below_quick";
            ClientConfig.save();
            ClientStateCache.syncInterceptPref();
            ClientStateCache.sendPlayerAction("open_inventory", this.menu.getOpenData().targetName(), this.openedFromManager() ? "force_fpm" : "force_fpm_world");
            return true;
         }
      }
      if (button == 0 && UiHelper.hit(mx, my, mgrBtnX, mgrBtnY, mgrBtnW, 14)) {
         if (this.minecraft != null) {
            if (this.minecraft.player != null) {
               this.minecraft.player.closeContainer();
            }
            this.minecraft.gui.setScreen(new FakePlayerManagerScreen());
         }
         return true;
      }

      // 1..9 active hand selector strip
      int selY = y + FakeInventoryMenu.FAKE_SELECTOR_Y;
      if (button == 0 && my >= selY && my < selY + 11) {
         for (int col = 0; col < 9; col++) {
            int bx = x + FakeInventoryMenu.GRID_X + col * 18;
            if (UiHelper.hit(mx, my, bx, selY, 16, 11)) {
               this.sendMenuButton(FakeInventoryMenu.BTN_SELECT_HOTBAR_BASE + col);
               return true;
            }
         }
      }

      // Floating Ender Chest toggles
      if (button == 0 && cfg.moduleEnderChestDrawer && !this.hideLeftEnderTabsBecauseQuickOpen()) {
         int tabX = this.enderTabX(x);
         int drwX = this.enderDrawerX(x);
         int fy = this.fakeEnderY(y);
         if (!this.menu.isFakeEnderChestOpen()) {
            if (UiHelper.hit(mx, my, tabX, fy, TAB_W, TAB_H)) {
               this.menu.setFakeEnderChestOpen(true);
               this.sendMenuButton(FakeInventoryMenu.BTN_OPEN_FAKE_ENDER);
               return true;
            }
         } else if (UiHelper.hit(mx, my, drwX + FakeInventoryMenu.DRAWER_W - 34, fy + 2, 30, 12)) {
            this.menu.setFakeEnderChestOpen(false);
            this.sendMenuButton(FakeInventoryMenu.BTN_CLOSE_FAKE_ENDER);
            return true;
         }

         int vy = this.viewerEnderY(y);
         if (!this.menu.isViewerEnderChestOpen()) {
            if (UiHelper.hit(mx, my, tabX, vy, TAB_W, TAB_H)) {
               this.menu.setViewerEnderChestOpen(true);
               this.sendMenuButton(FakeInventoryMenu.BTN_OPEN_VIEWER_ENDER);
               return true;
            }
         } else if (UiHelper.hit(mx, my, drwX + FakeInventoryMenu.DRAWER_W - 34, vy + 2, 30, 12)) {
            this.menu.setViewerEnderChestOpen(false);
            this.sendMenuButton(FakeInventoryMenu.BTN_CLOSE_VIEWER_ENDER);
            return true;
         }
      }

      // Left-side Quick Actions drawer (live fake players only)
      if (cfg.moduleQuickActions && !this.menu.isOfflineMode()) {
         int qy = y + 26;
         if (!this.quickDrawerOpen) {
            int qx = x - 6 - TAB_W;
            if (button == 0 && qx >= 2 && UiHelper.hit(mx, my, qx, qy, TAB_W, TAB_H)) {
               // If ender chests are positioned on left, auto-collapse them so Quick Actions has clean space
               if (this.menu.isEnderDrawerOnLeft()) {
                  if (this.menu.isFakeEnderChestOpen()) {
                     this.menu.setFakeEnderChestOpen(false);
                     this.sendMenuButton(FakeInventoryMenu.BTN_CLOSE_FAKE_ENDER);
                  }
                  if (this.menu.isViewerEnderChestOpen()) {
                     this.menu.setViewerEnderChestOpen(false);
                     this.sendMenuButton(FakeInventoryMenu.BTN_CLOSE_VIEWER_ENDER);
                  }
               }
               this.quickDrawerOpen = true;
               return true;
            }
         } else {
            int qx = x - 6 - QUICK_DRAWER_W;
            if (button == 0 && UiHelper.hit(mx, my, qx + QUICK_DRAWER_W - 52, qy + 2, 18, 12)) {
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new QuickActionEditScreen(this, -1, null));
               }
               return true;
            }
            if (button == 0 && UiHelper.hit(mx, my, qx + QUICK_DRAWER_W - 32, qy + 2, 28, 12)) {
               this.quickDrawerOpen = false;
               return true;
            }
            List<QuickActionEntry> actions = ClientStateCache.getQuickActions();
            int startIdx = this.quickScrollRow * 2;
            int endIdx = Math.min(actions.size(), startIdx + 12);
            for (int i = startIdx; i < endIdx; i++) {
               int rel = i - startIdx;
               int col = rel % 2;
               int row = rel / 2;
               int bx = qx + 6 + col * 62;
               int by = qy + 20 + row * 24;
               if (UiHelper.hit(mx, my, bx, by, 58, 20)) {
                  QuickActionEntry qa = actions.get(i);
                  if (button == 1) {
                     if (this.minecraft != null) {
                        this.minecraft.gui.setScreen(new QuickActionEditScreen(this, i, qa));
                     }
                  } else {
                     ClientStateCache.sendPlayerAction("quick_cmd", this.menu.getOpenData().targetName(), FpmGson.COMPACT.toJson(qa));
                  }
                  return true;
               }
            }
         }
      }

      return super.mouseClicked(event, doubled);
   }

   @Override
   public void onClose() {
      boolean returnToManager = this.openedFromManager();
      super.onClose();
      if (returnToManager && this.minecraft != null) {
         this.minecraft.gui.setScreen(new FakePlayerManagerScreen());
      }
   }
}
