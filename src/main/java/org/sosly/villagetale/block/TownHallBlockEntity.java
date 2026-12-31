package org.sosly.villagetale.block;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.item.LedgerItem;

public final class TownHallBlockEntity extends BlockEntity {
    private ItemStack ledger = ItemStack.EMPTY;

    public TownHallBlockEntity(BlockPos pos, BlockState state) {
        super(BlockTypes.TOWNHALL_ENTITY.get(), pos, state);
    }

    public boolean hasLedgerFor(UUID village) {
        return !ledger.isEmpty() && village.equals(LedgerItem.getVillageUUID(ledger));
    }

    boolean placeLedger(ItemStack held, UUID village) {
        if (!ledger.isEmpty() || held.isEmpty() || !(held.getItem() instanceof LedgerItem)) {
            return false;
        }
        ledger = held.split(1);
        LedgerItem.setVillageUUID(ledger, village);
        setChanged();
        return true;
    }

    ItemStack takeLedger() {
        ItemStack taken = ledger;
        ledger = ItemStack.EMPTY;
        setChanged();
        return taken;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!ledger.isEmpty()) {
            tag.put("Ledger", ledger.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ledger = tag.contains("Ledger") ? ItemStack.parseOptional(registries, tag.getCompound("Ledger")) : ItemStack.EMPTY;
    }
}
