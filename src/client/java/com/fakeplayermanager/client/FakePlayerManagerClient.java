package com.fakeplayermanager.client;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.config.SilencedMessageLog;
import com.fakeplayermanager.client.config.ThemeManager;
import com.fakeplayermanager.client.gui.FakeInventoryScreen;
import com.fakeplayermanager.client.gui.FakePlayerManagerScreen;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.menu.FakePlayerMenus;
import com.fakeplayermanager.network.FpmPayloads;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.AllowGame;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class FakePlayerManagerClient implements ClientModInitializer {
   public static KeyMapping OPEN_MANAGER_KEY;

   public void onInitializeClient() {
      ClientConfig.load();
      ThemeManager.reload();
      SilencedMessageLog.ensureLoaded();
      com.fakeplayermanager.menu.FakeInventoryMenu.clientEnderOnLeftSupplier =
         () -> "left_below_quick".equals(ClientConfig.get().enderDrawerPosition);
      Category category = Category.register(Identifier.fromNamespaceAndPath("fakeplayer-manager", "category"));
      OPEN_MANAGER_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.fakeplayer-manager.open", Type.KEYSYM, 296, category));
      MenuScreens.register(FakePlayerMenus.FAKE_INVENTORY, FakeInventoryScreen::new);
      ClientPlayNetworking.registerGlobalReceiver(
         FpmPayloads.SyncS2CPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> ClientStateCache.onFullSync(payload.snapshotJson()))
      );
      ClientPlayNetworking.registerGlobalReceiver(
         FpmPayloads.DeltaOnlineS2CPayload.TYPE,
         (payload, ctx) -> ctx.client().execute(() -> ClientStateCache.onDeltaOnline(payload.onlineJson(), payload.revision()))
      );
      ClientPlayNetworking.registerGlobalReceiver(
         FpmPayloads.ActionFeedbackS2CPayload.TYPE,
         (payload, ctx) -> ctx.client().execute(() -> ClientStateCache.onFeedback(payload.category(), payload.success(), payload.message()))
      );
      ClientPlayNetworking.registerGlobalReceiver(
         FpmPayloads.VerifyInventoryResultS2CPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> ClientStateCache.onVerifyInventoryResult(payload))
      );
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> client.execute(() -> {
            ClientStateCache.sendHello();
            if (FakePlayerManagerMod.versionMismatchMessage != null && client.player != null) {
               client.gui.chatListener().handleSystemMessage(Component.literal("§c[假人综合管理中枢] " + FakePlayerManagerMod.versionMismatchMessage), false);
            }
         }));
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> client.execute(ClientStateCache::resetOnDisconnect));
      ClientReceiveMessageEvents.ALLOW_GAME
         .register((AllowGame)(message, overlay) -> overlay ? true : SilencedMessageLog.shouldAllowIncomingGameMessage(message.getString()));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         ClientStateCache.tickVerification();

         while (OPEN_MANAGER_KEY.consumeClick()) {
            if (client.gui.screen() instanceof FakePlayerManagerScreen) {
               client.gui.setScreen(null);
            } else {
               client.gui.setScreen(new FakePlayerManagerScreen());
            }
         }
      });
   }
}
