package ru.schoolboyrunaway.network;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import ru.schoolboyrunaway.SchoolboyRunawayMod;

public final class NetworkHandler {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(SchoolboyRunawayMod.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private static int nextId;

    private NetworkHandler() {
    }

    public static void register() {
        CHANNEL.registerMessage(
                nextId++, OpenEditorPacket.class, OpenEditorPacket::encode, OpenEditorPacket::decode,
                OpenEditorPacket::handle, Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++, EditorActionPacket.class, EditorActionPacket::encode, EditorActionPacket::decode,
                EditorActionPacket::handle, Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
        );
    }
}
