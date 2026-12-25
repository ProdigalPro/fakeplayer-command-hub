package com.fakeplayermanager.model;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class FakePlayerProfile {
   public String id = "";
   public int numericId = 0;
   public String uuid = "";
   public String display = "";
   public String dimension = "minecraft:overworld";
   public double[] pos = new double[]{0.0, 64.0, 0.0};
   public double yaw = 0.0;
   public double pitch = 0.0;
   public String gameMode = "survival";
   public boolean op = false;
   public List<LoginAction> actions = new ArrayList<>();
   public String note = "";
   public String owner = "";
   public long savedAt = 0L;

   public FakePlayerProfile copy() {
      FakePlayerProfile p = new FakePlayerProfile();
      p.id = this.id;
      p.numericId = this.numericId;
      p.uuid = this.uuid;
      p.display = this.display;
      p.dimension = this.dimension;
      p.pos = this.pos != null && this.pos.length == 3 ? new double[]{this.pos[0], this.pos[1], this.pos[2]} : new double[]{0.0, 64.0, 0.0};
      p.yaw = this.yaw;
      p.pitch = this.pitch;
      p.gameMode = this.gameMode;
      p.op = this.op;
      p.actions = new ArrayList<>();
      if (this.actions != null) {
         for (LoginAction a : this.actions) {
            p.actions.add(a.copy());
         }
      }
      p.note = this.note;
      p.owner = this.owner;
      p.savedAt = this.savedAt;
      return p;
   }

   public String getDisplayResolved() {
      if (this.display != null && !this.display.isBlank()) {
         return this.display.trim();
      } else if (this.numericId > 0) {
         return "假人_" + this.numericId;
      } else {
         return this.id != null && !this.id.isBlank() ? this.id : "假人_1";
      }
   }

   public double x() {
      return this.pos != null && this.pos.length > 0 ? this.pos[0] : 0.0;
   }

   public double y() {
      return this.pos != null && this.pos.length > 1 ? this.pos[1] : 64.0;
   }

   public double z() {
      return this.pos != null && this.pos.length > 2 ? this.pos[2] : 0.0;
   }

   public void setPos(double x, double y, double z) {
      this.pos = new double[]{x, y, z};
   }

   public String formatCoords() {
      return String.format(Locale.ROOT, "%.2f, %.2f, %.2f", this.x(), this.y(), this.z());
   }

   public String formatFacing() {
      return String.format(Locale.ROOT, "左右 %.1f°  上下 %.1f°", this.yaw, this.pitch);
   }

   public static UUID offlineUuidForName(String name) {
      return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
   }

   public static String validateYawPitch(double yaw, double pitch) {
      if (Double.isNaN(yaw) || Double.isInfinite(yaw) || yaw < -180.0 || yaw >= 180.0) {
         return "左右朝向必须在 [-180, 180) 范围内";
      }
      if (Double.isNaN(pitch) || Double.isInfinite(pitch) || pitch < -90.0 || pitch > 90.0) {
         return "上下朝向必须在 [-90, 90] 范围内";
      }
      return null;
   }

   public static String validateCoordinate(double v, String axis) {
      return !Double.isNaN(v) && !Double.isInfinite(v) && Math.abs(v) <= 3.0E7 ? null : axis + " 坐标无效";
   }

   public static String formatDimensionName(String dimId) {
      if (dimId == null || dimId.isBlank()) {
         return "未知";
      }
      return switch (dimId) {
         case "minecraft:overworld" -> "主世界";
         case "minecraft:the_nether" -> "下界";
         case "minecraft:the_end" -> "末地";
         default -> {
            int colon = dimId.indexOf(':');
            yield colon >= 0 ? dimId.substring(colon + 1) : dimId;
         }
      };
   }

   public static String formatGameModeName(String mode) {
      if (mode == null) {
         return "生存";
      }
      return switch (mode.toLowerCase(Locale.ROOT)) {
         case "creative" -> "创造";
         case "adventure" -> "冒险";
         case "spectator" -> "旁观";
         default -> "生存";
      };
   }
}
