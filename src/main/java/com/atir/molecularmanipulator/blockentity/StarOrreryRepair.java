package com.atir.molecularmanipulator.blockentity;

import appeng.api.stacks.AEItemKey;
import com.atir.molecularmanipulator.blockentity.StarOrreryAutoAssembly.Slot;
import com.atir.molecularmanipulator.blockentity.StarOrreryAutoAssembly.Socket;
import com.atir.molecularmanipulator.building.BuildingTransfer;
import com.atir.molecularmanipulator.building.ConstructionEffectEmitter;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.network.BuildingPayloads;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.starcomputation.StarOrreryCoreStructure;
import com.atir.molecularmanipulator.starcomputation.StarOrreryFoundation;
import com.atir.molecularmanipulator.starcomputation.StarOrreryRepairSummary;
import com.atir.molecularmanipulator.starcomputation.StarOrreryRepairSummary.Gap;
import com.google.common.base.Suppliers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/** Server-side physical work only. Certification and calibration are owned by the core. */
public final class StarOrreryRepair {
    private StarOrreryRepair() {}

    public enum Part {
        CASING(() -> ModContent.STAR_COMPUTATION_ENGINE_CASING.get()),
        PORT(() -> ModContent.STAR_COMPUTATION_OBSERVATION_PORT.get()),
        ENGRAVED(() -> ModContent.STAR_ORRERY_ENGRAVED_PLINTH.get()),
        GILDED(() -> ModContent.STAR_ORRERY_GILDED_PLINTH.get()),
        REFERENCE(() -> ModContent.REFERENCE_STAR_POSITION_ANCHOR.get()),
        QUANTUM(() -> ModContent.QUANTUM_STAR_POSITION_ANCHOR.get()),
        TERMINAL(() -> ModContent.TERMINAL_STAR_POSITION_ANCHOR.get());

        private final Supplier<Block> block;
        private final Supplier<AEItemKey> key;
        Part(Supplier<Block> block) {
            this.block = block;
            key = Suppliers.memoize(() -> AEItemKey.of(block.get().asItem()));
        }
        public Block block() { return block.get(); }
        static Part anchor(int tier) { return switch (tier) { case 0 -> REFERENCE; case 1 -> QUANTUM; default -> TERMINAL; }; }
        BlockState state(Direction facing) {
            var state = block().defaultBlockState();
            return state.hasProperty(HorizontalDirectionalBlock.FACING)
                    ? state.setValue(HorizontalDirectionalBlock.FACING, facing) : state;
        }
    }

    public record Result(@Nullable String failure, @Nullable BlockPos position, int placed, boolean partial) {
        static Result fail(String reason, BlockPos pos) { return new Result(reason, pos, 0, false); }
    }
    record Alignment(Direction facing, int hits) {}
    private record Cell(Slot slot, Socket socket) {}

    private static final class Counts {
        int missing, blocked, unloaded;
        BlockPos first;
        void add(Cell cell) {
            if (cell.socket == Socket.AIR) missing++;
            else if (cell.socket != Socket.MATCH) {
                if (first == null) first = cell.slot.pos();
                if (cell.socket == Socket.CHUNKS) unloaded++; else blocked++;
            }
        }
    }

    public static final class Scan {
        private final List<Cell> cells = new ArrayList<>();
        private final List<StarOrreryAutoAssembly.Plan> prefixes = new ArrayList<>();
        private final int[] stock = new int[Part.values().length];
        private final Direction facing;
        private final List<StarOrreryAutoAssembly.MaterialSource> sources;

        private Scan(StarComputationEngineCoreBlockEntity core, ServerPlayer player, boolean body, int target, boolean queryStock) {
            facing = core.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
            var level = (ServerLevel) core.getLevel();
            var origin = core.getBlockPos();
            if (body) {
                for (var member : StarOrreryCoreStructure.members()) {
                    var part = member.material() == StarOrreryCoreStructure.Material.CASING ? Part.CASING : Part.PORT;
                    add(level, origin, player, new Slot(origin.offset(member.offset()), -1, part));
                }
                for (var member : StarOrreryFoundation.members()) {
                    var part = member.material() == StarOrreryFoundation.Material.PLINTH ? Part.ENGRAVED : Part.GILDED;
                    add(level, origin, player, new Slot(StarOrreryFoundation.position(origin, facing, member), -1, part));
                }
            }
            if (target > 0) for (var slot : StarOrreryAutoAssembly.slots(origin, facing, target)) add(level, origin, player, slot);
            var needed = new ArrayList<AEItemKey>();
            if (queryStock) for (var part : Part.values()) {
                if (stock[part.ordinal()] > 0) needed.add(part.key.get());
            }
            sources = needed.isEmpty() ? List.of() : StarOrreryAutoAssembly.sources(core, player, needed);
            for (var part : Part.values()) {
                int i = part.ordinal();
                if (stock[i] > 0) stock[i] = sources.isEmpty() ? 0 : StarOrreryAutoAssembly.available(sources, part.key.get(), stock[i]);
            }
        }

