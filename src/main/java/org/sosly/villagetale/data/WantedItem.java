package org.sosly.villagetale.data;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.matchers.ItemOrTagMatcher;

public class WantedItem implements IWantedItem {
    private final String searchKey;
    private final Predicate<ItemStack> matcher;
    private final int amount;
    private final int minimum;

    public WantedItem(Item item, int amount, int minimum) {
        this(itemId(item), stack -> stack.is(item), amount, minimum);
    }

    public WantedItem(ItemOrTagMatcher matcher, int amount, int minimum) {
        this(searchKey(matcher.getItems().stream(), matcher.getTags().stream().map(tag -> "#" + tag.location())),
                matcher::matches, amount, minimum);
    }

    public WantedItem(String searchKey, Predicate<ItemStack> matcher, int amount, int minimum) {
        this.searchKey = Objects.requireNonNull(searchKey);
        this.matcher = matcher;
        this.amount = amount;
        this.minimum = minimum;
    }

    public static String itemsKey(Stream<ItemStack> stacks) {
        return searchKey(stacks.map(ItemStack::getItem), Stream.empty());
    }

    private static String searchKey(Stream<Item> items, Stream<String> tags) {
        return Stream.concat(items.map(WantedItem::itemId), tags).distinct().sorted().collect(Collectors.joining(","));
    }

    private static String itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    @Override
    public String getSearchKey() {
        return searchKey;
    }

    @Override
    public int getAmount() {
        return amount;
    }

    @Override
    public int getMinimum() {
        return minimum;
    }

    @Override
    public Predicate<ItemStack> getMatcher() {
        return matcher;
    }
}
