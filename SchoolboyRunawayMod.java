package ru.schoolboyrunaway;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import ru.schoolboyrunaway.command.RunawayCommands;
import ru.schoolboyrunaway.event.GameplayHandler;
import ru.schoolboyrunaway.network.NetworkHandler;
import ru.schoolboyrunaway.registry.ModItems;

@Mod(SchoolboyRunawayMod.MOD_ID)
public final class SchoolboyRunawayMod {
    public static final String MOD_ID = "schoolboyrunaway";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup.schoolboyrunaway"))
                    .icon(() -> ModItems.EDITOR_WAND.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.EDITOR_WAND.get());
                        output.accept(ModItems.ROUTE_WAND.get());
                    })
                    .build()
    );

    public SchoolboyRunawayMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modBus);
        TABS.register(modBus);
        NetworkHandler.register();
        MinecraftForge.EVENT_BUS.register(new RunawayCommands());
        MinecraftForge.EVENT_BUS.register(GameplayHandler.INSTANCE);
    }
}
