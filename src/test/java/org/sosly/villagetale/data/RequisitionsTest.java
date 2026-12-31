package org.sosly.villagetale.data;

import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.profession.professions.Farmer;
import org.sosly.villagetale.profession.professions.Porter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RequisitionsTest {
    private final VillageCapability village = new VillageCapability();
    private final Requisitions orders = village.getRequisitions();
    private final UUID worker = UUID.randomUUID();
    private final UUID workplace = UUID.randomUUID();
    private final UUID porter = UUID.randomUUID();
    private final WantedItem hoe = new WantedItem(Items.IRON_HOE, 1, 0);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void mergesOnlyCompatibleUnclaimedDepositsAtOneWorkplace() {
        orders.pickup(workplace, new ItemStack(Items.EGG, 12));
        orders.pickup(workplace, new ItemStack(Items.EGG, 7));
        var first = orders.claim(porter);
        assertEquals(16, first.remaining());
        var second = orders.claim(UUID.randomUUID());
        assertEquals(3, second.remaining());
        orders.pickup(workplace, new ItemStack(Items.EGG, 1));
        orders.pickup(UUID.randomUUID(), new ItemStack(Items.EGG, 1));
        ItemStack tagged = new ItemStack(Items.EGG, 2);
        CustomData.update(DataComponents.CUSTOM_DATA, tagged, data -> data.putInt("batch", 2));
        orders.pickup(workplace, tagged);
        assertEquals(3, second.remaining());
        assertEquals(1, orders.claim(UUID.randomUUID()).remaining());
        assertEquals(1, orders.claim(UUID.randomUUID()).remaining());
        assertTrue(ItemStack.matches(tagged, orders.claim(UUID.randomUUID()).requested()));
        assertNull(orders.claim(UUID.randomUUID()));
    }

    @Test
    void preservesFifoClaimsPartialCargoAndToolIdentityAcrossReload() {
        village.setUUID(UUID.randomUUID());
        village.setName("Oak");
        orders.pickup(workplace, new ItemStack(Items.WHEAT, 64));
        orders.requestTool(workplace, worker, hoe, new ItemStack(Items.IRON_HOE));
        orders.requestTool(workplace, worker, hoe, new ItemStack(Items.IRON_HOE));
        var first = orders.claim(porter);
        assertSame(first, orders.claim(porter));
        first.collected(first.requested(), 24);
        first.deliverPartial();
        assertFalse(village.serializeForLedger().contains("requisitions"));
        VillageCapability saved = new VillageCapability();
        saved.deserializeNBT(village.serializeNBT());
        Requisitions loaded = saved.getRequisitions();
        var route = loaded.claim(porter);
        assertTrue(route.delivering());
        assertEquals(24, route.cargo().getCount());
        assertTrue(route.cargo().is(Items.WHEAT));
        var tool = loaded.claim(UUID.randomUUID());
        assertSame(loaded.replacement(worker, hoe), tool);
        assertEquals(workplace, tool.workplace());
        assertNull(loaded.claim(UUID.randomUUID()));
        route.delivered(7);
        assertEquals(17, route.cargo().getCount());
        route.delivered(17);
        assertNull(loaded.active(porter));
    }

    @Test
    void brokenToolCancelsUnclaimedOrderImmediately() {
        Villager villager = mock(Villager.class);
        when(villager.getUUID()).thenReturn(worker);
        orders.requestTool(workplace, worker, hoe, new ItemStack(Items.IRON_HOE));
        assertFalse(orders.waitForDelivery(villager, hoe));
        assertNull(orders.claim(porter));
    }

    @Test
    void porterNeedsNoWorkplaceAndChangingJobsReleasesClaim() {
        Resident resident = new Resident(porter, "Pat", Porter.ID, UUID.randomUUID(), null);
        village.putResident(resident);
        assertFalse(resident.requiresWorkplace());
        assertFalse(resident.unemployed());
        assertFalse(resident.needsAttention());
        assertTrue(resident.withHome(null).needsAttention());
        orders.requestTool(workplace, worker, hoe, new ItemStack(Items.IRON_HOE));
        orders.claim(porter).collected(new ItemStack(Items.IRON_HOE), 1);
        village.putResident(resident.withName("Sam"));
        assertTrue(orders.active(porter).delivering());
        village.putResident(resident.withProfession(Farmer.ID));
        assertNull(orders.active(porter));
        assertNull(orders.replacement(worker, hoe));
    }
}
