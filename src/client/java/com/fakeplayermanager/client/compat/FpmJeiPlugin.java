package com.fakeplayermanager.client.compat;

import com.fakeplayermanager.client.gui.FakeInventoryScreen;
import com.fakeplayermanager.client.gui.FakePlayerManagerScreen;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;

/**
 * Optional JEI integration plugin (loaded only when JEI is installed).
 * 1. Reports exact 1:1 screen-space bounds of open floating Ender Chest / Quick Action drawers
 *    in `FakeInventoryScreen` so JEI never overlaps them.
 * 2. Registers an `IScreenHandler` for `FakePlayerManagerScreen` in Minimalist 2-column mode
 *    so JEI displays cleanly on the side without clipping the manager window!
 */
public final class FpmJeiPlugin implements IModPlugin {
   private static final Identifier PLUGIN_UID = Identifier.fromNamespaceAndPath("fakeplayer-manager", "jei_plugin");

   @Override
   public Identifier getPluginUid() {
      return PLUGIN_UID;
   }

   @Override
   public void registerGuiHandlers(IGuiHandlerRegistration registration) {
      registration.addGuiContainerHandler(FakeInventoryScreen.class, new IGuiContainerHandler<>() {
         @Override
         public List<Rect2i> getGuiExtraAreas(FakeInventoryScreen screen) {
            return screen.getJeiExtraAreas();
         }
      });

      registration.addGuiScreenHandler(FakePlayerManagerScreen.class, screen -> {
         if (!screen.shouldShowJei()) {
            return null;
         }
         int guiLeft = screen.getGuiScreenLeft();
         int guiTop = screen.getGuiScreenTop();
         int guiXSize = screen.getGuiScreenWidth();
         int guiYSize = screen.getGuiScreenHeight();
         int screenW = screen.width;
         int screenH = screen.height;
         if (guiXSize <= 0 || guiYSize <= 0 || screenW <= 0 || screenH <= 0) {
            return null;
         }
         return new IGuiProperties() {
            @Override
            public Class<? extends Screen> screenClass() {
               return FakePlayerManagerScreen.class;
            }

            @Override
            public int guiLeft() {
               return guiLeft;
            }

            @Override
            public int guiTop() {
               return guiTop;
            }

            @Override
            public int guiXSize() {
               return guiXSize;
            }

            @Override
            public int guiYSize() {
               return guiYSize;
            }

            @Override
            public int screenWidth() {
               return screenW;
            }

            @Override
            public int screenHeight() {
               return screenH;
            }
         };
      });
   }
}
