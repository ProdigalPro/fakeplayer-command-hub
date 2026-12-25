package com.fakeplayermanager.api;

import com.fakeplayermanager.model.FakePlayerProfile;
import com.fakeplayermanager.model.QuickActionEntry;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lifecycle event observer interface for FakePlayer Command Hub.
 * Register via {@link FakePlayerHubApi#registerEventListener(HubEventListener)}.
 */
public interface HubEventListener {
   default void onFakePlayerSummoned(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
   }

   default void onFakePlayerRecalled(MinecraftServer server, ServerPlayer actor, String targetId) {
   }

   default void onProfileSaved(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile, String overwriteMode) {
   }

   default void onProfileDeleted(MinecraftServer server, ServerPlayer actor, FakePlayerProfile removed, boolean alsoRecalled) {
   }

   default void onInventoryOpened(MinecraftServer server, ServerPlayer viewer, UUID targetUuid, String targetId, boolean offline) {
   }

   default void onQuickActionExecuted(MinecraftServer server, ServerPlayer actor, String targetId, QuickActionEntry action) {
   }
}
