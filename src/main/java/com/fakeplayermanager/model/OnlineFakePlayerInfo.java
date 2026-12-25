package com.fakeplayermanager.model;

import java.util.Locale;

public class OnlineFakePlayerInfo {
   public String uuid = "";
   public String id = "";
   public int numericId = 0;
   public String display = "";
   public String dimension = "minecraft:overworld";
   public double x = 0.0;
   public double y = 64.0;
   public double z = 0.0;
   public double yaw = 0.0;
   public double pitch = 0.0;
   public float health = 20.0F;
   public float maxHealth = 20.0F;
   public int food = 20;
   public String gameMode = "survival";
   public boolean op = false;
   public String activeAction = "待机";
   public long onlineSince = 0L;
   public boolean positionKnown = true;
   public String lastKnownSummary = "";

   public String getDisplayResolved() {
      if (this.display != null && !this.display.isBlank()) {
         return this.display.trim();
      } else if (this.numericId > 0) {
         return "假人_" + this.numericId;
      } else {
         return this.id != null && !this.id.isBlank() ? this.id : "假人_1";
      }
   }

   public String formatCoords() {
      if (!this.positionKnown) {
         return this.lastKnownSummary != null && !this.lastKnownSummary.isBlank() ? "未知 (上次: " + this.lastKnownSummary + ")" : "未知 (未加载区块)";
      }
      return String.format(Locale.ROOT, "%.2f, %.2f, %.2f", this.x, this.y, this.z);
   }

   public String formatFacing() {
      return !this.positionKnown ? "未知" : String.format(Locale.ROOT, "左右 %.1f°  上下 %.1f°", this.yaw, this.pitch);
   }
}
