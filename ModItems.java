package ru.schoolboyrunaway.registry;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.schoolboyrunaway.SchoolboyRunawayMod;
import ru.schoolboyrunaway.item.EditorWandItem;
import ru.schoolboyrunaway.item.RouteWandItem;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SchoolboyRunawayMod.MOD_ID);

    public static final RegistryObject<Item> EDITOR_WAND = ITEMS.register(
            "editor_wand", () -> new EditorWandItem(new Item.Properties().stacksTo(1))
    );
    public static final RegistryObject<Item> ROUTE_WAND = ITEMS.register(
            "route_wand", () -> new RouteWandItem(new Item.Properties().stacksTo(1))
    );

    private ModItems() {
    }
}
