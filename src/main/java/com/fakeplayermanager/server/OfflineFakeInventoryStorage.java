package com.fakeplayermanager.server;

import com.fakeplayermanager.FakePlayerManagerMod;
import com.fakeplayermanager.model.FakePlayerProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Util;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Container;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Loads and atomically saves an offline/recalled fake player's inventory, armor, offhand,
 * selected hotbar slot, and ender chest directly against `<world>/playerdata/<uuid>.dat`.
 * Preserves all unrelated player NBT tags (position, XP, advancements, health, mod data).
 */
public final class OfflineFakeInventoryStorage {
   private OfflineFakeInventoryStorage() {
   }

   public static UUID resolveTargetUuid(MinecraftServer server, FakePlayerProfile profile) {
      if (profile.uuid != null && !profile.uuid.isBlank()) {
         try {
            return UUID.fromString(profile.uuid.trim());
         } catch (Exception ignored) {
         }
      }
      if (server != null && profile.id != null && !profile.id.isBlank()) {
         try {
            Optional<NameAndId> cached = server.services().nameToIdCache().get(profile.id);
            if (cached.isPresent()) {
               return cached.get().id();
            }
         } catch (Exception ignored) {
         }
      }
      return FakePlayerProfile.offlineUuidForName(profile.id != null ? profile.id : "Fake");
   }

   public static OfflineSession load(MinecraftServer server, UUID uuid, String playerName) {
      Path playerDir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
      Path datPath = playerDir.resolve(uuid.toString() + ".dat");
      Path oldPath = playerDir.resolve(uuid.toString() + ".dat_old");

      CompoundTag root = null;
      Path sourcePath = Files.isRegularFile(datPath) ? datPath : (Files.isRegularFile(oldPath) ? oldPath : null);
      if (sourcePath != null) {
         try {
            CompoundTag raw = NbtIo.readCompressed(sourcePath, NbtAccounter.unlimitedHeap());
            int dataVer = NbtUtils.getDataVersion(raw, -1);
            root = DataFixTypes.PLAYER.updateToCurrentVersion(server.getFixerUpper(), raw, dataVer);
         } catch (Exception e) {
            FakePlayerManagerMod.LOGGER.warn("Failed to read offline playerdata for {} ({}): {}", playerName, uuid, e.getMessage());
         }
      }
      if (root == null) {
         root = new CompoundTag();
      }

      final boolean[] dirtyFlag = new boolean[]{false};
      SimpleContainer invContainer = new SimpleContainer(41) {
         @Override
         public void setChanged() {
            super.setChanged();
            dirtyFlag[0] = true;
         }
      };
      PlayerEnderChestContainer enderContainer = new PlayerEnderChestContainer() {
         @Override
         public void setChanged() {
            super.setChanged();
            dirtyFlag[0] = true;
         }
      };
      EntityEquipment baseEquipment = new EntityEquipment();
      int selectedSlot = 0;

      try {
         ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), root);
         selectedSlot = Math.max(0, Math.min(8, input.getIntOr("SelectedItemSlot", 0)));

         // Main + hotbar slots (0..35)
         for (ItemStackWithSlot itemWithSlot : input.listOrEmpty("Inventory", ItemStackWithSlot.CODEC)) {
            int slot = itemWithSlot.slot();
            if (slot >= 0 && slot < 36) {
               invContainer.setItem(slot, itemWithSlot.stack().copy());
            }
         }

         // Equipment (armor 36..39 + offhand 40)
         Optional<EntityEquipment> loadedEq = input.read(LivingEntity.TAG_EQUIPMENT, EntityEquipment.CODEC);
         if (loadedEq.isPresent()) {
            baseEquipment.setAll(loadedEq.get());
            invContainer.setItem(EquipmentSlot.FEET.getIndex(36), baseEquipment.get(EquipmentSlot.FEET).copy());
            invContainer.setItem(EquipmentSlot.LEGS.getIndex(36), baseEquipment.get(EquipmentSlot.LEGS).copy());
            invContainer.setItem(EquipmentSlot.CHEST.getIndex(36), baseEquipment.get(EquipmentSlot.CHEST).copy());
            invContainer.setItem(EquipmentSlot.HEAD.getIndex(36), baseEquipment.get(EquipmentSlot.HEAD).copy());
            invContainer.setItem(Inventory.SLOT_OFFHAND, baseEquipment.get(EquipmentSlot.OFFHAND).copy());
         }

