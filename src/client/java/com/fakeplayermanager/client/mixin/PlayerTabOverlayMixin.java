package com.fakeplayermanager.client.mixin;

import com.fakeplayermanager.client.config.ClientConfig;
import com.fakeplayermanager.client.state.ClientStateCache;
import com.fakeplayermanager.model.OnlineFakePlayerInfo;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({PlayerTabOverlay.class})
public abstract class PlayerTabOverlayMixin {
   @Inject(
      method = {"getNameForDisplay"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void fpm$enhanceFakePlayerTabEntry(PlayerInfo playerInfo, CallbackInfoReturnable<Component> cir) {
      if (playerInfo == null || playerInfo.getProfile() == null) {
         return;
      }
      ClientConfig cfg = ClientConfig.get();
      if (!cfg.tabChineseNamesEnabled && !cfg.tabShowVitals) {
         return;
      }

      UUID uuid = playerInfo.getProfile().id();
      String name = playerInfo.getProfile().name();
      OnlineFakePlayerInfo onlineInfo = ClientStateCache.getOnlineInfoForTab(uuid, name);
      String fakeDisplay = cfg.tabChineseNamesEnabled ? ClientStateCache.getFakeDisplayNameForTab(uuid, name) : null;
      if (onlineInfo == null && (fakeDisplay == null || fakeDisplay.isBlank())) {
         return;
      }

      Component original = (Component)cir.getReturnValue();
      MutableComponent result;
      if (fakeDisplay != null && !fakeDisplay.isBlank()) {
         result = original != null
            ? Component.literal(fakeDisplay).withStyle(original.getStyle())
            : Component.literal(fakeDisplay);
      } else {
         result = original != null ? original.copy() : Component.literal(name);
      }

      // Append live HP & Food vitals cleanly in Tab list (uses universal MC bitmap symbols)
      if (cfg.tabShowVitals && onlineInfo != null) {
         int hp = Math.max(0, Math.round(onlineInfo.health));
         int food = Math.max(0, onlineInfo.food);
         ChatFormatting hpColor = hp <= 6 ? ChatFormatting.RED : (hp <= 12 ? ChatFormatting.YELLOW : ChatFormatting.LIGHT_PURPLE);
         ChatFormatting foodColor = food <= 6 ? ChatFormatting.RED : ChatFormatting.GOLD;
         result.append(Component.literal(" "));
         result.append(Component.literal("❤" + hp).withStyle(hpColor));
         result.append(Component.literal(" "));
         result.append(Component.literal("饱" + food).withStyle(foodColor));
      }

      cir.setReturnValue(result);
   }
}
