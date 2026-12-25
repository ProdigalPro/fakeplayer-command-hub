# 假人综合管理中枢 · 开放扩展接口文档 (Extension API v1)

> **API Package**: `com.fakeplayermanager.api`  
> **API Version**: `1` (`FakePlayerHubApi.API_VERSION`)  
> **Fabric Entrypoint Key**: `"fakeplayer-manager"`

本文档面向希望将**其他假人模组、AI 机器人模组、Carpet 扩展模组或自动化模组**接入「假人综合管理中枢（FakePlayer Command Hub）」的开发者。  
This guide explains how third-party Fabric mods can seamlessly integrate custom fake-player backends, custom quick actions, and lifecycle listeners into FakePlayer Command Hub without mixins or reflection.

---

## 1. 注册 Fabric Entrypoint / Registering Your Plugin

在你的模组 `fabric.mod.json` 中声明 `"fakeplayer-manager"` 入口点（推荐作为可选集成，无需强制依赖）：

```json
{
  "entrypoints": {
    "fakeplayer-manager": [
      "com.example.mybotmod.MyBotHubPlugin"
    ]
  },
  "suggests": {
    "fakeplayer-manager": ">=1.0.0"
  }
}
```

实现 `FakePlayerHubPlugin` 接口：

```java
package com.example.mybotmod;

import com.fakeplayermanager.api.FakePlayerHubApi;
import com.fakeplayermanager.api.FakePlayerHubPlugin;

public final class MyBotHubPlugin implements FakePlayerHubPlugin {
    @Override
    public void onHubInitialize(FakePlayerHubApi api) {
        api.registerBackend(new MyCustomBotBackend());
        api.registerActionProvider(new MyCustomActionProvider());
        api.registerEventListener(new MyBotAuditListener());
    }
}
```

> 也可以在任意初始化阶段直接调用 `FakePlayerHubApi.getInstance()` 动态注册或查询。

---

## 2. 接入自定义假人引擎 (`FakePlayerBackend`)

内置的 Carpet 后端以优先级 `0` 自动注册。第三方模组可注册更高优先级（默认 `100`）或并行后端，用于识别自有假人实体、自定义权限判断、派遣、召回与中止动作：

```java
package com.example.mybotmod;

import com.fakeplayermanager.api.FakePlayerBackend;
import com.fakeplayermanager.model.FakePlayerProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class MyCustomBotBackend implements FakePlayerBackend {
    @Override
    public String getId() {
        return "my-bot-engine";
    }

    @Override
    public String getDisplayName() {
        return "My Bot Engine";
    }

    @Override
    public int getPriority() {
        return 100; // Evaluated before built-in Carpet backend (0)
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean isFakePlayer(ServerPlayer player) {
        return player instanceof MyBotEntity;
    }

    @Override
    public boolean canOperate(MinecraftServer server, ServerPlayer actor) {
        return actor.hasPermissions(2);
    }

    @Override
    public boolean summon(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
        // Return true if handled by your engine, or false to fall through to Carpet
        return MyBotSpawner.spawnAt(server, profile.id, profile.dimension, profile.x(), profile.y(), profile.z());
    }

    @Override
    public boolean recall(MinecraftServer server, ServerPlayer actor, String targetId) {
        return MyBotSpawner.despawn(server, targetId);
    }

    @Override
    public boolean stopActions(MinecraftServer server, ServerPlayer actor, String targetId) {
        return MyBotSpawner.stopAllTasks(server, targetId);
    }
}
```

---

## 3. 注册自定义快捷指令处理器 (`HubActionProvider`)

当玩家在管理中枢或假人背包点击快捷指令时，服务端会先遍历所有已注册的 `HubActionProvider`：

```java
package com.example.mybotmod;

import com.fakeplayermanager.api.HubActionProvider;
import com.fakeplayermanager.model.QuickActionEntry;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class MyCustomActionProvider implements HubActionProvider {
    @Override
    public String getProviderId() {
        return "my-bot-actions";
    }

    @Override
    public List<QuickActionEntry> getSuggestedQuickActions() {
        return List.of(
            new QuickActionEntry("mybot:follow", "跟随我", "#5BA8FF", "once", 20, 0)
        );
    }

    @Override
    public boolean canHandleAction(String actionCmd) {
        return actionCmd != null && actionCmd.startsWith("mybot:");
    }

    @Override
    public boolean executeAction(MinecraftServer server, ServerPlayer actor, ServerPlayer target, QuickActionEntry action) {
        if ("mybot:follow".equals(action.cmd) && target != null) {
            MyBotTasks.startFollowing(target, actor);
            return true;
        }
        return false;
    }
}
```

---

## 4. 监听假人生命周期事件 (`HubEventListener`)

所有回调方法均提供空默认实现，按需覆写即可：

```java
package com.example.mybotmod;

import com.fakeplayermanager.api.HubEventListener;
import com.fakeplayermanager.model.FakePlayerProfile;
import com.fakeplayermanager.model.QuickActionEntry;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class MyBotAuditListener implements HubEventListener {
    @Override
    public void onFakePlayerSummoned(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile) {
        // Triggered whenever a profile is summoned through the Hub
    }

    @Override
    public void onFakePlayerRecalled(MinecraftServer server, ServerPlayer actor, String targetId) {
        // Triggered whenever a fake player is recalled
    }

    @Override
    public void onProfileSaved(MinecraftServer server, ServerPlayer actor, FakePlayerProfile profile, String overwriteMode) {
        // Triggered after creating/updating a shared profile
    }

    @Override
    public void onProfileDeleted(MinecraftServer server, ServerPlayer actor, FakePlayerProfile removed, boolean alsoRecalled) {
        // Triggered after deleting a shared profile
    }

    @Override
    public void onInventoryOpened(MinecraftServer server, ServerPlayer viewer, UUID targetUuid, String targetId, boolean offline) {
        // Triggered when live or offline inventory is opened
    }

    @Override
    public void onQuickActionExecuted(MinecraftServer server, ServerPlayer actor, String targetId, QuickActionEntry action) {
        // Triggered after a Quick Action completes
    }
}
```

---

## 5. 只读状态查询 / Querying Hub State

```java
FakePlayerHubApi api = FakePlayerHubApi.getInstance();
var onlineBots = api.getOnlineFakePlayers(server);
var savedProfiles = api.getSavedProfiles();
var profile = api.findProfileById("Fake_1");
```
