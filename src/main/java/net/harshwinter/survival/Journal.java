package net.harshwinter.survival;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;

/** Журнал выживальщика: книга со всеми механиками, выдаётся при первом входе. */
public final class Journal {
    public static final int PAGES = 12;
    private static final String GIVEN = "harshwinter_journal_given";

    public static ItemStack create() {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 1; i <= PAGES; i++) pages.add(Filterable.passThrough(Component.translatable("journal.harshwinter.page" + i)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Журнал выживальщика"), "Суровая зима", 0, pages, true));
        return book;
    }

    public static void giveOnFirstJoin(ServerPlayer p) {
        var root = p.getPersistentData();
        var data = root.getCompound("PlayerPersisted");
        if (data.getBoolean(GIVEN)) return;
        data.putBoolean(GIVEN, true);
        root.put("PlayerPersisted", data);
        ItemStack book = create();
        if (!p.getInventory().add(book)) p.drop(book, false);
    }

    private Journal() {}
}
