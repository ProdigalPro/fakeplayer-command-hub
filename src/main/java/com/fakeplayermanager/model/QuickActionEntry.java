package com.fakeplayermanager.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class QuickActionEntry {
   public String cmd = "attack";
   public String label = "左键攻击";
   public String color = "#FFFFFF";
   public String mode = "once";
   public int ticks = 10;
   public String customCommand = "";
   public String note = "";
   public boolean noteAuto = true;
   public int order = 0;

   public static final String[] COMMAND_TYPES = new String[]{
      "attack", "use", "jump", "sneak", "unsneak", "sprint", "unsprint",
      "stop", "drop", "dropStack", "dropAll", "swapHands", "look",
      "tp_to_fake", "tp_here", "mount", "dismount", "open_inv", "kill", "custom"
   };

   // Tasteful refined accent tags for quick visual grouping
   public static final String[] COLOR_PALETTE = new String[]{
      "#E8EDF5", "#5BA8FF", "#3FC68F", "#F0B954", "#EE6B73", "#B48CF2", "#52C9C9", "#E58E5A"
   };

   public QuickActionEntry() {
   }

   public QuickActionEntry(String cmd, String label, String color, String mode, int ticks, int order) {
      this.cmd = cmd;
      this.label = label;
      this.color = color;
      this.mode = mode;
      this.ticks = ticks;
      this.order = order;
      this.noteAuto = true;
      this.note = generateAutoNote(cmd, mode, ticks);
   }

   public QuickActionEntry copy() {
      QuickActionEntry e = new QuickActionEntry();
      e.cmd = this.cmd;
      e.label = this.label;
      e.color = this.color;
      e.mode = this.mode;
      e.ticks = this.ticks;
      e.customCommand = this.customCommand;
      e.note = this.note;
      e.noteAuto = this.noteAuto;
      e.order = this.order;
      return e;
   }

   /**
    * Full Chinese name for every command type (no English exposed on button faces).
    */
   public static String commandDisplayName(String cmd) {
      if (cmd == null) {
         return "未知指令";
      }
      return switch (cmd) {
         case "attack" -> "左键攻击";
         case "use" -> "右键使用";
         case "jump" -> "跳跃";
         case "sneak" -> "潜行";
         case "unsneak" -> "取消潜行";
         case "sprint" -> "疾跑";
         case "unsprint" -> "取消疾跑";
         case "stop" -> "停止动作";
         case "drop" -> "丢弃单个";
         case "dropStack" -> "丢弃整组";
         case "dropAll" -> "丢弃全部";
         case "swapHands" -> "交换主副手";
         case "look" -> "看向我";
         case "tp_to_fake" -> "前往假人";
         case "tp_here" -> "传送到我";
         case "mount" -> "骑乘实体";
         case "dismount" -> "脱离骑乘";
         case "open_inv" -> "查看背包";
         case "kill" -> "召回假人";
         case "custom" -> "自定义指令";
         default -> "假人动作";
      };
   }

   public static String modeDisplayName(String mode) {
      if (mode == null) {
         return "单次执行";
      }
      return switch (mode) {
         case "continuous" -> "持续按住";
         case "interval" -> "定时循环";
         default -> "单次执行";
      };
   }

   /**
    * Ensures button labels never leak legacy English words (e.g. "攻击 attack" -> "左键攻击").
    */
   public String getChineseLabel() {
      if (this.label == null || this.label.isBlank()) {
         return commandDisplayName(this.cmd);
      }
      String trimmed = this.label.trim();
      // Strip legacy English command suffix if present (e.g. "攻击 attack", "换手 swapHands")
      String cleaned = trimmed.replaceAll("\\s+[A-Za-z_][A-Za-z0-9_]*$", "").trim();
      if (cleaned.isEmpty() || cleaned.matches("[A-Za-z0-9_\\s]+")) {
         return commandDisplayName(this.cmd);
      }
      return cleaned;
   }

   public String getEffectiveNote() {
      if (this.note != null && !this.note.isBlank() && !this.noteAuto) {
         return this.note;
      }
      return generateAutoNote(this.cmd, this.mode, this.ticks);
   }

   public static boolean supportsMode(String cmd) {
      if (cmd == null) {
         return false;
      }
      return switch (cmd) {
         case "attack", "use", "jump", "drop", "dropStack" -> true;
         default -> false;
      };
   }

   public static String generateAutoNote(String cmd, String mode, int ticks) {
      if (cmd == null) {
         return "";
      }
      String safeMode = mode == null ? "once" : mode;
      int safeTicks = Math.max(1, ticks);
      String seconds = formatSeconds(safeTicks);

      return switch (cmd) {
         case "attack" -> switch (safeMode) {
            case "continuous" -> "让假人持续按住左键攻击或挖掘";
            case "interval" -> "让假人每隔 " + safeTicks + " 刻（" + seconds + " 秒）左键攻击一次";
            default -> "让假人执行一次左键攻击";
         };
         case "use" -> switch (safeMode) {
            case "continuous" -> "让假人持续按住右键使用物品或交互";
            case "interval" -> "让假人每隔 " + safeTicks + " 刻（" + seconds + " 秒）右键使用一次";
            default -> "让假人执行一次右键使用";
         };
         case "jump" -> switch (safeMode) {
            case "continuous" -> "让假人持续跳跃";
            case "interval" -> "让假人每隔 " + safeTicks + " 刻（" + seconds + " 秒）跳跃一次";
            default -> "让假人跳跃一次";
         };
         case "drop" -> switch (safeMode) {
            case "continuous" -> "让假人持续丢弃手中单个物品";
            case "interval" -> "让假人每隔 " + safeTicks + " 刻（" + seconds + " 秒）丢弃单个物品";
            default -> "让假人丢弃手中单个物品";
         };
         case "dropStack" -> switch (safeMode) {
            case "continuous" -> "让假人持续丢弃手中整组物品";
            case "interval" -> "让假人每隔 " + safeTicks + " 刻（" + seconds + " 秒）丢弃整组物品";
            default -> "让假人丢弃手中整组物品";
         };
         case "dropAll" -> "让假人丢弃背包中的全部物品";
         case "sneak" -> "让假人进入并保持潜行状态";
         case "unsneak" -> "让假人取消潜行状态";
         case "sprint" -> "让假人进入并保持疾跑状态";
         case "unsprint" -> "让假人取消疾跑状态";
         case "stop" -> "立即停止假人当前执行的全部动作";
         case "swapHands" -> "让假人交换主手与副手中的物品";
         case "look" -> "让假人将视线转向你当前眼睛所在坐标";
         case "tp_to_fake" -> "将你立即传送到该假人当前所在的位置（支持跨维度）";
         case "tp_here" -> "将假人传送到你的当前位置与朝向";
         case "mount" -> "让假人骑乘附近可交互的实体或载具";
         case "dismount" -> "让假人脱离当前骑乘的实体或载具";
         case "open_inv" -> "打开该假人的背包与装备管理界面";
         case "kill" -> "召回（移除）当前选中的在场假人";
         case "custom" -> "执行你配置的自定义服务端指令";
         default -> "对假人执行指定操作";
      };
   }

   public static String formatSeconds(int ticks) {
      double sec = (double)ticks / 20.0;
      return Math.abs(sec - Math.rint(sec)) < 1.0E-6
         ? String.valueOf((int)Math.rint(sec))
         : String.format(Locale.ROOT, "%.2f", sec).replaceAll("0+$", "").replaceAll("\\.$", "");
   }

   public String buildCommand(String fakePlayerId, String executorName) {
      return this.buildCommand(fakePlayerId, executorName, Double.NaN, Double.NaN, Double.NaN);
   }

   public String buildCommand(String fakePlayerId, String executorName, double lookX, double lookY, double lookZ) {
      if (fakePlayerId == null || fakePlayerId.isBlank()) {
         return "";
      }
      String exec = executorName != null && !executorName.isBlank() ? executorName : "@s";
      String safeMode = this.mode == null ? "once" : this.mode;
      return switch (this.cmd) {
         case "attack", "use", "jump", "drop", "dropStack" -> switch (safeMode) {
            case "continuous" -> "player " + fakePlayerId + " " + this.cmd + " continuous";
            case "interval" -> "player " + fakePlayerId + " " + this.cmd + " interval " + Math.max(1, this.ticks);
            default -> "player " + fakePlayerId + " " + this.cmd + " once";
         };
         case "dropAll" -> "player " + fakePlayerId + " dropStack all";
         case "sneak", "unsneak", "sprint", "unsprint", "stop", "swapHands", "mount", "dismount", "kill" ->
            "player " + fakePlayerId + " " + this.cmd;
         case "look" -> Double.isFinite(lookX) && Double.isFinite(lookY) && Double.isFinite(lookZ)
            ? String.format(Locale.ROOT, "player %s look at %.2f %.2f %.2f", fakePlayerId, lookX, lookY, lookZ)
            : "player " + fakePlayerId + " look at <你的坐标 X Y Z>";
         case "tp_to_fake" -> "tp " + exec + " " + fakePlayerId;
         case "tp_here" -> "tp " + fakePlayerId + " " + exec;
         case "open_inv" -> "player " + fakePlayerId + " inventory";
         case "custom" -> (this.customCommand == null ? "" : this.customCommand)
            .replace("{name}", fakePlayerId)
            .replace("<name>", fakePlayerId)
            .replace("{executor}", exec)
            .replaceAll("^/", "");
         default -> "player " + fakePlayerId + " " + this.cmd;
      };
   }

   public static List<QuickActionEntry> createDefaults() {
      List<QuickActionEntry> list = new ArrayList<>();
      list.add(new QuickActionEntry("attack", "左键攻击", "#FFFFFF", "interval", 10, 0));
      list.add(new QuickActionEntry("use", "右键使用", "#E0E0E0", "continuous", 20, 1));
      list.add(new QuickActionEntry("jump", "跳跃", "#C0C0C0", "once", 20, 2));
      list.add(new QuickActionEntry("sneak", "潜行", "#C0C0C0", "once", 20, 3));
      list.add(new QuickActionEntry("sprint", "疾跑", "#C0C0C0", "once", 20, 4));
      list.add(new QuickActionEntry("stop", "停止动作", "#FFFFFF", "once", 20, 5));
      list.add(new QuickActionEntry("drop", "丢弃单个", "#A0A0A0", "once", 20, 6));
      list.add(new QuickActionEntry("dropStack", "丢弃整组", "#A0A0A0", "once", 20, 7));
      list.add(new QuickActionEntry("swapHands", "交换主副手", "#C0C0C0", "once", 20, 8));
      list.add(new QuickActionEntry("look", "看向我", "#E0E0E0", "once", 20, 9));
      list.add(new QuickActionEntry("tp_here", "传送到我", "#E0E0E0", "once", 20, 10));
      return list;
   }
}
