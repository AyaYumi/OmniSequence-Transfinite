package com.atir.molecularmanipulator.starcomputation;

import appeng.menu.guisync.PacketWritable;
import com.atir.molecularmanipulator.blockentity.StarOrreryRepair.Part;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

/** Four body materials and one count per ring let the client select any prefix without another request. */
public record StarOrreryRepairSummary(int limit, int target, @Nullable Direction facing, int hits,
        List<Gap> gaps, List<Integer> stock) implements PacketWritable {
    public static final StarOrreryRepairSummary EMPTY = new StarOrreryRepairSummary(0, 0, null, 0, List.of(), List.of());
    public record Gap(Part part, int ring, int missing, int blocked, int unloaded, @Nullable BlockPos first) {}
    public record Demand(Part part, int missing, int available) {}
    public record Scope(List<Demand> demands, int body, int base, int rings, int blocked, int unloaded,
                        @Nullable BlockPos first) {
        public int total() { return body + base + rings; }
        public int available() { return demands.stream().mapToInt(Demand::available).sum(); }
        public boolean partial() { return first == null && available() > 0 && available() < total(); }
    }

    public Scope scope(int level) {
        int body = 0, base = 0, rings = 0, blocked = 0, unloaded = 0;
        BlockPos first = null;
        var needs = new int[Part.values().length];
        for (var gap : gaps) {
            if (gap.ring() > level) continue;
            if (first == null) first = gap.first();
            blocked += gap.blocked();
            unloaded += gap.unloaded();
            needs[gap.part().ordinal()] += gap.missing();
            switch (gap.part()) {
                case CASING, PORT -> body += gap.missing();
                case ENGRAVED, GILDED -> base += gap.missing();
                default -> rings += gap.missing();
            }
        }
        var demands = new ArrayList<Demand>();
        for (var part : Part.values()) {
            int need = needs[part.ordinal()];
            if (need > 0) demands.add(new Demand(part, need, Math.min(need, stock.get(part.ordinal()))));
        }
        return new Scope(List.copyOf(demands), body, base, rings, blocked, unloaded, first);
    }

    public StarOrreryRepairSummary(RegistryFriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt(), buf.readNullable(b -> b.readEnum(Direction.class)), buf.readVarInt(),
                buf.readList(b -> new Gap(b.readEnum(Part.class), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                        b.readVarInt(), b.readNullable(p -> p.readBlockPos()))), buf.readList(b -> b.readVarInt()));
    }

    @Override public void writeToPacket(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(limit);
        buf.writeVarInt(target);
        buf.writeNullable(facing, (b, d) -> b.writeEnum(d));
        buf.writeVarInt(hits);
        buf.writeCollection(gaps, (b, gap) -> {
            b.writeEnum(gap.part());
            b.writeVarInt(gap.ring());
            b.writeVarInt(gap.missing());
            b.writeVarInt(gap.blocked());
            b.writeVarInt(gap.unloaded());
            b.writeNullable(gap.first(), (p, pos) -> p.writeBlockPos(pos));
        });
        buf.writeCollection(stock, (b, amount) -> b.writeVarInt(amount));
    }
}
