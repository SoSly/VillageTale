package org.sosly.villagetale.network;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.network.packets.clientbound.OpenResidentRecord;
import org.sosly.villagetale.network.packets.clientbound.OpenVillagerConversionScreen;
import org.sosly.villagetale.network.packets.clientbound.RemoveZoneBoundary;
import org.sosly.villagetale.network.packets.clientbound.SetLedgerScreen;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;
import org.sosly.villagetale.network.packets.clientbound.VillageBoundary;
import org.sosly.villagetale.network.packets.clientbound.VillagerEquipmentSync;
import org.sosly.villagetale.network.packets.clientbound.VillagerProfessionSync;
import org.sosly.villagetale.network.packets.clientbound.VillagerRecipesSync;
import org.sosly.villagetale.network.packets.clientbound.ZoneBoundary;
import org.sosly.villagetale.network.packets.serverbound.AdjustZoneSetting;
import org.sosly.villagetale.network.packets.serverbound.AssignBed;
import org.sosly.villagetale.network.packets.serverbound.ConvertVillager;
import org.sosly.villagetale.network.packets.serverbound.CreateZone;
import org.sosly.villagetale.network.packets.serverbound.DeleteZone;
import org.sosly.villagetale.network.packets.serverbound.EndVillagerConversation;
import org.sosly.villagetale.network.packets.serverbound.ReplanZone;
import org.sosly.villagetale.network.packets.serverbound.SetLedgerMode;
import org.sosly.villagetale.network.packets.serverbound.UpdateProductionGoals;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillageInfo;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerAssignment;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerRecipes;
import org.sosly.villagetale.network.packets.serverbound.UpdateZoneFilters;
import org.sosly.villagetale.network.packets.serverbound.UpdateZoneName;

public final class NetworkHandler {
    private NetworkHandler() {}

    public record Clientbound<T extends BasePacket>(Type<T> type, StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {}

    public record Serverbound<T extends BasePacket>(Type<T> type, StreamCodec<RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {}

    public static final List<Clientbound<?>> CLIENTBOUND = List.of(
            new Clientbound<>(OpenResidentRecord.TYPE, StreamCodec.ofMember(OpenResidentRecord::encode, OpenResidentRecord::decode), OpenResidentRecord::handle),
            new Clientbound<>(OpenVillagerConversionScreen.TYPE, StreamCodec.ofMember(OpenVillagerConversionScreen::encode, OpenVillagerConversionScreen::decode), OpenVillagerConversionScreen::handle),
            new Clientbound<>(RemoveZoneBoundary.TYPE, StreamCodec.ofMember(RemoveZoneBoundary::encode, RemoveZoneBoundary::decode), RemoveZoneBoundary::handle),
            new Clientbound<>(SetLedgerScreen.TYPE, StreamCodec.ofMember(SetLedgerScreen::encode, SetLedgerScreen::decode), SetLedgerScreen::handle),
            new Clientbound<>(SyncVillageCapability.TYPE, StreamCodec.ofMember(SyncVillageCapability::encode, SyncVillageCapability::decode), SyncVillageCapability::handle),
            new Clientbound<>(VillageBoundary.TYPE, StreamCodec.ofMember(VillageBoundary::encode, VillageBoundary::decode), VillageBoundary::handle),
            new Clientbound<>(VillagerEquipmentSync.TYPE, StreamCodec.ofMember(VillagerEquipmentSync::encode, VillagerEquipmentSync::decode), VillagerEquipmentSync::handle),
            new Clientbound<>(VillagerProfessionSync.TYPE, StreamCodec.ofMember(VillagerProfessionSync::encode, VillagerProfessionSync::decode), VillagerProfessionSync::handle),
            new Clientbound<>(VillagerRecipesSync.TYPE, StreamCodec.ofMember(VillagerRecipesSync::encode, VillagerRecipesSync::decode), VillagerRecipesSync::handle),
            new Clientbound<>(ZoneBoundary.TYPE, StreamCodec.ofMember(ZoneBoundary::encode, ZoneBoundary::decode), ZoneBoundary::handle)
    );

    public static final List<Serverbound<?>> SERVERBOUND = List.of(
            new Serverbound<>(AdjustZoneSetting.TYPE, StreamCodec.ofMember(AdjustZoneSetting::encode, AdjustZoneSetting::decode), AdjustZoneSetting::handle),
            new Serverbound<>(AssignBed.TYPE, StreamCodec.ofMember(AssignBed::encode, AssignBed::decode), AssignBed::handle),
            new Serverbound<>(ConvertVillager.TYPE, StreamCodec.ofMember(ConvertVillager::encode, ConvertVillager::decode), ConvertVillager::handle),
            new Serverbound<>(CreateZone.TYPE, StreamCodec.ofMember(CreateZone::encode, CreateZone::decode), CreateZone::handle),
            new Serverbound<>(DeleteZone.TYPE, StreamCodec.ofMember(DeleteZone::encode, DeleteZone::decode), DeleteZone::handle),
            new Serverbound<>(EndVillagerConversation.TYPE, StreamCodec.ofMember(EndVillagerConversation::encode, EndVillagerConversation::decode), EndVillagerConversation::handle),
            new Serverbound<>(ReplanZone.TYPE, StreamCodec.ofMember(ReplanZone::encode, ReplanZone::decode), ReplanZone::handle),
            new Serverbound<>(SetLedgerMode.TYPE, StreamCodec.ofMember(SetLedgerMode::encode, SetLedgerMode::decode), SetLedgerMode::handle),
            new Serverbound<>(UpdateProductionGoals.TYPE, StreamCodec.ofMember(UpdateProductionGoals::encode, UpdateProductionGoals::decode), UpdateProductionGoals::handle),
            new Serverbound<>(UpdateVillageInfo.TYPE, StreamCodec.ofMember(UpdateVillageInfo::encode, UpdateVillageInfo::decode), UpdateVillageInfo::handle),
            new Serverbound<>(UpdateVillagerAssignment.TYPE, StreamCodec.ofMember(UpdateVillagerAssignment::encode, UpdateVillagerAssignment::decode), UpdateVillagerAssignment::handle),
            new Serverbound<>(UpdateVillagerRecipes.TYPE, StreamCodec.ofMember(UpdateVillagerRecipes::encode, UpdateVillagerRecipes::decode), UpdateVillagerRecipes::handle),
            new Serverbound<>(UpdateZoneFilters.TYPE, StreamCodec.ofMember(UpdateZoneFilters::encode, UpdateZoneFilters::decode), UpdateZoneFilters::handle),
            new Serverbound<>(UpdateZoneName.TYPE, StreamCodec.ofMember(UpdateZoneName::encode, UpdateZoneName::decode), UpdateZoneName::handle)
    );
}
