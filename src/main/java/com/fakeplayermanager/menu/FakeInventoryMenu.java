package com.fakeplayermanager.menu;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Compact GCA-aligned fake player inventory menu (supports live online, recalled offline,
 * and configurable right-side OR left-below-quick-actions floating Ender Chest drawers!).
 */
public class FakeInventoryMenu extends AbstractContainerMenu {
   // Client-registered hook so client menu knows whether Ender Chest drawers open on the left side
   public static BooleanSupplier clientEnderOnLeftSupplier = () -> false;

   // Compact 1:1 native panel dimensions
   public static final int GUI_WIDTH = 190;
   public static final int GUI_HEIGHT = 248;

   // Shared horizontal start for ALL 9-column rows (strict vertical alignment!)
   public static final int GRID_X = 14;

   // Top section: Fake player equipment & inventory
   public static final int FAKE_EQUIP_Y = 27;
   public static final int FAKE_INV_Y = 48;
   public static final int FAKE_HOTBAR_Y = 104;
   public static final int FAKE_SELECTOR_Y = 123;

   // Bottom section: Viewer inventory (exact same GRID_X as fake inventory!)
   public static final int VIEWER_INV_Y = 152;
   public static final int VIEWER_HOTBAR_Y = 210;

   // Floating drawer dimensions
   public static final int DRAWER_W = 178;
   public static final int DRAWER_H = 78;

   // Right-side layout (default)
   public static final int DRAWER_RIGHT_X = GUI_WIDTH + 6;
   public static final int FAKE_ENDER_RIGHT_Y = 26;
   public static final int VIEWER_ENDER_RIGHT_Y = 148;

   // Left-side layout (below Quick Actions tab on left, leaving right 100% clear for JEI!)
   public static final int DRAWER_LEFT_X = -6 - DRAWER_W;
   public static final int FAKE_ENDER_LEFT_Y = 52;
   public static final int VIEWER_ENDER_LEFT_Y = 136;

   // Legacy constants kept for readability
   public static final int DRAWER_X = DRAWER_RIGHT_X;
   public static final int FAKE_ENDER_DRAWER_Y = FAKE_ENDER_RIGHT_Y;
   public static final int VIEWER_ENDER_DRAWER_Y = VIEWER_ENDER_RIGHT_Y;

   // Native clickMenuButton IDs
   public static final int BTN_TOGGLE_VIEWER_ENDER = 0;
   public static final int BTN_TOGGLE_FAKE_ENDER = 1;
   public static final int BTN_OPEN_FAKE_ENDER = 2;
   public static final int BTN_CLOSE_FAKE_ENDER = 3;
   public static final int BTN_OPEN_VIEWER_ENDER = 4;
   public static final int BTN_CLOSE_VIEWER_ENDER = 5;
   public static final int BTN_SELECT_HOTBAR_BASE = 10; // 10..18 -> hotbar 0..8

   // Slot index constants
   public static final int FAKE_ARMOR_START = 0;
   public static final int FAKE_ARMOR_END = 4;
   public static final int FAKE_OFFHAND_SLOT = 4;
   public static final int FAKE_INV_START = 5;
   public static final int FAKE_INV_END = 41;
   public static final int FAKE_ENDER_START = 41;
   public static final int FAKE_ENDER_END = 68;
   public static final int VIEWER_INV_START = 68;
   public static final int VIEWER_INV_END = 104;
   public static final int VIEWER_ENDER_START = 104;
   public static final int VIEWER_ENDER_END = 131;

