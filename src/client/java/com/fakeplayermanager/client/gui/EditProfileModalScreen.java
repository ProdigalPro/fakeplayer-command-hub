package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.FakePlayerProfile;
import com.fakeplayermanager.model.LoginAction;
import com.fakeplayermanager.model.ServerSettingsData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class EditProfileModalScreen extends ResponsiveFpmScreen {
   private static final int[] ACTION_INTERVALS = new int[]{1, 5, 10, 20, 40, 100};
   private static final double[] STEPS = new double[]{0.1, 1.0, 15.0, 45.0};
   private static final String[] STEP_LABELS = new String[]{"0.1°", "1°", "15°", "45°"};
   private static final String[] GAME_MODES = new String[]{"survival", "creative", "adventure", "spectator"};
   private final Screen parent;
   private final FakePlayerProfile draft;
   private final boolean creatingNew;
   private EditBox displayBox;
   private EditBox idBox;
   private EditBox xBox;
   private EditBox yBox;
   private EditBox zBox;
   private EditBox yawBox;
   private EditBox pitchBox;
   private EditBox noteBox;
   private String displayVal;
   private String idVal;
   private String xVal;
   private String yVal;
   private String zVal;
   private String yawVal;
   private String pitchVal;
   private String noteVal;
   private int stepIndex = 1;
   private int dimIndex = 0;
   private int gameModeIndex = 0;
   private boolean opFlag = false;
   private boolean actSneak = false;
   private boolean actAttack = false;
   private boolean actUse = false;
   private boolean actJump = false;
   private boolean actDropAll = false;
   private int attackInterval = 10;
   private int useInterval = 20;
   private String validationError = "";

   private String openDropdown = null;
   private List<Component> pendingTooltip = null;

   public EditProfileModalScreen(Screen parent, FakePlayerProfile initial, boolean creatingNew) {
      super(Component.literal(creatingNew ? "新增假人" : "编辑假人档案"), 470, 310, 490, 320);
      this.parent = parent;
      this.creatingNew = creatingNew;
      this.draft = initial != null ? initial.copy() : createDefaultDraft();
      this.opFlag = this.draft.op;
      this.displayVal = this.draft.display != null ? this.draft.display : "";
      this.idVal = this.draft.id != null ? this.draft.id : "";
      this.xVal = fmt3(this.draft.x());
      this.yVal = fmt3(this.draft.y());
      this.zVal = fmt3(this.draft.z());
      this.yawVal = fmt3(this.draft.yaw);
      this.pitchVal = fmt3(this.draft.pitch);
      this.noteVal = this.draft.note != null ? this.draft.note : "";
      List<String> dims = ClientStateCache.getDimensions();

      for (int i = 0; i < dims.size(); i++) {
         if (dims.get(i).equals(this.draft.dimension)) {
            this.dimIndex = i;
            break;
         }
      }

      for (int ix = 0; ix < GAME_MODES.length; ix++) {
         if (GAME_MODES[ix].equalsIgnoreCase(this.draft.gameMode)) {
            this.gameModeIndex = ix;
            break;
         }
      }

      if (this.draft.actions != null) {
         for (LoginAction a : this.draft.actions) {
            if ("sneak".equalsIgnoreCase(a.type)) {
               this.actSneak = true;
            } else if ("attack".equalsIgnoreCase(a.type)) {
               this.actAttack = true;
               this.attackInterval = Math.max(1, a.ticks);
            } else if ("use".equalsIgnoreCase(a.type)) {
               this.actUse = true;
               this.useInterval = Math.max(1, a.ticks);
            } else if ("jump".equalsIgnoreCase(a.type)) {
               this.actJump = true;
            } else if ("drop".equalsIgnoreCase(a.type)) {
               this.actDropAll = true;
            }
         }
      }
   }

   private static FakePlayerProfile createDefaultDraft() {
      FakePlayerProfile p = new FakePlayerProfile();
      int nextId = ClientStateCache.getNextNumericId();
      p.numericId = nextId;
      p.id = "Fake_" + nextId;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         p.dimension = mc.level.dimension().identifier().toString();
         p.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
         double y = (double)mc.player.getYRot() % 360.0;
         if (y >= 180.0) {
            y -= 360.0;
         }
         if (y < -180.0) {
            y += 360.0;
         }
         p.yaw = y;
         p.pitch = Math.max(-90.0, Math.min(90.0, (double)mc.player.getXRot()));
      }
      return p;
   }

   @Override
   protected void initScaledWidgets() {
      int halfW = (this.canvasW - 42) / 2;
      this.displayBox = this.addBox(14, 42, halfW, 18, this.displayVal, "留空则显示 假人_" + this.draft.numericId);
      this.displayBox.setResponder(v -> this.displayVal = v);
      this.idBox = this.addBox(28 + halfW, 42, this.canvasW - 42 - halfW, 18, this.idVal, "真实游戏名 (如 Fake_21)");
      this.idBox.setResponder(v -> this.idVal = v);
      int coordW = (this.canvasW - 122) / 3;
      this.xBox = this.addBox(14, 124, coordW, 18, this.xVal, "X");
      this.xBox.setResponder(v -> this.xVal = v);
      this.yBox = this.addBox(20 + coordW, 124, coordW, 18, this.yVal, "Y");
      this.yBox.setResponder(v -> this.yVal = v);
      this.zBox = this.addBox(26 + coordW * 2, 124, coordW, 18, this.zVal, "Z");
      this.zBox.setResponder(v -> this.zVal = v);
      this.yawBox = this.addBox(34, 162, 100, 18, this.yawVal, "左右");
      this.yawBox.setResponder(v -> this.yawVal = v);
      this.pitchBox = this.addBox(186, 162, 100, 18, this.pitchVal, "上下");
      this.pitchBox.setResponder(v -> this.pitchVal = v);
      this.noteBox = this.addBox(14, 248, this.canvasW - 28, 18, this.noteVal, "备注说明（可选）");
      this.noteBox.setResponder(v -> this.noteVal = v);
   }

   private EditBox addBox(int x, int y, int w, int h, String val, String hint) {
      EditBox box = new EditBox(this.font, x, y, w, h, Component.literal(hint));
      box.setMaxLength(128);
      box.setValue(val != null ? val : "");
      box.setHint(Component.literal(hint));
      this.addRenderableWidget(box);
      return box;
   }

   private static String fmt3(double v) {
      return String.format(Locale.ROOT, "%.3f", v);
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      boolean hasDropdown = this.openDropdown != null;
      this.pendingTooltip = null;

      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme);
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);
      String titleStr = this.creatingNew ? "新增假人" : "编辑假人档案";
      g.text(this.font, titleStr, 14, 9, theme.text(), false);
      g.text(this.font, this.creatingNew ? "配置完成后将自动存档并直接派遣到场" : "派遣时将精确还原坐标与朝向", 14 + this.font.width(titleStr) + 10, 9, theme.muted(), false);
      g.text(this.font, "×", this.canvasW - 18, 9, theme.muted(), false);

      int halfW = (this.canvasW - 42) / 2;
      g.text(this.font, "中文显示名（留空默认 假人_" + this.draft.numericId + "）", 14, 31, theme.muted(), false);
      g.text(this.font, "游戏名（真实玩家 ID）  #" + this.draft.numericId, 28 + halfW, 31, theme.muted(), false);

      List<String> dims = ClientStateCache.getDimensions();
      String dimStr = dims.isEmpty() ? "minecraft:overworld" : dims.get(Math.min(this.dimIndex, dims.size() - 1));
      int perm = ClientStateCache.getViewerPermissionLevel();
      ServerSettingsData srvSet = ClientStateCache.getServerSettings();

      // Dimension Dropdown Trigger
      boolean dimOpen = "dimension".equals(this.openDropdown);
      boolean dimHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 14, 79, 150, 20);
      g.text(this.font, "维度", 14, 68, theme.muted(), false);
      this.drawDropdownBox(g, 14, 79, 150, 20, FakePlayerProfile.formatDimensionName(dimStr), dimOpen, dimHov, theme);
      if (dimHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("选择所在维度", "", "点击展开下拉列表，选择假人派遣的目标维度");
      }

      // Game Mode Dropdown Trigger
      boolean gmOpen = "gamemode".equals(this.openDropdown);
      boolean gmHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 174, 79, 130, 20);
      g.text(this.font, "游戏模式", 174, 68, theme.muted(), false);
      String gm = GAME_MODES[this.gameModeIndex];
      boolean creativeLocked = "creative".equals(gm) && (perm < 4 || !srvSet.allowCreativeFakePlayers);
      this.drawDropdownBox(g, 174, 79, 130, 20, FakePlayerProfile.formatGameModeName(gm) + (creativeLocked ? " (受限)" : ""), gmOpen, gmHov, theme);
      if (gmHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("选择游戏模式", "", "点击展开下拉列表；创造模式需 OP 4 级并在“权限与同步”中开启");
      }

      // OP toggle
      g.text(this.font, "是否授予 OP 权限", 314, 68, theme.muted(), false);
      boolean opAllowed = perm >= 4 && srvSet.allowOpFakePlayers;
      boolean opHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 314, 79, this.canvasW - 328, 20);
      UiHelper.drawButton(
         g, this.font, 314, 79, this.canvasW - 328, 20,
         this.opFlag ? "是 (OP)" : "否",
         this.opFlag ? theme.gold() : theme.panelAlt(),
         theme.border(),
         this.opFlag ? UiHelper.contrastTextOn(theme.gold()) : theme.text(),
         opHov,
         !opAllowed && !this.opFlag
      );
      if (opHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip(
            "假人 OP 权限",
            "",
            opAllowed ? "开启后派遣假人时自动授予 OP，关闭则自动撤销 OP" : "需要 OP 4 级权限并在“权限与同步”中允许派遣 OP 假人"
         );
      }

      g.text(this.font, "坐标 X / Y / Z（精确到 0.001）", 14, 112, theme.muted(), false);
      boolean grabHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 96, 123, 82, 20);
      UiHelper.drawButton(
         g, this.font, this.canvasW - 96, 123, 82, 20, "取当前坐标",
         theme.panelAlt(), theme.accent(), theme.accent(), grabHov, false
      );
      if (grabHov) {
         this.pendingTooltip = UiHelper.buildCommandTooltip("读取自身位置", "", "将你当前的维度、坐标与朝向一键填入下方输入框");
      }

      g.text(this.font, "朝向 左右 [-180, 180) / 上下 [-90, 90]", 14, 150, theme.muted(), false);
      UiHelper.drawButton(g, this.font, 14, 162, 18, 18, "-", theme.panelAlt(), theme.border(), theme.text(), !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 14, 162, 18, 18), false);
      UiHelper.drawButton(g, this.font, 136, 162, 18, 18, "+", theme.panelAlt(), theme.border(), theme.text(), !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 136, 162, 18, 18), false);
      UiHelper.drawButton(g, this.font, 166, 162, 18, 18, "-", theme.panelAlt(), theme.border(), theme.text(), !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 166, 162, 18, 18), false);
      UiHelper.drawButton(g, this.font, 288, 162, 18, 18, "+", theme.panelAlt(), theme.border(), theme.text(), !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, 288, 162, 18, 18), false);
      g.text(this.font, "步进", 314, 150, theme.muted(), false);

      for (int i = 0; i < STEPS.length; i++) {
         int sx = 314 + i * 36;
         boolean sel = i == this.stepIndex;
         UiHelper.drawButton(
            g, this.font, sx, 162, 34, 18, STEP_LABELS[i],
            sel ? theme.accent() : theme.panelAlt(),
            sel ? theme.accent() : theme.border(),
            sel ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, sx, 162, 34, 18), false
         );
      }

      g.text(this.font, "派遣后自动执行的动作（可多选，右键攻击/使用可调间隔）", 14, 190, theme.muted(), false);
      this.drawActionCheck(g, 14, 204, this.actSneak, "保持潜行", theme);
      this.drawActionCheck(g, 100, 204, this.actAttack, "左键攻击 每" + this.attackInterval + "刻", theme);
      this.drawActionCheck(g, 225, 204, this.actUse, "右键使用 每" + this.useInterval + "刻", theme);
      this.drawActionCheck(g, 350, 204, this.actJump, "执行跳跃", theme);
      this.drawActionCheck(g, 14, 220, this.actDropAll, "丢弃背包全部物品", theme);
      g.text(this.font, "备注", 14, 237, theme.muted(), false);
      if (!this.validationError.isEmpty()) {
         g.text(this.font, "⚠ " + this.validationError, 14, 272, theme.danger(), false);
      }

      int btnY = this.canvasH - 28;
      if (this.creatingNew) {
         boolean cancelHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 252, btnY, 64, 20);
         UiHelper.drawButton(g, this.font, this.canvasW - 252, btnY, 64, 20, "取消", theme.panelAlt(), theme.border(), theme.text(), cancelHov, false);

         boolean saveOnlyHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 182, btnY, 78, 20);
         UiHelper.drawButton(g, this.font, this.canvasW - 182, btnY, 78, 20, "仅保存档案", theme.panelAlt(), theme.border(), theme.text(), saveOnlyHov, false);
         if (saveOnlyHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("仅保存档案", "", "只写入假人档案库，暂不立即派遣进世界");
         }

         boolean summonHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 98, btnY, 86, 20);
         UiHelper.drawButton(
            g, this.font, this.canvasW - 98, btnY, 86, 20, "新增并派遣",
            theme.accent(), theme.accent(), UiHelper.contrastTextOn(theme.accent()), summonHov, false
         );
         if (summonHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("新增并立即派遣", "/player <假人名> spawn ...", "保存档案后立刻在所设坐标与维度召唤该假人");
         }
      } else {
         boolean cancelHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 168, btnY, 72, 20);
         UiHelper.drawButton(g, this.font, this.canvasW - 168, btnY, 72, 20, "取消", theme.panelAlt(), theme.border(), theme.text(), cancelHov, false);

         boolean saveHov = !hasDropdown && UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 88, btnY, 76, 20);
         UiHelper.drawButton(
            g, this.font, this.canvasW - 88, btnY, 76, 20, "保存配置",
            theme.accent(), theme.accent(), UiHelper.contrastTextOn(theme.accent()), saveHov, false
         );
         if (saveHov) {
            this.pendingTooltip = UiHelper.buildCommandTooltip("保存档案配置", "", "保存修改；若该假人已在场则同步更新其位置、模式与 OP 权限");
         }
      }
   }

   private void drawDropdownBox(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean open, boolean hov, ThemeManager.Theme theme) {
      int bg = hov || open ? UiHelper.brighten(theme.panelAlt(), theme.isLightTheme() ? -8 : 10) : theme.panelAlt();
      int bdr = open ? theme.accent() : (hov ? UiHelper.blend(theme.border(), theme.accent(), 0.6F) : theme.border());
      g.fill(x, y, x + w, y + h, bg);
      g.outline(x, y, w, h, bdr);
      g.text(this.font, UiHelper.truncate(this.font, label, w - 20), x + 6, y + (h - 8) / 2, theme.text(), false);
      g.text(this.font, open ? "▲" : "▼", x + w - 13, y + (h - 8) / 2, open ? theme.accent() : theme.muted(), false);
   }

   @Override
   protected void renderUnscaledOverlay(GuiGraphicsExtractor g, int screenMouseX, int screenMouseY, float delta) {
      if (this.openDropdown != null) {
         g.nextStratum();
         ThemeManager.Theme theme = ThemeManager.current();
         int vmx = (int)Math.round(this.toVirtualX((double)screenMouseX));
         int vmy = (int)Math.round(this.toVirtualY((double)screenMouseY));

         g.pose().pushMatrix();
         g.pose().translate((float)this.offsetX, (float)this.offsetY);
         if (this.uiScale != 1.0F) {
            g.pose().scale(this.uiScale, this.uiScale);
         }

         if ("dimension".equals(this.openDropdown)) {
            List<String> dims = ClientStateCache.getDimensions();
            this.drawDropdownMenu(g, 14, 99, 150, dims.stream().map(FakePlayerProfile::formatDimensionName).toList(), this.dimIndex, vmx, vmy, theme);
         } else if ("gamemode".equals(this.openDropdown)) {
            List<String> labels = new ArrayList<>();
            int perm = ClientStateCache.getViewerPermissionLevel();
            ServerSettingsData srvSet = ClientStateCache.getServerSettings();
            for (String m : GAME_MODES) {
               boolean locked = "creative".equals(m) && (perm < 4 || !srvSet.allowCreativeFakePlayers);
               labels.add(FakePlayerProfile.formatGameModeName(m) + (locked ? " (受限)" : ""));
            }
            this.drawDropdownMenu(g, 174, 99, 130, labels, this.gameModeIndex, vmx, vmy, theme);
         }

         g.pose().popMatrix();
      } else if (this.pendingTooltip != null) {
         g.setComponentTooltipForNextFrame(this.font, this.pendingTooltip, screenMouseX, screenMouseY);
      }
   }

   private void drawDropdownMenu(GuiGraphicsExtractor g, int x, int y, int w, List<String> items, int selectedIdx, int mx, int my, ThemeManager.Theme theme) {
      int itemH = 19;
      int h = Math.max(itemH, items.size() * itemH) + 2;
      UiHelper.drawWindow(g, x, y, w, h, theme, theme.accent());
      for (int i = 0; i < items.size(); i++) {
         int iy = y + 1 + i * itemH;
         boolean sel = i == selectedIdx;
         boolean hov = UiHelper.hit((double)mx, (double)my, x + 1, iy, w - 2, itemH);
         int fill = sel
            ? UiHelper.blend(theme.panelAlt(), theme.accent(), 0.24F)
            : (hov ? theme.panelAlt() : theme.bg());
         g.fill(x + 1, iy, x + w - 1, iy + itemH, fill);
         if (sel) {
            g.fill(x + 1, iy, x + 3, iy + itemH, theme.accent());
         }
         g.text(this.font, UiHelper.truncate(this.font, items.get(i), w - 16), x + 8, iy + 5, sel ? theme.accent() : theme.text(), false);
      }
   }

   private void drawActionCheck(GuiGraphicsExtractor g, int x, int y, boolean checked, String label, ThemeManager.Theme theme) {
      UiHelper.drawCheckbox(g, x, y, checked, false, theme);
      g.text(this.font, label, x + 16, y + 2, theme.text(), false);
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (this.openDropdown != null && event.key() == 256) {
         this.openDropdown = null;
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   protected boolean onScaledMouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();

      if ("dimension".equals(this.openDropdown)) {
         List<String> dims = ClientStateCache.getDimensions();
         int itemH = 19;
         int menuH = dims.size() * itemH + 2;
         if (UiHelper.hit(mx, my, 14, 99, 150, menuH)) {
            int row = (int)((my - 100.0) / itemH);
            if (row >= 0 && row < dims.size()) {
               this.dimIndex = row;
            }
            this.openDropdown = null;
            return true;
         }
         this.openDropdown = null;
         return true;
      }

      if ("gamemode".equals(this.openDropdown)) {
         int itemH = 19;
         int menuH = GAME_MODES.length * itemH + 2;
         if (UiHelper.hit(mx, my, 174, 99, 130, menuH)) {
            int row = (int)((my - 100.0) / itemH);
            if (row >= 0 && row < GAME_MODES.length) {
               this.gameModeIndex = row;
            }
            this.openDropdown = null;
            return true;
         }
         this.openDropdown = null;
         return true;
      }

      if (UiHelper.hit(mx, my, this.canvasW - 24, 4, 20, 20)) {
         this.onClose();
         return true;
      } else if (UiHelper.hit(mx, my, 14, 79, 150, 20)) {
         this.openDropdown = "dimension";
         this.setFocused(null);
         return true;
      } else if (UiHelper.hit(mx, my, 174, 79, 130, 20)) {
         this.openDropdown = "gamemode";
         this.setFocused(null);
         return true;
      } else if (UiHelper.hit(mx, my, 314, 79, this.canvasW - 328, 20)) {
         int perm = ClientStateCache.getViewerPermissionLevel();
         boolean opAllowed = perm >= 4 && ClientStateCache.getServerSettings().allowOpFakePlayers;
         if (this.opFlag || opAllowed) {
            this.opFlag = !this.opFlag;
            this.validationError = "";
         } else {
            this.validationError = "OP 假人需要 OP 4 级权限并在“权限与同步”中开启允许 OP 假人";
         }
         return true;
      } else if (UiHelper.hit(mx, my, this.canvasW - 96, 123, 82, 20)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            this.xBox.setValue(fmt3(mc.player.getX()));
            this.yBox.setValue(fmt3(mc.player.getY()));
            this.zBox.setValue(fmt3(mc.player.getZ()));
            double y = (double)mc.player.getYRot() % 360.0;
            if (y >= 180.0) {
               y -= 360.0;
            }
            if (y < -180.0) {
               y += 360.0;
            }
            this.yawBox.setValue(fmt3(y));
            this.pitchBox.setValue(fmt3(Math.max(-90.0, Math.min(90.0, (double)mc.player.getXRot()))));
            String curDim = mc.level.dimension().identifier().toString();
            List<String> dims = ClientStateCache.getDimensions();
            for (int ix = 0; ix < dims.size(); ix++) {
               if (dims.get(ix).equals(curDim)) {
                  this.dimIndex = ix;
                  break;
               }
            }
            this.validationError = "";
         }
         return true;
      } else if (UiHelper.hit(mx, my, 14, 162, 18, 18)) {
         this.nudgeBox(this.yawBox, -STEPS[this.stepIndex], true);
         return true;
      } else if (UiHelper.hit(mx, my, 136, 162, 18, 18)) {
         this.nudgeBox(this.yawBox, STEPS[this.stepIndex], true);
         return true;
      } else if (UiHelper.hit(mx, my, 166, 162, 18, 18)) {
         this.nudgeBox(this.pitchBox, -STEPS[this.stepIndex], false);
         return true;
      } else if (UiHelper.hit(mx, my, 288, 162, 18, 18)) {
         this.nudgeBox(this.pitchBox, STEPS[this.stepIndex], false);
         return true;
      } else {
         for (int i = 0; i < STEPS.length; i++) {
            int sx = 314 + i * 36;
            if (UiHelper.hit(mx, my, sx, 162, 34, 18)) {
               this.stepIndex = i;
               return true;
            }
         }

         if (UiHelper.hit(mx, my, 14, 202, 82, 16)) {
            this.actSneak = !this.actSneak;
            return true;
         } else if (UiHelper.hit(mx, my, 100, 202, 120, 16)) {
            if (event.button() == 1) {
               this.attackInterval = nextInterval(this.attackInterval);
               this.actAttack = true;
            } else {
               this.actAttack = !this.actAttack;
            }
            return true;
         } else if (UiHelper.hit(mx, my, 225, 202, 120, 16)) {
            if (event.button() == 1) {
               this.useInterval = nextInterval(this.useInterval);
               this.actUse = true;
            } else {
               this.actUse = !this.actUse;
            }
            return true;
         } else if (UiHelper.hit(mx, my, 350, 202, 95, 16)) {
            this.actJump = !this.actJump;
            return true;
         } else if (UiHelper.hit(mx, my, 14, 218, 130, 16)) {
            this.actDropAll = !this.actDropAll;
            return true;
         } else {
            int btnY = this.canvasH - 28;
            if (this.creatingNew) {
               if (UiHelper.hit(mx, my, this.canvasW - 252, btnY, 64, 20)) {
                  this.onClose();
                  return true;
               }
               if (UiHelper.hit(mx, my, this.canvasW - 182, btnY, 78, 20)) {
                  this.attemptSave(false);
                  return true;
               }
               if (UiHelper.hit(mx, my, this.canvasW - 98, btnY, 86, 20)) {
                  this.attemptSave(true);
                  return true;
               }
            } else {
               if (UiHelper.hit(mx, my, this.canvasW - 168, btnY, 72, 20)) {
                  this.onClose();
                  return true;
               }
               if (UiHelper.hit(mx, my, this.canvasW - 88, btnY, 76, 20)) {
                  this.attemptSave(false);
                  return true;
               }
            }
            return false;
         }
      }
   }

   private void nudgeBox(EditBox box, double delta, boolean isYaw) {
      try {
         double v = Double.parseDouble(box.getValue().trim()) + delta;
         if (!isYaw) {
            v = Math.max(-90.0, Math.min(90.0, v));
         } else {
            while (v >= 180.0) {
               v -= 360.0;
            }
            while (v < -180.0) {
               v += 360.0;
            }
         }
         box.setValue(fmt3(v));
         this.validationError = "";
      } catch (NumberFormatException var7) {
         this.validationError = isYaw ? "左右朝向格式无效" : "上下朝向格式无效";
      }
   }

   private void attemptSave(boolean autoSummon) {
      String id = this.idBox.getValue().trim();
      if (!id.isEmpty() && id.matches("[A-Za-z0-9_]{1,16}")) {
         double x;
         double y;
         double z;
         try {
            x = Double.parseDouble(this.xBox.getValue().trim());
            y = Double.parseDouble(this.yBox.getValue().trim());
            z = Double.parseDouble(this.zBox.getValue().trim());
         } catch (NumberFormatException var20) {
            this.validationError = "坐标 X / Y / Z 必须为有效数字";
            return;
         }

         String coordErrX = FakePlayerProfile.validateCoordinate(x, "X");
         String coordErrY = FakePlayerProfile.validateCoordinate(y, "Y");
         String coordErrZ = FakePlayerProfile.validateCoordinate(z, "Z");
         if (coordErrX != null || coordErrY != null || coordErrZ != null) {
            this.validationError = coordErrX != null ? coordErrX : (coordErrY != null ? coordErrY : coordErrZ);
            return;
         }

         double yaw;
         double pitch;
         try {
            yaw = Double.parseDouble(this.yawBox.getValue().trim());
            pitch = Double.parseDouble(this.pitchBox.getValue().trim());
         } catch (NumberFormatException var19) {
            this.validationError = "朝向 左右 / 上下 必须为有效数字";
            return;
         }

         String yawErr = FakePlayerProfile.validateYawPitch(yaw, pitch);
         if (yawErr != null) {
            this.validationError = yawErr;
         } else {
            String gm = GAME_MODES[this.gameModeIndex];
            int perm = ClientStateCache.getViewerPermissionLevel();
            ServerSettingsData srvSet = ClientStateCache.getServerSettings();
            if ("creative".equals(gm) && (perm < 4 || !srvSet.allowCreativeFakePlayers)) {
               this.validationError = "创造模式假人需要 OP 4 级并在“权限与同步”中开启允许创造假人";
               return;
            }
            if (this.opFlag && (perm < 4 || !srvSet.allowOpFakePlayers)) {
               this.validationError = "OP 假人需要 OP 4 级并在“权限与同步”中开启允许 OP 假人";
               return;
            }

            FakePlayerProfile out = this.draft.copy();
            out.id = id;
            out.display = this.displayBox.getValue().trim();
            List<String> dims = ClientStateCache.getDimensions();
            out.dimension = dims.isEmpty() ? "minecraft:overworld" : dims.get(Math.min(this.dimIndex, dims.size() - 1));
            out.setPos(x, y, z);
            out.yaw = yaw;
            out.pitch = pitch;
            out.gameMode = gm;
            out.op = this.opFlag;
            out.note = this.noteBox.getValue().trim();
            out.actions = new ArrayList<>();
            if (this.actSneak) {
               out.actions.add(new LoginAction("sneak", "once", 1));
            }
            if (this.actAttack) {
               out.actions.add(new LoginAction("attack", "interval", this.attackInterval));
            }
            if (this.actUse) {
               out.actions.add(new LoginAction("use", "interval", this.useInterval));
            }
            if (this.actJump) {
               out.actions.add(new LoginAction("jump", "once", 1));
            }
            if (this.actDropAll) {
               out.actions.add(new LoginAction("drop", "once", 1));
            }

            FakePlayerProfile existing = ClientStateCache.findProfileById(out.id);
            if (existing != null && this.creatingNew && autoSummon) {
               this.validationError = "已存在同名档案 (" + out.id + ")，请更换游戏名或点击“仅保存档案”选择覆盖";
               return;
            }
            if (existing != null && !autoSummon) {
               if (this.minecraft != null) {
                  this.minecraft.gui.setScreen(new OverwriteConfirmScreen(this.parent, out, existing));
               }
            } else {
               ClientStateCache.saveProfile(out, autoSummon ? "create_and_summon" : "full");
               this.onClose();
            }
         }
      } else {
         this.validationError = "游戏名必须为 1-16 位字母/数字/下划线";
      }
   }

   private static int nextInterval(int current) {
      for (int i = 0; i < ACTION_INTERVALS.length; i++) {
         if (ACTION_INTERVALS[i] == current) {
            return ACTION_INTERVALS[(i + 1) % ACTION_INTERVALS.length];
         }
      }
      return 10;
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
