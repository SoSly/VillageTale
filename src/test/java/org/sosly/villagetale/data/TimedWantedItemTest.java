package org.sosly.villagetale.data;

import com.google.gson.JsonArray;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.matchers.ItemOrTagMatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimedWantedItemTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void descriptionsUseItemTranslationKeysWithoutChangingSearchIdentity() {
        var stairs = new WantedItem(Items.OAK_STAIRS, 1, 0);
        assertEquals("block.minecraft.oak_stairs", stairs.getDescriptionId());
        assertEquals(stairs.getDescriptionId(), selector("minecraft:oak_stairs").getDescriptionId());
        var matcher = new ItemOrTagMatcher();
        matcher.getItems().add(Items.COAL);
        matcher.getItems().add(Items.CHARCOAL);
        var fuel = new WantedItem(matcher, 3, 0, "villagetale.wanted.fuel");
        assertEquals("villagetale.wanted.fuel", fuel.getDescriptionId());
        assertTrue(new TimedWantedItem(fuel, 18000).matches(selector("minecraft:charcoal", "minecraft:coal")));
    }

    @Test
    void itemIdentityIgnoresQuantitiesAndRequestSource() {
        var missing = new TimedWantedItem(new WantedItem(Items.LEAD, 2, 1), 18000);
        assertTrue(missing.matches(selector("minecraft:lead")));
        assertFalse(missing.matches(new WantedItem(Items.STICK, 2, 1)));
    }

    @Test
    void selectorsIgnoreOrderAndDuplicatesButNotTags() {
        var missing = new TimedWantedItem(selector("#minecraft:hoes", "minecraft:stick"), 18000);
        assertTrue(missing.matches(selector("minecraft:stick", "#minecraft:hoes", "minecraft:stick")));
        assertFalse(missing.matches(selector("minecraft:stick", "#minecraft:axes")));
        assertFalse(missing.matches(selector("#minecraft:hoes")));
    }

    @Test
    void predicateIdentitySurvivesReconstructionWithoutMergingOverlappingSearches() {
        var missing = new TimedWantedItem(new WantedItem("villagetale:food", stack -> stack.has(DataComponents.FOOD), 3, 0), 18000);
        assertTrue(missing.matches(new WantedItem("villagetale:food", stack -> stack.has(DataComponents.FOOD), 1, 0)));
        assertFalse(missing.matches(new WantedItem(Items.BREAD, 1, 0)));
    }

    private WantedItem selector(String... entries) {
        JsonArray json = new JsonArray();
        for (String entry : entries) {
            json.add(entry);
        }
        var matcher = new ItemOrTagMatcher();
        matcher.loadFromJson(json);
        return new WantedItem(matcher, 1, 0);
    }
}
