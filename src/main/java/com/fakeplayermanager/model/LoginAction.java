package com.fakeplayermanager.model;

public class LoginAction {
   public String type = "attack";
   public String mode = "once";
   public int ticks = 10;
   public String customCmd = "";

   public LoginAction() {
   }

   public LoginAction(String type, String mode, int ticks) {
      this.type = type;
      this.mode = mode;
      this.ticks = ticks;
   }

   public LoginAction copy() {
      LoginAction a = new LoginAction(this.type, this.mode, this.ticks);
      a.customCmd = this.customCmd;
      return a;
   }

   public String toPlayerCommand(String playerName) {
      if ("custom".equalsIgnoreCase(this.type)) {
         return this.customCmd != null && !this.customCmd.isBlank()
            ? this.customCmd.replace("{name}", playerName).replace("<name>", playerName)
            : null;
      } else if ("sneak".equalsIgnoreCase(this.type) || "sprint".equalsIgnoreCase(this.type) || "stop".equalsIgnoreCase(this.type)) {
         return "player " + playerName + " " + this.type;
      } else if ("drop".equalsIgnoreCase(this.type) || "dropStack".equalsIgnoreCase(this.type)) {
         return "player " + playerName + " " + this.type + " all";
      } else {
         String safeMode = this.mode == null ? "once" : this.mode;
         return switch (safeMode) {
            case "continuous" -> "player " + playerName + " " + this.type + " continuous";
            case "interval" -> "player " + playerName + " " + this.type + " interval " + Math.max(1, this.ticks);
            default -> "player " + playerName + " " + this.type + " once";
         };
      }
   }

   public String describeShort() {
      if ("custom".equalsIgnoreCase(this.type)) {
         return "自定义指令";
      }
      String base = QuickActionEntry.commandDisplayName(this.type);
      if ("interval".equals(this.mode)) {
         return base + "（每 " + this.ticks + " 刻）";
      } else if ("continuous".equals(this.mode)) {
         return base + "（持续）";
      }
      return base;
   }
}
