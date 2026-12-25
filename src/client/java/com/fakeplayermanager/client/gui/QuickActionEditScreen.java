package com.fakeplayermanager.client.gui;

import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.QuickActionEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class QuickActionEditScreen extends ResponsiveFpmScreen {
   private static final String[] MODES = new String[]{"once", "continuous", "interval"};
   private static final String[] MODE_LABELS = new String[]{"单次执行", "持续按住", "定时循环"};
   private final Screen parent;
   private final int editIndex;
   private final QuickActionEntry draft;
   private EditBox labelBox;
   private EditBox ticksBox;
   private EditBox noteBox;
   private EditBox customCmdBox;
   private boolean suppressNoteResponder = false;
   private String validationError = "";

   public QuickActionEditScreen(Screen parent, int editIndex, QuickActionEntry initial) {
      super(Component.literal(editIndex < 0 ? "新增快捷指令" : "编辑此快捷指令"), 430, 290, 450, 300);
      this.parent = parent;
      this.editIndex = editIndex;
      this.draft = initial != null ? initial.copy() : new QuickActionEntry("attack", "左键攻击", "#E8EDF5", "once", 10, 0);
   }

   @Override
   protected void initScaledWidgets() {
      this.labelBox = new EditBox(this.font, 14, 42, 194, 18, Component.literal("显示文字"));
      this.labelBox.setMaxLength(40);
      this.labelBox.setValue(this.draft.getChineseLabel());
      this.labelBox.setResponder(v -> this.draft.label = v);
      this.addRenderableWidget(this.labelBox);
      this.ticksBox = new EditBox(this.font, 14, 124, 90, 18, Component.literal("游戏刻"));
      this.ticksBox.setMaxLength(8);
      this.ticksBox.setValue(String.valueOf(Math.max(1, this.draft.ticks)));
      this.ticksBox.setResponder(v -> {
         try {
            int parsed = Integer.parseInt(v.trim());
            if (parsed > 0) {
               this.draft.ticks = parsed;
               this.refreshAutoNoteIfEnabled();
            }
         } catch (NumberFormatException var3) {
         }
      });
      this.addRenderableWidget(this.ticksBox);
      this.customCmdBox = new EditBox(this.font, 220, 124, this.canvasW - 234, 18, Component.literal("自定义命令 (支持 {name})"));
      this.customCmdBox.setMaxLength(128);
      this.customCmdBox.setValue(this.draft.customCommand != null ? this.draft.customCommand : "");
      this.customCmdBox.setHint(Component.literal("选择“自定义指令”时填写，支持 {name}"));
      this.customCmdBox.setResponder(v -> this.draft.customCommand = v);
      this.addRenderableWidget(this.customCmdBox);
      this.noteBox = new EditBox(this.font, 14, 166, this.canvasW - 28, 18, Component.literal("中文注释"));
      this.noteBox.setMaxLength(120);
      if (this.draft.noteAuto) {
         this.draft.note = QuickActionEntry.generateAutoNote(this.draft.cmd, this.draft.mode, this.draft.ticks);
      }

      this.noteBox.setValue(this.draft.note != null ? this.draft.note : "");
      this.noteBox.setResponder(v -> {
         if (!this.suppressNoteResponder) {
            this.draft.note = v;
            this.draft.noteAuto = false;
         }
      });
      this.addRenderableWidget(this.noteBox);
   }

   private void refreshAutoNoteIfEnabled() {
      if (this.draft.noteAuto) {
         this.draft.note = QuickActionEntry.generateAutoNote(this.draft.cmd, this.draft.mode, this.draft.ticks);
         if (this.noteBox != null) {
            this.suppressNoteResponder = true;
            this.noteBox.setValue(this.draft.note);
            this.suppressNoteResponder = false;
         }
      }
   }

   @Override
   protected void renderScaled(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      ThemeManager.Theme theme = ThemeManager.current();
      UiHelper.drawWindow(g, 0, 0, this.canvasW, this.canvasH, theme);
      UiHelper.drawHeader(g, 1, 1, this.canvasW - 2, 26, theme);
      String title = this.editIndex < 0 ? "新增快捷指令" : "编辑此快捷指令";
      g.text(this.font, title, 14, 9, theme.text(), false);
      g.text(this.font, "按钮仅显示中文 · 悬停展示完整指令", 14 + this.font.width(title) + 10, 9, theme.muted(), false);
      g.text(this.font, "×", this.canvasW - 18, 9, theme.muted(), false);
      g.text(this.font, "按钮显示文字（纯中文）", 14, 31, theme.muted(), false);
      g.text(this.font, "指令类型（点击切换）", 220, 31, theme.muted(), false);
      UiHelper.drawButton(
         g,
         this.font,
         220,
         42,
         this.canvasW - 234,
         18,
         QuickActionEntry.commandDisplayName(this.draft.cmd),
         theme.panelAlt(),
         theme.accent(),
         theme.text(),
         UiHelper.hit((double)mouseX, (double)mouseY, 220, 42, this.canvasW - 234, 18),
         false
      );
      boolean modeSupported = QuickActionEntry.supportsMode(this.draft.cmd);
      g.text(this.font, "执行模式" + (modeSupported ? "" : "（当前指令无需模式）"), 14, 70, theme.muted(), false);
      int modeW = (this.canvasW - 40) / 3;

      for (int i = 0; i < MODES.length; i++) {
         int mx = 14 + i * (modeW + 6);
         boolean sel = MODES[i].equals(this.draft.mode) && modeSupported;
         UiHelper.drawButton(
            g,
            this.font,
            mx,
            82,
            modeW,
            20,
            MODE_LABELS[i],
            sel ? theme.accent() : theme.panelAlt(),
            sel ? theme.accent() : theme.border(),
            sel ? UiHelper.contrastTextOn(theme.accent()) : theme.text(),
            UiHelper.hit((double)mouseX, (double)mouseY, mx, 82, modeW, 20),
            !modeSupported
         );
      }

      g.text(this.font, "间隔（游戏刻）", 14, 112, theme.muted(), false);
      g.text(this.font, "= " + QuickActionEntry.formatSeconds(Math.max(1, this.draft.ticks)) + " 秒", 110, 129, theme.accent(), false);
      g.text(this.font, "自定义命令（仅“自定义指令”生效）", 220, 112, theme.muted(), false);
      g.text(this.font, "中文注释（参数变化时自动改写）", 14, 154, theme.muted(), false);
      if (!this.draft.noteAuto) {
         String recLabel = "已手动修改，点击恢复自动生成";
         int rw = this.font.width(recLabel) + 12;
         UiHelper.drawButton(
            g,
            this.font,
            this.canvasW - 14 - rw,
            150,
            rw,
            14,
            recLabel,
            theme.panelAlt(),
            theme.gold(),
            theme.gold(),
            UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 14 - rw, 150, rw, 14),
            false
         );
      } else {
         g.text(this.font, "自动生成中", this.canvasW - 66, 154, theme.accent(), false);
      }

      g.text(this.font, "按钮色标（左侧提示条）", 14, 194, theme.muted(), false);

      for (int i = 0; i < QuickActionEntry.COLOR_PALETTE.length; i++) {
         String hex = QuickActionEntry.COLOR_PALETTE[i];
         int cx = 14 + i * 22;
         int cy = 208;
         int col = ThemeManager.parseColorHex(hex, theme.accent());
         g.fill(cx, cy, cx + 16, cy + 16, col);
         if (hex.equalsIgnoreCase(this.draft.color)) {
            g.outline(cx - 1, cy - 1, 18, 18, -1);
         }
      }

      int px = 206;
      int py = 194;
      int pw = this.canvasW - 220;
      int ph = 52;
      UiHelper.drawPanel(g, px, py, pw, ph, theme.panel(), theme.border());
      int chipColor = ThemeManager.parseColorHex(this.draft.color, theme.accent());
      g.fill(px + 8, py + 8, px + 11, py + 22, chipColor);
      g.text(this.font, UiHelper.truncate(this.font, this.draft.getChineseLabel(), pw - 24), px + 16, py + 11, theme.text(), false);
      g.text(this.font, UiHelper.truncate(this.font, "/" + this.draft.buildCommand("假人_1", "你"), pw - 16), px + 8, py + 28, theme.muted(), false);
      g.text(this.font, UiHelper.truncate(this.font, this.draft.getEffectiveNote(), pw - 16), px + 8, py + 39, theme.text(), false);
      if (!this.validationError.isEmpty()) {
         g.text(this.font, "⚠ " + this.validationError, 14, this.canvasH - 42, theme.danger(), false);
      }
      int btnY = this.canvasH - 28;
      if (this.editIndex >= 0) {
         boolean delHov = UiHelper.hit((double)mouseX, (double)mouseY, 14, btnY, 72, 20);
         UiHelper.drawButton(
            g, this.font, 14, btnY, 72, 20, "删除指令",
            theme.panelAlt(), delHov ? theme.danger() : theme.border(), theme.danger(), delHov, false
         );
      }
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 166,
         btnY,
         72,
         20,
         "取消",
         theme.panelAlt(),
         theme.border(),
         theme.text(),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 166, btnY, 72, 20),
         false
      );
      UiHelper.drawButton(
         g,
         this.font,
         this.canvasW - 86,
         btnY,
         72,
         20,
         "保存",
         theme.accent(),
         theme.accent(),
         UiHelper.contrastTextOn(theme.accent()),
         UiHelper.hit((double)mouseX, (double)mouseY, this.canvasW - 86, btnY, 72, 20),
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
      } else if (UiHelper.hit(mx, my, 220, 42, this.canvasW - 234, 18)) {
         int idx = 0;

         for (int i = 0; i < QuickActionEntry.COMMAND_TYPES.length; i++) {
            if (QuickActionEntry.COMMAND_TYPES[i].equals(this.draft.cmd)) {
               idx = i;
               break;
            }
         }

         this.draft.cmd = QuickActionEntry.COMMAND_TYPES[(idx + 1) % QuickActionEntry.COMMAND_TYPES.length];
         this.draft.label = QuickActionEntry.commandDisplayName(this.draft.cmd);
         if (this.labelBox != null) {
            this.labelBox.setValue(this.draft.label);
         }
         this.refreshAutoNoteIfEnabled();
         return true;
      } else {
         if (QuickActionEntry.supportsMode(this.draft.cmd)) {
            int modeW = (this.canvasW - 40) / 3;

            for (int ix = 0; ix < MODES.length; ix++) {
               int rx = 14 + ix * (modeW + 6);
               if (UiHelper.hit(mx, my, rx, 82, modeW, 20)) {
                  this.draft.mode = MODES[ix];
                  this.refreshAutoNoteIfEnabled();
                  return true;
               }
            }
         }

         if (!this.draft.noteAuto) {
            String recLabel = "已手动修改，点击恢复自动生成";
            int rw = this.font.width(recLabel) + 12;
            if (UiHelper.hit(mx, my, this.canvasW - 14 - rw, 150, rw, 14)) {
               this.draft.noteAuto = true;
               this.refreshAutoNoteIfEnabled();
               return true;
            }
         }

         for (int ixx = 0; ixx < QuickActionEntry.COLOR_PALETTE.length; ixx++) {
            int cx = 14 + ixx * 22;
            if (UiHelper.hit(mx, my, cx, 208, 16, 16)) {
               this.draft.color = QuickActionEntry.COLOR_PALETTE[ixx];
               return true;
            }
         }

         int btnY = this.canvasH - 28;
         if (this.editIndex >= 0 && UiHelper.hit(mx, my, 14, btnY, 72, 20)) {
            this.deleteAndClose();
            return true;
         }
         if (UiHelper.hit(mx, my, this.canvasW - 166, btnY, 72, 20)) {
            this.onClose();
            return true;
         } else if (UiHelper.hit(mx, my, this.canvasW - 86, btnY, 72, 20)) {
            this.saveAndClose();
            return true;
         } else {
            return false;
         }
      }
   }

   private void saveAndClose() {
      if ("custom".equals(this.draft.cmd) && (this.draft.customCommand == null || this.draft.customCommand.isBlank())) {
         this.validationError = "选择“自定义指令”时，请先填写右侧的自定义命令";
         return;
      }
      this.validationError = "";
      List<QuickActionEntry> updated = new ArrayList<>();

      for (QuickActionEntry e : ClientStateCache.getQuickActions()) {
         updated.add(e.copy());
      }

      if (this.draft.label == null || this.draft.label.isBlank()) {
         this.draft.label = QuickActionEntry.commandDisplayName(this.draft.cmd);
      }

      if (this.editIndex >= 0 && this.editIndex < updated.size()) {
         updated.set(this.editIndex, this.draft.copy());
      } else {
         this.draft.order = updated.size();
         updated.add(this.draft.copy());
      }

      ClientStateCache.saveQuickActions(updated);
      this.onClose();
   }

   private void deleteAndClose() {
      List<QuickActionEntry> cur = ClientStateCache.getQuickActions();
      List<QuickActionEntry> updated = new ArrayList<>();
      for (int i = 0; i < cur.size(); i++) {
         if (i != this.editIndex) {
            updated.add(cur.get(i).copy());
         }
      }
      ClientStateCache.saveQuickActions(updated);
      this.onClose();
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
