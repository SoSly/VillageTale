package org.sosly.villagetale.menu;

import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.IContainerFactory;

final class MenuOpening {
    private MenuOpening() {}

    static <T extends AbstractContainerMenu> MenuType<T> create(IContainerFactory<T> factory) {
        return IMenuTypeExtension.create(factory);
    }

    static void open(ServerPlayer player, MenuProvider menu, Consumer<FriendlyByteBuf> write) {
        player.openMenu(menu, write::accept);
    }
}
