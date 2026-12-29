package com.atir.molecularmanipulator.blockentity;

import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.networking.GridFlags;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.me.helpers.MachineSource;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;
import appeng.api.util.AECableType;
import appeng.api.orientation.BlockOrientation;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import com.atir.molecularmanipulator.integration.ae2.AEKeyTransferScheduler;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessHost;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessLink;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.menu.MolecularAutoCrafterMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.block.MolecularAutoCrafterBlock;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Single-block host for the sequence array's passive auto-crafting subsystem. */
public final class MolecularAutoCrafterBlockEntity extends PatternProviderBlockEntity
        implements InternalInventoryHost, MolecularAutoCrafterHost, SequenceWirelessHost {
    private static final String OUTPUTS_TAG = "outputs";
    private static final String OUTPUT_READY_TAG = "output_ready_tick";
    private static final String OUTPUT_MODE_TAG = "output_mode";
    private static final String OUTPUT_SIDES_TAG = "output_sides";
    private static final int MAX_BUFFERED_TYPES = 256;

    private final SequenceWirelessLink wirelessLink = new SequenceWirelessLink(this, () -> 128.0);
    private final MachineSource actionSource = new MachineSource(this);
    private final MolecularAssemblerTickBudget assemblerBudget = new MolecularAssemblerTickBudget();
    private final MolecularAutoCrafter autoCrafter = new MolecularAutoCrafter(this);
    // Safety recovery only (legacy saves, failed rollback or input refunds).
    // Normal production goes straight to the destination; there is no output inventory/menu.
    private final Object2LongOpenHashMap<AEKey> bufferedOutputs = new Object2LongOpenHashMap<>();
    private final AEKeyTransferScheduler outputTransferScheduler = new AEKeyTransferScheduler();
    private boolean assembling;
    private long outputReadyTick = Long.MIN_VALUE;
    private int menuSelectedSlot = -1;
    private OutputMode outputMode = OutputMode.NETWORK;
    private int outputSides;

    public MolecularAutoCrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MOLECULAR_AUTO_CRAFTER_BE.get(), pos, state);
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(128.0);
    }

    @Override public SequenceWirelessLink getWirelessLink() { return wirelessLink; }
    @Override public void refreshRemoteConnection() {
        wirelessLink.update(MolecularCenterBlockEntity.QuantumLinkState.CONNECTED);
    }
    @Override public void onReady() { super.onReady(); refreshRemoteConnection(); }
    @Override public void onChunkUnloaded() { wirelessLink.disconnect(); super.onChunkUnloaded(); }
    @Override public void setRemoved() { wirelessLink.disconnect(); super.setRemoved(); }

    @Override
    protected PatternProviderLogic createLogic() {
        // The nine private slots are intentionally not advertised as ordinary AE2
        // pattern-provider slots. They are scheduled by MolecularAutoCrafter.
        return new PatternProviderLogic(getMainNode(), this, 0);
    }

    public MolecularAutoCrafter getAutoCrafter() {
        return autoCrafter;
    }

    public AppEngInternalInventory getAutoCraftPatternInventory() {
        return autoCrafter.getPatternInventory();
    }

    public int getMenuSelectedSlot() {
        return menuSelectedSlot;
    }

    public void setMenuSelectedSlot(int slot) {
        menuSelectedSlot = slot >= 0 && slot < MolecularAutoCrafter.PATTERN_SLOTS ? slot : -1;
    }

    public OutputMode getOutputMode() {
        return outputMode;
    }

    public int getOutputSides() {
        return outputSides;
    }

    public void toggleOutputMode() {
        outputMode = outputMode == OutputMode.NETWORK ? OutputMode.ADJACENT : OutputMode.NETWORK;
        outputReadyTick = 0;
        autoCrafter.outputDestinationChanged();
        saveChanges();
    }

    public void toggleOutputSide(int side) {
        if (side < 0 || side >= 6) return;
        outputSides ^= 1 << side;
        outputReadyTick = 0;
        autoCrafter.outputDestinationChanged();
        saveChanges();
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(ModContent.MOLECULAR_AUTO_CRAFTER_ITEM.get());
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inventory) {
        saveChanges();
    }

    @Override
    public AECableType getCableConnectionType(Direction direction) {
        return AECableType.SMART;
    }

    @Override
    public EnumSet<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }

    public boolean isOperational() {
        return getLevel() != null && getMainNode().isActive();
    }

    @Override
    public long getAutoCraftingBudget() {
        var level = getLevel();
        return level == null || getMainNode().getGrid() == null ? 0
                : assemblerBudget.remaining(level.getGameTime(),
                        MolecularAutoCrafterHost.super.getAutoCraftingBudget());
    }

    @Override
    public boolean canRunAutoCrafting() {
        return !assembling && isOperational() && bufferedOutputs.isEmpty();
    }

    @Override
    public boolean hasAutoCraftRecovery() {
        return !bufferedOutputs.isEmpty();
    }

    @Override
    public IActionSource autoCraftActionSource() {
        return actionSource;
    }

    @Override
    public boolean canQueueAutoCraftOutputs(Object2LongOpenHashMap<AEKey> primary,
            Object2LongOpenHashMap<AEKey> remainders) {
        int types = bufferedOutputs.size();
        var totals = new Object2LongOpenHashMap<AEKey>();
        totals.putAll(bufferedOutputs);
        try {
            for (var group : List.of(primary, remainders)) {
                for (var entry : group.object2LongEntrySet()) {
                    if (!totals.containsKey(entry.getKey()) && ++types > MAX_BUFFERED_TYPES) {
                        return false;
                    }
                    totals.put(entry.getKey(), Math.addExact(totals.getLong(entry.getKey()), entry.getLongValue()));
                }
            }
            return true;
        } catch (ArithmeticException exception) {
            return false;
        }
    }

    private List<ResourceHandler<ItemResource>> adjacentTargets() {
        var targets = new ArrayList<ResourceHandler<ItemResource>>();
        var level = getLevel();
        for (var side : Direction.values()) {
            if ((outputSides & 1 << side.get3DDataValue()) == 0) continue;
            BlockPos neighbor = worldPosition.relative(side);
            if (!level.hasChunkAt(neighbor)) continue;
            var target = level.getCapability(Capabilities.Item.BLOCK, neighbor, side.getOpposite());
            if (target != null && !targets.contains(target)) targets.add(target);
        }
        return targets;
    }

    @Override
    public MolecularAutoCrafterHost.OutputDestination autoCraftOutputDestination() {
        if (outputMode == OutputMode.NETWORK) {
            return MolecularAutoCraftOutput.network(
                    getMainNode().getGrid().getStorageService().getInventory(), actionSource);
        }
        var targets = adjacentTargets();
        return new MolecularAutoCrafterHost.OutputDestination() {
            @Override
            public long insert(AEKey key, long amount, Actionable mode) {
                if (!(key instanceof AEItemKey itemKey)) return 0;
                // One bulk stack per container, never a loop per crafted item.
                int requested = (int) Math.min(amount, Integer.MAX_VALUE);
                int remaining = requested;
                try (var tx = Transaction.openRoot()) {
                    var resource = ItemResource.of(itemKey.toStack());
                    for (var target : targets) {
                        if (remaining == 0) break;
                        remaining -= ResourceHandlerUtil.insertStacking(target, resource, remaining, tx);
                    }
                    if (mode == Actionable.MODULATE) tx.commit();
                }
                return requested - remaining;
            }

            @Override
            public long extract(AEKey key, long amount) {
                if (!(key instanceof AEItemKey itemKey)) return 0;
                long remaining = amount;
                try (var tx = Transaction.openRoot()) {
                    var resource = ItemResource.of(itemKey.toStack());
                    for (var target : targets) {
                        if (remaining == 0) break;
                        remaining -= target.extract(resource, (int) Math.min(remaining, Integer.MAX_VALUE), tx);
                    }
                    tx.commit();
                }
                return amount - remaining;
            }
        };
    }

    @Override
    public boolean deliverAutoCraftOutputs(Object2LongOpenHashMap<AEKey> primary,
            Object2LongOpenHashMap<AEKey> remainders, long gameTime, long craftCount,
            MolecularAutoCrafterHost.OutputDestination destination) {
        var level = getLevel();
        if (assembling || level == null || getMainNode().getGrid() == null) {
            return false;
        }
        long reservationTick = level.getGameTime();
        if (!assemblerBudget.tryConsume(reservationTick,
                MolecularAutoCrafterHost.super.getAutoCraftingBudget(), craftCount)) {
            return false;
        }
        assembling = true;
        try {
            var result = MolecularAutoCraftOutput.deliver(primary, remainders, destination);
            if (!result.committed()) {
                assemblerBudget.refund(reservationTick, craftCount);
                return false;
            }
            // Keep old saved outputs and exceptional recovery, never normal production.
            addOutputs(result.recovery());
            if (!bufferedOutputs.isEmpty()) outputReadyTick = gameTime + 1;
            saveChanges();
            return true;
        } finally {
            assembling = false;
        }
    }

    @Override
    public void queueAutoCraftRefund(AEKey key, long amount) {
        if (key != null && amount > 0) {
            bufferedOutputs.put(key, MolecularAutoCraftMath.saturatedAdd(
                    bufferedOutputs.getLong(key), amount));
            saveChanges();
        }
    }

    @Override
    public long getBufferedAutoCraftAmount(AEKey key) {
        return key == null ? 0 : bufferedOutputs.getLong(key);
    }

    @Override
    public long getAutoCraftOutputStock(AEKey key, long limit,
            MolecularAutoCrafter.OutputLimitMode mode) {
        if (key == null || limit <= 0) return 0;
        Level level = getLevel();
        if (mode == MolecularAutoCrafter.OutputLimitMode.DESTINATION
                && outputMode == OutputMode.ADJACENT && key instanceof AEItemKey itemKey
                && level != null) {
            if (outputSides == 0) return 0;
            try {
                return autoCrafter.adjacentOutputStock(itemKey, limit, level.getGameTime(), this::adjacentTargets);
            } catch (RuntimeException exception) {
                return limit;
            }
        }
        var grid = getMainNode().getGrid();
        if (grid == null) return 0;
        try {
            return grid.getStorageService().getInventory().extract(
                    key, limit, Actionable.SIMULATE, actionSource);
        } catch (RuntimeException exception) {
            return limit;
        }
    }

    @Override
    public void flushAutoCraftOutputsAfterControlChange() {
        Level level = getLevel();
        if (level != null && !level.isClientSide() && !assembling) {
            flushOutputs(level);
        }
    }

    private void addOutputs(Object2LongOpenHashMap<AEKey> outputs) {
        for (var entry : outputs.object2LongEntrySet()) {
            bufferedOutputs.put(entry.getKey(), Math.addExact(
                    bufferedOutputs.getLong(entry.getKey()), entry.getLongValue()));
        }
    }

    public void serverTick() {
        Level level = getLevel();
        if (level == null || level.isClientSide()) return;
        if (MachineScanSchedule.due(worldPosition, level.getGameTime(), 20)) refreshRemoteConnection();
        flushOutputs(level);
        autoCrafter.tick(level.getGameTime());
        updateWorkingState();
    }

    private void updateWorkingState() {
        boolean working = autoCrafter.isWorking();
        if (getBlockState().getValue(MolecularAutoCrafterBlock.WORKING) != working) {
            getLevel().setBlock(worldPosition,
                    getBlockState().setValue(MolecularAutoCrafterBlock.WORKING, working), 3);
        }
    }

    private void flushOutputs(Level level) {
        if (assembling || bufferedOutputs.isEmpty() || level.getGameTime() < outputReadyTick) return;
        var grid = getMainNode().getGrid();
        if (outputMode == OutputMode.NETWORK && grid == null) return;
        assembling = true;
        try {
            long transferred;
            if (outputMode == OutputMode.NETWORK) {
                var result = outputTransferScheduler.flush(bufferedOutputs,
                        AEKeyTransferScheduler.defaultBudget(),
                        (key, amount) -> grid.getStorageService().getInventory().insert(
                                key, amount, Actionable.MODULATE, actionSource));
                transferred = result.transferred();
                if (result.changed()) saveChanges();
            } else {
                transferred = flushToAdjacent(level);
            }
            outputReadyTick = bufferedOutputs.isEmpty()
                    ? Long.MIN_VALUE : level.getGameTime() + (transferred > 0 ? 1 : 5);
        } finally {
            assembling = false;
        }
    }

    private long flushToAdjacent(Level level) {
        if (outputSides == 0) return 0;
        var result = outputTransferScheduler.flush(bufferedOutputs, AEKeyTransferScheduler.defaultBudget(),
                (key, amount) -> {
                    if (!(key instanceof AEItemKey itemKey)) return 0;
                    int requested = (int) Math.min(amount, itemKey.getMaxStackSize());
                    int remaining = requested;
                    for (var side : Direction.values()) {
                        if (remaining == 0) break;
                        if ((outputSides & 1 << side.get3DDataValue()) == 0) continue;
                        BlockPos neighbor = worldPosition.relative(side);
                        if (!level.hasChunkAt(neighbor)) continue;
                        var target = level.getCapability(Capabilities.Item.BLOCK, neighbor, side.getOpposite());
                        if (target == null) continue;
                        remaining -= ResourceHandlerUtil.insertStacking(target, ItemResource.of(itemKey.toStack()), remaining, null);
                    }
                    return requested - remaining;
                });
        if (result.changed()) saveChanges();
        return result.transferred();
    }

    public boolean hasRemovalRecovery() {
        return wirelessLink.isBound() || !bufferedOutputs.isEmpty() || !autoCrafter.getPatternInventory().isEmpty();
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        if (!hasRemovalRecovery()) return;
        var payload = new CompoundTag();
        payload.merge(MachineData.write(level.registryAccess(), this::saveAdditional));
        drops.add(RetainedBlockContents.createDrop(this, payload));
    }

    @Override
    public void clearContent() {
        wirelessLink.clear();
        super.clearContent();
        bufferedOutputs.clear();
        autoCrafter.clear();
        outputReadyTick = Long.MIN_VALUE;
        outputMode = OutputMode.NETWORK;
        outputSides = 0;
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = new CompoundTag();
        wirelessLink.save(tag);
        autoCrafter.save(tag, registries);
        var outputs = new ListTag();
        for (var entry : bufferedOutputs.object2LongEntrySet()) {
            if (entry.getKey() != null && entry.getLongValue() > 0) {
                outputs.add(TagIo.writeStack(registries,
                        new GenericStack(entry.getKey(), entry.getLongValue())));
            }
        }
        tag.put(OUTPUTS_TAG, outputs);
        tag.putLong(OUTPUT_READY_TAG, outputReadyTick);
        tag.putString(OUTPUT_MODE_TAG, outputMode.name());
        tag.putInt(OUTPUT_SIDES_TAG, outputSides);
        output.store(tag);
    }

    @Override
    public void loadTag(ValueInput input) {
        var registries = input.lookup();
        var tag = MachineData.read(input);
        tag = RetainedBlockContents.unpack(tag);
        wirelessLink.load(tag);
        super.loadTag(TagIo.input(registries, tag));
        autoCrafter.load(tag, registries);
        bufferedOutputs.clear();
        for (var element : tag.getListOrEmpty(OUTPUTS_TAG)) {
            var stack = GenericStack.readTag(TagIo.input(registries, (CompoundTag) element));
            if (stack != null && stack.amount() > 0) bufferedOutputs.addTo(stack.what(), stack.amount());
        }
        outputReadyTick = tag.get(OUTPUT_READY_TAG) instanceof LongTag
                ? tag.getLongOr(OUTPUT_READY_TAG, 0L) : Long.MIN_VALUE;
        outputMode = parseOutputMode(tag.getStringOr(OUTPUT_MODE_TAG, ""));
        outputSides = tag.get(OUTPUT_SIDES_TAG) instanceof IntTag
                ? tag.getIntOr(OUTPUT_SIDES_TAG, 0) & 63 : 0;
    }

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        if (BuildingMenu.isAlreadyOpen(player, MolecularAutoCrafterMenu.TYPE, this, locator)) return;
        MenuOpener.open(MolecularAutoCrafterMenu.TYPE, player, locator);
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(MolecularAutoCrafterMenu.TYPE, player, subMenu.getLocator());
    }

    private static OutputMode parseOutputMode(String value) {
        try {
            return value == null || value.isBlank() ? OutputMode.NETWORK : OutputMode.valueOf(value);
        } catch (IllegalArgumentException exception) {
            return OutputMode.NETWORK;
        }
    }

    public enum OutputMode {
        NETWORK,
        ADJACENT
    }
}
