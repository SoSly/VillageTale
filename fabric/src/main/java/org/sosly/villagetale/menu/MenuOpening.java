package org.sosly.villagetale.menu;

import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

final class MenuOpening {
    private MenuOpening() {}

    interface Factory<T> {
        T create(int id, Inventory inventory, FriendlyByteBuf data);
    }

    static <T extends AbstractContainerMenu> MenuType<T> create(Factory<T> factory) {
        return new ExtendedScreenHandlerType<>((id, inventory, bytes) -> {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
            try {
                return factory.create(id, inventory, buffer);
            } finally {
                buffer.release();
            }
        }, ByteBufCodecs.BYTE_ARRAY);
    }

    static void open(ServerPlayer player, MenuProvider menu, Consumer<FriendlyByteBuf> write) {
        player.openMenu(new ExtendedScreenHandlerFactory<byte[]>() {
            @Override
            public byte[] getScreenOpeningData(ServerPlayer user) {
                FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    write.accept(buffer);
                    byte[] data = new byte[buffer.readableBytes()];
                    buffer.readBytes(data);
                    return data;
                } finally {
                    buffer.release();
                }
            }

            @Override
            public Component getDisplayName() {
                return menu.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player user) {
                return menu.createMenu(id, inventory, user);
            }
        });
    }
}
