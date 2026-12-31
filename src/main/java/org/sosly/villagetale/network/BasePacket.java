package org.sosly.villagetale.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;

public abstract class BasePacket implements CustomPacketPayload {
    protected boolean messageIsValid = true;

    protected static <T extends BasePacket> Type<T> packetType(String name) {
        return new Type<>(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, name));
    }

    public final boolean isMessageValid() {
        return messageIsValid;
    }
}
