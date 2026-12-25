package com.fakeplayermanager.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public final class FpmGson {
   public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   public static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();

   private FpmGson() {
   }
}