        private void add(ServerLevel level, BlockPos origin, ServerPlayer player, Slot slot) {
            var socket = probe(level, origin, player, facing, slot);
            cells.add(new Cell(slot, socket));
            if (socket == Socket.AIR) stock[slot.part().ordinal()]++;
        }

        public StarOrreryAutoAssembly.Plan assembly(int target) {
            if (prefixes.isEmpty()) {
                var counts = new StarOrreryAutoAssembly.SocketCounts();
                int ring = 0;
                for (var cell : cells) {
                    if (cell.slot.ring() < 0) continue;
                    if (cell.slot.ring() != ring) {
                        prefixes.add(counts.plan(tier -> stock[Part.anchor(tier).ordinal()]));
                        ring++;
                    }
                    counts.add(cell.slot, cell.socket);
                }
                prefixes.add(counts.plan(tier -> stock[Part.anchor(tier).ordinal()]));
            }
            return target < 1 || target > prefixes.size() ? new StarOrreryAutoAssembly.Plan(List.of(), "anchor_chunks")
                    : prefixes.get(target - 1);
        }

        public StarOrreryRepairSummary summary(StarComputationEngineCoreBlockEntity core, int limit, int target) {
            var counts = new Counts[4 + limit];
            Arrays.setAll(counts, i -> new Counts());
            Counts firstConflict = null;
            for (var cell : cells) {
                var slot = cell.slot;
                if (slot.ring() >= limit) continue;
                var group = counts[slot.ring() < 0 ? slot.part().ordinal() : 4 + slot.ring()];
                group.add(cell);
                if (firstConflict == null && group.first != null) firstConflict = group;
            }
            var gaps = new ArrayList<Gap>();
            for (int i = 0; i < counts.length; i++) {
                var c = counts[i];
                if (c.missing == 0 && c.first == null) continue;
                var part = i < 4 ? Part.values()[i] : Part.anchor((i - 4) / 3);
                var gap = new Gap(part, Math.max(0, i - 3), c.missing, c.blocked, c.unloaded, c.first);
                // Body materials are interleaved in placement order, unlike the ring prefixes.
                if (c == firstConflict) gaps.addFirst(gap); else gaps.add(gap);
            }
            var alignment = suggest(core);
            return new StarOrreryRepairSummary(limit, target,
                    alignment.facing, alignment.hits, List.copyOf(gaps), Arrays.stream(stock).boxed().toList());
        }

        private List<BuildingPayloads.Placement> projection() {
            var result = new ArrayList<BuildingPayloads.Placement>();
            for (var cell : cells) {
                if (cell.socket != Socket.AIR && cell.socket != Socket.SPACE) continue;
                result.add(new BuildingPayloads.Placement(cell.slot.pos(), Block.getId(cell.slot.part().state(facing)),
                        cell.socket == Socket.SPACE));
            }
            return result;
        }
    }

    public static Scan scan(StarComputationEngineCoreBlockEntity core, @Nullable ServerPlayer player,
                            boolean body, int target) {
        if (target < 0 || target > 9) throw new IllegalArgumentException("Invalid ring count");
        return new Scan(core, player, body, target, true);
    }

    public static List<BuildingPayloads.Placement> projection(StarComputationEngineCoreBlockEntity core,
                                                               ServerPlayer player, int target) {
        return new Scan(core, player, true, target, false).projection();
    }

    static boolean permitted(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return player.level() == level && player.mayBuild() && !player.isSpectator() && level.mayInteract(player, pos)
                && player.mayUseItemAt(pos, Direction.UP, ItemStack.EMPTY) && !BuildingTransfer.locked(level, pos);
    }

    private static Socket probe(ServerLevel level, BlockPos origin, @Nullable ServerPlayer player, Direction facing, Slot slot) {
        var pos = slot.pos();
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return Socket.SPACE;
        if (!level.hasChunkAt(pos)) return Socket.CHUNKS;
        if (StarOrreryOwnership.ownedByOther(level, pos, origin)) return Socket.SPACE;
        var state = level.getBlockState(pos);
        var block = slot.part().block();
        if (slot.ring() < 0 ? state.is(block) : StarComputationEngineCoreBlockEntity.starOrreryProbe(
                state, block, facing, slot.ring(), false) == StarOrreryRings.Probe.MATCH) return Socket.MATCH;
        if (!state.isAir() || level.getBlockEntity(pos) != null) return Socket.SPACE;
        if (BuildingTransfer.locked(level, pos) || player != null && !permitted(level, player, pos)) return Socket.PERMISSION;
        return Socket.AIR;
    }

