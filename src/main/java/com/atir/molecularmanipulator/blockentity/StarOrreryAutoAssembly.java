package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.me.helpers.MachineSource;
import appeng.me.helpers.PlayerSource;
import com.atir.molecularmanipulator.blockentity.StarOrreryRepair.Part;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A read-only preview and a reversible, server-thread transaction for fixed ring sockets. */
public final class StarOrreryAutoAssembly {
    public record Supply(int tier, int placed, int required, long available) {}
    public record Plan(List<Supply> supplies, @Nullable String blocked) {
        public Plan { supplies = List.copyOf(supplies); }
    }

    record Slot(BlockPos pos, int ring, Part part) {
        int tier() { return StarOrreryRings.tierOf(ring); }
    }
    enum Socket { MATCH, AIR, SPACE, CHUNKS, PERMISSION }
    record Inspection(Plan plan, List<Slot> missing) {
        Inspection { missing = List.copyOf(missing); }
    }

    private StarOrreryAutoAssembly() {}

    /** With no player, only the core's ME storage contributes to the material preview. */
    public static Plan plan(StarComputationEngineCoreBlockEntity core, int target,
            @Nullable ServerPlayer player) {
        if (!(core.getLevel() instanceof ServerLevel) || target < 1 || target > 9) return new Plan(List.of(), "anchor_chunks");
        return StarOrreryRepair.scan(core, player, false, target).assembly(target);
    }

    public static IntFunction<Plan> preview(StarComputationEngineCoreBlockEntity core, @Nullable ServerPlayer player) {
        if (!(core.getLevel() instanceof ServerLevel)) return target -> new Plan(List.of(), "anchor_chunks");
        return StarOrreryRepair.scan(core, player, false, 9)::assembly;
    }

    /** Only called after the core has checked the upgrade rule, target and energy prerequisites. */
    @Nullable
    static String assemble(StarComputationEngineCoreBlockEntity core, int target, ServerPlayer player) {
        var result = StarOrreryRepair.execute(core, player, false, target, false);
        return result.failure() == null ? null : "anchor_" + result.failure();
    }

    static List<Slot> slots(BlockPos core, Direction facing, int target) {
        if (target < 1 || target > StarOrreryRings.RINGS) throw new IllegalArgumentException("Target ring must be 1..9");
        var result = new ArrayList<Slot>();
        for (int ring = 0; ring < target; ring++) for (int index = 0; index < StarOrreryRings.slotCount(ring); index++) {
            result.add(new Slot(StarOrreryRings.slot(core, facing, ring, index), ring, Part.anchor(ring / 3)));
        }
        return List.copyOf(result);
    }

    static Inspection inspect(List<Slot> slots, Function<Slot, Socket> reader, IntToLongFunction available) {
        var counts = new SocketCounts();
        var missing = new ArrayList<Slot>();
        for (var slot : slots) {
            var socket = reader.apply(slot);
            counts.add(slot, socket);
            if (socket == Socket.AIR) missing.add(slot);
        }
        return new Inspection(counts.plan(available), missing);
    }

    static final class SocketCounts {
        private final int[] placed = new int[3];
        private final int[] required = new int[3];
        private final int[] missing = new int[3];
        private String firstFailure;

        void add(Slot slot, Socket socket) {
            int tier = slot.tier();
            required[tier]++;
            if (socket == Socket.MATCH) placed[tier]++;
            else if (socket == Socket.AIR) missing[tier]++;
            else if (firstFailure == null) firstFailure = blocked(socket);
        }

        Plan plan(IntToLongFunction available) {
            var supplies = new ArrayList<Supply>(3);
            for (int tier = 0; tier < required.length; tier++) {
                supplies.add(new Supply(tier, placed[tier], required[tier],
                        missing[tier] == 0 ? 0 : Math.min(missing[tier], available.applyAsLong(tier))));
            }
            return new Plan(supplies, firstFailure);
        }
    }

    static String blocked(Socket socket) {
        return switch (socket) {
            case CHUNKS -> "anchor_chunks";
            case PERMISSION -> "anchor_permission";
            case SPACE -> "anchor_space";
            default -> "anchor_failed";
        };
    }

    interface MaterialSource {
        long extract(AEItemKey key, long amount, Actionable mode);
        long insert(AEItemKey key, long amount);
    }
    record Withdrawal(MaterialSource source, AEItemKey key, long amount) {}

    static int available(List<MaterialSource> sources, AEItemKey key, int demand) {
        int remaining = demand;
        for (var source : sources) {
            if (remaining <= 0) break;
            remaining -= Math.clamp(source.extract(key, remaining, Actionable.SIMULATE), 0, remaining);
        }
        return demand - remaining;
    }