         // Ender chest (0..26)
         enderContainer.fromSlots(input.listOrEmpty("EnderItems", ItemStackWithSlot.CODEC));
      } catch (Exception e) {
         FakePlayerManagerMod.LOGGER.warn("Failed to decode offline inventory for {} ({}): {}", playerName, uuid, e.getMessage());
      }

      // Reset dirty flag after initial hydration so opening without edits does not rewrite disk
      dirtyFlag[0] = false;
      return new OfflineSession(server, uuid, playerName, root, baseEquipment, invContainer, enderContainer, selectedSlot, dirtyFlag);
   }

   public static final class OfflineSession {
      private final MinecraftServer server;
      private final UUID uuid;
      private final String playerName;
      private final CompoundTag preservedRoot;
      private final EntityEquipment preservedEquipment;
      public final SimpleContainer inventoryContainer;
      public final PlayerEnderChestContainer enderChestContainer;
      private int selectedHotbar;
      private final boolean[] dirtyFlag;

      OfflineSession(
         MinecraftServer server,
         UUID uuid,
         String playerName,
         CompoundTag preservedRoot,
         EntityEquipment preservedEquipment,
         SimpleContainer inventoryContainer,
         PlayerEnderChestContainer enderChestContainer,
         int selectedHotbar,
         boolean[] dirtyFlag
      ) {
         this.server = server;
         this.uuid = uuid;
         this.playerName = playerName;
         this.preservedRoot = preservedRoot;
         this.preservedEquipment = preservedEquipment;
         this.inventoryContainer = inventoryContainer;
         this.enderChestContainer = enderChestContainer;
         this.selectedHotbar = selectedHotbar;
         this.dirtyFlag = dirtyFlag;
      }

      public int getSelectedHotbar() {
         return this.selectedHotbar;
      }

      public void setSelectedHotbar(int slot) {
         this.selectedHotbar = Math.max(0, Math.min(8, slot));
         this.dirtyFlag[0] = true;
      }

      /**
       * Persists changes atomically back to `<world>/playerdata/<uuid>.dat`
       * (or applies directly to the live player if the fake player was summoned while editing).
       */
      public void save() {
         if (!this.dirtyFlag[0]) {
            return;
         }
         this.dirtyFlag[0] = false;

         // Safety check: if fake player was summoned while this offline menu was open, apply live instead of clobbering disk!
         ServerPlayer online = this.server.getPlayerList().getPlayer(this.uuid);
         if (online == null && this.playerName != null && !this.playerName.isBlank()) {
            online = this.server.getPlayerList().getPlayerByName(this.playerName);
         }
         if (online != null && !online.isRemoved()) {
            applyToLivePlayer(online);
            return;
         }

         try {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, this.server.registryAccess());

            // 1. Main + hotbar (0..35)
            ValueOutput.TypedOutputList<ItemStackWithSlot> invList = out.list("Inventory", ItemStackWithSlot.CODEC);
            for (int i = 0; i < 36; i++) {
               ItemStack stack = this.inventoryContainer.getItem(i);
               if (!stack.isEmpty()) {
                  invList.add(new ItemStackWithSlot(i, stack.copy()));
               }
            }

            // 2. Equipment (merge armor + offhand onto preserved equipment so body/saddle etc. stay intact)
            EntityEquipment updatedEq = new EntityEquipment();
            updatedEq.setAll(this.preservedEquipment);
            updatedEq.set(EquipmentSlot.FEET, this.inventoryContainer.getItem(EquipmentSlot.FEET.getIndex(36)).copy());
            updatedEq.set(EquipmentSlot.LEGS, this.inventoryContainer.getItem(EquipmentSlot.LEGS.getIndex(36)).copy());
            updatedEq.set(EquipmentSlot.CHEST, this.inventoryContainer.getItem(EquipmentSlot.CHEST.getIndex(36)).copy());
            updatedEq.set(EquipmentSlot.HEAD, this.inventoryContainer.getItem(EquipmentSlot.HEAD.getIndex(36)).copy());
            updatedEq.set(EquipmentSlot.OFFHAND, this.inventoryContainer.getItem(Inventory.SLOT_OFFHAND).copy());
            if (!updatedEq.isEmpty()) {
               out.store(LivingEntity.TAG_EQUIPMENT, EntityEquipment.CODEC, updatedEq);
            }

            // 3. Ender chest
            this.enderChestContainer.storeAsSlots(out.list("EnderItems", ItemStackWithSlot.CODEC));

            // 4. Selected slot
            out.putInt("SelectedItemSlot", this.selectedHotbar);

            CompoundTag patch = out.buildResult();

            // Merge patch into preservedRoot
            CompoundTag merged = this.preservedRoot.copy();
            NbtUtils.addCurrentDataVersion(merged);
            merged.remove("Inventory");
            merged.remove(LivingEntity.TAG_EQUIPMENT);
            merged.remove("EnderItems");
            if (patch.contains("Inventory")) {
               merged.put("Inventory", patch.get("Inventory").copy());
            }
            if (patch.contains(LivingEntity.TAG_EQUIPMENT)) {
               merged.put(LivingEntity.TAG_EQUIPMENT, patch.get(LivingEntity.TAG_EQUIPMENT).copy());
            }
            if (patch.contains("EnderItems")) {
               merged.put("EnderItems", patch.get("EnderItems").copy());
            }
            merged.putInt("SelectedItemSlot", this.selectedHotbar);

            Path playerDir = this.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
            Files.createDirectories(playerDir);
            Path tmpPath = Files.createTempFile(playerDir, this.uuid + "-", ".dat");
            NbtIo.writeCompressed(merged, tmpPath);
            Path datPath = playerDir.resolve(this.uuid + ".dat");
            Path oldPath = playerDir.resolve(this.uuid + ".dat_old");
            Util.safeReplaceFile(datPath, tmpPath, oldPath);
         } catch (Exception e) {
            FakePlayerManagerMod.LOGGER.error("Failed to save offline playerdata for {} ({}): {}", this.playerName, this.uuid, e.getMessage());
         }
      }

      private void applyToLivePlayer(ServerPlayer online) {
         Inventory liveInv = online.getInventory();
         for (int i = 0; i < 36; i++) {
            liveInv.setItem(i, this.inventoryContainer.getItem(i).copy());
         }
         liveInv.setItem(EquipmentSlot.FEET.getIndex(36), this.inventoryContainer.getItem(EquipmentSlot.FEET.getIndex(36)).copy());
         liveInv.setItem(EquipmentSlot.LEGS.getIndex(36), this.inventoryContainer.getItem(EquipmentSlot.LEGS.getIndex(36)).copy());
         liveInv.setItem(EquipmentSlot.CHEST.getIndex(36), this.inventoryContainer.getItem(EquipmentSlot.CHEST.getIndex(36)).copy());
         liveInv.setItem(EquipmentSlot.HEAD.getIndex(36), this.inventoryContainer.getItem(EquipmentSlot.HEAD.getIndex(36)).copy());
         liveInv.setItem(Inventory.SLOT_OFFHAND, this.inventoryContainer.getItem(Inventory.SLOT_OFFHAND).copy());
         liveInv.setSelectedSlot(this.selectedHotbar);
         liveInv.setChanged();

         Container liveEnder = online.getEnderChestInventory();
         for (int i = 0; i < Math.min(liveEnder.getContainerSize(), this.enderChestContainer.getContainerSize()); i++) {
            liveEnder.setItem(i, this.enderChestContainer.getItem(i).copy());
         }
         liveEnder.setChanged();
      }
   }
}
