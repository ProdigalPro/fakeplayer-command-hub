package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.client.state.FakeSkinCache;
import com.fakeplayermanager.model.AuditEntry;
import com.fakeplayermanager.model.FakePlayerProfile;
import com.fakeplayermanager.model.FpmGson;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import com.fakeplayermanager.model.QuickActionEntry;
import com.mojang.authlib.GameProfile;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class FakePlayerManagerScreen extends ResponsiveFpmScreen {
   private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
   private static final String[] SORT_KEYS = new String[]{"default", "id", "name", "dimension"};
   private static final String[] SORT_LABELS = new String[]{"默认排序", "编号升序", "名称排序", "维度排序"};

   private EditBox searchBox;
   private String searchQuery = "";
   private String dimFilter = "all";
   private int sortIndex = 0;
   private String selectedId = null;
   private boolean selectedIsOnline = true;
   private int onlineScroll = 0;
   private int savedScroll = 0;
   private int quickScrollRow = 0;

   // Quick-action right-click context menu
   private int qaContextMenuIndex = -1;
   private int qaContextX = 0;
   private int qaContextY = 0;

   // Saved-profile right-click context menu
   private FakePlayerProfile savedContextProfile = null;
   private int savedContextX = 0;
   private int savedContextY = 0;

   // Online (present) fake-player right-click context menu
   private OnlineFakePlayerInfo onlineContextInfo = null;
   private int onlineContextX = 0;
   private int onlineContextY = 0;

   // Drag & drop state (saved -> online = summon, online -> saved = recall, saved up/down = reorder!)
   private String dragSource = null; // "online" or "saved"
   private String dragId = null;
   private String dragDisplay = null;
   private UUID dragUuid = null;
   private double dragStartX = 0.0;
   private double dragStartY = 0.0;
   private double dragCurX = 0.0;
   private double dragCurY = 0.0;
   private boolean draggingCard = false;

   // Hover tooltip queue (rendered unscaled at real cursor)
   private List<Component> pendingTooltip = null;

   // 3D entity preview state (stationary by default, drag to rotate, sneak/walk/run animation!)
   private String previewEntityKey = "";
   private LivingEntity previewEntity = null;
   private boolean hasActivePreviewTarget = false;
   private UUID activePreviewUuid = null;
   private String activePreviewId = "";
   private int previewBoxX;
   private int previewBoxY;
   private int previewBoxW;
   private int previewBoxH;
   private float previewYaw = 22.0F;
   private float previewPitch = 0.0F;
   private boolean draggingPreview = false;
   private int previewAnimMode = 0; // 0 = 静止, 1 = 走, 2 = 跑, 3 = 潜行

   private boolean initialRefreshRequested = false;

   public FakePlayerManagerScreen() {
      super(Component.literal("假人综合管理中枢"), 540, 360, 780, 460);
      String savedSort = ClientConfig.get().sortOrder;
      for (int i = 0; i < SORT_KEYS.length; i++) {
         if (SORT_KEYS[i].equals(savedSort)) {
            this.sortIndex = i;
            break;
         }
      }
   }

   /**
    * Exposes JEI display eligibility: in Minimalist 2-column mode, JEI displays cleanly beside the window!
    */
   public boolean shouldShowJei() {
      return !ClientConfig.get().moduleControlPanel;
   }

   @Override
   protected int getTargetCanvasW(int availW, float userScale) {
      ClientConfig cfg = ClientConfig.get();
      String wMode = cfg.uiWidthMode != null ? cfg.uiWidthMode : "standard";
      if (!cfg.moduleControlPanel) {
         return switch (wMode) {
            case "narrow" -> 336;
            case "wide" -> 456;
            default -> 392;
         };
      }
      return switch (wMode) {
         case "narrow" -> 540;
         case "wide" -> 780;
         default -> 648;
      };
   }

   @Override
   protected int getPreferredMinCanvasH() {
      return ClientConfig.get().moduleControlPanel ? 360 : 320;
   }

   @Override
   protected int getPreferredMaxCanvasH() {
      return ClientConfig.get().moduleControlPanel ? 460 : 420;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   protected void initScaledWidgets() {
      int searchW = ClientConfig.get().moduleControlPanel ? Math.min(138, Math.max(96, this.canvasW - 430)) : Math.max(96, this.canvasW - 178);
      this.searchBox = new EditBox(this.font, 10, 28, searchW, 16, Component.literal("搜索: 名称 / 编号"));
      this.searchBox.setHint(Component.literal("搜索: 名称 / 编号"));
      this.searchBox.setValue(this.searchQuery);
      this.searchBox.setResponder(v -> {
         this.searchQuery = v;
         this.onlineScroll = 0;
         this.savedScroll = 0;
      });
      this.addRenderableWidget(this.searchBox);

      if (!this.initialRefreshRequested) {
         this.initialRefreshRequested = true;
         ClientStateCache.sendPlayerAction("refresh", "", "");
      }
   }

   private boolean hasAnyContextMenu() {
      return this.qaContextMenuIndex >= 0 || this.savedContextProfile != null || this.onlineContextInfo != null;
   }

   private void closeAllContextMenus() {
      this.qaContextMenuIndex = -1;
      this.savedContextProfile = null;
      this.onlineContextInfo = null;
   }

   private void clearDragState() {
      this.dragSource = null;
      this.dragId = null;
      this.dragDisplay = null;
      this.dragUuid = null;
      this.draggingCard = false;
   }

   private int col1W() {
      if (!ClientConfig.get().moduleControlPanel) {
         return (this.canvasW - 24) / 2;
      }
      return Math.max(132, Math.min(170, (int)((float)this.canvasW * 0.23F)));
   }

   private int col2W() {
      if (!ClientConfig.get().moduleControlPanel) {
         return this.canvasW - 24 - this.col1W();
      }
      return Math.max(134, Math.min(176, (int)((float)this.canvasW * 0.235F)));
   }

   private List<OnlineFakePlayerInfo> filteredOnline() {
      String q = this.searchQuery.trim().toLowerCase(Locale.ROOT);
      List<OnlineFakePlayerInfo> out = new ArrayList<>();
      for (OnlineFakePlayerInfo o : ClientStateCache.getOnlineFakePlayers()) {
         if (("all".equals(this.dimFilter) || this.dimFilter.equals(o.dimension))
            && (q.isEmpty() || this.matchesQuery(o.id, o.getDisplayResolved(), o.numericId, q))) {
            out.add(o);
         }
      }
      this.sortOnline(out);
      return out;
   }

   private List<FakePlayerProfile> filteredSaved() {
      String q = this.searchQuery.trim().toLowerCase(Locale.ROOT);
      List<FakePlayerProfile> out = new ArrayList<>();
      for (FakePlayerProfile p : ClientStateCache.getProfiles()) {
         if (("all".equals(this.dimFilter) || this.dimFilter.equals(p.dimension))
            && (q.isEmpty() || this.matchesQuery(p.id, p.getDisplayResolved(), p.numericId, q))) {
            out.add(p);
         }
      }
      this.sortSaved(out);
      return out;
   }

   private boolean matchesQuery(String id, String display, int numId, String q) {
      return (id != null && id.toLowerCase(Locale.ROOT).contains(q))
         || (display != null && display.toLowerCase(Locale.ROOT).contains(q))
         || ("#" + numId).contains(q);
   }

   private void sortOnline(List<OnlineFakePlayerInfo> list) {
      switch (SORT_KEYS[this.sortIndex]) {
         case "id" -> list.sort(Comparator.comparingInt(a -> a.numericId));
         case "name" -> list.sort(Comparator.comparing(OnlineFakePlayerInfo::getDisplayResolved, String.CASE_INSENSITIVE_ORDER));
         case "dimension" -> list.sort(Comparator.comparing(a -> a.dimension == null ? "" : a.dimension));
      }
   }

   private void sortSaved(List<FakePlayerProfile> list) {
      switch (SORT_KEYS[this.sortIndex]) {
         case "id" -> list.sort(Comparator.comparingInt(a -> a.numericId));
         case "name" -> list.sort(Comparator.comparing(FakePlayerProfile::getDisplayResolved, String.CASE_INSENSITIVE_ORDER));
         case "dimension" -> list.sort(Comparator.comparing(a -> a.dimension == null ? "" : a.dimension));
      }
   }

   private List<String> visibleDimensionFilters() {
      Map<String, Integer> counts = this.countByDimension();
      List<String> dims = new ArrayList<>();
      dims.add("all");
      dims.add("minecraft:overworld");
      dims.add("minecraft:the_nether");
      dims.add("minecraft:the_end");
      for (String d : ClientStateCache.getDimensions()) {
         if (!dims.contains(d) && counts.getOrDefault(d, 0) > 0) {
            dims.add(d);
         }
      }
      return dims;
   }

   private Map<String, Integer> countByDimension() {
      Map<String, Integer> map = new HashMap<>();
      Set<String> seen = new HashSet<>();
      for (OnlineFakePlayerInfo o : ClientStateCache.getOnlineFakePlayers()) {
         map.merge(o.dimension, 1, Integer::sum);
         if (o.id != null) {
            seen.add(o.id.toLowerCase(Locale.ROOT));
         }
      }
      for (FakePlayerProfile p : ClientStateCache.getProfiles()) {
         if (p.id == null || !seen.contains(p.id.toLowerCase(Locale.ROOT))) {
            map.merge(p.dimension, 1, Integer::sum);
         }
      }
      return map;
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      ClientConfig cfg = ClientConfig.get();
      boolean carpetOk = ClientStateCache.isCarpetPresent();
      boolean serverOk = ClientStateCache.isServerComponentPresent();
      boolean canOperate = ClientStateCache.canOperateFakePlayers();
      boolean showControlPanel = cfg.moduleControlPanel;
      boolean allowHover = !this.hasAnyContextMenu() && !this.draggingCard;
      this.hasActivePreviewTarget = false;
      this.pendingTooltip = null;

      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme);
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 23, theme);

      UiHelper.drawAnimatedHubIcon(g, 8, 4, 15);
      String headerTitle = "假人综合管理中枢";
      g.text(this.font, headerTitle, 27, 8, theme.text(), false);
      int syncX = 27 + this.font.width(headerTitle) + 8;
      String syncText = serverOk ? "实时同步" : "兼容模式";
      g.text(this.font, syncText, syncX, 8, serverOk ? theme.accent() : theme.muted(), false);

      // 1-click Minimalist / Expand mode toggle in header right
      int modeBtnW = 54;
      int modeBtnX = this.canvasW - modeBtnW - 8;
      boolean modeHov = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, modeBtnX, 4, modeBtnW, 16);
      UiHelper.drawButton(
         g, this.font, modeBtnX, 4, modeBtnW, 16, showControlPanel ? "极简模式" : "展开面板",
         theme.panelAlt(), modeHov ? theme.accent() : theme.border(), theme.text(), modeHov, false
      );
      if (modeHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip(
            showControlPanel ? "切换为极简双栏模式" : "展开右侧控制面板",
            "",
            showControlPanel ? "隐藏右侧控制面板、自动收窄窗口并在右侧正常显示 JEI" : "恢复显示右侧控制面板、3D 假人预览与快捷指令栏"
         );
      }

      int warnX = syncX + this.font.width(syncText) + 8;
      if (showControlPanel) {
         if (FakePlayerManagerMod.versionMismatchMessage != null) {
            UiHelper.drawPill(g, this.font, warnX, 5, FakePlayerManagerMod.versionMismatchMessage, UiHelper.blend(theme.panelAlt(), theme.danger(), 0.25F), theme.danger());
         } else if (!carpetOk) {
            UiHelper.drawPill(g, this.font, warnX, 5, "未检测到 Carpet 模组", UiHelper.blend(theme.panelAlt(), theme.danger(), 0.22F), theme.danger());
         } else if (!serverOk) {
            UiHelper.drawPill(g, this.font, warnX, 5, "纯客户端模式（档案同步不可用）", theme.panelAlt(), theme.muted());
         }
      }

      List<OnlineFakePlayerInfo> allOnline = ClientStateCache.getOnlineFakePlayers();
      List<FakePlayerProfile> allSaved = ClientStateCache.getProfiles();
      if (showControlPanel && this.canvasW >= 540) {
         int statStart = 10 + (this.searchBox != null ? this.searchBox.getWidth() : 120) + 10;
         g.text(this.font, "■ 在场 " + allOnline.size(), statStart, 32, theme.accent(), false);
         g.text(this.font, "□ 已存档 " + allSaved.size(), statStart + 52, 32, theme.gold(), false);
         if (this.canvasW >= 620) {
            g.text(this.font, "下一编号 #" + ClientStateCache.getNextNumericId(), statStart + 114, 32, theme.muted(), false);
         }
      }

      int btnY = 27;
      boolean addHov = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 158, btnY, 64, 18);
      UiHelper.drawButton(
         g, this.font, this.canvasW - 158, btnY, 64, 18, "+ 新增假人",
         theme.accent(), theme.accent(), UiHelper.contrastTextOn(theme.accent()), addHov, !serverOk
      );
      if (addHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("新增假人", "", "配置新假人的名称、维度、坐标与动作，确认后立即存档并派遣到场");
      }

      boolean setHov = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 90, btnY, 40, 18);
      UiHelper.drawButton(
         g, this.font, this.canvasW - 90, btnY, 40, 18, "设置",
         theme.panelAlt(), theme.border(), theme.text(), setHov, false
      );
      if (setHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("打开设置", "", "调整窗口缩放、宽窄布局、界面配色、末影箱位置与功能模块开关");
      }

      boolean refHov = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 46, btnY, 36, 18);
      UiHelper.drawButton(
         g, this.font, this.canvasW - 46, btnY, 36, 18, "刷新",
         theme.panelAlt(), theme.border(), theme.text(), refHov, false
      );
      if (refHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("刷新同步", "", "立即从服务端拉取最新假人状态、权限与档案列表");
      }

      // Dimension filter bar
      int dimY = 50;
      g.fill(1, dimY - 2, this.canvasW - 1, dimY + 18, theme.panel());
      g.fill(1, dimY + 17, this.canvasW - 1, dimY + 18, theme.border());
      g.text(this.font, "维度", 10, dimY + 4, theme.muted(), false);
      Map<String, Integer> dimCounts = this.countByDimension();
      int dx = 38;
      int sortW = showControlPanel ? 74 : 64;
      int maxDimRight = this.canvasW - sortW - 16;

      for (String d : this.visibleDimensionFilters()) {
         String label = "all".equals(d) ? "全部" : FakePlayerProfile.formatDimensionName(d) + " " + dimCounts.getOrDefault(d, 0);
         int dw = this.font.width(label) + 12;
         if (dx + dw > maxDimRight) {
            break;
         }
         boolean active = this.dimFilter.equals(d);
         boolean dHov = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, dx, dimY, dw, 16);
         UiHelper.drawButton(
            g, this.font, dx, dimY, dw, 16, label,
            active ? theme.accent() : theme.panelAlt(),
            active ? theme.accent() : theme.border(),
            active ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            dHov, false
         );
         if (dHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("维度筛选", "", "all".equals(d) ? "显示所有维度的假人" : "仅筛选显示位于「" + FakePlayerProfile.formatDimensionName(d) + "」的假人");
         }
         dx += dw + 4;
      }

      boolean sortHov = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - sortW - 10, dimY, sortW, 16);
      UiHelper.drawButton(
         g, this.font, this.canvasW - sortW - 10, dimY, sortW, 16, SORT_LABELS[this.sortIndex],
         theme.panelAlt(), theme.border(), theme.text(), sortHov, false
      );
      if (sortHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("切换列表排序", "", "当前：" + SORT_LABELS[this.sortIndex] + "（默认排序支持在已存档栏上下拖动调整顺序）");
      }

      // Main 2-column (minimalist) or 3-column body
      int bodyY = 72;
      int footerH = 26;
      int bodyH = this.canvasH - bodyY - footerH - 4;
      int c1W = this.col1W();
      int c2W = this.col2W();
      int col1X = 8;
      int col2X = col1X + c1W + 8;

      List<OnlineFakePlayerInfo> onlineList = this.filteredOnline();
      List<FakePlayerProfile> savedList = this.filteredSaved();
      this.ensureValidSelection(onlineList, savedList);

      this.drawOnlineColumn(g, col1X, bodyY, c1W, bodyH, onlineList, savedList, mouseX, mouseY, theme, serverOk, canOperate);
      this.drawSavedColumn(g, col2X, bodyY, c2W, bodyH, savedList, onlineList, mouseX, mouseY, theme, canOperate);

      if (showControlPanel) {
         int col3X = col2X + c2W + 8;
         int c3W = this.canvasW - c1W - c2W - 32;
         this.drawDetailColumn(g, col3X, bodyY, c3W, bodyH, onlineList, savedList, mouseX, mouseY, theme, cfg, serverOk, canOperate);
      }

      // Footer
      int fy = this.canvasH - footerH;
      g.fill(1, fy, this.canvasW - 1, this.canvasH - 1, theme.panel());
      g.fill(1, fy, this.canvasW - 1, fy + 1, theme.border());

      boolean showBatch = cfg.moduleBatchBar && this.canvasW >= 320;
      int batchReserve = showBatch ? (showControlPanel ? 216 : 186) : 14;
      int maxBannerW = Math.max(40, this.canvasW - batchReserve - 10);
      String banner = ClientStateCache.getActiveBannerMessage();
      if (!banner.isEmpty()) {
         int bannerColor = ClientStateCache.isActiveBannerError() ? theme.danger() : theme.text();
         g.text(this.font, UiHelper.truncate(this.font, banner, maxBannerW), 10, fy + 9, bannerColor, false);
      } else {
         String hint = showControlPanel
            ? "拖拽跨栏派遣/召回 · 存档栏上下拖拽排序 · 右键菜单"
            : "拖拽跨栏派遣/召回 · 存档上下拖拽排序 · 右键菜单";
         g.text(this.font, UiHelper.truncate(this.font, hint, maxBannerW), 10, fy + 9, theme.muted(), false);
      }

      if (showBatch) {
         int bw = showControlPanel ? 62 : 54;
         int gap = 4;
         int xStop = this.canvasW - bw - 8;
         int xRecall = xStop - bw - gap;
         int xDeploy = xRecall - bw - gap;

         boolean hovDeployAll = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, xDeploy, fy + 4, bw, 18);
         UiHelper.drawButton(
            g, this.font, xDeploy, fy + 4, bw, 18, "全部派遣",
            theme.panelAlt(), hovDeployAll ? theme.accent() : theme.border(), theme.text(), hovDeployAll, !canOperate || !serverOk
         );
         if (hovDeployAll) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("全部派遣", "/player <所有档案> spawn ...", "将所有休眠中的已存档假人批量派遣到世界中");
         }

         boolean hovRecallAll = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, xRecall, fy + 4, bw, 18);
         UiHelper.drawButton(
            g, this.font, xRecall, fy + 4, bw, 18, "全部召回",
            theme.panelAlt(), hovRecallAll ? theme.danger() : theme.border(), hovRecallAll ? theme.danger() : theme.text(), hovRecallAll, !canOperate
         );
         if (hovRecallAll) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("全部召回", "/player <所有在场假人> kill", "批量召回并移除当前世界中所有在场的假人");
         }

         boolean hovStopAll = allowHover && UiHelper.hit((double)mouseX, (double)mouseY, xStop, fy + 4, bw, 18);
         UiHelper.drawButton(
            g, this.font, xStop, fy + 4, bw, 18, "全部中止",
            theme.panelAlt(), theme.border(), theme.text(), hovStopAll, !canOperate
         );
         if (hovStopAll) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("全部中止", "/player <所有在场假人> stop", "立即中止所有在场假人的当前动作并进入待机");
         }
      }
   }

   /**
    * Renders stationary/draggable 3D preview FIRST (with full outer skin layers + Sneak/Walk/Run animations),
    * then advances stratum to render 3D pose buttons, floating drag ghost card, and right-click context menus ON TOP.
    */
   @Override
   protected void renderUnscaledOverlay(GuiGraphicsExtractor g, int screenMouseX, int screenMouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      int vmx = (int)Math.round(this.toVirtualX((double)screenMouseX));
      int vmy = (int)Math.round(this.toVirtualY((double)screenMouseY));

      if (ClientConfig.get().moduleControlPanel && ClientConfig.get().module3dPreview && this.hasActivePreviewTarget) {
         int sx0 = this.toScreenX((double)(this.previewBoxX + 2));
         int sy0 = this.toScreenY((double)(this.previewBoxY + 4));
         int sx1 = this.toScreenX((double)(this.previewBoxX + this.previewBoxW - 2));
         int sy1 = this.toScreenY((double)(this.previewBoxY + this.previewBoxH - 16));
         if (sx1 > sx0 + 8 && sy1 > sy0 + 8) {
            LivingEntity entity = this.resolvePreviewEntity(this.activePreviewUuid, this.activePreviewId);
            if (entity != null) {
               int entityScale = Math.max(14, Math.min((sy1 - sy0) / 2 - 4, Math.round(35.0F * this.uiScale)));
               try {
                  this.renderStaticAnimatedEntity(g, sx0, sy0, sx1, sy1, entityScale, entity);
               } catch (Throwable t) {
                  int headSize = Math.max(16, Math.min(sx1 - sx0 - 8, sy1 - sy0 - 8));
                  UiHelper.drawPlayerHead(
                     g, this.activePreviewUuid, this.activePreviewId, sx0 + (sx1 - sx0 - headSize) / 2, sy0 + (sy1 - sy0 - headSize) / 2, headSize
                  );
               }
            } else {
               int headSize = Math.max(16, Math.min(sx1 - sx0 - 8, sy1 - sy0 - 8));
               UiHelper.drawPlayerHead(
                  g, this.activePreviewUuid, this.activePreviewId, sx0 + (sx1 - sx0 - headSize) / 2, sy0 + (sy1 - sy0 - headSize) / 2, headSize
               );
            }
         }

         // Draw bottom-right 潜 / 走 / 跑 pose buttons ON TOP of 3D preview
         g.nextStratum();
         g.pose().pushMatrix();
         g.pose().translate((float)this.offsetX, (float)this.offsetY);
         if (this.uiScale != 1.0F) {
            g.pose().scale(this.uiScale, this.uiScale);
         }
         int runX = this.previewBoxX + this.previewBoxW - 17;
         int walkX = runX - 16;
         int sneakX = walkX - 16;
         int animY = this.previewBoxY + this.previewBoxH - 26;
         boolean allowHov = !this.hasAnyContextMenu() && !this.draggingCard;

         boolean sneakAct = this.previewAnimMode == 3;
         boolean sneakHov = allowHov && UiHelper.hit((double)vmx, (double)vmy, sneakX, animY, 14, 12);
         UiHelper.drawButton(
            g, this.font, sneakX, animY, 14, 12, "潜",
            sneakAct ? theme.accent() : theme.panelAlt(),
            sneakAct ? theme.accent() : theme.border(),
            sneakAct ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            sneakHov, false
         );
         if (sneakHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("潜行姿势预览", "", "切换潜行蹲伏姿势（再次点击恢复站立 · 拖动模型可旋转）");
         }

         boolean walkAct = this.previewAnimMode == 1;
         boolean walkHov = allowHov && UiHelper.hit((double)vmx, (double)vmy, walkX, animY, 14, 12);
         UiHelper.drawButton(
            g, this.font, walkX, animY, 14, 12, "走",
            walkAct ? theme.accent() : theme.panelAlt(),
            walkAct ? theme.accent() : theme.border(),
            walkAct ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            walkHov, false
         );
         if (walkHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("行走动作预览", "", "切换行走动画（默认静止 · 按住模型拖动可 360° 旋转 · 双击回正）");
         }

         boolean runAct = this.previewAnimMode == 2;
         boolean runHov = allowHov && UiHelper.hit((double)vmx, (double)vmy, runX, animY, 14, 12);
         UiHelper.drawButton(
            g, this.font, runX, animY, 14, 12, "跑",
            runAct ? theme.accent() : theme.panelAlt(),
            runAct ? theme.accent() : theme.border(),
            runAct ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            runHov, false
         );
         if (runHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("奔跑动作预览", "", "切换疾跑动画（默认静止 · 按住模型拖动可 360° 旋转 · 双击回正）");
         }
         g.pose().popMatrix();
      }

      // Floating drag ghost card
      if (this.draggingCard && this.dragId != null) {
         g.nextStratum();
         g.pose().pushMatrix();
         g.pose().translate((float)this.offsetX, (float)this.offsetY);
         if (this.uiScale != 1.0F) {
            g.pose().scale(this.uiScale, this.uiScale);
         }
         int gw = 118;
         int gh = 26;
         int gx = (int)this.dragCurX - gw / 2;
         int gy = (int)this.dragCurY - gh / 2;
         UiHelper.drawWindow(g, gx, gy, gw, gh, theme, theme.accent());
         UiHelper.drawPlayerHead(g, this.dragUuid, this.dragId, gx + 5, gy + 5, 16);
         g.text(this.font, UiHelper.truncate(this.font, this.dragDisplay != null ? this.dragDisplay : this.dragId, gw - 28), gx + 25, gy + 9, theme.text(), false);
         g.pose().popMatrix();
      }

      if (this.hasAnyContextMenu()) {
         g.nextStratum();
         g.pose().pushMatrix();
         g.pose().translate((float)this.offsetX, (float)this.offsetY);
         if (this.uiScale != 1.0F) {
            g.pose().scale(this.uiScale, this.uiScale);
         }
         if (this.qaContextMenuIndex >= 0) {
            this.drawQuickActionContextMenu(g, vmx, vmy, theme);
         } else if (this.savedContextProfile != null) {
            this.drawSavedProfileContextMenu(g, vmx, vmy, theme);
         } else if (this.onlineContextInfo != null) {
            this.drawOnlineProfileContextMenu(g, vmx, vmy, theme);
         }
         g.pose().popMatrix();
      } else if (this.pendingTooltip != null && !this.draggingCard) {
         g.setComponentTooltipForNextFrame(this.font, this.pendingTooltip, screenMouseX, screenMouseY);
      }
   }

   private void renderStaticAnimatedEntity(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int scale, LivingEntity entity) {
      Minecraft mc = Minecraft.getInstance();
      EntityRenderState state = mc.getEntityRenderDispatcher().extractEntity(entity, 1.0F);
      if (state instanceof LivingEntityRenderState living) {
         living.bodyRot = 180.0F + this.previewYaw;
         living.yRot = 0.0F;
         living.xRot = living.pose == Pose.FALL_FLYING ? 0.0F : this.previewPitch;
         float safeScale = Math.max(0.01F, living.scale);
         living.boundingBoxWidth /= safeScale;
         living.boundingBoxHeight /= safeScale;
         living.scale = 1.0F;

         if (this.previewAnimMode == 3) {
            living.pose = Pose.CROUCHING;
            living.walkAnimationPos = 0.0F;
            living.walkAnimationSpeed = 0.0F;
         } else if (this.previewAnimMode == 1) {
            living.pose = Pose.STANDING;
            float sec = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;
            living.walkAnimationPos = sec * 5.0F;
            living.walkAnimationSpeed = 0.60F;
         } else if (this.previewAnimMode == 2) {
            living.pose = Pose.STANDING;
            float sec = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;
            living.walkAnimationPos = sec * 9.5F;
            living.walkAnimationSpeed = 1.0F;
         } else {
            living.pose = Pose.STANDING;
            living.walkAnimationPos = 0.0F;
            living.walkAnimationSpeed = 0.0F;
         }

         if (living instanceof HumanoidRenderState humanoid) {
            humanoid.isCrouching = (this.previewAnimMode == 3);
         }
         if (living instanceof AvatarRenderState avatar) {
            avatar.skin = FakeSkinCache.resolveSkin(this.activePreviewUuid, this.activePreviewId);
            avatar.showHat = true;
            avatar.showJacket = true;
            avatar.showLeftSleeve = true;
            avatar.showRightSleeve = true;
            avatar.showLeftPants = true;
            avatar.showRightPants = true;
            avatar.showCape = true;
         }
      }

      Quaternionf poseRot = new Quaternionf().rotateZ((float)Math.PI);
      Quaternionf camRot = new Quaternionf().rotateX(this.previewPitch * 0.017453292F);
      poseRot.mul(camRot);
      Vector3f offset = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
      g.entity(state, (float)scale, offset, poseRot, camRot, x0, y0, x1, y1);
   }

   private void drawOnlineColumn(
      GuiGraphicsExtractor g,
      int x,
      int y,
      int w,
      int h,
      List<OnlineFakePlayerInfo> list,
      List<FakePlayerProfile> savedList,
      int mx,
      int my,
      ThemeManager.Theme theme,
      boolean serverOk,
      boolean canOperate
   ) {
      boolean isDropTarget = this.draggingCard && "saved".equals(this.dragSource) && UiHelper.hit(this.dragCurX, this.dragCurY, x, y, w, h);
      UiHelper.drawPanel(g, x, y, w, h, theme.panel(), isDropTarget ? theme.accent() : theme.border());
      g.text(this.font, "■ 在场 (" + list.size() + ") · 拖拽", x + 6, y + 6, theme.accent(), false);

      int listY = y + 20;
      int listH = h - 24;
      int cardH = 38;
      int visible = Math.max(1, listH / cardH);
      this.onlineScroll = Math.max(0, Math.min(this.onlineScroll, Math.max(0, list.size() - visible)));
      boolean allowHover = !this.hasAnyContextMenu() && !this.draggingCard;

      if (list.isEmpty()) {
         g.centeredText(this.font, isDropTarget ? "松开立即派遣假人" : "当前无在场假人", x + w / 2, listY + listH / 2 - 4, isDropTarget ? theme.accent() : theme.muted());
      } else {
         g.enableScissor(x + 1, listY, x + w - 1, y + h - 1);
         for (int i = this.onlineScroll; i < Math.min(list.size(), this.onlineScroll + visible + 1); i++) {
            OnlineFakePlayerInfo info = list.get(i);
            int cy = listY + (i - this.onlineScroll) * cardH;
            boolean sel = this.selectedIsOnline && info.id.equalsIgnoreCase(this.selectedId);
            boolean inBounds = allowHover && my >= listY && my < y + h - 1;
            boolean hov = inBounds && UiHelper.hit((double)mx, (double)my, x + 4, cy, w - 12, cardH - 4);
            UiHelper.drawCard(g, x + 4, cy, w - 12, cardH - 4, sel, hov, theme);
            UiHelper.drawPlayerHead(g, UiHelper.parseUuidOrNull(info.uuid), info.id, x + 8, cy + 6, 16);
            g.text(this.font, UiHelper.truncate(this.font, info.getDisplayResolved(), w - 62), x + 28, cy + 5, theme.text(), false);
            g.text(this.font, UiHelper.truncate(this.font, info.id, w - 82), x + 28, cy + 16, theme.muted(), false);
            String dimShort = FakePlayerProfile.formatDimensionName(info.dimension);
            g.text(this.font, dimShort, x + w - this.font.width(dimShort) - 12, cy + 5, theme.muted(), false);

            // Two crisp action buttons on in-world card: [召回] + [覆盖 / 存档]
            boolean hasSaved = this.findSaved(savedList, info.id) != null;
            boolean recallHov = inBounds && UiHelper.hit((double)mx, (double)my, x + w - 70, cy + 17, 28, 13);
            UiHelper.drawButton(
               g, this.font, x + w - 70, cy + 17, 28, 13, "召回",
               theme.panelAlt(), recallHov && canOperate ? theme.danger() : theme.border(), recallHov && canOperate ? theme.danger() : theme.text(),
               recallHov, !canOperate
            );
            if (recallHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("召回假人", "/player " + info.id + " kill", "将该在场假人从世界中安全召回（也可向右拖动到已存档栏召回）");
            }

            String saveLbl = hasSaved ? "覆盖" : "存档";
            boolean saveHov = inBounds && UiHelper.hit((double)mx, (double)my, x + w - 39, cy + 17, 27, 13);
            UiHelper.drawButton(
               g, this.font, x + w - 39, cy + 17, 27, 13, saveLbl,
               theme.panelAlt(), theme.border(), theme.text(), saveHov, !serverOk
            );
            if (saveHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip(
                  hasSaved ? "以当前位置覆盖档案 (假人 → 档案)" : "存入假人档案",
                  "",
                  hasSaved ? "用该假人当前坐标与状态覆盖已有档案（可选择完整覆盖/仅覆盖档案/另存）" : "将该在场假人的坐标、维度与状态保存为新档案"
               );
            }
         }
         g.disableScissor();
         UiHelper.drawScrollbar(g, x + w - 6, listY, listH, this.onlineScroll, visible, list.size(), theme);
      }

      if (isDropTarget) {
         g.fill(x + 2, y + h - 18, x + w - 2, y + h - 2, UiHelper.withAlpha(theme.accent(), 220));
         g.centeredText(this.font, "松开派遣: " + UiHelper.truncate(this.font, this.dragDisplay, w - 52), x + w / 2, y + h - 14, UiHelper.contrastTextOn(theme.accent()));
      }
   }

   private void drawSavedColumn(
      GuiGraphicsExtractor g,
      int x,
      int y,
      int w,
      int h,
      List<FakePlayerProfile> list,
      List<OnlineFakePlayerInfo> onlineList,
      int mx,
      int my,
      ThemeManager.Theme theme,
      boolean canOperate
   ) {
      boolean isRecallDrop = this.draggingCard && "online".equals(this.dragSource) && UiHelper.hit(this.dragCurX, this.dragCurY, x, y, w, h);
      boolean isReorderDrop = this.draggingCard && "saved".equals(this.dragSource) && UiHelper.hit(this.dragCurX, this.dragCurY, x, y, w, h);
      int bdr = isRecallDrop ? theme.danger() : (isReorderDrop ? theme.accent() : theme.border());
      UiHelper.drawPanel(g, x, y, w, h, theme.panel(), bdr);
      g.text(this.font, "□ 已存档 (" + list.size() + ") · 拖拽", x + 6, y + 6, theme.gold(), false);

      int listY = y + 20;
      int listH = h - 24;
      int cardH = 38;
      int visible = Math.max(1, listH / cardH);
      this.savedScroll = Math.max(0, Math.min(this.savedScroll, Math.max(0, list.size() - visible)));
      boolean allowHover = !this.hasAnyContextMenu() && !this.draggingCard;

      if (list.isEmpty()) {
         g.centeredText(this.font, isRecallDrop ? "松开召回该假人" : "暂无已存档假人", x + w / 2, listY + listH / 2 - 4, isRecallDrop ? theme.danger() : theme.muted());
      } else {
         g.enableScissor(x + 1, listY, x + w - 1, y + h - 1);
         for (int i = this.savedScroll; i < Math.min(list.size(), this.savedScroll + visible + 1); i++) {
            FakePlayerProfile prof = list.get(i);
            int cy = listY + (i - this.savedScroll) * cardH;
            boolean sel = !this.selectedIsOnline && prof.id.equalsIgnoreCase(this.selectedId);
            boolean isPresent = this.findOnline(onlineList, prof.id) != null;
            boolean inBounds = allowHover && my >= listY && my < y + h - 1;
            boolean hov = inBounds && UiHelper.hit((double)mx, (double)my, x + 4, cy, w - 12, cardH - 4);
            UiHelper.drawCard(g, x + 4, cy, w - 12, cardH - 4, sel, hov, theme);
            UiHelper.drawPlayerHead(g, UiHelper.parseUuidOrNull(prof.uuid), prof.id, x + 8, cy + 6, 16);
            g.text(this.font, UiHelper.truncate(this.font, prof.getDisplayResolved(), w - 62), x + 28, cy + 5, theme.text(), false);
            g.text(this.font, UiHelper.truncate(this.font, (isPresent ? "[在场] " : "") + prof.id, w - 82), x + 28, cy + 16, isPresent ? theme.accent() : theme.muted(), false);

            String actLbl = isPresent ? "召回" : "派遣";
            boolean actHov = inBounds && UiHelper.hit((double)mx, (double)my, x + w - 70, cy + 17, 28, 13);
            UiHelper.drawButton(
               g, this.font, x + w - 70, cy + 17, 28, 13, actLbl,
               isPresent ? theme.panelAlt() : theme.accent(),
               isPresent ? (actHov ? theme.danger() : theme.border()) : theme.accent(),
               isPresent ? (actHov ? theme.danger() : theme.text()) : UiHelper.contrastTextOn(theme.accent()),
               actHov, !canOperate
            );
            if (actHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip(
                  isPresent ? "召回假人" : "派遣假人",
                  isPresent ? "/player " + prof.id + " kill" : "/player " + prof.id + " spawn ...",
                  isPresent ? "将该在场假人从世界中安全召回" : "立即在档案坐标派遣该假人（也可向左拖动到在场栏派遣）"
               );
            }

            boolean editHov = inBounds && UiHelper.hit((double)mx, (double)my, x + w - 39, cy + 17, 27, 13);
            UiHelper.drawButton(
               g, this.font, x + w - 39, cy + 17, 27, 13, "编辑",
               theme.panelAlt(), theme.border(), theme.text(), editHov, false
            );
            if (editHov) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("编辑档案配置", "", "修改该假人的名称、维度、坐标、朝向、模式与自动动作");
            }
         }

         // Draw crisp reorder insertion line when dragging a saved card up/down
         if (isReorderDrop) {
            int insertIdx = this.computeSavedInsertIndex(this.dragCurY, listY, cardH, list.size());
            int lineY = listY + (insertIdx - this.savedScroll) * cardH - 2;
            if (lineY >= listY - 2 && lineY <= y + h - 2) {
               g.fill(x + 6, lineY, x + w - 10, lineY + 2, theme.accent());
            }
         }
         g.disableScissor();
         UiHelper.drawScrollbar(g, x + w - 6, listY, listH, this.savedScroll, visible, list.size(), theme);
      }

      if (isRecallDrop) {
         g.fill(x + 2, y + h - 18, x + w - 2, y + h - 2, UiHelper.withAlpha(theme.danger(), 220));
         g.centeredText(this.font, "松开召回: " + UiHelper.truncate(this.font, this.dragDisplay, w - 52), x + w / 2, y + h - 14, UiHelper.contrastTextOn(theme.danger()));
      }
   }

   private int computeSavedInsertIndex(double curY, int listY, int cardH, int listSize) {
      int rel = (int)Math.round((curY - listY) / (double)cardH);
      return Math.max(0, Math.min(listSize, this.savedScroll + rel));
   }

   private void drawDetailColumn(
      GuiGraphicsExtractor g,
      int x,
      int y,
      int w,
      int h,
      List<OnlineFakePlayerInfo> onlineList,
      List<FakePlayerProfile> savedList,
      int mx,
      int my,
      ThemeManager.Theme theme,
      ClientConfig cfg,
      boolean serverOk,
      boolean canOperate
   ) {
      UiHelper.drawPanel(g, x, y, w, h, theme.panel(), theme.border());
      g.text(this.font, "控制面板", x + 8, y + 6, theme.text(), false);

      OnlineFakePlayerInfo selOnline = this.findOnline(onlineList, this.selectedId);
      FakePlayerProfile selSaved = this.findSaved(savedList, this.selectedId);
      int topH = 118;
      boolean show3d = cfg.module3dPreview;
      int prevW = show3d ? 86 : 0;
      boolean allowHover = !this.hasAnyContextMenu() && !this.draggingCard;

      if (selOnline == null && selSaved == null) {
         g.centeredText(this.font, "请选择左侧假人或点击“+ 新增假人”", x + w / 2, y + 62, theme.muted());
      } else {
         String id = selOnline != null ? selOnline.id : selSaved.id;
         String display = selOnline != null ? selOnline.getDisplayResolved() : selSaved.getDisplayResolved();
         UUID uuid = UiHelper.parseUuidOrNull(selOnline != null ? selOnline.uuid : selSaved.uuid);
         String dim = selOnline != null ? selOnline.dimension : selSaved.dimension;
         String gm = selOnline != null ? selOnline.gameMode : selSaved.gameMode;
         boolean isOp = selOnline != null ? selOnline.op : selSaved.op;

         if (show3d) {
            this.previewBoxX = x + 8;
            this.previewBoxY = y + 18;
            this.previewBoxW = prevW;
            this.previewBoxH = topH;
            UiHelper.drawPanel(g, this.previewBoxX, this.previewBoxY, this.previewBoxW, this.previewBoxH, theme.bg(), this.draggingPreview ? theme.accent() : theme.border());
            // Sleek tactical corner brackets + hologram stage floor inside 3D preview box
            int cornerCol = UiHelper.withAlpha(theme.accent(), 140);
            g.fill(this.previewBoxX + 3, this.previewBoxY + 3, this.previewBoxX + 10, this.previewBoxY + 4, cornerCol);
            g.fill(this.previewBoxX + 3, this.previewBoxY + 3, this.previewBoxX + 4, this.previewBoxY + 10, cornerCol);
            g.fill(this.previewBoxX + this.previewBoxW - 10, this.previewBoxY + 3, this.previewBoxX + this.previewBoxW - 3, this.previewBoxY + 4, cornerCol);
            g.fill(this.previewBoxX + this.previewBoxW - 4, this.previewBoxY + 3, this.previewBoxX + this.previewBoxW - 3, this.previewBoxY + 10, cornerCol);
            g.fill(this.previewBoxX + 10, this.previewBoxY + topH - 16, this.previewBoxX + this.previewBoxW - 10, this.previewBoxY + topH - 15, UiHelper.withAlpha(theme.accent(), 70));
            this.hasActivePreviewTarget = true;
            this.activePreviewUuid = uuid;
            this.activePreviewId = id;
            g.centeredText(this.font, UiHelper.truncate(this.font, display, prevW - 6), this.previewBoxX + prevW / 2, this.previewBoxY + topH - 11, theme.muted());
         }

         int ix = show3d ? (x + prevW + 14) : (x + 10);
         int iw = show3d ? (w - prevW - 22) : (w - 20);

         if (!show3d) {
            UiHelper.drawPlayerHead(g, uuid, id, ix, y + 19, 14);
            g.text(this.font, UiHelper.truncate(this.font, display + "  (" + id + ")", iw - 20), ix + 18, y + 22, theme.text(), false);
         } else {
            g.text(this.font, UiHelper.truncate(this.font, display + "  " + id, iw), ix, y + 20, theme.text(), false);
         }

         String dimName = FakePlayerProfile.formatDimensionName(dim);
         UiHelper.drawPill(g, this.font, ix, y + 34, dimName, theme.panelAlt(), theme.text());
         int pillX = ix + this.font.width(dimName) + 14;
         String gmName = FakePlayerProfile.formatGameModeName(gm);
         UiHelper.drawPill(g, this.font, pillX, y + 34, gmName, theme.panelAlt(), theme.text());
         pillX += this.font.width(gmName) + 14;
         if (isOp) {
            UiHelper.drawPill(g, this.font, pillX, y + 34, "OP", UiHelper.blend(theme.panelAlt(), theme.gold(), 0.22F), theme.gold());
            pillX += 26;
         }
         UiHelper.drawPill(
            g, this.font, pillX, y + 34,
            selOnline != null ? "在场" : "休眠",
            selOnline != null ? theme.accent() : theme.panelAlt(),
            selOnline != null ? UiHelper.contrastTextOn(theme.accent()) : theme.muted()
         );

         String coords = selOnline != null ? selOnline.formatCoords() : selSaved.formatCoords();
         String facing = selOnline != null ? selOnline.formatFacing() : selSaved.formatFacing();
         g.text(this.font, "坐标: " + UiHelper.truncate(this.font, coords, iw - 30), ix, y + 52, theme.text(), false);
         g.text(this.font, "朝向: " + UiHelper.truncate(this.font, facing, iw - 30), ix, y + 64, theme.muted(), false);

         if (selOnline != null) {
            float maxHp = Math.max(1.0F, selOnline.maxHealth);
            int halfBar = Math.max(40, (iw - 10) / 2);
            g.text(this.font, String.format(Locale.ROOT, "生命 %.0f/%.0f", selOnline.health, maxHp), ix, y + 75, theme.text(), false);
            UiHelper.drawProgressBar(g, ix, y + 85, halfBar, 4, selOnline.health / maxHp, theme.accent(), theme);
            g.text(this.font, "饱食 " + selOnline.food + "/20", ix + halfBar + 10, y + 75, theme.text(), false);
            UiHelper.drawProgressBar(g, ix + halfBar + 10, y + 85, halfBar, 4, selOnline.food / 20.0F, theme.gold(), theme);
            g.text(this.font, "动作: " + UiHelper.truncate(this.font, selOnline.activeAction, iw - 30), ix, y + 91, theme.text(), false);
         } else {
            g.text(this.font, "备注: " + UiHelper.truncate(this.font, selSaved.note != null && !selSaved.note.isBlank() ? selSaved.note : "无", iw - 30), ix, y + 78, theme.muted(), false);
         }

         // Action Row (streamlined, zero redundancy with card/drag/context controls): [编辑] [背包] [前往] ([删除])
         int abY = y + 105;
         int count = selSaved != null ? 4 : 3;
         int gap = 4;
         int bw = (iw - gap * (count - 1)) / count;

         // 0: 编辑
         boolean hov0 = allowHover && UiHelper.hit((double)mx, (double)my, ix, abY, bw, 18);
         UiHelper.drawButton(
            g, this.font, ix, abY, bw, 18, "编辑",
            theme.panelAlt(), theme.border(), theme.text(), hov0, !serverOk
         );
         if (hov0) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("编辑假人配置", "", "打开档案编辑弹窗，修改名称、维度、坐标、朝向、OP 与自动动作");
         }

         // 1: 背包 (works for BOTH 在场 and 休眠!)
         boolean invDisabled = !cfg.moduleFakeInventory || (selOnline == null && !serverOk);
         boolean hov1 = allowHover && UiHelper.hit((double)mx, (double)my, ix + (bw + gap), abY, bw, 18);
         UiHelper.drawButton(
            g, this.font, ix + (bw + gap), abY, bw, 18, "背包",
            theme.panelAlt(), hov1 && !invDisabled ? theme.accent() : theme.border(), theme.text(), hov1, invDisabled
         );
         if (hov1) {
            String desc = !cfg.moduleFakeInventory
               ? "假人背包模块已在设置中关闭"
               : (selOnline != null
                  ? "查看并管理该在场假人的装备、背包与末影箱"
                  : "直接编辑该休眠假人的离线装备、背包与末影箱（关闭自动保存）");
            this.pendingTooltip = UiHelper.buildCommandTooltip(selOnline != null ? "查看假人背包" : "编辑休眠假人背包", "", desc);
         }

         // 2: 前往 (传送到假人身边 / 传送到档案坐标)
         boolean tpDisabled = !canOperate || (selOnline == null && !serverOk);
         boolean hov2 = allowHover && UiHelper.hit((double)mx, (double)my, ix + (bw + gap) * 2, abY, bw, 18);
         UiHelper.drawButton(
            g, this.font, ix + (bw + gap) * 2, abY, bw, 18, "前往",
            theme.accent(), theme.accent(), UiHelper.contrastTextOn(theme.accent()), hov2, tpDisabled
         );
         if (hov2) {
            if (selOnline != null) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("传送到假人身边", "/tp @s " + id, "将你立即传送到该在场假人的当前位置（支持跨维度）");
            } else {
               this.pendingTooltip = UiHelper.buildCommandTooltip("传送到档案位置", "/execute in " + dim + " run tp @s ...", "假人当前休眠，将你直接传送到该档案记录的维度与坐标");
            }
         }

         // 3: 删除
         if (selSaved != null) {
            boolean hov3 = allowHover && UiHelper.hit((double)mx, (double)my, ix + (bw + gap) * 3, abY, bw, 18);
            UiHelper.drawButton(
               g, this.font, ix + (bw + gap) * 3, abY, bw, 18, "删除",
               theme.panelAlt(), hov3 && serverOk ? theme.danger() : theme.border(), hov3 && serverOk ? theme.danger() : theme.text(), hov3, !serverOk
            );
            if (hov3) {
               this.pendingTooltip = UiHelper.buildCommandTooltip("删除假人档案", "", "从全服共享档案库中移除该假人（弹窗可勾选是否同时召回）");
            }
         }
      }

      // Quick Actions section (auto-adapts columns when narrow + smooth vertical scroll!)
      int nextY = y + 144;
      if (cfg.moduleQuickActions) {
         String qaHeader = w >= 240 ? "快捷指令（滚轮向下滚动 · 右键编辑/删除）" : "快捷指令（滚轮滚动）";
         g.text(this.font, qaHeader, x + 8, nextY, theme.muted(), false);
         boolean headerAddHov = allowHover && UiHelper.hit((double)mx, (double)my, x + w - 56, nextY - 2, 48, 12);
         UiHelper.drawButton(
            g, this.font, x + w - 56, nextY - 2, 48, 12, "+ 添加",
            theme.panelAlt(), headerAddHov ? theme.accent() : theme.border(), theme.text(), headerAddHov, false
         );
         if (headerAddHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("添加快捷指令", "", "点击自由添加新的中文快捷指令按钮（数量无上限）");
         }

         List<QuickActionEntry> actions = ClientStateCache.getQuickActions();
         int cols = this.computeQuickActionCols(w);
         int visibleRows = this.computeQuickActionVisibleRows(y, h, cfg);
         int totalItems = actions.size() + 1; // +1 for trailing "+ 添加指令" tile
         int totalRows = (totalItems + cols - 1) / cols;
         this.quickScrollRow = Math.max(0, Math.min(this.quickScrollRow, Math.max(0, totalRows - visibleRows)));

         int gridW = totalRows > visibleRows ? (w - 24) : (w - 16);
         int cellW = (gridW - (cols - 1) * 4) / cols;
         int cellH = 19;
         int qaGridTop = nextY + 12;
         int qaGridH = visibleRows * (cellH + 3) - 3;
         String execName = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getGameProfile().name() : "@s";
         double lx = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getX() : 0.0;
         double ly = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getEyeY() : 64.0;
         double lz = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getZ() : 0.0;
         String targetName = selOnline != null ? selOnline.id : (selSaved != null ? selSaved.id : "<假人名>");

         int startIdx = this.quickScrollRow * cols;
         int endIdx = Math.min(totalItems, startIdx + visibleRows * cols);
         for (int idx = startIdx; idx < endIdx; idx++) {
            int rel = idx - startIdx;
            int c = rel % cols;
            int r = rel / cols;
            int bx = x + 8 + c * (cellW + 4);
            int by = qaGridTop + r * (cellH + 3);
            boolean hov = allowHover && UiHelper.hit((double)mx, (double)my, bx, by, cellW, cellH);

            if (idx < actions.size()) {
               QuickActionEntry qa = actions.get(idx);
               boolean disabled = selOnline == null || !canOperate;
               boolean hasAccentTag = qa.color != null && !qa.color.isBlank()
                  && !"#FFFFFF".equalsIgnoreCase(qa.color) && !"#E8EDF5".equalsIgnoreCase(qa.color)
                  && !"#E0E0E0".equalsIgnoreCase(qa.color) && !"#C0C0C0".equalsIgnoreCase(qa.color);
               int tagCol = ThemeManager.parseColorHex(qa.color, theme.accent());
               UiHelper.drawTaggedButton(g, this.font, bx, by, cellW, cellH, qa.getChineseLabel(), tagCol, hasAccentTag, hov, disabled);
               if (hov) {
                  this.pendingTooltip = UiHelper.buildQuickActionTooltip(qa, targetName, execName, lx, ly, lz, !disabled);
               }
            } else {
               UiHelper.drawButton(g, this.font, bx, by, cellW, cellH, "+ 添加指令", theme.panelAlt(), hov ? theme.accent() : theme.border(), theme.text(), hov, false);
               if (hov) {
                  this.pendingTooltip = UiHelper.buildCommandTooltip("添加快捷指令", "支持全部预设与自定义命令", "点击新增一条个人快捷指令按钮；右键任意按钮可编辑或删除");
               }
            }
         }
         if (totalRows > visibleRows) {
            UiHelper.drawScrollbar(g, x + w - 10, qaGridTop, qaGridH, this.quickScrollRow, visibleRows, totalRows, theme);
         }
         nextY = qaGridTop + qaGridH + 6;
      }

      // Audit Log section
      if (cfg.moduleAuditLog) {
         int audH = Math.min(64, Math.max(30, y + h - nextY - 6));
         int audY = y + h - audH - 4;
         UiHelper.drawPanel(g, x + 8, audY, w - 16, audH, theme.bg(), theme.border());
         g.text(this.font, "最近操作", x + 13, audY + 4, theme.muted(), false);
         List<AuditEntry> audits = ClientStateCache.getRecentAudit();
         int maxLines = Math.max(1, (audH - 16) / 11);
         int line = 0;
         for (int i = audits.size() - 1; i >= Math.max(0, audits.size() - maxLines); i--) {
            AuditEntry ae = audits.get(i);
            String txt = SHORT_TIME.format(Instant.ofEpochSecond(ae.at)) + "  " + ae.byName + " · " + ae.target + " · " + ae.detail;
            g.text(this.font, UiHelper.truncate(this.font, txt, w - 28), x + 13, audY + 15 + line * 11, theme.text(), false);
            line++;
         }
      }
   }

   private int computeQuickActionCols(int panelW) {
      if (panelW >= 285) {
         return 4;
      }
      if (panelW >= 205) {
         return 3;
      }
      return 2;
   }

   private int computeQuickActionVisibleRows(int panelY, int panelH, ClientConfig cfg) {
      int qaGridTop = panelY + 144 + 12;
      int bottomLimit = cfg.moduleAuditLog ? (panelY + panelH - 54) : (panelY + panelH - 8);
      int availH = Math.max(44, bottomLimit - qaGridTop);
      return Math.max(2, Math.min(6, (availH + 3) / 22));
   }

   private void drawQuickActionContextMenu(GuiGraphicsExtractor g, int mx, int my, ThemeManager.Theme theme) {
      int mw = 112;
      int mh = 68;
      int x = Math.max(6, Math.min(this.qaContextX, this.canvasW - mw - 6));
      int y = Math.max(6, Math.min(this.qaContextY, this.canvasH - mh - 6));
      UiHelper.drawWindow(g, x, y, mw, mh, theme, theme.accent());
      String[] items = new String[]{"编辑此快捷指令", "恢复默认栏位", "从快捷栏移除"};
      for (int i = 0; i < items.length; i++) {
         int iy = y + 4 + i * 20;
         boolean hov = UiHelper.hit((double)mx, (double)my, x + 4, iy, mw - 8, 18);
         int txtColor = i == 2 && hov ? theme.danger() : theme.text();
         UiHelper.drawButton(g, this.font, x + 4, iy, mw - 8, 18, items[i], hov ? theme.panelAlt() : theme.bg(), theme.border(), txtColor, hov, false);
      }
   }

   private void drawSavedProfileContextMenu(GuiGraphicsExtractor g, int mx, int my, ThemeManager.Theme theme) {
      FakePlayerProfile prof = this.savedContextProfile;
      if (prof == null) {
         return;
      }
      boolean isPresent = this.findOnline(ClientStateCache.getOnlineFakePlayers(), prof.id) != null;
      boolean canOperate = ClientStateCache.canOperateFakePlayers();
      boolean serverOk = ClientStateCache.isServerComponentPresent();
      boolean invOk = ClientConfig.get().moduleFakeInventory && (isPresent || serverOk);

      String[] labels = new String[]{
         isPresent ? "按档案归位 (档案→假人)" : "派遣该假人",
         "召回该假人",
         isPresent ? "查看假人背包" : "编辑离线背包",
         isPresent ? "传送到假人身边" : "传送到档案位置",
         "传送假人到我身边",
         "编辑档案配置",
         "删除该档案"
      };
      boolean[] enabled = new boolean[]{
         canOperate,
         isPresent && canOperate,
         invOk,
         canOperate && (isPresent || serverOk),
         isPresent && canOperate,
         serverOk,
         serverOk
      };
      boolean[] dangerRow = new boolean[]{false, true, false, false, false, false, true};

      int mw = 148;
      int mh = 8 + labels.length * 20;
      int x = Math.max(6, Math.min(this.savedContextX, this.canvasW - mw - 6));
      int y = Math.max(6, Math.min(this.savedContextY, this.canvasH - mh - 6));
      UiHelper.drawWindow(g, x, y, mw, mh, theme, theme.accent());

      for (int i = 0; i < labels.length; i++) {
         int iy = y + 4 + i * 20;
         boolean hov = UiHelper.hit((double)mx, (double)my, x + 4, iy, mw - 8, 18);
         int txtColor = (dangerRow[i] && enabled[i] && hov) ? theme.danger() : theme.text();
         UiHelper.drawButton(g, this.font, x + 4, iy, mw - 8, 18, labels[i], hov ? theme.panelAlt() : theme.bg(), theme.border(), txtColor, hov, !enabled[i]);
      }
   }

   private void drawOnlineProfileContextMenu(GuiGraphicsExtractor g, int mx, int my, ThemeManager.Theme theme) {
      OnlineFakePlayerInfo info = this.onlineContextInfo;
      if (info == null) {
         return;
      }
      FakePlayerProfile savedProf = ClientStateCache.findProfileById(info.id);
      boolean canOperate = ClientStateCache.canOperateFakePlayers();
      boolean serverOk = ClientStateCache.isServerComponentPresent();
      boolean invOk = ClientConfig.get().moduleFakeInventory;

      String[] labels = new String[]{
         "查看假人背包",
         "传送到假人身边",
         "传送假人到我身边",
         "中止当前动作",
         "按档案归位 (档案→假人)",
         savedProf != null ? "以当前位置覆盖档案" : "存入新档案",
         "编辑档案配置",
         "召回该假人"
      };
      boolean[] enabled = new boolean[]{
         invOk,
         canOperate,
         canOperate,
         canOperate,
         savedProf != null && canOperate,
         serverOk,
         serverOk,
         canOperate
      };

      int mw = 148;
      int mh = 8 + labels.length * 20;
      int x = Math.max(6, Math.min(this.onlineContextX, this.canvasW - mw - 6));
      int y = Math.max(6, Math.min(this.onlineContextY, this.canvasH - mh - 6));
      UiHelper.drawWindow(g, x, y, mw, mh, theme, theme.accent());

      for (int i = 0; i < labels.length; i++) {
         int iy = y + 4 + i * 20;
         boolean hov = UiHelper.hit((double)mx, (double)my, x + 4, iy, mw - 8, 18);
         int txtColor = (i == 7 && enabled[i] && hov) ? theme.danger() : theme.text();
         UiHelper.drawButton(g, this.font, x + 4, iy, mw - 8, 18, labels[i], hov ? theme.panelAlt() : theme.bg(), theme.border(), txtColor, hov, !enabled[i]);
      }
   }

   private LivingEntity resolvePreviewEntity(UUID uuid, String id) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         return null;
      }
      if (uuid != null) {
         Player loaded = level.getPlayerByUUID(uuid);
         if (loaded != null) {
            return loaded;
         }
      }
      String key = (uuid != null ? uuid.toString() : "") + "|" + id;
      if (!key.equals(this.previewEntityKey) || this.previewEntity == null) {
         this.previewEntityKey = key;
         UUID effectiveUuid = uuid != null ? uuid : FakePlayerProfile.offlineUuidForName(id);
         PreviewFakePlayer synthetic = new PreviewFakePlayer(level, new GameProfile(effectiveUuid, id != null && !id.isBlank() ? id : "Steve"), uuid, id);
         synthetic.setId(-100000 - Math.abs(key.hashCode() % 50000));
         this.previewEntity = synthetic;
      }
      return this.previewEntity;
   }

   private static final class PreviewFakePlayer extends RemotePlayer {
      private final UUID targetUuid;
      private final String targetName;

      PreviewFakePlayer(ClientLevel level, GameProfile profile, UUID targetUuid, String targetName) {
         super(level, profile);
         this.targetUuid = targetUuid;
         this.targetName = targetName;
      }

      @Override
      public PlayerSkin getSkin() {
         return FakeSkinCache.resolveSkin(this.targetUuid, this.targetName);
      }
   }

   private void ensureValidSelection(List<OnlineFakePlayerInfo> online, List<FakePlayerProfile> saved) {
      if (this.selectedId != null) {
         if (this.selectedIsOnline && this.findOnline(online, this.selectedId) != null) {
            return;
         }
         if (!this.selectedIsOnline && this.findSaved(saved, this.selectedId) != null) {
            return;
         }
         if (this.findOnline(online, this.selectedId) != null) {
            this.selectedIsOnline = true;
            return;
         }
         if (this.findSaved(saved, this.selectedId) != null) {
            this.selectedIsOnline = false;
            return;
         }
      }
      if (!online.isEmpty()) {
         this.selectedId = online.get(0).id;
         this.selectedIsOnline = true;
      } else if (!saved.isEmpty()) {
         this.selectedId = saved.get(0).id;
         this.selectedIsOnline = false;
      } else {
         this.selectedId = null;
      }
   }

   private OnlineFakePlayerInfo findOnline(List<OnlineFakePlayerInfo> list, String id) {
      if (id == null) {
         return null;
      }
      for (OnlineFakePlayerInfo o : list) {
         if (id.equalsIgnoreCase(o.id)) {
            return o;
         }
      }
      return null;
   }

   private FakePlayerProfile findSaved(List<FakePlayerProfile> list, String id) {
      if (id == null) {
         return null;
      }
      for (FakePlayerProfile p : list) {
         if (id.equalsIgnoreCase(p.id)) {
            return p;
         }
      }
      return null;
   }

   @Override
   protected boolean onScaledMouseScrolled(double mx, double my, double sx, double sy) {
      int c1W = this.col1W();
      int c2W = this.col2W();
      int col1X = 8;
      int col2X = col1X + c1W + 8;
      int col3X = col2X + c2W + 8;
      int delta = -((int)Math.signum(sy));
      if (mx >= (double)col1X && mx < (double)(col1X + c1W)) {
         this.onlineScroll = Math.max(0, this.onlineScroll + delta);
         return true;
      } else if (mx >= (double)col2X && mx < (double)(col2X + c2W)) {
         this.savedScroll = Math.max(0, this.savedScroll + delta);
         return true;
      } else if (ClientConfig.get().moduleControlPanel && ClientConfig.get().moduleQuickActions && mx >= (double)col3X && my >= 210.0) {
         this.quickScrollRow = Math.max(0, this.quickScrollRow + delta);
         return true;
      }
      return false;
   }

   @Override
   protected boolean onScaledMouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.draggingPreview) {
         this.previewYaw = (this.previewYaw - (float)dx * 1.45F) % 360.0F;
         this.previewPitch = Math.max(-25.0F, Math.min(25.0F, this.previewPitch + (float)dy * 0.45F));
         return true;
      }
      if (this.dragSource != null && this.dragId != null) {
         this.dragCurX = event.x();
         this.dragCurY = event.y();
         if (!this.draggingCard) {
            double distSq = Math.pow(this.dragCurX - this.dragStartX, 2.0) + Math.pow(this.dragCurY - this.dragStartY, 2.0);
            if (distSq >= 25.0) {
               this.draggingCard = true;
            }
         }
         return this.draggingCard;
      }
      return false;
   }

   @Override
   protected boolean onScaledMouseReleased(MouseButtonEvent event) {
      if (this.draggingPreview) {
         this.draggingPreview = false;
         return true;
      }
      if (this.dragSource != null) {
         boolean wasDragging = this.draggingCard;
         String src = this.dragSource;
         String id = this.dragId;
         double mx = event.x();
         double my = event.y();
         this.clearDragState();

         if (wasDragging && id != null) {
            int bodyY = 72;
            int footerH = 26;
            int bodyH = this.canvasH - bodyY - footerH - 4;
            int c1W = this.col1W();
            int c2W = this.col2W();
            int col1X = 8;
            int col2X = col1X + c1W + 8;
            boolean canOperate = ClientStateCache.canOperateFakePlayers();
            boolean serverOk = ClientStateCache.isServerComponentPresent();

            if ("saved".equals(src) && UiHelper.hit(mx, my, col1X, bodyY, c1W, bodyH)) {
               // Saved -> Online: Summon!
               if (canOperate) {
                  ClientStateCache.sendPlayerAction("summon", id, "");
               }
               return true;
            }
            if ("online".equals(src) && UiHelper.hit(mx, my, col2X, bodyY, c2W, bodyH)) {
               // Online -> Saved: Recall!
               if (canOperate) {
                  ClientStateCache.sendPlayerAction("kill", id, "");
               }
               return true;
            }
            if ("saved".equals(src) && serverOk && UiHelper.hit(mx, my, col2X, bodyY, c2W, bodyH)) {
               // Saved -> Saved: Reorder!
               List<FakePlayerProfile> savedList = this.filteredSaved();
               int listY = bodyY + 20;
               int insertIdx = this.computeSavedInsertIndex(my, listY, 38, savedList.size());
               int curIdx = -1;
               for (int i = 0; i < savedList.size(); i++) {
                  if (savedList.get(i).id.equalsIgnoreCase(id)) {
                     curIdx = i;
                     break;
                  }
               }
               if (curIdx >= 0 && insertIdx != curIdx && insertIdx != curIdx + 1) {
                  List<String> fullOrder = new ArrayList<>();
                  for (FakePlayerProfile p : ClientStateCache.getProfiles()) {
                     fullOrder.add(p.id);
                  }
                  String targetAnchor = insertIdx < savedList.size() ? savedList.get(insertIdx).id : null;
                  fullOrder.removeIf(s -> s.equalsIgnoreCase(id));
                  if (targetAnchor == null) {
                     fullOrder.add(id);
                  } else {
                     int anchorPos = -1;
                     for (int i = 0; i < fullOrder.size(); i++) {
                        if (fullOrder.get(i).equalsIgnoreCase(targetAnchor)) {
                           anchorPos = i;
                           break;
                        }
                     }
                     if (anchorPos >= 0) {
                        fullOrder.add(anchorPos, id);
                     } else {
                        fullOrder.add(id);
                     }
                  }
                  this.sortIndex = 0; // Switch to default order so custom drag order is visible immediately
                  ClientConfig.get().sortOrder = SORT_KEYS[0];
                  ClientConfig.save();
                  ClientStateCache.sendPlayerAction("reorder_profiles", "", FpmGson.COMPACT.toJson(fullOrder));
               }
               return true;
            }
         }
         return wasDragging;
      }
      return false;
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      int button = event.button();

      // 1. Handle open Quick-Action context menu
      if (this.qaContextMenuIndex >= 0) {
         int mw = 112;
         int mh = 68;
         int cmx = Math.max(6, Math.min(this.qaContextX, this.canvasW - mw - 6));
         int cmy = Math.max(6, Math.min(this.qaContextY, this.canvasH - mh - 6));
         if (UiHelper.hit(mx, my, cmx, cmy, mw, mh)) {
            List<QuickActionEntry> cur = ClientStateCache.getQuickActions();
            if (UiHelper.hit(mx, my, cmx + 4, cmy + 4, mw - 8, 18) && this.qaContextMenuIndex < cur.size()) {
               int idx = this.qaContextMenuIndex;
               this.closeAllContextMenus();
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new QuickActionEditScreen(this, idx, cur.get(idx)));
               }
               return true;
            }
            if (UiHelper.hit(mx, my, cmx + 4, cmy + 24, mw - 8, 18)) {
               this.closeAllContextMenus();
               ClientStateCache.saveQuickActions(QuickActionEntry.createDefaults());
               return true;
            }
            if (UiHelper.hit(mx, my, cmx + 4, cmy + 44, mw - 8, 18) && this.qaContextMenuIndex < cur.size()) {
               List<QuickActionEntry> copy = new ArrayList<>();
               for (int i = 0; i < cur.size(); i++) {
                  if (i != this.qaContextMenuIndex) {
                     copy.add(cur.get(i).copy());
                  }
               }
               this.closeAllContextMenus();
               ClientStateCache.saveQuickActions(copy);
               return true;
            }
         }
         this.closeAllContextMenus();
         return true;
      }

      // 2. Handle open Saved-Profile right-click context menu
      if (this.savedContextProfile != null) {
         FakePlayerProfile prof = this.savedContextProfile;
         boolean isPresent = this.findOnline(ClientStateCache.getOnlineFakePlayers(), prof.id) != null;
         boolean canOperate = ClientStateCache.canOperateFakePlayers();
         boolean serverOk = ClientStateCache.isServerComponentPresent();
         ClientConfig cfg = ClientConfig.get();

         int mw = 148;
         int mh = 8 + 7 * 20;
         int cmx = Math.max(6, Math.min(this.savedContextX, this.canvasW - mw - 6));
         int cmy = Math.max(6, Math.min(this.savedContextY, this.canvasH - mh - 6));
         if (UiHelper.hit(mx, my, cmx, cmy, mw, mh)) {
            int row = (int)((my - (cmy + 4)) / 20);
            this.closeAllContextMenus();
            switch (row) {
               case 0 -> {
                  if (canOperate) {
                     ClientStateCache.sendPlayerAction("summon", prof.id, "");
                  }
               }
               case 1 -> {
                  if (isPresent && canOperate) {
                     ClientStateCache.sendPlayerAction("kill", prof.id, "");
                  }
               }
               case 2 -> {
                  if (cfg.moduleFakeInventory && (isPresent || serverOk)) {
                     boolean forceFpm = !cfg.mainButtonFollowsIntercept || cfg.interceptFakeInventory;
                     ClientStateCache.sendPlayerAction("open_inventory", prof.id, forceFpm ? "force_fpm" : "");
                  }
               }
               case 3 -> {
                  if (canOperate && (isPresent || serverOk)) {
                     ClientStateCache.sendPlayerAction("tp_to_fake", prof.id, "");
                  }
               }
               case 4 -> {
                  if (isPresent && canOperate) {
                     ClientStateCache.sendPlayerAction("tp_here", prof.id, "");
                  }
               }
               case 5 -> {
                  if (serverOk && this.minecraft != null) {
                     this.minecraft.gui.setScreen(new EditProfileModalScreen(this, prof, false));
                  }
               }
               case 6 -> {
                  if (serverOk && this.minecraft != null) {
                     this.minecraft.gui.setScreen(new DeleteConfirmScreen(this, prof));
                  }
               }
            }
            return true;
         }
         this.closeAllContextMenus();
         return true;
      }

      // 3. Handle open Online fake-player right-click context menu
      if (this.onlineContextInfo != null) {
         OnlineFakePlayerInfo info = this.onlineContextInfo;
         FakePlayerProfile savedProf = ClientStateCache.findProfileById(info.id);
         boolean canOperate = ClientStateCache.canOperateFakePlayers();
         boolean serverOk = ClientStateCache.isServerComponentPresent();
         ClientConfig cfg = ClientConfig.get();

         int mw = 148;
         int mh = 8 + 8 * 20;
         int cmx = Math.max(6, Math.min(this.onlineContextX, this.canvasW - mw - 6));
         int cmy = Math.max(6, Math.min(this.onlineContextY, this.canvasH - mh - 6));
         if (UiHelper.hit(mx, my, cmx, cmy, mw, mh)) {
            int row = (int)((my - (cmy + 4)) / 20);
            this.closeAllContextMenus();
            switch (row) {
               case 0 -> {
                  if (cfg.moduleFakeInventory) {
                     boolean forceFpm = !cfg.mainButtonFollowsIntercept || cfg.interceptFakeInventory;
                     ClientStateCache.sendPlayerAction("open_inventory", info.id, forceFpm ? "force_fpm" : "");
                  }
               }
               case 1 -> {
                  if (canOperate) {
                     ClientStateCache.sendPlayerAction("tp_to_fake", info.id, "");
                  }
               }
               case 2 -> {
                  if (canOperate) {
                     ClientStateCache.sendPlayerAction("tp_here", info.id, "");
                  }
               }
               case 3 -> {
                  if (canOperate) {
                     ClientStateCache.sendPlayerAction("stop", info.id, "");
                  }
               }
               case 4 -> {
                  if (savedProf != null && canOperate) {
                     ClientStateCache.sendPlayerAction("summon", savedProf.id, "");
                  }
               }
               case 5 -> {
                  if (serverOk) {
                     this.openSaveFromOnline(info);
                  }
               }
               case 6 -> {
                  if (serverOk && this.minecraft != null) {
                     FakePlayerProfile editTarget = savedProf != null ? savedProf : this.profileFromOnline(info);
                     this.minecraft.gui.setScreen(new EditProfileModalScreen(this, editTarget, savedProf == null));
                  }
               }
               case 7 -> {
                  if (canOperate) {
                     ClientStateCache.sendPlayerAction("kill", info.id, "");
                  }
               }
            }
            return true;
         }
         this.closeAllContextMenus();
         return true;
      }

      ClientConfig cfg = ClientConfig.get();
      boolean serverOk = ClientStateCache.isServerComponentPresent();
      boolean canOperate = ClientStateCache.canOperateFakePlayers();
      boolean showControlPanel = cfg.moduleControlPanel;

      // 1-click Minimalist / Expand mode toggle
      int modeBtnW = 54;
      int modeBtnX = this.canvasW - modeBtnW - 8;
      if (button == 0 && UiHelper.hit(mx, my, modeBtnX, 4, modeBtnW, 16)) {
         cfg.moduleControlPanel = !cfg.moduleControlPanel;
         ClientConfig.save();
         this.rebuildWidgets();
         return true;
      }

      int btnY = 27;
      if (serverOk && UiHelper.hit(mx, my, this.canvasW - 158, btnY, 64, 18)) {
         if (this.minecraft != null) {
            this.minecraft.gui.setScreen(new EditProfileModalScreen(this, null, true));
         }
         return true;
      }
      if (UiHelper.hit(mx, my, this.canvasW - 90, btnY, 40, 18)) {
         if (this.minecraft != null) {
            this.minecraft.gui.setScreen(new SettingsScreen(this));
         }
         return true;
      }
      if (UiHelper.hit(mx, my, this.canvasW - 46, btnY, 36, 18)) {
         ClientStateCache.sendPlayerAction("refresh", "", "");
         return true;
      }

      // Dimension filters & sort button
      int dimY = 50;
      Map<String, Integer> dimCounts = this.countByDimension();
      int dx = 38;
      int sortW = showControlPanel ? 74 : 64;
      int maxDimRight = this.canvasW - sortW - 16;
      for (String d : this.visibleDimensionFilters()) {
         String label = "all".equals(d) ? "全部" : FakePlayerProfile.formatDimensionName(d) + " " + dimCounts.getOrDefault(d, 0);
         int dw = this.font.width(label) + 12;
         if (dx + dw > maxDimRight) {
            break;
         }
         if (UiHelper.hit(mx, my, dx, dimY, dw, 16)) {
            this.dimFilter = d;
            this.onlineScroll = 0;
            this.savedScroll = 0;
            return true;
         }
         dx += dw + 4;
      }
      if (UiHelper.hit(mx, my, this.canvasW - sortW - 10, dimY, sortW, 16)) {
         this.sortIndex = (this.sortIndex + 1) % SORT_KEYS.length;
         ClientConfig.get().sortOrder = SORT_KEYS[this.sortIndex];
         ClientConfig.save();
         return true;
      }

      // Main 2-column / 3-column clicks
      int bodyY = 72;
      int footerH = 26;
      int bodyH = this.canvasH - bodyY - footerH - 4;
      int c1W = this.col1W();
      int c2W = this.col2W();
      int col1X = 8;
      int col2X = col1X + c1W + 8;
      List<OnlineFakePlayerInfo> onlineList = this.filteredOnline();
      List<FakePlayerProfile> savedList = this.filteredSaved();
      int listY = bodyY + 20;
      int cardH = 38;
      int visible = Math.max(1, (bodyH - 24) / cardH);

      if (my >= listY && my < bodyY + bodyH - 1) {
         // Present (online) list clicks + drag start
         for (int i = this.onlineScroll; i < Math.min(onlineList.size(), this.onlineScroll + visible + 1); i++) {
            OnlineFakePlayerInfo info = onlineList.get(i);
            int cy = listY + (i - this.onlineScroll) * cardH;
            if (UiHelper.hit(mx, my, col1X + 4, cy, c1W - 12, cardH - 4)) {
               this.selectedId = info.id;
               this.selectedIsOnline = true;
               if (button == 1) {
                  this.onlineContextInfo = info;
                  this.onlineContextX = (int)mx;
                  this.onlineContextY = (int)my;
                  return true;
               }
               if (button == 0) {
                  if (canOperate && UiHelper.hit(mx, my, col1X + c1W - 70, cy + 17, 28, 13)) {
                     ClientStateCache.sendPlayerAction("kill", info.id, "");
                     return true;
                  }
                  if (serverOk && UiHelper.hit(mx, my, col1X + c1W - 39, cy + 17, 27, 13)) {
                     this.openSaveFromOnline(info);
                     return true;
                  }
                  this.dragSource = "online";
                  this.dragId = info.id;
                  this.dragDisplay = info.getDisplayResolved();
                  this.dragUuid = UiHelper.parseUuidOrNull(info.uuid);
                  this.dragStartX = mx;
                  this.dragStartY = my;
                  this.dragCurX = mx;
                  this.dragCurY = my;
                  this.draggingCard = false;
               }
               return true;
            }
         }

         // Saved list clicks + drag start
         for (int i = this.savedScroll; i < Math.min(savedList.size(), this.savedScroll + visible + 1); i++) {
            FakePlayerProfile prof = savedList.get(i);
            int cy = listY + (i - this.savedScroll) * cardH;
            if (UiHelper.hit(mx, my, col2X + 4, cy, c2W - 12, cardH - 4)) {
               this.selectedId = prof.id;
               this.selectedIsOnline = false;
               if (button == 1) {
                  this.savedContextProfile = prof;
                  this.savedContextX = (int)mx;
                  this.savedContextY = (int)my;
                  return true;
               }
               if (button == 0) {
                  boolean isPresent = this.findOnline(onlineList, prof.id) != null;
                  if (canOperate && UiHelper.hit(mx, my, col2X + c2W - 70, cy + 17, 28, 13)) {
                     ClientStateCache.sendPlayerAction(isPresent ? "kill" : "summon", prof.id, "");
                     return true;
                  }
                  if (UiHelper.hit(mx, my, col2X + c2W - 39, cy + 17, 27, 13) && this.minecraft != null) {
                     this.minecraft.gui.setScreen(new EditProfileModalScreen(this, prof, false));
                     return true;
                  }
                  this.dragSource = "saved";
                  this.dragId = prof.id;
                  this.dragDisplay = prof.getDisplayResolved();
                  this.dragUuid = UiHelper.parseUuidOrNull(prof.uuid);
                  this.dragStartX = mx;
                  this.dragStartY = my;
                  this.dragCurX = mx;
                  this.dragCurY = my;
                  this.draggingCard = false;
               }
               return true;
            }
         }
      }

      // Control panel interactions
      if (showControlPanel) {
         int col3X = col2X + c2W + 8;
         int c3W = this.canvasW - c1W - c2W - 32;
         OnlineFakePlayerInfo selOnline = this.findOnline(onlineList, this.selectedId);
         FakePlayerProfile selSaved = this.findSaved(savedList, this.selectedId);

         // 3D Preview Box: Sneak / Walk / Run buttons + Drag rotation + Double-click reset
         if (cfg.module3dPreview && this.hasActivePreviewTarget) {
            int runX = this.previewBoxX + this.previewBoxW - 17;
            int walkX = runX - 16;
            int sneakX = walkX - 16;
            int animY = this.previewBoxY + this.previewBoxH - 26;
            if (button == 0 && UiHelper.hit(mx, my, sneakX, animY, 14, 12)) {
               this.previewAnimMode = (this.previewAnimMode == 3) ? 0 : 3;
               return true;
            }
            if (button == 0 && UiHelper.hit(mx, my, walkX, animY, 14, 12)) {
               this.previewAnimMode = (this.previewAnimMode == 1) ? 0 : 1;
               return true;
            }
            if (button == 0 && UiHelper.hit(mx, my, runX, animY, 14, 12)) {
               this.previewAnimMode = (this.previewAnimMode == 2) ? 0 : 2;
               return true;
            }
            if (button == 0 && UiHelper.hit(mx, my, this.previewBoxX, this.previewBoxY, this.previewBoxW, this.previewBoxH)) {
               if (doubled) {
                  this.previewYaw = 22.0F;
                  this.previewPitch = 0.0F;
               } else {
                  this.draggingPreview = true;
               }
               return true;
            }
         }

         int prevW = cfg.module3dPreview ? 86 : 0;
         int ix = cfg.module3dPreview ? (col3X + prevW + 14) : (col3X + 10);
         int iw = cfg.module3dPreview ? (c3W - prevW - 22) : (c3W - 20);
         int abY = bodyY + 105;

         if (selOnline != null || selSaved != null) {
            int count = selSaved != null ? 4 : 3;
            int gap = 4;
            int bw = (iw - gap * (count - 1)) / count;
            String targetId = selOnline != null ? selOnline.id : selSaved.id;
            if (serverOk && UiHelper.hit(mx, my, ix, abY, bw, 18)) {
               FakePlayerProfile editTarget = selSaved != null ? selSaved : this.profileFromOnline(selOnline);
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new EditProfileModalScreen(this, editTarget, selSaved == null));
               }
               return true;
            }
            if (cfg.moduleFakeInventory && (selOnline != null || serverOk) && UiHelper.hit(mx, my, ix + (bw + gap), abY, bw, 18)) {
               boolean forceFpm = !cfg.mainButtonFollowsIntercept || cfg.interceptFakeInventory;
               ClientStateCache.sendPlayerAction("open_inventory", targetId, forceFpm ? "force_fpm" : "");
               return true;
            }
            if (canOperate && (selOnline != null || serverOk) && UiHelper.hit(mx, my, ix + (bw + gap) * 2, abY, bw, 18)) {
               ClientStateCache.sendPlayerAction("tp_to_fake", targetId, "");
               return true;
            }
            if (serverOk && selSaved != null && UiHelper.hit(mx, my, ix + (bw + gap) * 3, abY, bw, 18)) {
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new DeleteConfirmScreen(this, selSaved));
               }
               return true;
            }
         }

         // Quick actions grid (auto-adapts columns + smooth vertical scroll!)
         if (cfg.moduleQuickActions) {
            int qaY = bodyY + 144;
            if (button == 0 && UiHelper.hit(mx, my, col3X + c3W - 56, qaY - 2, 48, 12)) {
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new QuickActionEditScreen(this, -1, null));
               }
               return true;
            }

            List<QuickActionEntry> actions = ClientStateCache.getQuickActions();
            int cols = this.computeQuickActionCols(c3W);
            int visibleRows = this.computeQuickActionVisibleRows(bodyY, bodyH, cfg);
            int totalItems = actions.size() + 1;
            int totalRows = (totalItems + cols - 1) / cols;
            int gridW = totalRows > visibleRows ? (c3W - 24) : (c3W - 16);
            int cellW = (gridW - (cols - 1) * 4) / cols;
            int cellH = 19;
            int startIdx = this.quickScrollRow * cols;
            int endIdx = Math.min(totalItems, startIdx + visibleRows * cols);

            for (int idx = startIdx; idx < endIdx; idx++) {
               int rel = idx - startIdx;
               int bx = col3X + 8 + rel % cols * (cellW + 4);
               int by = qaY + 12 + rel / cols * (cellH + 3);
               if (UiHelper.hit(mx, my, bx, by, cellW, cellH)) {
                  if (idx < actions.size()) {
                     if (button == 1) {
                        this.qaContextMenuIndex = idx;
                        this.qaContextX = (int)mx;
                        this.qaContextY = (int)my;
                        return true;
                     }
                     if (selOnline != null && canOperate) {
                        ClientStateCache.sendPlayerAction("quick_cmd", selOnline.id, FpmGson.COMPACT.toJson(actions.get(idx)));
                        return true;
                     }
                  } else if (button == 0 && this.minecraft != null) {
                     this.minecraft.gui.setScreen(new QuickActionEditScreen(this, -1, null));
                     return true;
                  }
               }
            }
         }
      }

      // Footer batch buttons
      boolean showBatch = cfg.moduleBatchBar && this.canvasW >= 320;
      if (showBatch) {
         int fy = this.canvasH - footerH;
         int bw = showControlPanel ? 62 : 54;
         int gap = 4;
         int xStop = this.canvasW - bw - 8;
         int xRecall = xStop - bw - gap;
         int xDeploy = xRecall - bw - gap;

         if (canOperate && serverOk && UiHelper.hit(mx, my, xDeploy, fy + 4, bw, 18)) {
            ClientStateCache.sendPlayerAction("summon_all", "", "");
            return true;
         }
         if (canOperate && UiHelper.hit(mx, my, xRecall, fy + 4, bw, 18)) {
            ClientStateCache.sendPlayerAction("kill_all", "", "");
            return true;
         }
         if (canOperate && UiHelper.hit(mx, my, xStop, fy + 4, bw, 18)) {
            ClientStateCache.sendPlayerAction("stop_all", "", "");
            return true;
         }
      }

      return false;
   }

   private void openSaveFromOnline(OnlineFakePlayerInfo info) {
      FakePlayerProfile draft = this.profileFromOnline(info);
      FakePlayerProfile existing = ClientStateCache.findProfileById(info.id);
      if (existing != null && this.minecraft != null) {
         this.minecraft.gui.setScreen(new OverwriteConfirmScreen(this, draft, existing));
      } else {
         ClientStateCache.saveProfile(draft, "full");
      }
   }

   private FakePlayerProfile profileFromOnline(OnlineFakePlayerInfo info) {
      FakePlayerProfile p = new FakePlayerProfile();
      p.id = info.id;
      p.numericId = info.numericId > 0 ? info.numericId : ClientStateCache.getNextNumericId();
      p.uuid = info.uuid;
      p.display = info.display;
      p.dimension = info.dimension;
      p.setPos(info.x, info.y, info.z);
      p.yaw = info.yaw;
      p.pitch = info.pitch;
      p.gameMode = info.gameMode;
      p.op = info.op;
      return p;
   }
}