    static boolean withdraw(List<MaterialSource> sources, AEItemKey key, int demand, List<Withdrawal> taken) {
        long remaining = demand;
        for (var source : sources) {
            if (remaining <= 0) break;
            long amount = source.extract(key, remaining, Actionable.MODULATE);
            if (amount > 0) {
                taken.add(new Withdrawal(source, key, amount));
                remaining -= amount;
            }
        }
        return remaining == 0;
    }

    static void refund(List<Withdrawal> taken, Consumer<ItemStack> remainder) {
        for (int index = taken.size() - 1; index >= 0; index--) {
            var entry = taken.get(index);
            long left = entry.amount();
            try {
                left -= entry.source().insert(entry.key(), left);
            } catch (RuntimeException error) {
                RateLimitedLog.error("Orrery refund failed for {}, returning to player", entry.key(), error);
            }
            while (left > 0) {
                int count = (int) Math.min(left, entry.key().toStack().getMaxStackSize());
                remainder.accept(entry.key().toStack(count));
                left -= count;
            }
        }
        taken.clear();
    }

    static List<MaterialSource> sources(StarComputationEngineCoreBlockEntity core, @Nullable ServerPlayer player,
                                        List<AEItemKey> needed) {
        var result = new ArrayList<MaterialSource>(2);
        if (player != null) result.add(new InventorySource(player.getInventory(), needed));
        var grid = core.getMainNode().isActive() ? core.getMainNode().getGrid() : null;
        if (grid != null) result.add(new NetworkSource(grid.getStorageService().getInventory(),
                player == null ? new MachineSource(core) : new PlayerSource(player)));
        return result;
    }

    record NetworkSource(MEStorage storage, IActionSource source) implements MaterialSource {
        @Override public long extract(AEItemKey key, long amount, Actionable mode) {
            return storage.extract(key, amount, mode, source);
        }
        @Override public long insert(AEItemKey key, long amount) {
            return storage.insert(key, amount, Actionable.MODULATE, source);
        }
    }

    static final class InventorySource implements MaterialSource {
        private final Inventory inventory;
        private final HashMap<AEItemKey, Integer> counts = new HashMap<>();

        InventorySource(Inventory inventory, List<AEItemKey> needed) {
            this.inventory = inventory;
            if (needed.isEmpty()) return;
            for (var stack : inventory.getNonEquipmentItems()) {
                if (stack.isEmpty()) continue;
                for (var key : needed) {
                    if (!key.matches(stack)) continue;
                    counts.merge(key, stack.getCount(), Integer::sum);
                    break;
                }
            }
        }

        @Override public long extract(AEItemKey key, long amount, Actionable mode) {
            if (mode == Actionable.SIMULATE) return Math.min(amount, counts.getOrDefault(key, 0));
            long taken = 0;
            for (int index = 0; index < inventory.getNonEquipmentItems().size() && taken < amount; index++) {
                var stack = inventory.getItem(index);
                if (!key.matches(stack)) continue;
                int count = (int) Math.min(amount - taken, stack.getCount());
                taken += count;
                inventory.removeItem(index, count);
            }
            if (taken > 0) inventory.setChanged();
            return taken;
        }
        @Override public long insert(AEItemKey key, long amount) {
            long remaining = amount;
            // Inventory.add discards a full-inventory remainder for creative players. These are paid
            // construction materials even in creative, so refund explicitly and never use that shortcut.
            for (var stack : inventory.getNonEquipmentItems()) {
                if (!key.matches(stack)) continue;
                int count = (int) Math.min(remaining, Math.max(0, stack.getMaxStackSize() - stack.getCount()));
                stack.grow(count);
                remaining -= count;
                if (remaining == 0) break;
            }
            for (int index = 0; index < inventory.getNonEquipmentItems().size() && remaining > 0; index++) {
                if (!inventory.getNonEquipmentItems().get(index).isEmpty()) continue;
                int count = (int) Math.min(remaining, key.toStack().getMaxStackSize());
                inventory.getNonEquipmentItems().set(index, key.toStack(count));
                remaining -= count;
            }
            inventory.setChanged();
            return amount - remaining;
        }
    }

    static void returnToPlayer(ServerPlayer player, ItemStack stack) {
        var key = AEItemKey.of(stack);
        if (key == null) return;
        stack.shrink((int) new InventorySource(player.getInventory(), List.of()).insert(key, stack.getCount()));
        if (!stack.isEmpty()) player.drop(stack, false);
    }
}
