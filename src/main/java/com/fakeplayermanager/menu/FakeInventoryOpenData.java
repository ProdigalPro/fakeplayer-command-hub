package com.fakeplayermanager.menu;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record FakeInventoryOpenData(
   UUID targetUuid,
   String targetName,
   String displayName,
   String sourceLabel,
   String verifyMethod,
   String dimension,
   double x,
   double y,
   double z,
   boolean quickShulkerInstalled
) {
   public static final StreamCodec<RegistryFriendlyByteBuf, FakeInventoryOpenData> STREAM_CODEC = new StreamCodec<RegistryFriendlyByteBuf, FakeInventoryOpenData>() {
      public FakeInventoryOpenData decode(RegistryFriendlyByteBuf buf) {
         UUID uuid = (UUID)UUIDUtil.STREAM_CODEC.decode(buf);
         String targetName = buf.readUtf(64);
         String displayName = buf.readUtf(128);
         String sourceLabel = buf.readUtf(256);
         String verifyMethod = buf.readUtf(64);
         String dimension = buf.readUtf(128);
         double x = buf.readDouble();
         double y = buf.readDouble();
         double z = buf.readDouble();
         boolean quickShulker = buf.readBoolean();
         return new FakeInventoryOpenData(uuid, targetName, displayName, sourceLabel, verifyMethod, dimension, x, y, z, quickShulker);
      }

      public void encode(RegistryFriendlyByteBuf buf, FakeInventoryOpenData data) {
         UUIDUtil.STREAM_CODEC.encode(buf, data.targetUuid);
         buf.writeUtf(data.targetName, 64);
         buf.writeUtf(data.displayName, 128);
         buf.writeUtf(data.sourceLabel, 256);
         buf.writeUtf(data.verifyMethod, 64);
         buf.writeUtf(data.dimension, 128);
         buf.writeDouble(data.x);
         buf.writeDouble(data.y);
         buf.writeDouble(data.z);
         buf.writeBoolean(data.quickShulkerInstalled);
      }
   };
}
