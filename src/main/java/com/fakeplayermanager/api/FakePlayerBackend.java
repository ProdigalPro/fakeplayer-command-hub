package com.fakeplayermanager.api;

import com.fakeplayermanager.model.FakePlayerProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Pluggable backend interface for fake-player engines.
 * <p>
 * Carpet Mod is registered automatically as the default built-in backend (priority {@code 0}).
 * Third-party fake-player or bot mods can implement this interface and register it via
 * {@link FakePlayerHubPlugin} ({@code "fakeplayer-manager"} Fabric entrypoint) or
 * {@link FakePlayerHubApi#registerBackend(FakePlayerBackend)}.
 */
public interface FakePlayerBackend {
   /** Unique backend identifier, e.g. {@code "carpet"} or {@code "my-bot-mod"}. */
   String getId();

   /** Human-readable display name shown in logs and the About screen. */
   String getDisplayName();

   /** Higher priority backends are evaluated first. Built-in Carpet backend uses {@code 0}. */
   default int getPriority() {
      return 100;
   }

   /** Whether this backend is currently loaded and ready to serve requests. */
   boolean isAvailable();

   /** Returns {@code true} if the given server player is a fake player managed by this backend. */
   boolean isFakePlayer(ServerPlayer player);

   /** Returns {@code true} if {@code actor} is permitted to manage fake players via this backend. */
   default boolean canOperate(MinecraftServer server, ServerPlayer actor) {
      return false;
   }

   /** Summons (spawns) a fake player using the given profile. Return {@code true} if handled. */
   default boolean summon(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
      return false;
   }

   /** Recalls (despawns/kills) an online fake player by ID. Return {@code true} if handled. */
   default boolean recall(MinecraftServer server, ServerPlayer actor, String targetId) {
      return false;
   }

   /** Stops all ongoing actions for an online fake player. Return {@code true} if handled. */
   default boolean stopActions(MinecraftServer server, ServerPlayer actor, String targetId) {
      return false;
   }

   /** Executes a raw fake-player command as {@code actor}. Return {@code true} if handled. */
   default boolean executeCommand(MinecraftServer server, ServerPlayer actor, String rawCommand) {
      return false;
   }
}
