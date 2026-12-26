package org.sosly.villagetale.network;

import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.slf4j.Logger;
import org.sosly.villagetale.VillageTale;

public class ClientPacketHandler {
    public static void enqueue(BasePacket message, NetworkEvent.Context ctx, Runnable clientWork) {
        if (!validateBasics(message, ctx)) {
            return;
        }

        ctx.enqueueWork(clientWork).whenComplete((r, e) -> {
            if (e != null) {
                throw new RuntimeException("Failed to handle " + message.getClass().getSimpleName(), e);
            }
        });
    }

    public static <T extends BasePacket> boolean validateBasics(T message, NetworkEvent.Context ctx) {
        LogicalSide sideReceived = ctx.getDirection().getReceptionSide();
        ctx.setPacketHandled(true);

        if (sideReceived != LogicalSide.CLIENT) {
            Logger logger = VillageTale.LOGGER;
            String messageName = message.getClass().getName();
            logger.error(messageName + " received on wrong side: " + sideReceived);
            return false;
        }

        if (!message.isMessageValid()) {
            Logger logger = VillageTale.LOGGER;
            String messageName = message.getClass().getName();
            logger.error(messageName + " was invalid: " + message);
            return false;
        }

        return true;
    }
}
