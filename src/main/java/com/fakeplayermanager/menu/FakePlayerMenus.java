package com.fakeplayermanager.menu;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class FakePlayerMenus {
   public static final ExtendedMenuType<FakeInventoryMenu, FakeInventoryOpenData> FAKE_INVENTORY = Registry.register(
      BuiltInRegistries.MENU,
      Identifier.fromNamespaceAndPath("fakeplayer-manager", "fake_inventory"),
      new ExtendedMenuType<>(FakeInventoryMenu::new, FakeInventoryOpenData.STREAM_CODEC)
   );

   private FakePlayerMenus() {
   }

   public static void init() {
   }
}
