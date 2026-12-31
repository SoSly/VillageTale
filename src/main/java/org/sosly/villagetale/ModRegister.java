package org.sosly.villagetale;

import com.google.common.base.Suppliers;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

public final class ModRegister<T> {
    private final Registry<T> registry;
    private final Map<ResourceLocation, Supplier<? extends T>> entries = new LinkedHashMap<>();

    public ModRegister(Registry<T> registry) {
        this.registry = registry;
    }

    public <V extends T> Supplier<V> register(String name, Supplier<V> factory) {
        Supplier<V> entry = Suppliers.memoize(factory::get);
        entries.put(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, name), entry);
        return entry;
    }

    public void registerAll(Registry<?> target) {
        if (registry == target) {
            entries.forEach((id, entry) -> Registry.register(registry, id, entry.get()));
        }
    }

    public void registerAll() {
        registerAll(registry);
    }
}
