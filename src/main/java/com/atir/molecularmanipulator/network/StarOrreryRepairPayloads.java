package com.atir.molecularmanipulator.network;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.network.BuildingPayloads.Placement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Requests use the permission-checked menu. Even a completely missing structure fits one bounded page. */
public final class StarOrreryRepairPayloads {
    private static final int MAX_ENTRIES = 26 + 928 + 504;
    private static Consumer<Preview> handler = ignored -> {};
    private StarOrreryRepairPayloads() {}

    public record Preview(GlobalPos core, List<Placement> placements) implements CustomPacketPayload {
        static final Type<Preview> TYPE = new Type<>(MolecularManipulator.id("star_orrery_repair_preview"));
        static final StreamCodec<RegistryFriendlyByteBuf, Preview> CODEC = StreamCodec.of((buf, data) -> {
            buf.writeGlobalPos(data.core);
            buf.writeVarInt(data.placements.size());
            for (var entry : data.placements) {
                buf.writeBlockPos(entry.position());
                buf.writeVarInt(entry.state());
                buf.writeBoolean(entry.conflict());
            }
        }, buf -> {
            var core = buf.readGlobalPos();
            int size = buf.readVarInt();
            if (size < 0 || size > MAX_ENTRIES) throw new IllegalArgumentException("Invalid repair preview size");
            var entries = new ArrayList<Placement>(size);
            for (int i = 0; i < size; i++) entries.add(new Placement(buf.readBlockPos(), buf.readVarInt(), buf.readBoolean()));
            return new Preview(core, entries);
        });
        @Override public Type<Preview> type() { return TYPE; }
    }

    public static void send(ServerPlayer player, BlockPos core, List<Placement> entries) {
        PacketDistributor.sendToPlayer(player, new Preview(GlobalPos.of(player.level().dimension(), core), entries));
    }

    public static void setHandler(Consumer<Preview> receiver) { handler = receiver; }
    static void receive(Preview preview) { handler.accept(preview); }
}
