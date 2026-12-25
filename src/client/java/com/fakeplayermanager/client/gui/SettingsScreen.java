package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.api.FakePlayerHubApi;
import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.config.SilencedMessageLog;
import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.ServerSettingsData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class SettingsScreen extends ResponsiveFpmScreen {
   private static final String[][] NAV = new String[][]{
      {"general", "界面与尺寸"},
      {"modules", "功能模块"},
      {"perms", "权限与同步"},
      {"silence", "消息静默"},
      {"about", "关于模组"}
   };
   private static final String[] SILENCE_KEYS = new String[]{
      "joinQuit", "summon", "kill", "teleport", "openInventory", "save", "error"
   };
   private static final int[] SCALE_PRESETS = new int[]{75, 85, 100, 115, 130};
   private static final String[] SCALE_LABELS = new String[]{"紧凑 75%", "小巧 85%", "标准 100%", "偏大 115%", "宽大 130%"};
   private static final String[] WIDTH_KEYS = new String[]{"narrow", "standard", "wide"};
   private static final String[] WIDTH_LABELS = new String[]{"紧凑窄版", "标准宽度", "宽屏舒展"};

   private final Screen parent;
   private String activeTab = "general";
   private int generalScroll = 0;
   private int moduleScroll = 0;
   private List<Component> pendingTooltip = null;

   public SettingsScreen(Screen parent) {
      super(Component.literal("假人综合管理中枢设置"), 540, 360, 760, 450);
      this.parent = parent;
   }

   @Override
   protected int getTargetCanvasW(int availW, float userScale) {
      String wMode = ClientConfig.get().uiWidthMode;
      return switch (wMode != null ? wMode : "standard") {
         case "narrow" -> 540;
         case "wide" -> 760;
         default -> 648;
      };
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      this.pendingTooltip = null;

      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme);
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);

      g.text(this.font, "设置  ·  " + tabTitle(this.activeTab), 14, 9, theme.text(), false);
      boolean backHov = UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 58, 4, 48, 18);
      UiHelper.drawButton(
         g, this.font, this.canvasW - 58, 4, 48, 18, "返回",
         theme.panelAlt(), theme.border(), theme.text(), backHov, false
      );
      if (backHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("返回上级界面", "快捷键 E / Esc", "保存并返回假人综合管理中枢");
      }

      int navX = 10;
      int navY = 34;
      int navW = 102;
      int navH = this.canvasH - 44;
      UiHelper.drawPanel(g, navX, navY, navW, navH, theme.panel(), theme.border());

      for (int i = 0; i < NAV.length; i++) {
         int iy = navY + 8 + i * 26;
         boolean sel = this.activeTab.equals(NAV[i][0]);
         boolean hov = UiHelper.hit((double)mouseX, (double)mouseY, navX + 6, iy, navW - 12, 22);
         UiHelper.drawButton(
            g, this.font, navX + 6, iy, navW - 12, 22, NAV[i][1],
            sel ? theme.accent() : theme.panel(),
            sel ? theme.accent() : theme.border(),
            sel ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            hov, false
         );
      }

      int cx = navX + navW + 10;
      int cw = this.canvasW - navW - 30;
      UiHelper.drawPanel(g, cx, navY, cw, navH, theme.panel(), theme.border());

      switch (this.activeTab) {
         case "general" -> this.drawGeneral(g, cx, navY, cw, navH, mouseX, mouseY, theme);
         case "modules" -> this.drawModules(g, cx, navY, cw, navH, mouseX, mouseY, theme);
         case "perms" -> this.drawPerms(g, cx, navY, cw, navH, mouseX, mouseY, theme);
         case "silence" -> this.drawSilence(g, cx, navY, cw, navH, mouseX, mouseY, theme);
         case "about" -> this.drawAbout(g, cx, navY, cw, navH, theme);
      }
   }

   @Override
   protected void renderUnscaledOverlay(GuiGraphicsExtractor g, int screenMouseX, int screenMouseY, float delta) {
      if (this.pendingTooltip != null) {
         g.setComponentTooltipForNextFrame(this.font, this.pendingTooltip, screenMouseX, screenMouseY);
      }
   }

   private int computeGeneralContentHeight() {
      List<ThemeManager.Theme> themes = new ArrayList<>(ThemeManager.allThemes());
      int themeRows = (themes.size() + 1) / 2;
      // Scale+Width box (92) + Ender drawer box (74) + Palette header (22) + Theme grid (themeRows * 38) + Custom dir hint (20)
      // + General toggles header (14) + 3 toggles (3 * 38) + Bottom buttons (48)
      return 10 + 92 + 78 + 22 + themeRows * 38 + 20 + 14 + 3 * 38 + 48;
   }

   private void drawGeneral(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, int mx, int my, ThemeManager.Theme theme) {
      ClientConfig cfg = ClientConfig.get();
      int viewTop = cy + 4;
      int viewH = ch - 8;
      int totalH = this.computeGeneralContentHeight();
      int maxScroll = Math.max(0, totalH - viewH);
      this.generalScroll = Math.max(0, Math.min(this.generalScroll, maxScroll));

      int innerW = cw - 30;
      boolean inClip = my >= viewTop && my < viewTop + viewH;
      int y = viewTop + 6 - this.generalScroll;

      g.enableScissor(cx + 2, viewTop, cx + cw - 10, viewTop + viewH);

      // 1. Page Size & Width adjustment section
      g.text(this.font, "页面大小与宽窄布局（点击立即生效 · 背包保持 1:1 适配 JEI）", cx + 12, y, theme.text(), false);
      g.text(this.font, cfg.uiScalePercent + "%", cx + 12 + innerW - 30, y, theme.accent(), false);
      y += 14;
      UiHelper.drawPanel(g, cx + 12, y, innerW, 74, theme.panelAlt(), theme.border());

      int btnAreaW = innerW - 12;
      int pw = (btnAreaW - (SCALE_PRESETS.length - 1) * 4) / SCALE_PRESETS.length;
      for (int i = 0; i < SCALE_PRESETS.length; i++) {
         int px = cx + 18 + i * (pw + 4);
         boolean sel = cfg.uiScalePercent == SCALE_PRESETS[i];
         boolean hov = inClip && UiHelper.hit((double)mx, (double)my, px, y + 6, pw, 17);
         UiHelper.drawButton(
            g, this.font, px, y + 6, pw, 17, SCALE_LABELS[i],
            sel ? theme.accent() : theme.panel(),
            sel ? theme.accent() : theme.border(),
            sel ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            hov, false
         );
      }

      UiHelper.drawButton(
         g, this.font, cx + 18, y + 27, 66, 16, "- 缩小 5%",
         theme.panel(), theme.border(), theme.text(),
         inClip && UiHelper.hit((double)mx, (double)my, cx + 18, y + 27, 66, 16), cfg.uiScalePercent <= 70
      );
      UiHelper.drawButton(
         g, this.font, cx + 90, y + 27, 66, 16, "+ 放大 5%",
         theme.panel(), theme.border(), theme.text(),
         inClip && UiHelper.hit((double)mx, (double)my, cx + 90, y + 27, 66, 16), cfg.uiScalePercent >= 140
      );
      UiHelper.drawButton(
         g, this.font, cx + 162, y + 27, 70, 16, "重置 100%",
         theme.panel(), theme.border(), theme.text(),
         inClip && UiHelper.hit((double)mx, (double)my, cx + 162, y + 27, 70, 16), cfg.uiScalePercent == 100
      );

      // Width mode selector (LIVE resize!) + Minimalist 2-column quick toggle
      g.text(this.font, "宽度:", cx + 18, y + 53, theme.muted(), false);
      int wx = cx + 50;
      int wBtnW = Math.max(54, Math.min(68, (innerW - 140) / 3));
      for (int i = 0; i < WIDTH_KEYS.length; i++) {
         boolean sel = WIDTH_KEYS[i].equals(cfg.uiWidthMode);
         boolean hov = inClip && UiHelper.hit((double)mx, (double)my, wx, y + 49, wBtnW, 17);
         UiHelper.drawButton(
            g, this.font, wx, y + 49, wBtnW, 17, WIDTH_LABELS[i],
            sel ? theme.accent() : theme.panel(),
            sel ? theme.accent() : theme.border(),
            sel ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            hov, false
         );
         if (hov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("调整页面宽度", "", "立即改变管理界面与设置界面的逻辑宽度（窄版 / 标准 / 宽屏）");
         }
         wx += wBtnW + 4;
      }
      boolean minActive = !cfg.moduleControlPanel;
      int minW = Math.max(76, cx + 12 + innerW - 6 - wx);
      boolean minHov = inClip && UiHelper.hit((double)mx, (double)my, wx + 4, y + 49, minW - 4, 17);
      UiHelper.drawButton(
         g, this.font, wx + 4, y + 49, minW - 4, 17, minActive ? "极简双栏: 开" : "极简双栏: 关",
         minActive ? theme.accent() : theme.panel(),
         minActive ? theme.accent() : theme.border(),
         minActive ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
         minHov, false
      );
      if (minHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("极简双栏模式", "", "隐藏控制面板，只保留在场与已存档两栏，并在右侧正常显示 JEI");
      }

      // 2. Floating Ender Chest & Quick Drawer position + default open states (#12)
      y += 84;
      g.text(this.font, "假人背包悬浮抽屉位置与默认展开", cx + 12, y, theme.text(), false);
      y += 14;
      UiHelper.drawPanel(g, cx + 12, y, innerW, 54, theme.panelAlt(), theme.border());

      g.text(this.font, "末影箱位置:", cx + 18, y + 10, theme.muted(), false);
      boolean posRight = !"left_below_quick".equals(cfg.enderDrawerPosition);
      boolean prHov = inClip && UiHelper.hit((double)mx, (double)my, cx + 82, y + 6, 86, 17);
      UiHelper.drawButton(
         g, this.font, cx + 82, y + 6, 86, 17, "右侧悬浮",
         posRight ? theme.accent() : theme.panel(), posRight ? theme.accent() : theme.border(),
         posRight ? UiHelper.contrastTextOn(theme.accent()) : theme.text(), prHov, false
      );
      if (prHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("右侧悬浮（默认）", "", "假人末影箱与我的末影箱开关位于背包右侧（已自动避让 JEI）");
      }

      boolean plHov = inClip && UiHelper.hit((double)mx, (double)my, cx + 174, y + 6, 118, 17);
      UiHelper.drawButton(
         g, this.font, cx + 174, y + 6, 118, 17, "左侧 · 快捷指令下方",
         !posRight ? theme.accent() : theme.panel(), !posRight ? theme.accent() : theme.border(),
         !posRight ? UiHelper.contrastTextOn(theme.accent()) : theme.text(), plHov, false
      );
      if (plHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("左侧 · 快捷指令下方", "", "将两个末影箱开关放到左侧快捷指令下方，右侧完全留给 JEI");
      }

      // Default open checkboxes row
      g.text(this.font, "默认展开:", cx + 18, y + 34, theme.muted(), false);
      int defW = (innerW - 76 - 8) / 3;
      boolean dfHov = inClip && UiHelper.hit((double)mx, (double)my, cx + 72, y + 29, defW, 18);
      UiHelper.drawButton(
         g, this.font, cx + 72, y + 29, defW, 18, (cfg.defaultOpenFakeEnderChest ? "✓ " : "") + "假人末影箱",
         cfg.defaultOpenFakeEnderChest ? theme.accent() : theme.panel(),
         cfg.defaultOpenFakeEnderChest ? theme.accent() : theme.border(),
         cfg.defaultOpenFakeEnderChest ? UiHelper.contrastTextOn(theme.accent()) : theme.text(), dfHov, false
      );
      if (dfHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("默认展开假人末影箱", "", "开启后，打开假人背包时假人末影箱会直接保持展开状态（实时同步）");
      }
      boolean dvHov = inClip && UiHelper.hit((double)mx, (double)my, cx + 72 + defW + 4, y + 29, defW, 18);
      UiHelper.drawButton(
         g, this.font, cx + 72 + defW + 4, y + 29, defW, 18, (cfg.defaultOpenViewerEnderChest ? "✓ " : "") + "我的末影箱",
         cfg.defaultOpenViewerEnderChest ? theme.accent() : theme.panel(),
         cfg.defaultOpenViewerEnderChest ? theme.accent() : theme.border(),
         cfg.defaultOpenViewerEnderChest ? UiHelper.contrastTextOn(theme.accent()) : theme.text(), dvHov, false
      );
      if (dvHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("默认展开我的末影箱", "", "开启后，打开假人背包时你的末影箱会直接保持展开状态（实时同步）");
      }
      boolean dqHov = inClip && UiHelper.hit((double)mx, (double)my, cx + 72 + (defW + 4) * 2, y + 29, defW, 18);
      UiHelper.drawButton(
         g, this.font, cx + 72 + (defW + 4) * 2, y + 29, defW, 18, (cfg.defaultOpenQuickDrawer ? "✓ " : "") + "快捷指令栏",
         cfg.defaultOpenQuickDrawer ? theme.accent() : theme.panel(),
         cfg.defaultOpenQuickDrawer ? theme.accent() : theme.border(),
         cfg.defaultOpenQuickDrawer ? UiHelper.contrastTextOn(theme.accent()) : theme.text(), dqHov, false
      );
      if (dqHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("默认展开快捷指令栏", "", "开启后，打开在场假人背包时自动展开左侧快捷指令栏（未与左侧末影箱冲突时）");
      }

      // 3. Refined Palette selector
      y += 64;
      g.text(this.font, "界面配色方案（8 套高质感纯色主题 · 支持自定义 JSON）", cx + 12, y + 3, theme.text(), false);
      boolean reloadHov = inClip && UiHelper.hit((double)mx, (double)my, cx + 12 + innerW - 68, y - 1, 68, 16);
      UiHelper.drawButton(
         g, this.font, cx + 12 + innerW - 68, y - 1, 68, 16, "重载配色",
         theme.panelAlt(), theme.border(), theme.text(), reloadHov, false
      );
      if (reloadHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("重新扫描自定义配色", "", "重新加载内置与 themes/ 目录下的全部 JSON 配色方案");
      }
      y += 20;

      List<ThemeManager.Theme> themes = new ArrayList<>(ThemeManager.allThemes());
      int cols = 2;
      int gap = 6;
      int cardW = (innerW - gap) / cols;
      int cardH = 34;
      for (int i = 0; i < themes.size(); i++) {
         ThemeManager.Theme t = themes.get(i);
         int c = i % cols;
         int r = i / cols;
         int tx = cx + 12 + c * (cardW + gap);
         int ty = y + r * (cardH + 4);
         boolean active = t.id().equals(theme.id());
         boolean hov = inClip && UiHelper.hit((double)mx, (double)my, tx, ty, cardW, cardH);
         UiHelper.drawCard(g, tx, ty, cardW, cardH, active, hov, theme);

         int chipX = tx + 6;
         int chipY = ty + 7;
         int[] chips = new int[]{t.bg(), t.panel(), t.accent(), t.gold()};
         for (int ci = 0; ci < chips.length; ci++) {
            int cx0 = chipX + ci * 10;
            g.fill(cx0, chipY, cx0 + 8, chipY + 20, chips[ci]);
            g.outline(cx0, chipY, 8, 20, t.border());
         }

         int textX = chipX + 44;
         int textMaxW = cardW - 50 - (active ? 28 : 4);
         g.text(this.font, UiHelper.truncate(this.font, t.displayName(), textMaxW), textX, ty + 6, theme.text(), false);
         g.text(this.font, UiHelper.truncate(this.font, t.subtitle(), cardW - 54), textX, ty + 18, theme.muted(), false);
         if (active) {
            g.text(this.font, "当前", tx + cardW - 28, ty + 6, theme.accent(), false);
         }
      }
      int themeRows = (themes.size() + 1) / 2;
      y += themeRows * (cardH + 4) + 2;

      List<ThemeManager.RejectedTheme> rejected = ThemeManager.rejectedThemes();
      if (!rejected.isEmpty()) {
         g.text(this.font, UiHelper.truncate(this.font, "已忽略自定义配色: " + rejected.get(0).fileName() + " (" + rejected.get(0).reason() + ")", innerW), cx + 12, y, theme.danger(), false);
      } else {
         g.text(this.font, "自定义配色目录: config/fakeplayer-manager/themes/*.json（滚轮查看更多）", cx + 12, y, theme.muted(), false);
      }

      // 4. General interaction options
      y += 18;
      g.text(this.font, "常规交互", cx + 12, y, theme.text(), false);
      y += 14;
      this.drawToggleRow(g, cx + 12, y, innerW, "主界面“背包”按钮跟随拦截开关", "关闭背包接管时，点击主界面背包按钮将优先调用 GCA / Org 原生页面", cfg.mainButtonFollowsIntercept, false, theme);
      y += 38;
      this.drawToggleRow(g, cx + 12, y, innerW, "记住排序与窗口状态", "下次打开时自动恢复上次使用的排序方式", cfg.rememberWindowState, false, theme);
      y += 38;
      this.drawToggleRow(g, cx + 12, y, innerW, "单人子弹窗暂停游戏（主界面始终实时）", "主界面不暂停以保证指令立即执行与状态实时同步；此项仅影响设置与编辑弹窗", cfg.pauseInSingleplayerOnOpen, false, theme);

      y += 44;
      g.text(this.font, "快捷键: F7 开关主界面 · E / Esc 关闭当前页面", cx + 12, y, theme.muted(), false);
      y += 14;
      UiHelper.drawButton(
         g, this.font, cx + 12, y, 108, 20, "查看静默消息",
         theme.panelAlt(), theme.border(), theme.text(),
         inClip && UiHelper.hit((double)mx, (double)my, cx + 12, y, 108, 20), false
      );
      UiHelper.drawButton(
         g, this.font, cx + 126, y, 118, 20, "清理本地缓存快照",
         theme.panelAlt(), theme.border(), theme.text(),
         inClip && UiHelper.hit((double)mx, (double)my, cx + 126, y, 118, 20), false
      );

      g.disableScissor();
      if (maxScroll > 0) {
         UiHelper.drawScrollbar(g, cx + cw - 8, viewTop, viewH, this.generalScroll, viewH, totalH, theme);
      }
   }

   private record ModuleItem(String key, String title, String desc, boolean enabled) {
   }

   private List<ModuleItem> buildModuleItems() {
      ClientConfig cfg = ClientConfig.get();
      List<ModuleItem> list = new ArrayList<>();
      list.add(new ModuleItem("controlPanel", "右侧控制面板模块", "关闭后主界面自动收窄为极简双栏模式，并在右侧正常显示 JEI", cfg.moduleControlPanel));
      list.add(new ModuleItem("fakeInv", "假人背包接管模块", "右键假人或打开背包时使用本模组上下对齐背包（支持休眠离线编辑）", cfg.moduleFakeInventory && cfg.interceptFakeInventory));
      list.add(new ModuleItem("enderDrawer", "末影箱悬浮抽屉模块", "在假人背包显示“假人末影箱”和“我的末影箱”悬浮开关（可设左右位置）", cfg.moduleEnderChestDrawer));
      list.add(new ModuleItem("quickActions", "快捷指令栏模块", "在主界面及假人背包左侧显示可自由增删的中文快捷指令栏", cfg.moduleQuickActions));
      list.add(new ModuleItem("preview3d", "3D 假人预览模块", "在控制面板展示可拖动旋转、支持潜行/行走/奔跑预览的 3D 假人模型", cfg.module3dPreview));
      list.add(new ModuleItem("auditLog", "最近操作日志模块", "在控制面板右下角展示派遣、召回、同步等最近操作记录", cfg.moduleAuditLog));
      list.add(new ModuleItem("batchBar", "底部批量控制栏模块", "在主界面底栏显示“全部派遣 / 全部召回 / 全部中止”批量操作按钮", cfg.moduleBatchBar));
      list.add(new ModuleItem("tabChinese", "Tab 列表中文名模块", "在 Tab 玩家列表将假人显示为中文备注名（不影响延迟与 Carpet /log）", cfg.tabChineseNamesEnabled));
      list.add(new ModuleItem("tabVitals", "Tab 列表血量与饱食度模块", "在 Tab 玩家列表为在场假人实时显示彩色生命值 (❤) 与饱食度 (饱)", cfg.tabShowVitals));
      list.add(new ModuleItem("silence", "聊天消息静默模块", "折叠聊天栏中假人进出世界、背包打开与操作刷屏，记录可在“消息静默”页查看", cfg.silence.master));
      return list;
   }

   private void drawModules(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, int mx, int my, ThemeManager.Theme theme) {
      g.text(this.font, "功能模块独立开关（按需启停，关闭即隐藏对应面板并自适应宽度）", cx + 12, cy + 12, theme.text(), false);
      List<ModuleItem> items = this.buildModuleItems();
      int listY = cy + 28;
      int listH = ch - 36;
      int rowH = 38;
      int visible = Math.max(1, listH / rowH);
      this.moduleScroll = Math.max(0, Math.min(this.moduleScroll, Math.max(0, items.size() - visible)));

      g.enableScissor(cx + 8, listY, cx + cw - 12, listY + listH);
      for (int i = this.moduleScroll; i < Math.min(items.size(), this.moduleScroll + visible + 1); i++) {
         ModuleItem item = items.get(i);
         int ry = listY + (i - this.moduleScroll) * rowH;
         this.drawToggleRow(g, cx + 12, ry, cw - 30, item.title(), item.desc(), item.enabled(), false, theme);
      }
      g.disableScissor();
      UiHelper.drawScrollbar(g, cx + cw - 10, listY, listH, this.moduleScroll, visible, items.size(), theme);
   }

   private void drawPerms(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, int mx, int my, ThemeManager.Theme theme) {
      int perm = ClientStateCache.getViewerPermissionLevel();
      boolean canOperate = ClientStateCache.canOperateFakePlayers();
      ServerSettingsData srv = ClientStateCache.getServerSettings();
      boolean serverConnected = ClientStateCache.isServerComponentPresent();
      boolean canEditSrv = serverConnected && perm >= 4;

      g.text(this.font, "权限状态与服务端全局开关（需管理员 OP 4 级权限方可修改）", cx + 12, cy + 12, theme.text(), false);
      String connMode = serverConnected
         ? "已连接服务端组件（实时状态同步与档案共享已启用）"
         : "纯客户端兼容模式（未检测到服务端组件）";
      g.text(this.font, UiHelper.truncate(this.font, connMode, cw - 24), cx + 12, cy + 28, theme.muted(), false);
      g.text(
         this.font,
         "当前权限: OP " + perm + " 级   ·   修改全局开关: " + (canEditSrv ? "已授权" : "权限不足（需 OP 4 级或单人开启作弊）"),
         cx + 12, cy + 44, canEditSrv ? theme.accent() : theme.danger(), false
      );

      this.drawToggleRow(
         g, cx + 12, cy + 66, cw - 24,
         "允许派遣创造模式假人" + (canEditSrv ? "" : "（需 OP 4 权限）"),
         "关闭后禁止新增或派遣创造模式假人；仅管理员 (OP 4) 可开关此项",
         srv.allowCreativeFakePlayers, !canEditSrv, theme
      );
      if (!canEditSrv && UiHelper.hit((double)mx, (double)my, cx + 12, cy + 66, cw - 24, 32)) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("权限不足", "", "修改服务端权限开关需要 OP 4 级管理员权限（单人存档需开启作弊）");
      }

      this.drawToggleRow(
         g, cx + 12, cy + 108, cw - 24,
         "允许派遣 OP 假人" + (canEditSrv ? "" : "（需 OP 4 权限）"),
         "关闭后禁止授予假人 OP 权限；仅管理员 (OP 4) 可开关此项",
         srv.allowOpFakePlayers, !canEditSrv, theme
      );
      if (!canEditSrv && UiHelper.hit((double)mx, (double)my, cx + 12, cy + 108, cw - 24, 32)) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("权限不足", "", "修改服务端权限开关需要 OP 4 级管理员权限（单人存档需开启作弊）");
      }

      boolean syncHov = UiHelper.hit((double)mx, (double)my, cx + 12, cy + 156, 124, 22);
      UiHelper.drawButton(
         g, this.font, cx + 12, cy + 156, 124, 22, "立即重新全量同步",
         theme.panelAlt(), theme.border(), theme.text(), syncHov, !serverConnected
      );
      if (syncHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("重新全量同步", "", "强制向服务端重新握手并刷新权限、档案列表与在场状态");
      }

      g.text(
         this.font,
         "基础假人操作权限: " + (canOperate ? "可用（允许派遣/召回/指令）" : "受限（需 OP 2+ 或 Carpet 开放 commandPlayer）"),
         cx + 12, cy + 190, canOperate ? theme.muted() : theme.danger(), false
      );
   }

   private void drawSilence(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, int mx, int my, ThemeManager.Theme theme) {
      ClientConfig.SilenceConfig sc = ClientConfig.get().silence;
      int y = cy + 10;
      UiHelper.drawPanel(g, cx + 10, y, cw - 20, 34, theme.panelAlt(), theme.border());
      g.text(this.font, "静默假人相关消息（总开关）", cx + 18, y + 6, theme.text(), false);
      g.text(this.font, "今日已静默 " + SilencedMessageLog.countToday() + " 条 · 仅影响本机聊天栏", cx + 18, y + 19, theme.muted(), false);
      UiHelper.drawToggle(g, cx + cw - 48, y + 10, sc.master, false, theme);
      y += 40;
      UiHelper.drawButton(g, this.font, cx + 10, y, 84, 18, "一键静默全部", theme.panelAlt(), theme.border(), theme.text(), UiHelper.hit((double)mx, (double)my, cx + 10, y, 84, 18), false);
      UiHelper.drawButton(g, this.font, cx + 100, y, 68, 18, "恢复默认", theme.panelAlt(), theme.border(), theme.text(), UiHelper.hit((double)mx, (double)my, cx + 100, y, 68, 18), false);
      UiHelper.drawButton(g, this.font, cx + 174, y, 88, 18, "查看消息记录", theme.panelAlt(), theme.border(), theme.text(), UiHelper.hit((double)mx, (double)my, cx + 174, y, 88, 18), false);
      y += 26;

      int rowH = 24;
      for (String key : SILENCE_KEYS) {
         boolean isError = "error".equals(key);
         boolean on = !isError && sc.types.getOrDefault(key, false);
         g.text(this.font, SilencedMessageLog.categoryLabel(key), cx + 14, y + 6, theme.text(), false);
         g.text(this.font, SilencedMessageLog.categorySource(key), cx + 168, y + 6, theme.muted(), false);
         if (isError) {
            g.text(this.font, "强制显示，不可静默", cx + cw - 122, y + 6, theme.muted(), false);
         } else {
            String st = sc.master ? (on ? "静默" : "显示") : "总开关关闭";
            g.text(this.font, st, cx + cw - 92, y + 6, on && sc.master ? theme.accent() : theme.muted(), false);
            UiHelper.drawToggle(g, cx + cw - 48, y + 4, on, !sc.master, theme);
         }
         y += rowH;
      }
   }

   private void drawAbout(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, ThemeManager.Theme theme) {
      UiHelper.drawAnimatedHubIcon(g, cx + 14, cy + 12, 42);
      g.text(this.font, "假人综合管理中枢 (FakePlayer Command Hub)", cx + 64, cy + 14, theme.text(), false);
      g.text(this.font, "版本: v" + FakePlayerManagerMod.MOD_VERSION + " · 目标版本: Minecraft 26.2 (Fabric)", cx + 64, cy + 28, theme.muted(), false);
      g.text(this.font, String.format("逻辑画布: %dx%d · 缩放设置: %d%% (实际 %.0f%%)", this.canvasW, this.canvasH, ClientConfig.get().uiScalePercent, this.uiScale * 100.0F), cx + 64, cy + 42, theme.muted(), false);
      g.text(this.font, UiHelper.truncate(this.font, "专注 Carpet 假人派遣、召回、传送、快捷指令、Tab 状态与在线/离线背包管理。", cw - 28), cx + 14, cy + 64, theme.muted(), false);
      int backendCount = FakePlayerHubApi.getInstance().getBackends().size();
      int providerCount = FakePlayerHubApi.getInstance().getActionProviders().size();
      g.text(
         this.font,
         "开放扩展接口: API v" + FakePlayerHubApi.API_VERSION + " · 已注册假人后端 " + backendCount + " 个 · 自定义动作扩展 " + providerCount + " 个",
         cx + 14, cy + 78, theme.accent(), false
      );

      g.text(this.font, "已检测到的生态模组：", cx + 14, cy + 96, theme.text(), false);
      int y = cy + 112;
      int col = 0;
      int cardW = (cw - 36) / 3;
      for (Entry<String, Boolean> e : ClientStateCache.getDetectedMods().entrySet()) {
         int bx = cx + 12 + col * (cardW + 6);
         boolean loaded = Boolean.TRUE.equals(e.getValue());
         UiHelper.drawPanel(g, bx, y, cardW, 24, theme.panelAlt(), loaded ? theme.accent() : theme.border());
         g.text(this.font, e.getKey(), bx + 8, y + 8, theme.text(), false);
         g.text(this.font, loaded ? "已加载" : "未安装", bx + cardW - 42, y + 8, loaded ? theme.accent() : theme.muted(), false);
         if (++col >= 3) {
            col = 0;
            y += 28;
         }
      }
   }

   private void drawToggleRow(GuiGraphicsExtractor g, int x, int y, int w, String title, String desc, boolean on, boolean disabled, ThemeManager.Theme theme) {
      UiHelper.drawPanel(g, x, y, w, 32, theme.panelAlt(), theme.border());
      g.text(this.font, title, x + 8, y + 5, disabled ? theme.muted() : theme.text(), false);
      g.text(this.font, UiHelper.truncate(this.font, desc, w - 52), x + 8, y + 18, theme.muted(), false);
      UiHelper.drawToggle(g, x + w - 38, y + 9, on, disabled, theme);
   }

   @Override
   protected boolean onScaledMouseScrolled(double mx, double my, double sx, double sy) {
      if ("general".equals(this.activeTab)) {
         int viewH = this.canvasH - 52;
         int maxScroll = Math.max(0, this.computeGeneralContentHeight() - viewH);
         this.generalScroll = Math.max(0, Math.min(maxScroll, this.generalScroll - (int)Math.signum(sy) * 24));
         return true;
      }
      if ("modules".equals(this.activeTab)) {
         this.moduleScroll = Math.max(0, this.moduleScroll - (int)Math.signum(sy));
         return true;
      }
      return false;
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      if (UiHelper.hit(mx, my, this.canvasW - 58, 4, 48, 18)) {
         this.onClose();
         return true;
      }

      int navX = 10;
      int navY = 34;
      int navW = 102;
      int navH = this.canvasH - 44;
      for (int i = 0; i < NAV.length; i++) {
         int iy = navY + 8 + i * 26;
         if (UiHelper.hit(mx, my, navX + 6, iy, navW - 12, 22)) {
            this.activeTab = NAV[i][0];
            return true;
         }
      }

      int cx = navX + navW + 10;
      int cw = this.canvasW - navW - 30;
      ClientConfig cfg = ClientConfig.get();

      switch (this.activeTab) {
         case "general" -> {
            int viewTop = navY + 4;
            int viewH = navH - 8;
            if (my < viewTop || my >= viewTop + viewH) {
               return false;
            }
            int innerW = cw - 30;
            int y = viewTop + 6 - this.generalScroll + 14;

            // 1. Scale presets, fine controls & width mode
            int btnAreaW = innerW - 12;
            int pw = (btnAreaW - (SCALE_PRESETS.length - 1) * 4) / SCALE_PRESETS.length;
            for (int i = 0; i < SCALE_PRESETS.length; i++) {
               int px = cx + 18 + i * (pw + 4);
               if (UiHelper.hit(mx, my, px, y + 6, pw, 17)) {
                  cfg.uiScalePercent = SCALE_PRESETS[i];
                  ClientConfig.save();
                  this.computeResponsiveLayout();
                  return true;
               }
            }
            if (UiHelper.hit(mx, my, cx + 18, y + 27, 66, 16)) {
               cfg.uiScalePercent = Math.max(70, cfg.uiScalePercent - 5);
               ClientConfig.save();
               this.computeResponsiveLayout();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 90, y + 27, 66, 16)) {
               cfg.uiScalePercent = Math.min(140, cfg.uiScalePercent + 5);
               ClientConfig.save();
               this.computeResponsiveLayout();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 162, y + 27, 70, 16)) {
               cfg.uiScalePercent = 100;
               ClientConfig.save();
               this.computeResponsiveLayout();
               return true;
            }

            int wx = cx + 50;
            int wBtnW = Math.max(54, Math.min(68, (innerW - 140) / 3));
            for (int i = 0; i < WIDTH_KEYS.length; i++) {
               if (UiHelper.hit(mx, my, wx, y + 49, wBtnW, 17)) {
                  cfg.uiWidthMode = WIDTH_KEYS[i];
                  ClientConfig.save();
                  this.computeResponsiveLayout(); // Immediately resize screen!
                  return true;
               }
               wx += wBtnW + 4;
            }
            int minW = Math.max(76, cx + 12 + innerW - 6 - wx);
            if (UiHelper.hit(mx, my, wx + 4, y + 49, minW - 4, 17)) {
               cfg.moduleControlPanel = !cfg.moduleControlPanel;
               ClientConfig.save();
               return true;
            }

            // 2. Floating Ender Chest position & defaults (sync to server immediately!)
            y += 84 + 14;
            if (UiHelper.hit(mx, my, cx + 82, y + 6, 86, 17)) {
               cfg.enderDrawerPosition = "right";
               ClientConfig.save();
               ClientStateCache.syncInterceptPref();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 174, y + 6, 118, 17)) {
               cfg.enderDrawerPosition = "left_below_quick";
               ClientConfig.save();
               ClientStateCache.syncInterceptPref();
               return true;
            }
            int defW = (innerW - 76 - 8) / 3;
            if (UiHelper.hit(mx, my, cx + 72, y + 29, defW, 18)) {
               cfg.defaultOpenFakeEnderChest = !cfg.defaultOpenFakeEnderChest;
               ClientConfig.save();
               ClientStateCache.syncInterceptPref();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 72 + defW + 4, y + 29, defW, 18)) {
               cfg.defaultOpenViewerEnderChest = !cfg.defaultOpenViewerEnderChest;
               ClientConfig.save();
               ClientStateCache.syncInterceptPref();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 72 + (defW + 4) * 2, y + 29, defW, 18)) {
               cfg.defaultOpenQuickDrawer = !cfg.defaultOpenQuickDrawer;
               ClientConfig.save();
               return true;
            }

            // 3. Reload palette button & 2-column palette grid
            y += 64;
            if (UiHelper.hit(mx, my, cx + 12 + innerW - 68, y - 1, 68, 16)) {
               ThemeManager.reload();
               return true;
            }
            y += 20;

            List<ThemeManager.Theme> themes = new ArrayList<>(ThemeManager.allThemes());
            int cols = 2;
            int gap = 6;
            int cardW = (innerW - gap) / cols;
            int cardH = 34;
            for (int i = 0; i < themes.size(); i++) {
               int c = i % cols;
               int r = i / cols;
               int tx = cx + 12 + c * (cardW + gap);
               int ty = y + r * (cardH + 4);
               if (UiHelper.hit(mx, my, tx, ty, cardW, cardH)) {
                  cfg.themeId = themes.get(i).id();
                  ClientConfig.save();
                  return true;
               }
            }
            int themeRows = (themes.size() + 1) / 2;
            y += themeRows * (cardH + 4) + 2 + 18 + 14;

            // 4. General toggles & utility buttons
            if (UiHelper.hit(mx, my, cx + 12, y, innerW, 32)) {
               cfg.mainButtonFollowsIntercept = !cfg.mainButtonFollowsIntercept;
               ClientConfig.save();
               return true;
            }
            y += 38;
            if (UiHelper.hit(mx, my, cx + 12, y, innerW, 32)) {
               cfg.rememberWindowState = !cfg.rememberWindowState;
               ClientConfig.save();
               return true;
            }
            y += 38;
            if (UiHelper.hit(mx, my, cx + 12, y, innerW, 32)) {
               cfg.pauseInSingleplayerOnOpen = !cfg.pauseInSingleplayerOnOpen;
               ClientConfig.save();
               return true;
            }
            y += 58;
            if (UiHelper.hit(mx, my, cx + 12, y, 108, 20)) {
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new SilencedMessagesScreen(this));
               }
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 126, y, 118, 20)) {
               cfg.cachedSnapshot = null;
               ClientConfig.save();
               ClientStateCache.setBanner("已清理本地缓存快照", false);
               return true;
            }
         }
         case "modules" -> {
            List<ModuleItem> items = this.buildModuleItems();
            int listY = navY + 28;
            int listH = navH - 36;
            int rowH = 38;
            int visible = Math.max(1, listH / rowH);
            if (my >= listY && my < listY + listH) {
               for (int i = this.moduleScroll; i < Math.min(items.size(), this.moduleScroll + visible + 1); i++) {
                  int ry = listY + (i - this.moduleScroll) * rowH;
                  if (UiHelper.hit(mx, my, cx + 12, ry, cw - 30, 32)) {
                     switch (items.get(i).key()) {
                        case "controlPanel" -> {
                           cfg.moduleControlPanel = !cfg.moduleControlPanel;
                           ClientConfig.save();
                        }
                        case "fakeInv" -> {
                           boolean next = !(cfg.moduleFakeInventory && cfg.interceptFakeInventory);
                           cfg.moduleFakeInventory = next;
                           cfg.interceptFakeInventory = next;
                           ClientConfig.save();
                           ClientStateCache.syncInterceptPref();
                        }
                        case "enderDrawer" -> {
                           cfg.moduleEnderChestDrawer = !cfg.moduleEnderChestDrawer;
                           ClientConfig.save();
                           ClientStateCache.syncInterceptPref();
                        }
                        case "quickActions" -> {
                           cfg.moduleQuickActions = !cfg.moduleQuickActions;
                           ClientConfig.save();
                        }
                        case "preview3d" -> {
                           cfg.module3dPreview = !cfg.module3dPreview;
                           ClientConfig.save();
                        }
                        case "auditLog" -> {
                           cfg.moduleAuditLog = !cfg.moduleAuditLog;
                           ClientConfig.save();
                        }
                        case "batchBar" -> {
                           cfg.moduleBatchBar = !cfg.moduleBatchBar;
                           ClientConfig.save();
                        }
                        case "tabChinese" -> {
                           cfg.tabChineseNamesEnabled = !cfg.tabChineseNamesEnabled;
                           ClientConfig.save();
                        }
                        case "tabVitals" -> {
                           cfg.tabShowVitals = !cfg.tabShowVitals;
                           ClientConfig.save();
                        }
                        case "silence" -> {
                           cfg.silence.master = !cfg.silence.master;
                           ClientConfig.save();
                        }
                     }
                     return true;
                  }
               }
            }
         }
         case "perms" -> {
            boolean canEditSrv = ClientStateCache.isServerComponentPresent() && ClientStateCache.getViewerPermissionLevel() >= 4;
            ServerSettingsData srv = ClientStateCache.getServerSettings();
            if (canEditSrv && UiHelper.hit(mx, my, cx + 12, navY + 66, cw - 24, 32)) {
               ClientStateCache.updateServerSettings(!srv.allowCreativeFakePlayers, srv.allowOpFakePlayers);
               return true;
            }
            if (canEditSrv && UiHelper.hit(mx, my, cx + 12, navY + 108, cw - 24, 32)) {
               ClientStateCache.updateServerSettings(srv.allowCreativeFakePlayers, !srv.allowOpFakePlayers);
               return true;
            }
            if (ClientStateCache.isServerComponentPresent() && UiHelper.hit(mx, my, cx + 12, navY + 156, 124, 22)) {
               ClientStateCache.sendHello();
               return true;
            }
         }
         case "silence" -> {
            ClientConfig.SilenceConfig sc = cfg.silence;
            int y = navY + 10;
            if (UiHelper.hit(mx, my, cx + 10, y, cw - 20, 34)) {
               sc.master = !sc.master;
               ClientConfig.save();
               return true;
            }
            y += 40;
            if (UiHelper.hit(mx, my, cx + 10, y, 84, 18)) {
               sc.silenceAll();
               ClientConfig.save();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 100, y, 68, 18)) {
               sc.resetDefaults();
               ClientConfig.save();
               return true;
            }
            if (UiHelper.hit(mx, my, cx + 174, y, 88, 18)) {
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new SilencedMessagesScreen(this));
               }
               return true;
            }
            y += 26;
            for (String key : SILENCE_KEYS) {
               if (!"error".equals(key) && sc.master && UiHelper.hit(mx, my, cx + 10, y, cw - 20, 24)) {
                  sc.setCategory(key, !sc.types.getOrDefault(key, false));
                  ClientConfig.save();
                  return true;
               }
               y += 24;
            }
         }
      }

      return false;
   }

   private static String tabTitle(String key) {
      for (String[] n : NAV) {
         if (n[0].equals(key)) {
            return n[1];
         }
      }
      return "界面与尺寸";
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
