package com.fakeplayermanager.api;

import com.fakeplayermanager.model.QuickActionEntry;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Extension port for third-party mods to register custom Quick Action types and server handlers.
 * <p>
 * When a player triggers a Quick Action whose {@link QuickActionEntry#cmd} matches
 * {@link #canHandleAction(String)}, {@link #executeAction} is invoked directly on the server thread
 * before falling back to command execution.
 */
public interface HubActionProvider {
   /** Unique provider identifier, e.g. {@code "carpet-tis-extension"}. */
   String getProviderId();

   /** Optional suggested quick actions that external tooling or presets may inspect. */
   default List<QuickActionEntry> getSuggestedQuickActions() {
      return List.of();
   }

   /** Returns {@code true} if this provider handles {@link QuickActionEntry#cmd}. */
   boolean canHandleAction(String actionCmd);

   /**
    * Executes the custom action on the server.
    *
    * @return {@code true} if handled (suppresses default command dispatch)
    */
   boolean executeAction(MinecraftServer server, ServerPlayer actor, ServerPlayer targetFakePlayer, QuickActionEntry action);
}
