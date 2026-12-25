package com.fakeplayermanager.api;

/**
 * Fabric entrypoint interface for external mods integrating with FakePlayer Command Hub.
 * <p>
 * Declare in your mod's {@code fabric.mod.json}:
 * <pre>{@code
 * "entrypoints": {
 *   "fakeplayer-manager": [
 *     "com.example.mybotmod.MyBotHubPlugin"
 *   ]
 * }
 * }</pre>
 */
@FunctionalInterface
public interface FakePlayerHubPlugin {
   void onHubInitialize(FakePlayerHubApi api);
}
