package com.fakeplayermanager.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FpmSyncSnapshot {
   public int schemaVersion = 5;
   public long revision = 0L;
   public boolean carpetInstalled = false;
   public Map<String, Boolean> detectedMods = new LinkedHashMap<>();
   public List<String> dimensions = new ArrayList<>();
   public int nextNumericId = 1;
   public ServerSettingsData settings = new ServerSettingsData();
   public Map<String, NameMappingEntry> names = new LinkedHashMap<>();
   public List<FakePlayerProfile> profiles = new ArrayList<>();
   public List<OnlineFakePlayerInfo> online = new ArrayList<>();
   public List<QuickActionEntry> quickActions = new ArrayList<>();
   public List<AuditEntry> recentAudit = new ArrayList<>();
   public int viewerPermissionLevel = 0;
   public boolean canUsePlayerCommand = false;
}
