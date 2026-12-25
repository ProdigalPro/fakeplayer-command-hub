package com.fakeplayermanager.server;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.ModCompat;
import com.fakeplayermanager.api.FakePlayerBackend;
import com.fakeplayermanager.api.FakePlayerHubApi;
import com.fakeplayermanager.model.FakePlayerProfile;
import com.mojang.brigadier.tree.CommandNode;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class CarpetBridge {
   private CarpetBridge() {
   }

   /**
    * Creates the default built-in Carpet Mod backend registered into {@link FakePlayerHubApi}.
    */
   public static FakePlayerBackend createDefaultBackend() {
      return new FakePlayerBackend() {
         @Override
         public String getId() {
            return "carpet";
         }

         @Override
         public String getDisplayName() {
            return "Carpet Mod";
         }

         @Override
         public int getPriority() {
            return 0;
         }

         @Override
         public boolean isAvailable() {
            return ModCompat.isCarpetLoaded();
         }

         @Override
         public boolean isFakePlayer(ServerPlayer player) {
            return isCarpetFakePlayer(player);
         }

         @Override
         public boolean canOperate(MinecraftServer server, ServerPlayer actor) {
            return canUseCarpetPlayerCommand(server, actor);
         }

         @Override
         public boolean summon(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
            return executeCommandAs(server, actor, buildSpawnCommand(profile));
         }

         @Override
         public boolean recall(MinecraftServer server, ServerPlayer actor, String targetId) {
            return executeCommandAs(server, actor, "player " + targetId + " kill");
         }

         @Override
         public boolean stopActions(MinecraftServer server, ServerPlayer actor, String targetId) {
            return executeCommandAs(server, actor, "player " + targetId + " stop");
         }

         @Override
         public boolean executeCommand(MinecraftServer server, ServerPlayer actor, String rawCommand) {
            return executeCommandAs(server, actor, rawCommand);
         }
      };
   }

   public static boolean isFakePlayer(ServerPlayer player) {
      return FakePlayerHubApi.isAnyFakePlayer(player);
   }

   public static boolean isCarpetFakePlayer(ServerPlayer player) {
      if (player == null) {
         return false;
      }
      for (Class<?> cls = player.getClass(); cls != null && cls != Object.class; cls = cls.getSuperclass()) {
         String name = cls.getName();
         if (name.equals("carpet.patches.EntityPlayerMPFake") || name.endsWith(".EntityPlayerMPFake")) {
            return true;
         }
      }
      return false;
   }

   /**
    * Queries all registered {@link FakePlayerBackend} engines (including Carpet's Brigadier `/player` node).
    */
   public static boolean canUsePlayerCommand(MinecraftServer server, ServerPlayer player) {
      return FakePlayerHubApi.canAnyOperate(server, player);
   }

   public static boolean canUseCarpetPlayerCommand(MinecraftServer server, ServerPlayer player) {
      if (server == null || player == null || !ModCompat.isCarpetLoaded()) {
         return false;
      }
      try {
         CommandNode<CommandSourceStack> playerNode = server.getCommands().getDispatcher().getRoot().getChild("player");
         if (playerNode != null && playerNode.canUse(player.createCommandSourceStack())) {
            return true;
         }
      } catch (Exception e) {
         FakePlayerManagerMod.LOGGER.debug("Command tree check failed: {}", e.getMessage());
      }
      return FpmServerManager.getPermissionLevel(player) >= 2;
   }

   public static String buildSpawnCommand(FakePlayerProfile profile) {
      String id = profile.id == null ? "" : profile.id.trim();
      String dim = profile.dimension != null && !profile.dimension.isBlank() ? profile.dimension : "minecraft:overworld";
      String gm = profile.gameMode != null && !profile.gameMode.isBlank() ? profile.gameMode.toLowerCase(Locale.ROOT) : "survival";
      return String.format(
         Locale.ROOT,
         "player %s spawn at %.3f %.3f %.3f facing %.3f %.3f in %s in %s",
         id, profile.x(), profile.y(), profile.z(), profile.yaw, profile.pitch, dim, gm
      );
   }

   public static boolean tryOpenGcaInventory(ServerPlayer viewer, ServerPlayer target) {
      if (viewer == null || target == null || !ModCompat.isGcaLoaded()) {
         return false;
      }
      try {
         Class<?> iGcaPlayer = Class.forName("dev.dubhe.gugle.carpet.tools.player.IGcaPlayer");
         if (!iGcaPlayer.isInstance(target)) {
            return false;
         }
         Object invContainer = iGcaPlayer.getMethod("getInventoryContainer").invoke(target);
         Class<?> menuCls = Class.forName("dev.dubhe.gugle.carpet.tools.player.PlayerInventoryMenu");
         var ctor = menuCls.getConstructor(int.class, Inventory.class, Container.class);
         SimpleMenuProvider provider = new SimpleMenuProvider(
            (syncId, viewerInv, p) -> {
               try {
                  return (AbstractContainerMenu)ctor.newInstance(syncId, viewerInv, invContainer);
               } catch (Exception e) {
                  return null;
               }
            },
            Component.literal(target.getGameProfile().name() + " Inventory")
         );
         return viewer.openMenu(provider).isPresent();
      } catch (Exception e) {
         FakePlayerManagerMod.LOGGER.debug("GCA inventory fallback skipped: {}", e.getMessage());
         return false;
      }
   }

   public static boolean executeCommandAs(MinecraftServer server, ServerPlayer actor, String rawCommand) {
      if (server == null || actor == null || rawCommand == null || rawCommand.isBlank()) {
         return false;
      }
      String cmd = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;
      try {
         CommandSourceStack source = actor.createCommandSourceStack();
         // In singleplayer with Creative/Cheats/Owner, ensure command execution is not blocked by stale source perms
         if (server.isSingleplayer() && FpmServerManager.getPermissionLevel(actor) >= 4) {
            source = source.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER);
         }
         server.getCommands().performPrefixedCommand(source, cmd);
         return true;
      } catch (Exception e) {
         FakePlayerManagerMod.LOGGER.warn("Failed to execute command '{}' as {}: {}", cmd, actor.getGameProfile().name(), e.getMessage());
         return false;
      }
   }
}
