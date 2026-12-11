package net.harshwinter.survival;

import net.harshwinter.item.ClothingItem;
import net.harshwinter.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Окно одежды: 5 слотов (шапка, шарф, тулуп, штаны, валенки) + инвентарь игрока. */
public class ClothingMenu extends AbstractContainerMenu {
    private final Container clothes;
    private final Player owner;

    /** Клиент. */
    public ClothingMenu(int id, Inventory inv) {
        this(id, inv, new SimpleContainer(Clothing.Slot.values().length));
    }

    /** Сервер. */
    public static ClothingMenu server(int id, Inventory inv) {
        SimpleContainer c = new SimpleContainer(Clothing.Slot.values().length);
        List<ItemStack> worn = Clothing.get(inv.player);
        for (int i = 0; i < worn.size(); i++) c.setItem(i, worn.get(i));
        c.addListener(changed -> {
            List<ItemStack> now = new ArrayList<>();
            for (int i = 0; i < changed.getContainerSize(); i++) now.add(changed.getItem(i));
            Clothing.set(inv.player, now);
        });
        return new ClothingMenu(id, inv, c);
    }

    private ClothingMenu(int id, Inventory inv, Container clothes) {
        super(ModMenus.CLOTHING.get(), id);
        this.clothes = clothes;
        this.owner = inv.player;
        for (int i = 0; i < clothes.getContainerSize(); i++) {
            final int index = i;
            addSlot(new Slot(clothes, i, 44 + i * 18, 20) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof ClothingItem c && c.slot().ordinal() == index;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 51 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 109));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int n = clothes.getContainerSize();
        if (index < n) {
            if (!moveItemStackTo(stack, n, slots.size(), true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof ClothingItem c) {
            if (!moveItemStackTo(stack, c.slot().ordinal(), c.slot().ordinal() + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner && player.isAlive();
    }
}