   private static final EquipmentSlot[] ARMOR_ORDER = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };
   private static final Identifier[] ARMOR_ICONS = new Identifier[]{
      InventoryMenu.EMPTY_ARMOR_SLOT_HELMET,
      InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
      InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
      InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS
   };

   private final FakeInventoryOpenData openData;
   private final Player targetPlayer;
   private final Runnable onCloseCallback;
   private final IntConsumer onHotbarChangeCallback;
   private final boolean enderOnLeft;
   private int fakeEnderChestOpen = 0;
   private int viewerEnderChestOpen = 0;
   private int fakeSelectedHotbar = 0;

   public FakeInventoryMenu(int syncId, Inventory viewerInventory, FakeInventoryOpenData data) {
      this(
         syncId,
         viewerInventory,
         new SimpleContainer(41),
         new SimpleContainer(27),
         new SimpleContainer(27),
         null,
         0,
         null,
         null,
         data,
         clientEnderOnLeftSupplier.getAsBoolean(),
         false,
         false
      );
   }

   public FakeInventoryMenu(
      int syncId,
      Inventory viewerInventory,
      Container fakeInvRaw,
      Container fakeEnder,
      Container viewerEnder,
      Player targetPlayer,
      FakeInventoryOpenData data,
      boolean initialFakeEnderOpen,
      boolean initialViewerEnderOpen
   ) {
      this(
         syncId,
         viewerInventory,
         fakeInvRaw,
         fakeEnder,
         viewerEnder,
         targetPlayer,
         targetPlayer != null ? targetPlayer.getInventory().getSelectedSlot() : 0,
         null,
         null,
         data,
         false,
         initialFakeEnderOpen,
         initialViewerEnderOpen
      );
   }

   public FakeInventoryMenu(
      int syncId,
      Inventory viewerInventory,
      Container fakeInvRaw,
      Container fakeEnder,
      Container viewerEnder,
      Player targetPlayer,
      int initialSelectedHotbar,
      IntConsumer onHotbarChangeCallback,
      Runnable onCloseCallback,
      FakeInventoryOpenData data,
      boolean initialFakeEnderOpen,
      boolean initialViewerEnderOpen
   ) {
      this(
         syncId,
         viewerInventory,
         fakeInvRaw,
         fakeEnder,
         viewerEnder,
         targetPlayer,
         initialSelectedHotbar,
         onHotbarChangeCallback,
         onCloseCallback,
         data,
         false,
         initialFakeEnderOpen,
         initialViewerEnderOpen
      );
   }

   private FakeInventoryMenu(
      int syncId,
      Inventory viewerInventory,
      Container fakeInvRaw,
      Container fakeEnder,
      Container viewerEnder,
      Player targetPlayer,
      int initialSelectedHotbar,
      IntConsumer onHotbarChangeCallback,
      Runnable onCloseCallback,
      FakeInventoryOpenData data,
      boolean enderOnLeft,
      boolean initialFakeEnderOpen,
      boolean initialViewerEnderOpen
   ) {
      super(FakePlayerMenus.FAKE_INVENTORY, syncId);
      this.openData = data;
      this.targetPlayer = targetPlayer;
      this.fakeSelectedHotbar = Math.max(0, Math.min(8, initialSelectedHotbar));
      this.onHotbarChangeCallback = onHotbarChangeCallback;
      this.onCloseCallback = onCloseCallback;
      this.enderOnLeft = enderOnLeft;
      this.fakeEnderChestOpen = initialFakeEnderOpen ? 1 : 0;
      this.viewerEnderChestOpen = initialViewerEnderOpen ? 1 : 0;

      Container fakeInv = (fakeInvRaw instanceof Inventory) ? new FakeInventoryContainerWrapper(fakeInvRaw) : fakeInvRaw;

      // 0..3: Fake player armor (HEAD, CHEST, LEGS, FEET)
      for (int i = 0; i < 4; i++) {
         EquipmentSlot eqSlot = ARMOR_ORDER[i];
         int invIdx = eqSlot.getIndex(36);
         this.addSlot(new ArmorSlot(fakeInv, invIdx, GRID_X + i * 18, FAKE_EQUIP_Y, eqSlot, ARMOR_ICONS[i]));
      }

      // 4: Fake player offhand at col 5
      this.addSlot(new OffhandSlot(fakeInv, Inventory.SLOT_OFFHAND, GRID_X + 5 * 18, FAKE_EQUIP_Y));

      // 5..31: Fake player main inventory (9..35)
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            int invIndex = 9 + row * 9 + col;
            this.addSlot(new Slot(fakeInv, invIndex, GRID_X + col * 18, FAKE_INV_Y + row * 18));
         }
      }

      // 32..40: Fake player hotbar (0..8)
      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(fakeInv, col, GRID_X + col * 18, FAKE_HOTBAR_Y));
      }

      int enderDrawerX = enderOnLeft ? DRAWER_LEFT_X : DRAWER_RIGHT_X;
      int fakeEnderY = enderOnLeft ? FAKE_ENDER_LEFT_Y : FAKE_ENDER_RIGHT_Y;
      int viewerEnderY = enderOnLeft ? VIEWER_ENDER_LEFT_Y : VIEWER_ENDER_RIGHT_Y;

      // 41..67: Fake player ender chest (floating drawer, toggleable)
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            int idx = row * 9 + col;
            this.addSlot(new ToggleableSlot(
               fakeEnder, idx, enderDrawerX + 8 + col * 18, fakeEnderY + 18 + row * 18, this::isFakeEnderChestOpen
            ));
         }
      }

      // 68..94: Viewer main inventory (9..35)
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            int invIndex = 9 + row * 9 + col;
            this.addSlot(new Slot(viewerInventory, invIndex, GRID_X + col * 18, VIEWER_INV_Y + row * 18));
         }
      }

      // 95..103: Viewer hotbar (0..8)
      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(viewerInventory, col, GRID_X + col * 18, VIEWER_HOTBAR_Y));
      }

      // 104..130: Viewer ender chest (floating drawer, toggleable)
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            int idx = row * 9 + col;
            this.addSlot(new ToggleableSlot(
               viewerEnder, idx, enderDrawerX + 8 + col * 18, viewerEnderY + 18 + row * 18, this::isViewerEnderChestOpen
            ));
         }
      }

      // DataSlot 0: viewerEnderChestOpen
      this.addDataSlot(new DataSlot() {
         @Override
         public int get() {
            return FakeInventoryMenu.this.viewerEnderChestOpen;
         }

         @Override
         public void set(int value) {
            FakeInventoryMenu.this.viewerEnderChestOpen = value != 0 ? 1 : 0;
         }
      });

      // DataSlot 1: fakeEnderChestOpen
      this.addDataSlot(new DataSlot() {
         @Override
         public int get() {
            return FakeInventoryMenu.this.fakeEnderChestOpen;
         }

         @Override
         public void set(int value) {
            FakeInventoryMenu.this.fakeEnderChestOpen = value != 0 ? 1 : 0;
         }
      });

      // DataSlot 2: fakeSelectedHotbar
      this.addDataSlot(new DataSlot() {
         @Override
         public int get() {
            return FakeInventoryMenu.this.targetPlayer != null
               ? FakeInventoryMenu.this.targetPlayer.getInventory().getSelectedSlot()
               : FakeInventoryMenu.this.fakeSelectedHotbar;
         }

         @Override
         public void set(int value) {
            FakeInventoryMenu.this.fakeSelectedHotbar = Math.max(0, Math.min(8, value));
         }
      });
   }

   public FakeInventoryOpenData getOpenData() {
      return this.openData;
   }

   public boolean isEnderDrawerOnLeft() {
      return this.enderOnLeft;
   }

   public int getEnderDrawerX() {
      return this.enderOnLeft ? DRAWER_LEFT_X : DRAWER_RIGHT_X;
   }

   public int getFakeEnderDrawerY() {
      return this.enderOnLeft ? FAKE_ENDER_LEFT_Y : FAKE_ENDER_RIGHT_Y;
   }

   public int getViewerEnderDrawerY() {
      return this.enderOnLeft ? VIEWER_ENDER_LEFT_Y : VIEWER_ENDER_RIGHT_Y;
   }

   public boolean isOfflineMode() {
      return "离线存档".equals(this.openData.verifyMethod());
   }

   public boolean isFakeEnderChestOpen() {
      return this.fakeEnderChestOpen != 0;
   }

   public void setFakeEnderChestOpen(boolean open) {
      this.fakeEnderChestOpen = open ? 1 : 0;
   }

   public boolean isViewerEnderChestOpen() {
      return this.viewerEnderChestOpen != 0;
   }

   public void setViewerEnderChestOpen(boolean open) {
      this.viewerEnderChestOpen = open ? 1 : 0;
   }

   public int getFakeSelectedHotbar() {
      return this.targetPlayer != null ? this.targetPlayer.getInventory().getSelectedSlot() : this.fakeSelectedHotbar;
   }

   @Override
   public boolean clickMenuButton(Player player, int buttonId) {
      if (buttonId == BTN_TOGGLE_VIEWER_ENDER) {
         this.viewerEnderChestOpen = this.viewerEnderChestOpen == 0 ? 1 : 0;
         this.broadcastChanges();
         return true;
      }
      if (buttonId == BTN_TOGGLE_FAKE_ENDER) {
         this.fakeEnderChestOpen = this.fakeEnderChestOpen == 0 ? 1 : 0;
         this.broadcastChanges();
         return true;
      }
      if (buttonId == BTN_OPEN_FAKE_ENDER) {
         this.fakeEnderChestOpen = 1;
         this.broadcastChanges();
         return true;
      }
      if (buttonId == BTN_CLOSE_FAKE_ENDER) {
         this.fakeEnderChestOpen = 0;
         this.broadcastChanges();
         return true;
      }
      if (buttonId == BTN_OPEN_VIEWER_ENDER) {
         this.viewerEnderChestOpen = 1;
         this.broadcastChanges();
         return true;
      }
      if (buttonId == BTN_CLOSE_VIEWER_ENDER) {
         this.viewerEnderChestOpen = 0;
         this.broadcastChanges();
         return true;
      }
      if (buttonId >= BTN_SELECT_HOTBAR_BASE && buttonId < BTN_SELECT_HOTBAR_BASE + 9) {
         int slot = buttonId - BTN_SELECT_HOTBAR_BASE;
         this.fakeSelectedHotbar = slot;
         if (this.targetPlayer != null) {
            this.targetPlayer.getInventory().setSelectedSlot(slot);
            this.targetPlayer.getInventory().setChanged();
         } else if (this.onHotbarChangeCallback != null) {
            this.onHotbarChangeCallback.accept(slot);
         }
         this.broadcastChanges();
         return true;
      }
      return false;
   }

   @Override
   public void removed(Player player) {
      super.removed(player);
      if (this.onCloseCallback != null) {
         this.onCloseCallback.run();
      }
   }

   @Override
   public boolean stillValid(Player player) {
      return this.targetPlayer == null || (this.targetPlayer.isAlive() && !this.targetPlayer.isRemoved());
   }

   @Override
   public ItemStack quickMoveStack(Player player, int slotIndex) {
      if (slotIndex < 0 || slotIndex >= this.slots.size()) {
         return ItemStack.EMPTY;
      }
      Slot slot = this.slots.get(slotIndex);
      if (!slot.hasItem() || !slot.isActive()) {
         return ItemStack.EMPTY;
      }

      ItemStack stack = slot.getItem();
      ItemStack copy = stack.copy();

      if (slotIndex < FAKE_ENDER_END) {
         if (!this.moveItemStackTo(stack, VIEWER_INV_START, VIEWER_INV_END, true)) {
            return ItemStack.EMPTY;
         }
      } else if (slotIndex < VIEWER_INV_END) {
         boolean moved = false;
         int armorIdx = getMatchingArmorSlotIndex(stack);
         if (armorIdx >= 0 && !this.slots.get(armorIdx).hasItem()) {
            moved = this.moveItemStackTo(stack, armorIdx, armorIdx + 1, false);
         }
         if (!moved && isOffhandPreferred(stack) && !this.slots.get(FAKE_OFFHAND_SLOT).hasItem()) {
            moved = this.moveItemStackTo(stack, FAKE_OFFHAND_SLOT, FAKE_OFFHAND_SLOT + 1, false);
         }
         if (!moved) {
            moved = this.moveItemStackTo(stack, FAKE_INV_START, FAKE_INV_END, false);
            if (!moved && this.isFakeEnderChestOpen()) {
               moved = this.moveItemStackTo(stack, FAKE_ENDER_START, FAKE_ENDER_END, false);
            }
         }
         if (!moved) {
            return ItemStack.EMPTY;
         }
      } else {
         if (!this.moveItemStackTo(stack, VIEWER_INV_START, VIEWER_INV_END, true)) {
            return ItemStack.EMPTY;
         }
      }

      if (stack.isEmpty()) {
         slot.setByPlayer(ItemStack.EMPTY);
      } else {
         slot.setChanged();
      }

      if (stack.getCount() == copy.getCount()) {
         return ItemStack.EMPTY;
      }
      slot.onTake(player, stack);
      return copy;
   }

   private static int getMatchingArmorSlotIndex(ItemStack stack) {
      Equippable eq = stack.get(DataComponents.EQUIPPABLE);
      if (eq == null) {
         return -1;
      }
      return switch (eq.slot()) {
         case HEAD -> 0;
         case CHEST -> 1;
         case LEGS -> 2;
         case FEET -> 3;
         default -> -1;
      };
   }

   private static boolean isOffhandPreferred(ItemStack stack) {
      return stack.is(Items.SHIELD) || stack.is(Items.TOTEM_OF_UNDYING);
   }

   private static final class FakeInventoryContainerWrapper implements Container {
      private final Container delegate;

      FakeInventoryContainerWrapper(Container delegate) {
         this.delegate = delegate;
      }

      @Override
      public int getContainerSize() {
         return this.delegate.getContainerSize();
      }

      @Override
      public boolean isEmpty() {
         return this.delegate.isEmpty();
      }

      @Override
      public ItemStack getItem(int slot) {
         return this.delegate.getItem(slot);
      }

      @Override
      public ItemStack removeItem(int slot, int amount) {
         return this.delegate.removeItem(slot, amount);
      }

      @Override
      public ItemStack removeItemNoUpdate(int slot) {
         return this.delegate.removeItemNoUpdate(slot);
      }

      @Override
      public void setItem(int slot, ItemStack stack) {
         this.delegate.setItem(slot, stack);
      }

      @Override
      public int getMaxStackSize() {
         return this.delegate.getMaxStackSize();
      }

      @Override
      public void setChanged() {
         this.delegate.setChanged();
      }

      @Override
      public boolean stillValid(Player player) {
         return true;
      }

      @Override
      public void clearContent() {
         this.delegate.clearContent();
      }
   }

   public static class ArmorSlot extends Slot {
      private final EquipmentSlot equipmentSlot;
      private final Identifier emptyIcon;

      public ArmorSlot(Container container, int slot, int x, int y, EquipmentSlot equipmentSlot, Identifier emptyIcon) {
         super(container, slot, x, y);
         this.equipmentSlot = equipmentSlot;
         this.emptyIcon = emptyIcon;
      }

      @Override
      public int getMaxStackSize() {
         return 1;
      }

      @Override
      public boolean mayPlace(ItemStack stack) {
         Equippable eq = stack.get(DataComponents.EQUIPPABLE);
         return eq != null && eq.slot() == this.equipmentSlot;
      }

      @Override
      public Identifier getNoItemIcon() {
         return this.emptyIcon;
      }
   }

   public static class OffhandSlot extends Slot {
      public OffhandSlot(Container container, int slot, int x, int y) {
         super(container, slot, x, y);
      }

      @Override
      public Identifier getNoItemIcon() {
         return InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
      }
   }

   public static class ToggleableSlot extends Slot {
      private final BooleanSupplier activeSupplier;

      public ToggleableSlot(Container container, int slot, int x, int y, BooleanSupplier activeSupplier) {
         super(container, slot, x, y);
         this.activeSupplier = activeSupplier;
      }

      @Override
      public boolean isActive() {
         return this.activeSupplier.getAsBoolean();
      }
   }
}
