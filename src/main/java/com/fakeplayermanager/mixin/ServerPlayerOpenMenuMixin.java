package com.fakeplayermanager.mixin;

import com.fakeplayermanager.server.FpmServerManager;
import java.util.OptionalInt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerOpenMenuMixin {
   @Inject(
      method = "openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;",
      at = @At("HEAD"),
      cancellable = true
   )
   private void fpm$interceptFakeInventoryOpen(MenuProvider provider, CallbackInfoReturnable<OptionalInt> cir) {
      ServerPlayer viewer = (ServerPlayer)(Object)this;
      FpmServerManager.InterceptMatch match = FpmServerManager.tryMatchInterceptableFakePlayer(viewer, provider);
      if (match != null) {
         OptionalInt opened = FpmServerManager.openFakeInventory(viewer, match.target(), match.sourceLabel());
         cir.setReturnValue(opened);
      }
   }
}
