package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.survival.ClothingMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, HarshWinter.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ClothingMenu>> CLOTHING = MENUS.register("clothing",
            () -> new MenuType<>(ClothingMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private ModMenus() {}
}
