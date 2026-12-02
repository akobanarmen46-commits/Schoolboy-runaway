package ru.schoolboyrunaway.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import ru.schoolboyrunaway.client.ClientScreens;

public final class OpenEditorPacket {
    public static void encode(OpenEditorPacket packet, FriendlyByteBuf buffer) {
    }

    public static OpenEditorPacket decode(FriendlyByteBuf buffer) {
        return new OpenEditorPacket();
    }

    public static void handle(OpenEditorPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientScreens::openEditor)
        );
        context.setPacketHandled(true);
    }
}
