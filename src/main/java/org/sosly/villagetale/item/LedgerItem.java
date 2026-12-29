package org.sosly.villagetale.item;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.ResidentRecord;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.HomeBeds;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.network.packets.clientbound.OpenResidentRecord;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public class LedgerItem extends Item {
    private static final String VILLAGE_UUID_KEY = "VillageUUID";

    public LedgerItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copy();
    }

    @Nullable
    public static UUID getVillageUUID(ItemStack stack) {
        if (!stack.hasTag()) {
            return null;
        }

        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.hasUUID(VILLAGE_UUID_KEY)) {
            return null;
        }

        return tag.getUUID(VILLAGE_UUID_KEY);
    }

    public static void setVillageUUID(ItemStack stack, @Nullable UUID villageUUID) {
        if (villageUUID == null) {
            if (stack.hasTag()) {
                CompoundTag tag = stack.getTag();
                if (tag != null) {
                    tag.remove(VILLAGE_UUID_KEY);
                }
            }
            return;
        }

        stack.getOrCreateTag().putUUID(VILLAGE_UUID_KEY, villageUUID);
    }

    public static boolean hasVillageLink(ItemStack stack) {
        return getVillageUUID(stack) != null;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        UUID id = getVillageUUID(stack);
        BlockPos clicked = context.getClickedPos();
        Level level = context.getLevel();
        BlockPos bed = HomeBeds.head(clicked, level.getBlockState(clicked));
        if (id == null || bed == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        IVillageCapability village = LedgerAccess.resolve(player, id);
        if (village == null) {
            return InteractionResult.FAIL;
        }
        if (HomeBeds.zoneAt(village, bed) == null) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.bed_outside_home"));
            return InteractionResult.FAIL;
        }
        LedgerSession.openHeld(player, village, stack, bed);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!(context.getLevel() instanceof ServerLevel)) {
            return InteractionResult.FAIL;
        }

        if (!(context.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.FAIL;
        }

        return openVillageInfoScreen(context.getItemInHand(), serverPlayer);
    }

    public static void openRecord(ServerPlayer serverPlayer, Villager villager) {
        IVillageCapability villageCapability = villager.getVillage().map(id -> LedgerAccess.resolve(serverPlayer, id)).orElse(null);
        if (villageCapability == null) {
            return;
        }

        VillagerInteractionHandler.beginConversation(serverPlayer, villager);
        SyncVillageCapability.open(serverPlayer, villageCapability);
        OpenResidentRecord.send(serverPlayer, ResidentRecord.collect(villager, villageCapability.getUUID()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }

        if (!(level instanceof ServerLevel)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.fail(stack);
        }

        InteractionResult result = openVillageInfoScreen(stack, serverPlayer);
        if (result == InteractionResult.SUCCESS) {
            return InteractionResultHolder.success(stack);
        }

        return InteractionResultHolder.fail(stack);
    }

    private InteractionResult openVillageInfoScreen(ItemStack stack, ServerPlayer serverPlayer) {
        UUID villageId = getVillageUUID(stack);
        if (villageId == null) {
            serverPlayer.sendSystemMessage(Component.literal("This ledger is not linked to a village"));
            return InteractionResult.FAIL;
        }

        IVillageCapability villageCapability = LedgerAccess.resolve(serverPlayer, villageId);
        if (villageCapability == null) {
            return InteractionResult.FAIL;
        }

        LedgerSession.openHeld(serverPlayer, villageCapability, stack);

        return InteractionResult.SUCCESS;
    }
}
