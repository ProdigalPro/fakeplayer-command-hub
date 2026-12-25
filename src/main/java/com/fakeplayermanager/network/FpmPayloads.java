package com.fakeplayermanager.network;

import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;

public final class FpmPayloads {
   private static final int MAX_JSON_BYTES = 524288;

   private FpmPayloads() {
   }

   public static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("fakeplayer-manager", path);
   }

   public static void registerPayloads() {
      PayloadTypeRegistry<RegistryFriendlyByteBuf> c2s = PayloadTypeRegistry.serverboundPlay();
      c2s.register(HelloC2SPayload.TYPE, HelloC2SPayload.STREAM_CODEC);
      c2s.register(ProfileSaveC2SPayload.TYPE, ProfileSaveC2SPayload.STREAM_CODEC);
      c2s.register(ProfileDeleteC2SPayload.TYPE, ProfileDeleteC2SPayload.STREAM_CODEC);
      c2s.register(FakePlayerActionC2SPayload.TYPE, FakePlayerActionC2SPayload.STREAM_CODEC);
      c2s.register(QuickActionsSaveC2SPayload.TYPE, QuickActionsSaveC2SPayload.STREAM_CODEC);
      c2s.register(ServerSettingsUpdateC2SPayload.TYPE, ServerSettingsUpdateC2SPayload.STREAM_CODEC);
      c2s.register(ClientPrefsSyncC2SPayload.TYPE, ClientPrefsSyncC2SPayload.STREAM_CODEC);
      c2s.register(VerifyInventoryC2SPayload.TYPE, VerifyInventoryC2SPayload.STREAM_CODEC);

      PayloadTypeRegistry<RegistryFriendlyByteBuf> s2c = PayloadTypeRegistry.clientboundPlay();
      s2c.register(SyncS2CPayload.TYPE, SyncS2CPayload.STREAM_CODEC);
      s2c.register(DeltaOnlineS2CPayload.TYPE, DeltaOnlineS2CPayload.STREAM_CODEC);
      s2c.register(ActionFeedbackS2CPayload.TYPE, ActionFeedbackS2CPayload.STREAM_CODEC);
      s2c.register(VerifyInventoryResultS2CPayload.TYPE, VerifyInventoryResultS2CPayload.STREAM_CODEC);
   }

   public record ActionFeedbackS2CPayload(String category, boolean success, String message) implements CustomPacketPayload {
      public static final Type<ActionFeedbackS2CPayload> TYPE = new Type<>(FpmPayloads.id("s2c_feedback"));
      public static final StreamCodec<RegistryFriendlyByteBuf, ActionFeedbackS2CPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(32), ActionFeedbackS2CPayload::category,
         ByteBufCodecs.BOOL, ActionFeedbackS2CPayload::success,
         ByteBufCodecs.stringUtf8(4096), ActionFeedbackS2CPayload::message,
         ActionFeedbackS2CPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record ClientPrefsSyncC2SPayload(
      boolean interceptFakeInventory,
      boolean defaultOpenFakeEnder,
      boolean defaultOpenViewerEnder
   ) implements CustomPacketPayload {
      public static final Type<ClientPrefsSyncC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_client_prefs"));
      public static final StreamCodec<RegistryFriendlyByteBuf, ClientPrefsSyncC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.BOOL, ClientPrefsSyncC2SPayload::interceptFakeInventory,
         ByteBufCodecs.BOOL, ClientPrefsSyncC2SPayload::defaultOpenFakeEnder,
         ByteBufCodecs.BOOL, ClientPrefsSyncC2SPayload::defaultOpenViewerEnder,
         ClientPrefsSyncC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record DeltaOnlineS2CPayload(String onlineJson, long revision) implements CustomPacketPayload {
      public static final Type<DeltaOnlineS2CPayload> TYPE = new Type<>(FpmPayloads.id("s2c_delta_online"));
      public static final StreamCodec<RegistryFriendlyByteBuf, DeltaOnlineS2CPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(MAX_JSON_BYTES), DeltaOnlineS2CPayload::onlineJson,
         ByteBufCodecs.VAR_LONG, DeltaOnlineS2CPayload::revision,
         DeltaOnlineS2CPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record FakePlayerActionC2SPayload(String actionType, String targetId, String extraJson) implements CustomPacketPayload {
      public static final Type<FakePlayerActionC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_player_action"));
      public static final StreamCodec<RegistryFriendlyByteBuf, FakePlayerActionC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(64), FakePlayerActionC2SPayload::actionType,
         ByteBufCodecs.stringUtf8(128), FakePlayerActionC2SPayload::targetId,
         ByteBufCodecs.stringUtf8(MAX_JSON_BYTES), FakePlayerActionC2SPayload::extraJson,
         FakePlayerActionC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record HelloC2SPayload(
      String clientVersion,
      long lastRevision,
      boolean interceptFakeInventory,
      boolean defaultOpenFakeEnder,
      boolean defaultOpenViewerEnder
   ) implements CustomPacketPayload {
      public static final Type<HelloC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_hello"));
      public static final StreamCodec<RegistryFriendlyByteBuf, HelloC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(64), HelloC2SPayload::clientVersion,
         ByteBufCodecs.VAR_LONG, HelloC2SPayload::lastRevision,
         ByteBufCodecs.BOOL, HelloC2SPayload::interceptFakeInventory,
         ByteBufCodecs.BOOL, HelloC2SPayload::defaultOpenFakeEnder,
         ByteBufCodecs.BOOL, HelloC2SPayload::defaultOpenViewerEnder,
         HelloC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record ProfileDeleteC2SPayload(String profileId, boolean alsoKill) implements CustomPacketPayload {
      public static final Type<ProfileDeleteC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_profile_delete"));
      public static final StreamCodec<RegistryFriendlyByteBuf, ProfileDeleteC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(128), ProfileDeleteC2SPayload::profileId,
         ByteBufCodecs.BOOL, ProfileDeleteC2SPayload::alsoKill,
         ProfileDeleteC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record ProfileSaveC2SPayload(String profileJson, String overwriteMode) implements CustomPacketPayload {
      public static final Type<ProfileSaveC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_profile_save"));
      public static final StreamCodec<RegistryFriendlyByteBuf, ProfileSaveC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(MAX_JSON_BYTES), ProfileSaveC2SPayload::profileJson,
         ByteBufCodecs.stringUtf8(32), ProfileSaveC2SPayload::overwriteMode,
         ProfileSaveC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record QuickActionsSaveC2SPayload(String quickActionsJson) implements CustomPacketPayload {
      public static final Type<QuickActionsSaveC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_quick_actions_save"));
      public static final StreamCodec<RegistryFriendlyByteBuf, QuickActionsSaveC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(MAX_JSON_BYTES), QuickActionsSaveC2SPayload::quickActionsJson,
         QuickActionsSaveC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record ServerSettingsUpdateC2SPayload(boolean allowCreativeFakePlayers, boolean allowOpFakePlayers) implements CustomPacketPayload {
      public static final Type<ServerSettingsUpdateC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_settings_update"));
      public static final StreamCodec<RegistryFriendlyByteBuf, ServerSettingsUpdateC2SPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.BOOL, ServerSettingsUpdateC2SPayload::allowCreativeFakePlayers,
         ByteBufCodecs.BOOL, ServerSettingsUpdateC2SPayload::allowOpFakePlayers,
         ServerSettingsUpdateC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record SyncS2CPayload(String snapshotJson, boolean fullSync) implements CustomPacketPayload {
      public static final Type<SyncS2CPayload> TYPE = new Type<>(FpmPayloads.id("s2c_sync"));
      public static final StreamCodec<RegistryFriendlyByteBuf, SyncS2CPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(MAX_JSON_BYTES), SyncS2CPayload::snapshotJson,
         ByteBufCodecs.BOOL, SyncS2CPayload::fullSync,
         SyncS2CPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record VerifyInventoryC2SPayload(UUID targetUuid) implements CustomPacketPayload {
      public static final Type<VerifyInventoryC2SPayload> TYPE = new Type<>(FpmPayloads.id("c2s_verify_inventory"));
      public static final StreamCodec<RegistryFriendlyByteBuf, VerifyInventoryC2SPayload> STREAM_CODEC = StreamCodec.composite(
         UUIDUtil.STREAM_CODEC, VerifyInventoryC2SPayload::targetUuid,
         VerifyInventoryC2SPayload::new
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record VerifyInventoryResultS2CPayload(UUID targetUuid, boolean valid, String dimension, double x, double y, double z, String reason)
      implements CustomPacketPayload {
      public static final Type<VerifyInventoryResultS2CPayload> TYPE = new Type<>(FpmPayloads.id("s2c_verify_inventory_result"));
      public static final StreamCodec<RegistryFriendlyByteBuf, VerifyInventoryResultS2CPayload> STREAM_CODEC = new StreamCodec<>() {
         @Override
         public VerifyInventoryResultS2CPayload decode(RegistryFriendlyByteBuf buf) {
            UUID uuid = UUIDUtil.STREAM_CODEC.decode(buf);
            boolean valid = buf.readBoolean();
            String dim = buf.readUtf(128);
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            String reason = buf.readUtf(256);
            return new VerifyInventoryResultS2CPayload(uuid, valid, dim, x, y, z, reason);
         }

         @Override
         public void encode(RegistryFriendlyByteBuf buf, VerifyInventoryResultS2CPayload val) {
            UUIDUtil.STREAM_CODEC.encode(buf, val.targetUuid);
            buf.writeBoolean(val.valid);
            buf.writeUtf(val.dimension, 128);
            buf.writeDouble(val.x);
            buf.writeDouble(val.y);
            buf.writeDouble(val.z);
            buf.writeUtf(val.reason, 256);
         }
      };

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }
}
