package org.sosly.villagetale.item;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.sosly.villagetale.ModRegister;

public class ItemTypes {
    public static final ModRegister<Item> ITEMS =
        new ModRegister<>(BuiltInRegistries.ITEM);

    public static final Supplier<Item> LEDGER = ITEMS.register("ledger",
        () -> new LedgerItem(new Item.Properties().stacksTo(1)));
}
