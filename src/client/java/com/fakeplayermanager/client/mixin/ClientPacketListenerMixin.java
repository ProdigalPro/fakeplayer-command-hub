package com.fakeplayermanager.client.mixin;

import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.gui.FakePlayerDisambiguateScreen;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import com.fakeplayermanager.server.FpmServerManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
   @Inject(
      method = "handleOpenScreen",
      at = @At("HEAD"),
      cancellable = true
   )
   private void fpm$fallbackInterceptOpenScreen(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
      if (ClientStateCache.isServerComponentPresent() || !ClientConfig.get().interceptFakeInventory) {
         return;
      }
      MenuType<?> type = packet.getType();
      boolean chestLike = type == MenuType.GENERIC_9x3
         || type == MenuType.GENERIC_9x4
         || type == MenuType.GENERIC_9x5
         || type == MenuType.GENERIC_9x6;
      if (!chestLike) {
         return;
      }

      String title = packet.getTitle() != null ? packet.getTitle().getString() : "";
      String titleLower = title.toLowerCase(Locale.ROOT);
      if (title.isBlank() || titleLower.contains("shulker") || title.contains("潜影盒")) {
         return;
      }

      List<OnlineFakePlayerInfo> matches = new ArrayList<>();
      for (OnlineFakePlayerInfo info : ClientStateCache.getOnlineFakePlayers()) {
         if (info.id != null && !info.id.isBlank() && FpmServerManager.matchesWordBoundary(title, info.id)) {
            matches.add(info);
         }
      }

      if (matches.size() > 1) {
         Minecraft mc = Minecraft.getInstance();
         mc.execute(() -> mc.gui.setScreen(new FakePlayerDisambiguateScreen(
            matches,
            chosen -> {
               ClientStateCache.setBanner("已选择假人 " + chosen.getDisplayResolved() + " (" + chosen.id + ")", false);
               MenuScreens.create(packet.getType(), mc, packet.getContainerId(), packet.getTitle());
            },
            () -> MenuScreens.create(packet.getType(), mc, packet.getContainerId(), packet.getTitle())
         )));
         ci.cancel();
      }
   }
}
