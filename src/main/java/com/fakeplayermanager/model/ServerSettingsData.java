package com.fakeplayermanager.model;

public class ServerSettingsData {
   // Default true so creative/OP players aren't blocked unexpectedly; admins can restrict in Settings
   public boolean allowCreativeFakePlayers = true;
   public boolean allowOpFakePlayers = true;

   public ServerSettingsData copy() {
      ServerSettingsData s = new ServerSettingsData();
      s.allowCreativeFakePlayers = this.allowCreativeFakePlayers;
      s.allowOpFakePlayers = this.allowOpFakePlayers;
      return s;
   }
}