    static Result execute(StarComputationEngineCoreBlockEntity core, ServerPlayer player,
                          boolean body, int target, boolean allowPartial) {
        var origin = core.getBlockPos();
        if (!(core.getLevel() instanceof ServerLevel level) || !permitted(level, player, origin)
                || !core.canInteract(player) || !body && !core.isFormed()) return Result.fail("permission", origin);
        var scan = scan(core, player, body, target);
        var remaining = scan.stock.clone();
        var batch = new ArrayList<Slot>();
        var check = new ArrayList<Slot>();
        boolean partial = false;
        for (var cell : scan.cells) {
            var slot = cell.slot;
            if (cell.socket == Socket.AIR) {
                int i = slot.part().ordinal();
                if (remaining[i] == 0) { partial = true; continue; }
                remaining[i]--;
                batch.add(slot);
            } else if (cell.socket != Socket.MATCH) {
                return Result.fail(cell.socket.name().toLowerCase(Locale.ROOT), slot.pos());
            }
            check.add(slot);
        }
        if (partial && (!allowPartial || batch.isEmpty())) return Result.fail("materials", null);
        if (batch.isEmpty()) return new Result(null, null, 0, false);

        var taken = new ArrayList<StarOrreryAutoAssembly.Withdrawal>();
        var changed = new ArrayList<BlockSnapshot>();
        boolean committed = false;
        BlockPos current = origin;
        try {
            for (var part : Part.values()) {
                int i = part.ordinal();
                int demand = scan.stock[i] - remaining[i];
                if (demand > 0 && !StarOrreryAutoAssembly.withdraw(scan.sources, part.key.get(), demand, taken)) {
                    return Result.fail("materials", null);
                }
            }
            for (var slot : batch) {
                current = slot.pos();
                var socket = probe(level, origin, player, scan.facing, slot);
                if (socket != Socket.AIR) return Result.fail(socket == Socket.MATCH ? "failed"
                        : socket.name().toLowerCase(Locale.ROOT), current);
                var previous = level.getBlockState(current);
                var snapshot = BlockSnapshot.create(level.dimension(), level, current);
                changed.add(snapshot);
                if (!level.setBlock(current, slot.part().state(scan.facing), Block.UPDATE_CLIENTS)) {
                    return Result.fail("failed", current);
                }
                if (NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(snapshot, previous, player)).isCanceled()) {
                    return Result.fail("permission", current);
                }
            }
            for (var slot : batch) level.updateNeighborsAt(slot.pos(), slot.part().block());
            // Placement listeners and neighbor callbacks can invalidate previously correct members too.
            for (var slot : check) {
                current = slot.pos();
                if (probe(level, origin, player, scan.facing, slot) != Socket.MATCH || BuildingTransfer.locked(level, current)) {
                    return Result.fail("failed", current);
                }
            }
            if (core.isRemoved() || !level.hasChunkAt(origin) || level.getBlockEntity(origin) != core
                    || !permitted(level, player, origin) || core.getBlockState().getValue(HorizontalDirectionalBlock.FACING) != scan.facing) {
                return Result.fail("failed", origin);
            }
            committed = true;
        } catch (RuntimeException error) {
            RateLimitedLog.error("Orrery placement failed at {}", current, error);
            return Result.fail("failed", current);
        } finally {
            if (!committed) {
                for (var snapshot : changed.reversed()) {
                    try { snapshot.restore(Block.UPDATE_CLIENTS); }
                    catch (RuntimeException error) { RateLimitedLog.error("Orrery snapshot restore failed", error); }
                }
                StarOrreryAutoAssembly.refund(taken, stack -> StarOrreryAutoAssembly.returnToPlayer(player, stack));
            }
        }
        var positions = batch.stream().map(Slot::pos).toList();
        ConstructionEffectEmitter.emit(level, ConstructionEffectEmitter.siteId(level, origin), origin,
                ConstructionEffectEmitter.boundsForPositions(origin, positions), BuildingPayloads.EFFECT_COMPLETE, 1.0F, positions);
        return new Result(null, null, batch.size(), partial);
    }

    static Alignment suggest(StarComputationEngineCoreBlockEntity core) {
        // A rotated core can still light the symmetric first ring, or all three for a half turn.
        int lit = core.getLitRings();
        if (lit >= 4 && lit >= core.getBuiltRingsHighWater()) return new Alignment(null, 0);
        var level = (ServerLevel) core.getLevel();
        var origin = core.getBlockPos();
        return detect(origin, core.getBlockState().getValue(HorizontalDirectionalBlock.FACING),
                (pos, ring) -> level.hasChunkAt(pos) && level.getBlockState(pos).is(Part.anchor(ring / 3).block())
                        && !StarOrreryOwnership.ownedByOther(level, pos, origin));
    }

    static Alignment detect(BlockPos origin, Direction current, BiPredicate<BlockPos, Integer> matches) {
        int best = 3;
        Direction candidate = null;
        for (var facing : Direction.Plane.HORIZONTAL) {
            int hits = 0;
            for (int ring = 0; ring < 9; ring++) for (int i = 0; i < StarOrreryRings.slotCount(ring); i++) {
                if (matches.test(StarOrreryRings.slot(origin, facing, ring, i), ring)) hits++;
            }
            if (hits > best) { best = hits; candidate = facing; }
            else if (hits == best) candidate = null;
        }
        return candidate == null || candidate == current ? new Alignment(null, 0) : new Alignment(candidate, best);
    }
}
