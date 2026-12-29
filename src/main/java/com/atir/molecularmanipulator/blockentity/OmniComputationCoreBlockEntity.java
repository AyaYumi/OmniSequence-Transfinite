package com.atir.molecularmanipulator.blockentity;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.core.UUIDUtil;
import appeng.api.config.Actionable;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEItemKey;
import appeng.block.crafting.AbstractCraftingUnitBlock;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.MachineSource;
import appeng.me.helpers.PlayerSource;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import com.atir.molecularmanipulator.block.TransfiniteComputeNexusBlock;
import com.atir.molecularmanipulator.config.ModConfig;
import com.atir.molecularmanipulator.crafting.OmniCpuResources;
import com.atir.molecularmanipulator.crafting.OmniDispatchBudgetLedger;
import com.atir.molecularmanipulator.crafting.dispatch.OmniDispatchAllowance;
import com.atir.molecularmanipulator.starcomputation.StarComputationBenefits;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import com.atir.molecularmanipulator.integration.ae2.OmniCpuStorage;
import com.atir.molecularmanipulator.integration.ae2.OmniCraftingServiceBridge;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessHost;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessLink;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.menu.OmniComputationMenu;
import com.atir.molecularmanipulator.mixin.CraftingCPUClusterAccessor;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.world.MultiblockChunkLoading;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class OmniComputationCoreBlockEntity extends CraftingBlockEntity
        implements MachineEffectHost, SequenceWirelessHost {
    public static final long INFINITE_STORAGE = Long.MAX_VALUE;
    public static final long INFINITE_PARALLELISM = Long.MAX_VALUE;
    public static final int AE2_MAX_THREADS_PER_BLOCK = 16;
    public static final int AE2_PARALLELISM_SENTINEL = Integer.MAX_VALUE - 1;
    public static final double IDLE_POWER = 8_192.0;
    private static final int STRUCTURE_CHECK_INTERVAL = 20;
    private static final int BUILD_BLOCKS_PER_TICK = 128;
    private static final long DISPATCH_TARGET_TICK_NANOS = 45_000_000L;
    private static final long MIN_DISPATCH_WINDOW_NANOS = 250_000L;
    private static final String VIRTUAL_CPUS_TAG = "omni_virtual_cpus";
    private static final String SUSPENDED_CPUS_TAG = "omni_suspended_cpus";
    private static final String VIRTUAL_CPU_LANE_ID_TAG = "omni_lane_id";
    private static final String VIRTUAL_CPU_STATE_TAG = "omni_cpu_state";
    private static final String NEXT_VIRTUAL_CPU_LANE_ID_TAG = "omni_next_lane_id";
    private static final long PRIMARY_CPU_LANE_ID = 0L;
    private static final String QUANTUM_INVENTORY_TAG = "omni_quantum_inventory";
    private static final String STRUCTURE_FORMED_TAG = "omni_structure_formed";
    private static final String KNOWN_LAYOUT_TAG = "omni_known_structure_layout";
    private static final String CURRENT_BLUEPRINT_VERSION_TAG = "omni_current_blueprint_version";
    private static final String DISMANTLE_PLAN_TAG = "omni_dismantle_plan";
    private static final String DISMANTLE_ACTIVE_TAG = "omni_dismantle_active";
    private static final String DISMANTLE_OWNER_TAG = "omni_dismantle_owner";
    private static final Map<CraftingCPUCluster, OmniComputationCoreBlockEntity> CPU_OWNERS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<MinecraftServer, OmniDispatchBudgetLedger.ServerBudget> SERVER_DISPATCH_BUDGETS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final List<CraftingCPUCluster> virtualCpus = new ArrayList<>();
    private final OmniCpuResources.StorageBudget<CraftingCPUCluster> cpuStorageBudget =
            new OmniCpuResources.StorageBudget<>();
    private final Map<CraftingCPUCluster, Long> cpuLaneIds = new IdentityHashMap<>();
    private final List<PersistedCpuState> pendingVirtualCpuStates = new ArrayList<>();
    private boolean retiringStoredCpus;
    private final List<PersistedCpuState> suspendedCpuStates = new ArrayList<>();
    private final AtomicInteger activeMaterialCalculations = new AtomicInteger();
    private final AtomicLong completedMaterialCalculations = new AtomicLong();
    private final AtomicLong lastMaterialCalculationNanos = new AtomicLong();
    private final boolean singleBlock;
    private final MachineEffectSettings machineEffects = new MachineEffectSettings();
    private final SequenceWirelessLink wirelessLink = new SequenceWirelessLink(this, this::idlePowerUsage);
    private ItemStack legacyQuantumRecovery = ItemStack.EMPTY;
    private OmniComputationStructure.Inspection inspection =
            new OmniComputationStructure.Inspection(OmniComputationStructure.structureBlockCount(), 0,
                    OmniComputationStructure.structureBlockCount(), 0, false,
                    OmniComputationStructure.StructureLayout.INCOMPLETE);
    private boolean structureFormed;
    private boolean restoredCpuState;
    private long nextVirtualCpuLaneId = 1L;
    private long nextStructureCheck;
    private final OmniDispatchBudgetLedger<CraftingCPUCluster> dispatchBudget =
            new OmniDispatchBudgetLedger<>();
    private boolean dismantling;
    private OmniComputationStructure.StructureLayout knownLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
    private DismantlePlan dismantlePlan;
    private boolean dismantleBlockedNotified;
    private int dismantlableBlocks;
    private UUID buildOwner;
    private MolecularCenterBlockEntity.QuantumLinkState quantumLinkState =
            MolecularCenterBlockEntity.QuantumLinkState.EMPTY;
    private int syncedVisualActivity;
    private int clientVisualActivity;
    private OmniComputationStructure.StructureLayout visualLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
    private boolean visualFormed;
    private float clientVisualAngle;
    private double clientOrreryAngle;
    private float clientCompletionPulse;
    private double clientVisualSample = Double.NaN;

    public OmniComputationCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.OMNI_COMPUTATION_CONTROLLER_BE.get(), pos, state);
        singleBlock = state.getBlock() instanceof TransfiniteComputeNexusBlock;
        structureFormed = singleBlock;
        getMainNode()
                .setFlags(GridFlags.MULTIBLOCK, GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(idlePowerUsage());
    }

    @Override
    public MachineEffectSettings getMachineEffects() {
        return machineEffects;
    }

    public boolean isSingleBlock() {
        return singleBlock;
    }

    @Override
    protected EnumSet<Direction> getConnections() {
        if (!singleBlock || level == null) return EnumSet.noneOf(Direction.class);
        var connections = EnumSet.noneOf(Direction.class);
        for (var facing : Direction.values()) {
            if (level.getBlockState(worldPosition.relative(facing)).getBlock() instanceof TransfiniteComputeNexusBlock) {
                connections.add(facing);
            }
        }
        return connections;
    }

    private boolean hasExternalNetworkConnection() {
        var grid = getMainNode().getGrid();
        if (grid == null) return false;
        for (var node : grid.getNodes()) {
            if (!(node.getOwner() instanceof OmniComputationCoreBlockEntity other) || !other.isSingleBlock()) {
                return true;
            }
        }
        return false;
    }

    private double idlePowerUsage() {
        return singleBlock ? ModConfig.NEXUS_IDLE_POWER.get() : IDLE_POWER;
    }

    @Override
    protected Item getItemFromBlockEntity() {
        // AE2 requests the item while its superclass initializes the network node.
        return getBlockState().getBlock() instanceof TransfiniteComputeNexusBlock
                ? ModContent.TRANSFINITE_COMPUTE_NEXUS_ITEM.get()
                : ModContent.OMNI_COMPUTATION_CONTROLLER_ITEM.get();
    }

    @Override
    public long getStorageBytes() {
        return structureFormed ? entropyBenefits().storageBytes() : 0;
    }

    @Override
    public int getAcceleratorThreads() {
        return structureFormed ? AE2_MAX_THREADS_PER_BLOCK : 0;
    }

    public long getParallelismLimit() {
        return structureFormed ? entropyBenefits().cpuParallel() : 0;
    }

    public StarComputationBenefits entropyBenefits() {
        return StarComputationNetwork.forGrid(getMainNode().getGrid());
    }

    private boolean hasUnrestoredCpuStates() {
        return !pendingVirtualCpuStates.isEmpty() || !suspendedCpuStates.isEmpty();
    }

    public boolean canAcceptNewJob(CraftingCPUCluster cpu) {
        return structureFormed && !hasUnrestoredCpuStates() && !cpu.isDestroyed()
                && (cpu == getCluster() || CPU_OWNERS.get(cpu) == this);
    }

    private Map<CraftingCPUCluster, BigInteger> occupiedCpuStorage() {
        var occupied = new IdentityHashMap<CraftingCPUCluster, BigInteger>();
        for (var cpu : allCpus()) {
            if (cpu.craftingLogic instanceof OmniCpuStorage storage) {
                occupied.put(cpu, storage.omni$occupiedStorageBytes());
            }
        }
        return occupied;
    }

    public synchronized long availableCpuStorage(CraftingCPUCluster cpu) {
        // Saved lanes are not in allCpus() yet; their storage must not look like free capacity.
        if (hasUnrestoredCpuStates()) return 0;
        return cpuStorageBudget.available(getStorageBytes(), occupiedCpuStorage(), cpu);
    }

    public synchronized OmniCpuResources.StorageBudget<CraftingCPUCluster>.Reservation reserveCpuStorage(
            CraftingCPUCluster cpu, BigInteger bytes) {
        if (!structureFormed || hasUnrestoredCpuStates() || cpu.isDestroyed()) return null;
        return cpuStorageBudget.reserve(getStorageBytes(), occupiedCpuStorage(), cpu, bytes);
    }

    @Override
    public boolean isFormed() {
        return structureFormed;
    }

    @Override
    public EnumSet<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public void onReady() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        super.onReady();
        scheduleStructureCheck();
        updateQuantumLink();
        if (level != null && !level.isClientSide()) {
            refreshStructureNow();
            markForClientUpdate();
        }
    }

    @Override
    public void onChunkUnloaded() {
        wirelessLink.disconnect();
        quantumLinkState = MolecularCenterBlockEntity.QuantumLinkState.SEARCHING;
        retireStoredCpus(true);
        super.onChunkUnloaded();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        prepareRemovalRecovery();
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void setRemoved() {
        wirelessLink.disconnect();
        quantumLinkState = MolecularCenterBlockEntity.QuantumLinkState.SEARCHING;
        retireStoredCpus(true);
        super.setRemoved();
    }

    public boolean hasRemovalRecovery() {
        return wirelessLink.isBound() || hasStoredCpuContents();
    }

    /** Snapshot CPU contents before AbstractCraftingUnitBlock breaks the cluster on removal. */
    public void prepareRemovalRecovery() {
        retireStoredCpus(true);
    }

    private boolean hasStoredCpuContents() {
        if (!pendingVirtualCpuStates.isEmpty() || !suspendedCpuStates.isEmpty() || getPreviousState() != null) return true;
        return allCpus().stream().anyMatch(cpu -> cpu.isBusy() || !cpu.craftingLogic.getInventory().list.isEmpty()
                || ((com.atir.molecularmanipulator.api.crafting.IOmniCraftingCpu) cpu.craftingLogic).hasExactStoredItems());
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        if (!legacyQuantumRecovery.isEmpty()) {
            drops.add(legacyQuantumRecovery.copy());
            legacyQuantumRecovery = ItemStack.EMPTY;
        }
        if (!hasRemovalRecovery()) return;
        var contents = new CompoundTag();
        wirelessLink.save(contents);
        if (hasStoredCpuContents()) {
            var cpus = new ListTag();
            for (var state : snapshotStoredCpus()) cpus.add(wrapCpuState(state.laneId(), state.state()));
            contents.put(SUSPENDED_CPUS_TAG, cpus);
            contents.putLong(NEXT_VIRTUAL_CPU_LANE_ID_TAG, nextVirtualCpuLaneId);
        }
        drops.add(RetainedBlockContents.createDrop(this, contents));
    }

    private List<PersistedCpuState> snapshotStoredCpus() {
        if (!suspendedCpuStates.isEmpty()) return List.copyOf(suspendedCpuStates);
        var result = new ArrayList<PersistedCpuState>();
        var primary = getCluster();
        var primaryTag = new CompoundTag();
        if (primary != null && !primary.isDestroyed()) primaryTag.merge(MachineData.write(level.registryAccess(), primary::writeToNBT));
        else if (getPreviousState() != null) primaryTag = MachineData.read(getPreviousState()).copy();
        // The suspended format's first record always represents the physical CPU.
        result.add(new PersistedCpuState(PRIMARY_CPU_LANE_ID, primaryTag));
        if (!virtualCpus.isEmpty()) {
            for (var cpu : virtualCpus) {
                if (cpu.isDestroyed()) continue;
                var tag = new CompoundTag();
                tag.merge(MachineData.write(level.registryAccess(), cpu::writeToNBT));
                result.add(new PersistedCpuState(laneId(cpu), tag));
            }
        } else result.addAll(pendingVirtualCpuStates);
        return result;
    }

    private void retireStoredCpus(boolean retain) {
        if (level == null || level.isClientSide() || retiringStoredCpus) return;
        var snapshots = retain && hasStoredCpuContents() ? snapshotStoredCpus() : List.<PersistedCpuState>of();
        var cpus = allCpus();
        var grid = getMainNode().getGrid();
        var bridge = grid != null && grid.getCraftingService() instanceof OmniCraftingServiceBridge service ? service : null;
        retiringStoredCpus = true;
        try {
            for (var cpu : cpus) {
                if (bridge != null) bridge.molecularmanipulator$unregisterOmniCpu(cpu);
                CPU_OWNERS.remove(cpu, this);
                cpu.destroy();
                cpu.craftingLogic.getInventory().clear();
                ((com.atir.molecularmanipulator.api.crafting.IOmniCraftingCpu) cpu.craftingLogic).clearExactStoredItems();
            }
        } finally {
            retiringStoredCpus = false;
        }
        virtualCpus.clear();
        cpuLaneIds.clear();
        pendingVirtualCpuStates.clear();
        suspendedCpuStates.clear();
        suspendedCpuStates.addAll(snapshots);
        setPreviousState(null);
        setCoreBlock(false);
        restoredCpuState = false;
    }

    @Override
    public void breakCluster() {
        // destroy() calls updateStatus(null), which would normally cancel and drop
        // the CPU inventory. Those assets are already in the portable snapshot.
        if (!retiringStoredCpus) super.breakCluster();
    }

    @Override
    public void clearContent() {
        super.clearContent();
        wirelessLink.clear();
        legacyQuantumRecovery = ItemStack.EMPTY;
        retireStoredCpus(false);
    }

    @Override
    public void updateSubType(boolean updateFormed) {
        syncVisualStructure();
        if (level == null || notLoaded() || isRemoved() || retiringStoredCpus) {
            return;
        }
        var current = level.getBlockState(worldPosition);
        if (!current.is(getBlockState().getBlock())) {
            return;
        }
        boolean powered = structureFormed && getMainNode().isOnline()
                && (!singleBlock || hasExternalNetworkConnection());
        var next = current;
        if (next.getValue(AbstractCraftingUnitBlock.POWERED) != powered) {
            next = next.setValue(AbstractCraftingUnitBlock.POWERED, powered);
        }
        // AE2's own FORMED flag comes from AbstractCraftingUnitBlock, and AE2's block
        // logic reads it via isFormed(); keep the blockstate in step with our own
        // structure scan so AE2 never sees a formed core as unformed.
        if (next.hasProperty(AbstractCraftingUnitBlock.FORMED)
                && next.getValue(AbstractCraftingUnitBlock.FORMED) != structureFormed) {
            next = next.setValue(AbstractCraftingUnitBlock.FORMED, structureFormed);
        }
        if (next != current) {
            level.setBlock(worldPosition, next, 3);
        }
        if (updateFormed) {
            onGridConnectableSidesChanged();
        }
    }

    public Set<ChunkPos> getChunkLoadingChunks() {
        if (singleBlock) return Set.of();
        var result = new HashSet<ChunkPos>();
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        if (structureFormed) result.addAll(OmniComputationStructure.chunkFootprint(worldPosition, facing, inspection.layout()));
        if (dismantling) {
            result.addAll(OmniComputationStructure.chunkFootprint(worldPosition, facing, knownLayout));
            if (dismantlePlan != null) result.addAll(dismantlePlan.remainingChunks());
        }
        return result;
    }

    public void serverTick() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        if (level == null || level.isClientSide()) {
            return;
        }
        if (!legacyQuantumRecovery.isEmpty()) {
            int before = legacyQuantumRecovery.getCount();
            var grid = getMainNode().isActive() ? getMainNode().getGrid() : null;
            LegacyQuantumRecovery.deliver(legacyQuantumRecovery, grid, new MachineSource(this), level, worldPosition);
            if (legacyQuantumRecovery.getCount() != before) setChanged();
        }
        if (!singleBlock && dismantling) MultiblockChunkLoading.maintain(this);
        long gameTime = level.getGameTime();
        if (!singleBlock && dismantling) {
            processDismantle();
        }
        if (gameTime >= nextStructureCheck) {
            refreshStructureNow();
            nextStructureCheck = MachineScanSchedule.next(worldPosition, gameTime, STRUCTURE_CHECK_INTERVAL);
        }
        if (!structureFormed) {
            updateSubType(false);
            syncVisualActivity(0);
            return;
        }

        // Keep the controller model in sync even while AE2 is still rebuilding its
        // crafting cluster after a world or chunk load. Cluster restoration may
        // legitimately take longer than grid activation and must not leave a formed,
        // online controller displaying its inactive texture.
        updateSubType(false);

        if (getCluster() == null) {
            updateMultiBlock(worldPosition);
        }
        var primary = getCluster();
        if (primary == null || primary.isDestroyed()) {
            syncVisualActivity(activeMaterialCalculations.get());
            return;
        }
        cpuLaneIds.putIfAbsent(primary, PRIMARY_CPU_LANE_ID);
        CPU_OWNERS.put(primary, this);
        restoreAdditionalCpus(primary);
        ensureOneIdleCpu();
        registerCpusWithGrid();
        syncVisualActivity(getMainNode().isActive()
                ? getActiveJobCount() + activeMaterialCalculations.get()
                : 0);
    }

    private void syncVisualActivity(int activity) {
        int nextActivity = Math.max(0, Math.min(255, activity));
        if (syncedVisualActivity != nextActivity) {
            syncedVisualActivity = nextActivity;
            markForClientUpdate();
        }
    }

    private void syncVisualStructure() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        boolean nextFormed = structureFormed && inspection.formed();
        var nextLayout = nextFormed ? inspection.layout() : OmniComputationStructure.StructureLayout.INCOMPLETE;
        if (visualFormed != nextFormed || visualLayout != nextLayout) {
            visualFormed = nextFormed;
            visualLayout = nextLayout;
            markForClientUpdate();
        }
    }

    public void scheduleStructureCheck() {
        if (singleBlock) return;
        if (level != null) {
            nextStructureCheck = Math.min(nextStructureCheck, level.getGameTime() + 1);
        } else {
            nextStructureCheck = 0;
        }
    }

    public void refreshStructureNow() {
        if (level == null || level.isClientSide()) {
            return;
        }
        if (singleBlock) {
            structureFormed = true;
            getMainNode().setIdlePowerUsage(idlePowerUsage());
            updateSubType(false);
            return;
        }
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        var nextInspection = OmniComputationStructure.inspect(level, worldPosition, facing);
        boolean wasFormed = structureFormed;
        inspection = nextInspection;
        structureFormed = nextInspection.formed();
        if (nextInspection.formed()) {
            knownLayout = nextInspection.layout();
        }
        dismantlableBlocks = dismantlePlan != null ? dismantlePlan.remaining()
                : OmniComputationStructure.countDismantlableBlocks(level, worldPosition, facing, knownLayout);

        if (structureFormed && !wasFormed) {
            restoredCpuState = false;
            updateMultiBlock(worldPosition);
            var primary = getCluster();
            if (primary != null) {
                CPU_OWNERS.put(primary, this);
            }
        } else if (!structureFormed && wasFormed) {
            // Keep every CPU object and its inventory alive while the fixed structure is
            // incomplete. OmniCraftingCpuClusterMixin makes these lanes inactive until
            // the structure is repaired, so jobs resume instead of being cancelled.
            for (var cpu : allCpus()) {
                CPU_OWNERS.put(cpu, this);
            }
        }

        updateSubType(true);
        updateQuantumLink();
        setChanged();
        MultiblockChunkLoading.maintain(this);
    }

    public MolecularCenterBlockEntity.QuantumLinkState getQuantumLinkState() {
        return quantumLinkState;
    }

    @Override
    public SequenceWirelessLink getWirelessLink() {
        return wirelessLink;
    }

    @Override
    public void refreshRemoteConnection() {
        updateQuantumLink();
    }

    private void updateQuantumLink() {
        if (singleBlock) return;
        if (!(level instanceof ServerLevel)) {
            return;
        }
        quantumLinkState = wirelessLink.update(connectedQuantumLinkState());
    }

    private MolecularCenterBlockEntity.QuantumLinkState connectedQuantumLinkState() {
        return structureFormed
                ? MolecularCenterBlockEntity.QuantumLinkState.CONNECTED
                : MolecularCenterBlockEntity.QuantumLinkState.STRUCTURE_INCOMPLETE;
    }

    private void restoreAdditionalCpus(CraftingCPUCluster primary) {
        if (restoredCpuState || level == null) {
            return;
        }
        restoredCpuState = true;

        if (!suspendedCpuStates.isEmpty()) {
            var primaryState = suspendedCpuStates.getFirst();
            primary.readFromNBT(TagIo.input(level.registryAccess(), primaryState.state()));
            cpuLaneIds.put(primary, PRIMARY_CPU_LANE_ID);
            for (int index = 1; index < suspendedCpuStates.size(); index++) {
                var state = suspendedCpuStates.get(index);
                var cpu = createVirtualCpu(state.laneId());
                cpu.readFromNBT(TagIo.input(level.registryAccess(), state.state()));
            }
            suspendedCpuStates.clear();
            pendingVirtualCpuStates.clear();
            return;
        }

        for (var state : pendingVirtualCpuStates) {
            var cpu = createVirtualCpu(state.laneId());
            cpu.readFromNBT(TagIo.input(level.registryAccess(), state.state()));
        }
        pendingVirtualCpuStates.clear();
    }

    private CraftingCPUCluster createVirtualCpu() {
        if (hasUnrestoredCpuStates()) return null;
        return createVirtualCpu(allocateVirtualCpuLaneId());
    }

    private CraftingCPUCluster createVirtualCpu(long requestedLaneId) {
        long laneId = claimVirtualCpuLaneId(requestedLaneId);
        var cpu = new CraftingCPUCluster(worldPosition, worldPosition);
        var accessor = (CraftingCPUClusterAccessor) (Object) cpu;
        accessor.molecularmanipulator$addBlockEntity(this);
        accessor.molecularmanipulator$finishCluster();
        virtualCpus.add(cpu);
        cpuLaneIds.put(cpu, laneId);
        CPU_OWNERS.put(cpu, this);
        setChanged();
        return cpu;
    }

    private long allocateVirtualCpuLaneId() {
        long candidate = Math.max(1L, nextVirtualCpuLaneId);
        while (cpuLaneIds.containsValue(candidate) && candidate < Long.MAX_VALUE) {
            candidate++;
        }
        if (cpuLaneIds.containsValue(candidate)) {
            throw new IllegalStateException("OmniSequence virtual CPU lane id space exhausted");
        }
        nextVirtualCpuLaneId = candidate == Long.MAX_VALUE ? Long.MAX_VALUE : candidate + 1L;
        return candidate;
    }

    private long claimVirtualCpuLaneId(long requestedLaneId) {
        if (requestedLaneId <= PRIMARY_CPU_LANE_ID
                || cpuLaneIds.containsValue(requestedLaneId)) {
            return allocateVirtualCpuLaneId();
        }
        if (requestedLaneId >= nextVirtualCpuLaneId) {
            nextVirtualCpuLaneId = requestedLaneId == Long.MAX_VALUE
                    ? Long.MAX_VALUE : requestedLaneId + 1L;
        }
        return requestedLaneId;
    }

    public void ensureOneIdleCpu() {
        if (!structureFormed || getCluster() == null) {
            return;
        }
        int idleCount = getCluster().isBusy() ? 0 : 1;
        for (var cpu : virtualCpus) {
            if (!cpu.isBusy() && !cpu.isDestroyed()) {
                idleCount++;
            }
        }
        if (idleCount == 0) {
            createVirtualCpu();
            return;
        }

        if (idleCount > 1) {
            var grid = getMainNode().getGrid();
            var bridge = grid != null && grid.getCraftingService() instanceof OmniCraftingServiceBridge service
                    ? service : null;
            Iterator<CraftingCPUCluster> iterator = virtualCpus.iterator();
            while (iterator.hasNext() && idleCount > 1) {
                var cpu = iterator.next();
                if (!cpu.isBusy() && cpu.craftingLogic.getInventory().list.isEmpty()
                        && !((com.atir.molecularmanipulator.api.crafting.IOmniCraftingCpu) cpu.craftingLogic)
                                .hasExactStoredItems()) {
                    iterator.remove();
                    cpuLaneIds.remove(cpu);
                    CPU_OWNERS.remove(cpu, this);
                    if (bridge != null) {
                        bridge.molecularmanipulator$unregisterOmniCpu(cpu);
                    }
                    idleCount--;
                    setChanged();
                }
            }
        }
    }

    public CraftingCPUCluster getOrCreateIdleCpu(OmniCraftingServiceBridge bridge) {
        if (!structureFormed || getCluster() == null) {
            return null;
        }
        for (var cpu : allCpus()) {
            if (canAcceptNewJob(cpu) && !cpu.isBusy()) {
                CPU_OWNERS.put(cpu, this);
                bridge.molecularmanipulator$registerOmniCpu(cpu);
                return cpu;
            }
        }
        var cpu = createVirtualCpu();
        if (cpu != null) bridge.molecularmanipulator$registerOmniCpu(cpu);
        return cpu;
    }

    public void ensureSpareAndRegister(OmniCraftingServiceBridge bridge) {
        if (!structureFormed || getCluster() == null) {
            return;
        }
        ensureOneIdleCpu();
        for (var cpu : allCpus()) {
            CPU_OWNERS.put(cpu, this);
            bridge.molecularmanipulator$registerOmniCpu(cpu);
        }
    }

    private void registerCpusWithGrid() {
        var grid = getMainNode().isActive() ? getMainNode().getGrid() : null;
        if (grid != null && grid.getCraftingService() instanceof OmniCraftingServiceBridge bridge) {
            for (var cpu : allCpus()) {
                CPU_OWNERS.put(cpu, this);
                bridge.molecularmanipulator$registerOmniCpu(cpu);
            }
        }
    }

    public List<CraftingCPUCluster> allCpus() {
        var result = new ArrayList<CraftingCPUCluster>(virtualCpus.size() + 1);
        var primary = getCluster();
        if (primary != null && !primary.isDestroyed()) {
            cpuLaneIds.putIfAbsent(primary, PRIMARY_CPU_LANE_ID);
            result.add(primary);
        }
        boolean changed = false;
        Iterator<CraftingCPUCluster> iterator = virtualCpus.iterator();
        while (iterator.hasNext()) {
            var cpu = iterator.next();
            if (cpu.isDestroyed()) {
                iterator.remove();
                cpuLaneIds.remove(cpu);
                CPU_OWNERS.remove(cpu, this);
                changed = true;
                continue;
            }
            if (!cpuLaneIds.containsKey(cpu)) {
                cpuLaneIds.put(cpu, allocateVirtualCpuLaneId());
                changed = true;
            }
            result.add(cpu);
        }
        if (changed) {
            setChanged();
        }
        return result;
    }

    public int getActiveJobCount() {
        int active = 0;
        for (var cpu : allCpus()) {
            if (cpu.isBusy()) {
                active++;
            }
        }
        return active;
    }

    public int getCpuLaneCount() {
        return allCpus().size();
    }

    public OmniDispatchAllowance claimDispatchAllowance(CraftingCPUCluster cpu, long tick) {
        if (!(level instanceof ServerLevel serverLevel)) return dispatchBudget.noAllowance();
        prepareDispatchBudget(tick);
        if (!structureFormed || cpu.isDestroyed() || !participatesInDispatch(cpu)) return dispatchBudget.noAllowance();
        if (!dispatchBudget.capacityMode()) return dispatchBudget.claim(cpu, tick, null);

        var server = serverLevel.getServer();
        var shared = SERVER_DISPATCH_BUDGETS.computeIfAbsent(server, ignored -> new OmniDispatchBudgetLedger.ServerBudget());
        var allowance = dispatchBudget.claim(cpu, tick, shared);
        if (allowance.remainingCopies() > 0L && shared.needsTick(tick)
                && shared.beginTick(tick, ModConfig.OMNI_COMPAT_DISPATCH_MAX_CALLS_PER_TICK.get(),
                dispatchWindowNanos(server))) {
            prepareServerDispatchBudget(server, tick, shared);
        }
        return allowance;
    }

    private void prepareDispatchBudget(long tick) {
        if (!dispatchBudget.needsTick(tick)) return;
        var benefits = entropyBenefits();
        List<CraftingCPUCluster> active = List.of();
        if (structureFormed) {
            active = allCpus();
            active.removeIf(cpu -> !participatesInDispatch(cpu));
        }
        long work = benefits.level() >= 7 ? ModConfig.OMNI_DISPATCH_MAX_WORK_UNITS.get() : 0L;
        dispatchBudget.beginTick(tick, benefits, structureFormed, work, active);
    }

    private static boolean participatesInDispatch(CraftingCPUCluster cpu) {
        return cpu.isBusy() && cpu.isActive() && !cpu.craftingLogic.isJobSuspended();
    }

    private void prepareServerDispatchBudget(MinecraftServer server, long tick, OmniDispatchBudgetLedger.ServerBudget shared) {
        var owners = Collections.newSetFromMap(new IdentityHashMap<OmniComputationCoreBlockEntity, Boolean>());
        owners.add(this);
        synchronized (CPU_OWNERS) {
            for (var entry : CPU_OWNERS.entrySet()) {
                var owner = entry.getValue();
                var cpu = entry.getKey();
                if (owner.structureFormed && owner.level instanceof ServerLevel otherLevel
                        && otherLevel.getServer() == server && cpu != null && cpu.isBusy()) {
                    owners.add(owner);
                }
            }
        }
        for (var owner : owners) {
            owner.prepareDispatchBudget(tick);
            owner.dispatchBudget.registerServerLanes(tick, shared);
        }
        shared.selectPriority();
    }

    private static long dispatchWindowNanos(MinecraftServer server) {
        long averageTickNanos = Math.max(0L, server.getAverageTickTimeNanos());
        float smoothedTickMillis = server.getCurrentSmoothedTickTime();
        if (Float.isFinite(smoothedTickMillis) && smoothedTickMillis > 0.0F) {
            averageTickNanos = Math.max(averageTickNanos, (long) (smoothedTickMillis * 1_000_000.0F));
        }
        long headroom = Math.max(MIN_DISPATCH_WINDOW_NANOS, DISPATCH_TARGET_TICK_NANOS - averageTickNanos);
        return Math.min(ModConfig.OMNI_COMPAT_DISPATCH_MAX_TIME_US.get() * 1_000L, headroom);
    }

    public int getClientVisualActivity() {
        return clientVisualActivity;
    }

    public float sampleClientVisualAngle(float partialTick) {
        if (level == null) {
            return clientVisualAngle;
        }
        double sample = level.getGameTime() + (double) partialTick;
        if (Double.isNaN(clientVisualSample)) {
            clientVisualSample = sample;
            return clientVisualAngle;
        }
        double elapsed = sample - clientVisualSample;
        if (elapsed >= 0.0 && elapsed <= 5.0) {
            float activityScale = (float) (Math.log1p(clientVisualActivity) / Math.log(17.0));
            double advance = elapsed * (0.55F + Math.min(1.8F, activityScale) * 2.65F);
            clientVisualAngle += (float) advance;
            clientOrreryAngle += advance;
            clientCompletionPulse = Math.max(0.0F,
                    clientCompletionPulse - (float) elapsed * 0.045F);
            if (clientVisualAngle >= 3600.0F) {
                clientVisualAngle %= 360.0F;
            }
        }
        clientVisualSample = sample;
        return clientVisualAngle;
    }

    public float getClientCompletionPulse() {
        return clientCompletionPulse;
    }

    /** New orbital projections use an unwrapped phase; older renderers retain their legacy angle. */
    public double getClientOrreryAngle() {
        return clientOrreryAngle;
    }

    /** Render state comes from the server's validated layout, never a saved recovery hint. */
    public OmniComputationStructure.StructureLayout getVisualLayout() {
        return visualFormed ? visualLayout : OmniComputationStructure.StructureLayout.INCOMPLETE;
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeVarInt(syncedVisualActivity);
        data.writeBoolean(visualFormed);
        data.writeVarInt(getVisualLayout().ordinal());
        machineEffects.write(data);
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        int nextActivity = Math.max(0, data.readVarInt());
        if (nextActivity < clientVisualActivity && clientVisualActivity > 0) {
            clientCompletionPulse = 1.0F;
        }
        changed |= clientVisualActivity != nextActivity;
        clientVisualActivity = nextActivity;
        boolean nextFormed = data.readBoolean();
        int layoutId = data.readVarInt();
        var layouts = OmniComputationStructure.StructureLayout.values();
        var nextLayout = layoutId >= 0 && layoutId < layouts.length ? layouts[layoutId]
                : OmniComputationStructure.StructureLayout.INCOMPLETE;
        nextFormed &= nextLayout != OmniComputationStructure.StructureLayout.INCOMPLETE;
        if (!nextFormed) nextLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
        changed |= structureFormed != (singleBlock || nextFormed) || visualFormed != nextFormed || visualLayout != nextLayout;
        visualFormed = nextFormed;
        visualLayout = nextLayout;
        structureFormed = singleBlock || nextFormed;
        changed |= machineEffects.read(data);
        return changed;
    }

    public static @Nullable OmniComputationCoreBlockEntity findPlanningController(IGrid grid) {
        for (var node : grid.getMachineNodes(OmniComputationCoreBlockEntity.class)) {
            if (node.getOwner() instanceof OmniComputationCoreBlockEntity controller
                    && controller.isMaterialCalculationEnabled()) {
                return controller;
            }
        }
        return null;
    }

    public boolean isMaterialCalculationEnabled() {
        return structureFormed && !isRemoved() && getMainNode().isActive();
    }

    public void beginMaterialCalculation() {
        activeMaterialCalculations.incrementAndGet();
    }

    public void finishMaterialCalculation(long elapsedNanos) {
        activeMaterialCalculations.updateAndGet(value -> Math.max(0, value - 1));
        completedMaterialCalculations.incrementAndGet();
        lastMaterialCalculationNanos.set(Math.max(0, elapsedNanos));
    }

    public int getActiveMaterialCalculations() {
        return activeMaterialCalculations.get();
    }

    public int getCompletedMaterialCalculations() {
        return saturatedInt(completedMaterialCalculations.get());
    }

    public int getLastMaterialCalculationMillis() {
        return saturatedInt(lastMaterialCalculationNanos.get() / 1_000_000L);
    }

    public boolean isStructureFormed() {
        return structureFormed;
    }

    public boolean isNetworkOnline() {
        return getMainNode().isActive();
    }

    public OmniComputationStructure.Inspection getInspection() {
        return inspection;
    }

    public OmniComputationStructure.StructureLayout getFoldingLayout() { return knownLayout; }

    public boolean isDismantling() {
        return dismantling;
    }

    public int getDismantlableBlocks() {
        return dismantlableBlocks;
    }

    /** Keep new recovery on the archive path; legacy dismantle plans remain readable for existing saves. */
    public void startDismantle(ServerPlayer player) {
        if (!singleBlock) com.atir.molecularmanipulator.building.BuildingTransfer.seal(player, this);
    }

    private void processDismantle() {
        if (!(level instanceof ServerLevel serverLevel) || buildOwner == null || dismantlePlan == null) {
            return;
        }
        var player = serverLevel.getServer().getPlayerList().getPlayer(buildOwner);
        if (player == null || !dismantlePlan.remainingChunksLoaded(level)) {
            return;
        }
        int removed = 0;
        while (!dismantlePlan.isComplete() && removed < BUILD_BLOCKS_PER_TICK) {
            var entry = dismantlePlan.current();
            var targetPos = entry.pos();
            if (!entry.matches(level.getBlockState(targetPos))) {
                advanceDismantle();
                continue;
            }
            if (!player.mayUseItemAt(targetPos, Direction.UP, ItemStack.EMPTY)) {
                notifyDismantleBlocked(player, Component.translatable(
                        "message.molecularmanipulator.omni.build_conflict",
                        targetPos.getX(), targetPos.getY(), targetPos.getZ()));
                return;
            }
            var recovered = new ItemStack(entry.block());
            if (!canStoreDismantledBlock(player, recovered)) {
                notifyDismantleBlocked(player, Component.translatable(
                        "message.molecularmanipulator.omni.dismantle_storage_full"));
                return;
            }
            if (!level.removeBlock(targetPos, false) || entry.matches(level.getBlockState(targetPos))) {
                notifyDismantleBlocked(player, Component.translatable(
                        "message.molecularmanipulator.omni.build_conflict",
                        targetPos.getX(), targetPos.getY(), targetPos.getZ()));
                return;
            }
            storeDismantledBlock(player, recovered);
            advanceDismantle();
            removed++;
        }
        setChanged();
        if (dismantlePlan.isComplete()) {
            stopDismantle();
            refreshStructureNow();
            player.sendSystemMessage(
                    Component.translatable("message.molecularmanipulator.omni.dismantle_complete"));
        }
    }

    private void advanceDismantle() {
        dismantlePlan.advance();
        dismantlableBlocks = dismantlePlan.remaining();
        dismantleBlockedNotified = false;
    }

    private void notifyDismantleBlocked(ServerPlayer player, Component message) {
        if (!dismantleBlockedNotified) {
            player.sendSystemMessage(message);
            dismantleBlockedNotified = true;
        }
        // Keep the exact current entry, so freeing space or restoring permission
        // resumes this row instead of jumping to a lower layer or rebuilding a queue.
        setChanged();
    }

    private boolean canStoreDismantledBlock(ServerPlayer player, ItemStack stack) {
        var key = AEItemKey.of(stack);
        var grid = getMainNode().isActive() ? getMainNode().getGrid() : null;
        if (key != null && grid != null && grid.getStorageService().getInventory().insert(
                key, stack.getCount(), Actionable.SIMULATE, new PlayerSource(player)) == stack.getCount()) {
            return true;
        }
        for (var inventoryStack : player.getInventory().getNonEquipmentItems()) {
            if (inventoryStack.isEmpty()
                    || ItemStack.isSameItemSameComponents(inventoryStack, stack)
                    && inventoryStack.getCount() < inventoryStack.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void storeDismantledBlock(ServerPlayer player, ItemStack stack) {
        var key = AEItemKey.of(stack);
        var grid = getMainNode().isActive() ? getMainNode().getGrid() : null;
        if (key != null && grid != null) {
            long inserted = grid.getStorageService().getInventory().insert(
                    key, stack.getCount(), Actionable.MODULATE, new PlayerSource(player));
            stack.shrink((int) Math.min(inserted, stack.getCount()));
        }
        if (!stack.isEmpty()) {
            player.getInventory().add(stack);
        }
        if (!stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    private void stopDismantle() {
        dismantling = false;
        dismantlePlan = null;
        knownLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
        dismantlableBlocks = 0;
        buildOwner = null;
        setChanged();
    }

    public void openMenu(Player player) {
        if (singleBlock) return;
        var locator = MenuLocators.forBlockEntity(this);
        if (BuildingMenu.isAlreadyOpen(player, OmniComputationMenu.TYPE, this, locator)) return;
        MenuOpener.open(OmniComputationMenu.TYPE, player, locator);
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = MachineData.write(registries, super::saveAdditional);
        wirelessLink.save(tag);
        machineEffects.save(tag);
        LegacyQuantumRecovery.save(tag, QUANTUM_INVENTORY_TAG, registries, legacyQuantumRecovery);
        tag.putBoolean(STRUCTURE_FORMED_TAG, structureFormed);
        tag.putString(KNOWN_LAYOUT_TAG, knownLayout.name());
        tag.putInt(CURRENT_BLUEPRINT_VERSION_TAG, 2);
        if (dismantlePlan != null) {
            tag.put(DISMANTLE_PLAN_TAG, dismantlePlan.save());
            tag.putBoolean(DISMANTLE_ACTIVE_TAG, dismantling);
            if (buildOwner != null) tag.store(DISMANTLE_OWNER_TAG, UUIDUtil.CODEC, buildOwner);
            else tag.remove(DISMANTLE_OWNER_TAG);
        } else {
            tag.remove(DISMANTLE_PLAN_TAG);
            tag.remove(DISMANTLE_ACTIVE_TAG);
            tag.remove(DISMANTLE_OWNER_TAG);
        }
        tag.putLong(NEXT_VIRTUAL_CPU_LANE_ID_TAG, nextVirtualCpuLaneId);
        boolean wroteVirtualCpu = false;
        if (!virtualCpus.isEmpty()) {
            var list = new ListTag();
            for (var cpu : virtualCpus) {
                if (cpu.isDestroyed()) {
                    continue;
                }
                var cpuTag = new CompoundTag();
                cpuTag.merge(MachineData.write(registries, cpu::writeToNBT));
                list.add(wrapCpuState(laneId(cpu), cpuTag));
            }
            if (!list.isEmpty()) {
                tag.put(VIRTUAL_CPUS_TAG, list);
                wroteVirtualCpu = true;
            }
        }
        if (!wroteVirtualCpu && !pendingVirtualCpuStates.isEmpty()) {
            var list = new ListTag();
            for (var state : pendingVirtualCpuStates) {
                list.add(wrapCpuState(state.laneId(), state.state()));
            }
            tag.put(VIRTUAL_CPUS_TAG, list);
        }
        if (!suspendedCpuStates.isEmpty()) {
            var list = new ListTag();
            for (var state : suspendedCpuStates) {
                list.add(wrapCpuState(state.laneId(), state.state()));
            }
            tag.put(SUSPENDED_CPUS_TAG, list);
        }
        output.store(tag);
    }

    @Override
    public void loadTag(ValueInput input) {
        var registries = input.lookup();
        var tag = MachineData.read(input);
        tag = RetainedBlockContents.unpack(tag);
        if (singleBlock) {
            // The block defines the machine variant; portable CPU data cannot enable controller features.
            tag = tag.copy();
            tag.remove(QUANTUM_INVENTORY_TAG);
            tag.remove(KNOWN_LAYOUT_TAG);
            tag.remove(DISMANTLE_PLAN_TAG);
        }
        wirelessLink.load(tag);
        super.loadTag(TagIo.input(registries, tag));
        machineEffects.load(tag);
        legacyQuantumRecovery = singleBlock ? ItemStack.EMPTY : LegacyQuantumRecovery.load(tag, QUANTUM_INVENTORY_TAG, registries);
        try {
            knownLayout = OmniComputationStructure.StructureLayout.fromSavedName(tag.getStringOr(KNOWN_LAYOUT_TAG, ""));
        } catch (IllegalArgumentException ignored) {
            // Old saves never stored a dismantle queue or a reliable partial-layout
            // anchor. Inspect a complete structure again; never reuse an old index.
            knownLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
        }
        if (tag.getIntOr(CURRENT_BLUEPRINT_VERSION_TAG, 0) < 2
                && knownLayout == OmniComputationStructure.StructureLayout.CURRENT) {
            knownLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
        }
        dismantlePlan = tag.contains(DISMANTLE_PLAN_TAG)
                ? DismantlePlan.load(tag.getCompoundOrEmpty(DISMANTLE_PLAN_TAG)) : null;
        dismantling = dismantlePlan != null && !dismantlePlan.isComplete()
                && tag.getBooleanOr(DISMANTLE_ACTIVE_TAG, false) && tag.read(DISMANTLE_OWNER_TAG, UUIDUtil.CODEC).isPresent();
        dismantleBlockedNotified = false;
        if (dismantlePlan != null) {
            dismantlableBlocks = dismantlePlan.remaining();
            buildOwner = tag.read(DISMANTLE_OWNER_TAG, UUIDUtil.CODEC).orElse(null);
        }
        pendingVirtualCpuStates.clear();
        suspendedCpuStates.clear();
        cpuLaneIds.clear();
        long persistedNextLaneId = tag.contains(NEXT_VIRTUAL_CPU_LANE_ID_TAG)
                ? tag.getLongOr(NEXT_VIRTUAL_CPU_LANE_ID_TAG, 0L) : 1L;
        nextVirtualCpuLaneId = Math.max(1L, persistedNextLaneId);
        var usedLaneIds = new HashSet<Long>();
        long nextFallbackLaneId = 1L;
        nextFallbackLaneId = readCpuTags(
                tag.getListOrEmpty(VIRTUAL_CPUS_TAG),
                pendingVirtualCpuStates, usedLaneIds, nextFallbackLaneId, false);
        nextFallbackLaneId = readCpuTags(tag.getListOrEmpty(SUSPENDED_CPUS_TAG),
                suspendedCpuStates, usedLaneIds, nextFallbackLaneId, true);
        for (long candidate = nextVirtualCpuLaneId;
                usedLaneIds.contains(candidate) && candidate < Long.MAX_VALUE; candidate++) {
            nextVirtualCpuLaneId = candidate + 1L;
        }
        nextVirtualCpuLaneId = Math.max(nextVirtualCpuLaneId, nextFallbackLaneId);
        restoredCpuState = false;
        // Restore the last validated structure state optimistically so AE2's early
        // subtype callbacks do not turn off a persisted active model before the first
        // scheduled inspection. The inspection still runs immediately and corrects
        // stale state if the structure changed while this chunk was unloaded.
        structureFormed = tag.contains(STRUCTURE_FORMED_TAG)
                ? tag.getBooleanOr(STRUCTURE_FORMED_TAG, false)
                : getBlockState().getValue(AbstractCraftingUnitBlock.POWERED);
        if (dismantling) structureFormed = false;
        if (singleBlock) structureFormed = true;
        visualLayout = OmniComputationStructure.StructureLayout.INCOMPLETE;
        visualFormed = false;
        nextStructureCheck = 0;
        quantumLinkState = MolecularCenterBlockEntity.QuantumLinkState.EMPTY;
    }

    private static CompoundTag wrapCpuState(long laneId, CompoundTag state) {
        var entry = new CompoundTag();
        entry.putLong(VIRTUAL_CPU_LANE_ID_TAG, laneId);
        entry.put(VIRTUAL_CPU_STATE_TAG, state.copy());
        return entry;
    }

    private static long readCpuTags(ListTag list, List<PersistedCpuState> output,
            Set<Long> usedLaneIds, long nextFallbackLaneId, boolean firstEntryIsPrimary) {
        for (int index = 0; index < list.size(); index++) {
            var entry = list.getCompoundOrEmpty(index);
            boolean wrapped = entry.contains(VIRTUAL_CPU_STATE_TAG);
            var state = wrapped ? entry.getCompoundOrEmpty(VIRTUAL_CPU_STATE_TAG).copy() : entry.copy();
            long laneId;
            if (firstEntryIsPrimary && index == 0) {
                // The suspended list's first entry is the physical controller CPU.
                // Keep the primary lane invariant even if an older/corrupt tag
                // contains a non-zero lane id for that entry.
                laneId = PRIMARY_CPU_LANE_ID;
            } else if (wrapped && entry.contains(VIRTUAL_CPU_LANE_ID_TAG)) {
                laneId = entry.getLongOr(VIRTUAL_CPU_LANE_ID_TAG, 0L);
            } else {
                laneId = nextUnusedLaneId(usedLaneIds, nextFallbackLaneId);
            }

            boolean primarySlot = firstEntryIsPrimary && index == 0;
            if (laneId < PRIMARY_CPU_LANE_ID || (!primarySlot && laneId == PRIMARY_CPU_LANE_ID)
                    || usedLaneIds.contains(laneId)) {
                laneId = nextUnusedLaneId(usedLaneIds, nextFallbackLaneId);
            }
            usedLaneIds.add(laneId);
            output.add(new PersistedCpuState(laneId, state));
            if (laneId >= nextFallbackLaneId && laneId < Long.MAX_VALUE) {
                nextFallbackLaneId = laneId + 1L;
            }
        }
        return nextFallbackLaneId;
    }

    private static long nextUnusedLaneId(Set<Long> usedLaneIds, long candidate) {
        long next = Math.max(1L, candidate);
        while (usedLaneIds.contains(next) && next < Long.MAX_VALUE) {
            next++;
        }
        return next;
    }

    public static OmniComputationCoreBlockEntity ownerOf(CraftingCPUCluster cpu) {
        var owner = CPU_OWNERS.get(cpu);
        if (owner != null || cpu == null || cpu.isDestroyed()) return owner;
        // Cluster restoration and service selection may run before the controller's first tick.
        var blocks = cpu.getBlockEntities();
        while (blocks.hasNext()) {
            if (blocks.next() instanceof OmniComputationCoreBlockEntity core) {
                CPU_OWNERS.put(cpu, core);
                return core;
            }
        }
        return null;
    }

    /**
     * Returns the controller-local persistent lane number. The physical CPU is
     * always lane 0; virtual lanes use monotonically allocated positive IDs.
     */
    public long laneId(CraftingCPUCluster cpu) {
        if (cpu == null) {
            return -1L;
        }
        var known = cpuLaneIds.get(cpu);
        if (known != null) {
            return known;
        }
        if (cpu == getCluster()) {
            cpuLaneIds.put(cpu, PRIMARY_CPU_LANE_ID);
            return PRIMARY_CPU_LANE_ID;
        }
        int index = virtualCpus.indexOf(cpu);
        if (index < 0) {
            return -1L;
        }
        long assigned = allocateVirtualCpuLaneId();
        cpuLaneIds.put(cpu, assigned);
        setChanged();
        return assigned;
    }

    public String laneName(CraftingCPUCluster cpu) {
        long id = laneId(cpu);
        if (id < 0L) {
            return "?";
        }
        return Long.toString(id == Long.MAX_VALUE ? Long.MAX_VALUE : id + 1L);
    }

    public Component cpuDisplayName(CraftingCPUCluster cpu) {
        return Component.translatable(singleBlock ? "gui.molecularmanipulator.nexus.cpu_name"
                : "gui.molecularmanipulator.omni.cpu_name", laneName(cpu));
    }

    private record PersistedCpuState(long laneId, CompoundTag state) {
    }

    private static int saturatedInt(long value) {
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(0, value);
    }
}
