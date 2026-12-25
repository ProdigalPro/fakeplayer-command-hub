package com.fakeplayermanager.model;

public class AuditEntry {
   public long at = 0L;
   public String by = "";
   public String byName = "";
   public String action = "";
   public String target = "";
   public String detail = "";

   public AuditEntry() {
   }

   public AuditEntry(long at, String by, String byName, String action, String target, String detail) {
      this.at = at;
      this.by = by;
      this.byName = byName;
      this.action = action;
      this.target = target;
      this.detail = detail;
   }
}
