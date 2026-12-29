package com.atir.molecularmanipulator.blockentity;

import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.core.UUIDUtil;
import appeng.api.crafting.IPatternDetails;
import appeng.api.config.Actionable;
import appeng.api.networking.GridFlags;
import appeng.api.orientation.BlockOrientation;
import appeng.crafting.CraftingEvent;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.me.helpers.MachineSource;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import com.atir.molecularmanipulator.config.ModConfig;
import com.atir.molecularmanipulator.crafting.MolecularBatchCancellationData;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularReusableBatchPlan;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import com.atir.molecularmanipulator.integration.ae2.AEKeyTransferScheduler;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider.ReusableValidation;
import com.atir.molecularmanipulator.integration.ae2.SegmentedPatternContainerHost;
import com.atir.molecularmanipulator.integration.ae2.SegmentedPatternContainers;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessHost;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessLink;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.menu.MolecularCenterMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import com.atir.molecularmanipulator.world.MultiblockChunkLoading;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

public final class MolecularCenterBlockEntity extends PatternProviderBlockEntity
        implements InternalInventoryHost, SegmentedPatternContainerHost, MolecularAutoCrafterHost, MachineEffectHost,
        SequenceWirelessHost {
    public static final int PATTERNS_PER_PAGE = 36;
    public static final int MAX_PATTERN_PAGES = 300;
    public static final int MAX_PATTERN_SLOTS = PATTERNS_PER_PAGE * MAX_PATTERN_PAGES;
    private static final String PATTERNS_IN_CRYSTALS_TAG = "molecular_center_patterns_in_crystals";
    private final ResourceHandler<ItemResource> externalPatternInventory =
            new MolecularCenterPatternItemHandler(this);
    private boolean patternStorageReady;
    private boolean patternsInCrystals;
    private boolean restoringPatternInventory;
    private final MolecularCenterCrystalBlockEntity[] patternCrystals =
            new MolecularCenterCrystalBlockEntity[MolecularCenterPatternShards.CRYSTAL_COUNT];
    private final long[] patternCrystalRevisions = new long[MolecularCenterPatternShards.CRYSTAL_COUNT];
    private BlockPos[] patternCrystalPositions = new BlockPos[0];
    private Direction patternCrystalPositionsFacing;
    private MolecularCenterStructure.StructureLayout patternCrystalPositionsLayout;
    public static final long VIRTUAL_PARALLEL_LIMIT = Long.MAX_VALUE;
    private static final int MAX_BUFFERED_TYPES = 256;
    private static final String LEGACY_OUTPUT_BUFFER_TAG = "molecular_center_output_buffer";
    private static final String PENDING_PRIMARY_TAG = "pipeline_pending_primary";
    private static final String UNFINISHED_PRIMARY_TAG = "pipeline_unfinished_primary";
    private static final String PENDING_BYPRODUCT_TAG = "pipeline_pending_byproduct";
    private static final String CACHED_PRIMARY_TAG = "pipeline_cached_primary";
    private static final String CACHED_BYPRODUCT_TAG = "pipeline_cached_byproduct";
    private static final String AUTO_CRAFT_PRIMARY_ESCROW_TAG = "auto_craft_primary_escrow";
    private static final String AUTO_CRAFT_REMAINDER_ESCROW_TAG = "auto_craft_remainder_escrow";
    private static final String OUTPUT_READY_TICK_TAG = "molecular_center_output_ready_tick";
    private static final String ACTIVE_REUSABLE_BATCH_TAG = "active_reusable_batch";
    private static final String REUSABLE_BATCH_REFUNDS_TAG = "reusable_batch_refunds";
    private static final String CENTERED_CONTROLLER_TAG = "molecular_center_centered_controller";
    private static final String CONTROLLER_ANCHOR_TAG = "molecular_center_controller_anchor";
    private static final String DISMANTLE_LAYOUT_TAG = "molecular_center_dismantle_layout";
    private static final String DISMANTLE_PLAN_TAG = "molecular_center_dismantle_plan";
    private static final String DISMANTLE_UPGRADE_TAG = "molecular_center_dismantle_upgrade";
    private static final String LAST_KNOWN_LAYOUT_TAG = "molecular_center_last_known_layout";
    private static final String MATRIX_UPLOAD_CORE_TAG = "matrix_upload_core_inventory";
    private static final String AUTOMATIC_PATTERN_UPLOAD_TAG = "automatic_pattern_upload";
    private static final String QUANTUM_INVENTORY_TAG = "molecular_center_quantum_inventory";
    private static final String FIELD_COLOR_TAG = "visual_field_color";
    private static final String CORE_COLOR_TAG = "visual_core_color";
    private static final String PRIMARY_RING_COLOR_TAG = "visual_primary_ring_color";
    private static final String SECONDARY_RING_COLOR_TAG = "visual_secondary_ring_color";
    private static final String LATTICE_COLOR_TAG = "visual_lattice_color";
    private static final int VISUAL_ACTIVITY_EVENT = 91;
    private static final int CROWN_ACTIVITY_EVENT = 92;
    public static final int DEFAULT_FIELD_COLOR = 0xB6AEFF;
    public static final int DEFAULT_CORE_COLOR = 0xDFFFFF;
    public static final int DEFAULT_PRIMARY_RING_COLOR = 0x90EAFF;
    public static final int DEFAULT_SECONDARY_RING_COLOR = 0xC0ABFF;
    public static final int DEFAULT_LATTICE_COLOR = 0xBA8DFF;

    private final MachineSource actionSource = new MachineSource(this);
    private final SegmentedPatternContainers terminalPatternContainers =
            new SegmentedPatternContainers(this);
    private final SequenceWirelessLink wirelessLink = new SequenceWirelessLink(this, () -> ModConfig.IDLE_POWER.get());
    private final MachineEffectSettings machineEffects = new MachineEffectSettings();
    // Undecodable legacy items (e.g. EAEP temporarily absent) must survive saves and recovery drops.
    private Tag retiredUploadCoreData;
    private boolean automaticPatternUpload;
    private final MolecularCraftingBatcher craftingBatcher = new MolecularCraftingBatcher();
    private final MolecularAssemblerTickBudget assemblerBudget = new MolecularAssemblerTickBudget();
    private GenericStack unfinishedPrimary;
    private final Object2LongOpenHashMap<AEKey> pendingPrimaryOutputs = new Object2LongOpenHashMap<>();
    private final Object2LongOpenHashMap<AEKey> pendingByproducts = new Object2LongOpenHashMap<>();
    private final Object2LongOpenHashMap<AEKey> reusableBatchRefunds = new Object2LongOpenHashMap<>();
    private final AEKeyTransferScheduler pendingPrimaryTransferScheduler = new AEKeyTransferScheduler();
    private final AEKeyTransferScheduler pendingByproductTransferScheduler = new AEKeyTransferScheduler();
    private final AEKeyTransferScheduler reusableBatchRefundTransferScheduler = new AEKeyTransferScheduler();
    private final ReferenceOpenHashSet<IPatternDetails> craftingEventsThisTick = new ReferenceOpenHashSet<>();
    private final MolecularAutoCrafter autoCrafter = new MolecularAutoCrafter(this);
    private boolean assembling;
    private boolean formed;
    private MolecularCenterStructure.StructureLayout structureLayout =
            MolecularCenterStructure.StructureLayout.INCOMPLETE;
    private boolean pipelineBlocked;
    private long craftingEventTick = Long.MIN_VALUE;
    private long bufferDirtyTick = Long.MIN_VALUE;
    private long outputReadyTick = Long.MIN_VALUE;
    private final MolecularAutoCraftRetry bufferedOutputRetry = new MolecularAutoCraftRetry();
    private long pipelineActivityTick = Long.MIN_VALUE;
    private long pipelineCrafts;
    private long lastPipelineTransfer;
    private MolecularReusableBatchJob activeReusableBatch;
    private CompoundTag quarantinedReusableBatchTag;
    private long structureCheckTick = Long.MIN_VALUE;
    private int fieldColor = DEFAULT_FIELD_COLOR;
    private int coreColor = DEFAULT_CORE_COLOR;
    private int primaryRingColor = DEFAULT_PRIMARY_RING_COLOR;
    private int secondaryRingColor = DEFAULT_SECONDARY_RING_COLOR;
    private int latticeColor = DEFAULT_LATTICE_COLOR;
    private QuantumLinkState quantumLinkState = QuantumLinkState.EMPTY;
    private int visualModeAnnounced = -1;
    private int clientVisualMode;
    private float clientVisualAngle;
    private double clientVisualSample = Double.NaN;
    private final SequenceCrownAnimation crownAnimation = new SequenceCrownAnimation();
    private int crownWorkingAnnounced = -1;
    private long visualSuccessTick = Long.MIN_VALUE;
    private long visualPulseTick = Long.MIN_VALUE;
    private boolean dismantling;
    private ControllerAnchor controllerAnchor = ControllerAnchor.LOWERED;
    private MolecularCenterStructure.StructureLayout dismantleLayout =
            MolecularCenterStructure.StructureLayout.CURRENT;
    private MolecularCenterStructure.StructureLayout lastKnownStructureLayout =
            MolecularCenterStructure.StructureLayout.INCOMPLETE;
    private DismantlePlan dismantlePlan;
    private boolean dismantleIncludesUpgrade;
    private int workCursor;
    private int workTotal;
    private UUID workOwner;

    public MolecularCenterBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MOLECULAR_CENTER_CONTROLLER_BE.get(), pos, state);
        getMainNode()
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(ModConfig.IDLE_POWER.get());
    }

    @Override
    protected MolecularCenterLogic createLogic() {
        return new MolecularCenterLogic(this);
    }

    @Override
    public MolecularCenterLogic getLogic() {
        return (MolecularCenterLogic) super.getLogic();
    }

    @Override
    public appeng.api.inventories.InternalInventory getTerminalPatternInventory() {
        int activeSlots = Math.min(ModConfig.activePatternSlots(), getLogic().getFullPatternInventory().size());
        return getLogic().getFullPatternInventory().getSubInventory(0, activeSlots);
    }

    public ResourceHandler<ItemResource> getExternalPatternInventory() {
        return externalPatternInventory;
    }

    boolean canAccessExternalPatterns() {
        return level != null && !level.isClientSide() && !isRemoved() && patternStorageReady
                && !restoringPatternInventory && !dismantling
                && (!patternsInCrystals || usesPatternShards())
                && !com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this);
    }

    boolean canMutateExternalPatterns() {
        // A single live pass checks presence, mirror identity and the immediate
        // crystal revision. A crystal broken or replaced in this tick is seen
        // here before any extraction or insertion can duplicate ownership.
        return canAccessExternalPatterns()
                && (!patternsInCrystals || patternCrystalsUnchanged());
    }

    boolean isSupportedExternalPattern(ItemStack stack) {
        return MolecularCenterLogic.isSupportedPattern(stack)
                && appeng.api.crafting.PatternDetailsHelper.decodePattern(stack, level)
                        instanceof IMolecularAssemblerSupportedPattern;
    }

    void onPatternInventoryChanged(int slot) {
        if (!patternStorageReady || restoringPatternInventory || !patternsInCrystals || !usesPatternShards()
                || level == null || level.isClientSide() || slot < 0 || slot >= MAX_PATTERN_SLOTS) return;
        int size = MolecularCenterPatternShards.shardSize();
        int shard = slot / size;
        var crystal = crystalAt(MolecularCenterPatternShards.crystals().get(shard),
                getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        if (crystal != null) {
            crystal.setPattern(slot % size, getLogic().getFullPatternInventory().getStackInSlot(slot), level.registryAccess());
            patternCrystals[shard] = crystal;
            patternCrystalRevisions[shard] = crystal.patternRevision();
        }
    }

    @Override
    public List<PatternContainer> molecularmanipulator$getTerminalPatternContainers() {
        return terminalPatternContainers.getContainers();
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(ModContent.MOLECULAR_CENTER_CONTROLLER_ITEM.get());
    }

    @Override
    public MachineEffectSettings getMachineEffects() {
        return machineEffects;
    }

    public boolean isAutomaticPatternUploadEnabled() {
        return automaticPatternUpload;
    }

    public void setAutomaticPatternUploadEnabled(boolean enabled) {
        if (automaticPatternUpload != enabled) {
            automaticPatternUpload = enabled;
            saveChanges();
        }
    }

    public boolean canAcceptExternalPatternUpload() {
        return isOperational() && canMutateExternalPatterns();
    }

    /** Automated encoders use the same live decode/ownership validation as the external pattern port. */
    public boolean canAcceptExternalPatternUpload(ItemStack pattern) {
        if (!canAcceptExternalPatternUpload()) return false;
        try {
            return isSupportedExternalPattern(pattern);
        } catch (RuntimeException invalidPattern) {
            return false;
        }
    }

    public MolecularAutoCrafter getAutoCrafter() {
        return autoCrafter;
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inventory) {
        saveChanges();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
    }

    @Override
    public boolean isClientSide() {
        return level == null || level.isClientSide();
    }

    @Override
    public AECableType getCableConnectionType(Direction direction) {
        return AECableType.SMART;
    }

    @Override
    public EnumSet<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public void onReady() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        super.onReady();
        refreshStructure();
        normalizeIsolatedControllerAnchor();
        syncShellConnections(formed);
        loadPatternShards();
        if (!patternsInCrystals && !usesPatternShards()) patternStorageReady = true;
        updateQuantumLink();
    }

    @Override
    public void onChunkUnloaded() {
        patternStorageReady = false;
        wirelessLink.disconnect();
        quantumLinkState = QuantumLinkState.SEARCHING;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        patternStorageReady = false;
        wirelessLink.disconnect();
        quantumLinkState = QuantumLinkState.SEARCHING;
        super.setRemoved();
    }

    public boolean hasRemovalRecovery() {
        return wirelessLink.isBound()
                || unfinishedPrimary != null
                || activeReusableBatch != null
                || quarantinedReusableBatchTag != null
                || !pendingPrimaryOutputs.isEmpty()
                || !pendingByproducts.isEmpty()
                || !reusableBatchRefunds.isEmpty()
                || RetainedBlockContents.hasPatternContents(this)
                || retiredUploadCoreData != null
                || !autoCrafter.getPatternInventory().isEmpty();
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos,
            List<ItemStack> drops) {
        if (hasRemovalRecovery()) {
            drops.add(createRemovalRecovery(level.registryAccess()));
        }
    }

    @Override
    public void clearContent() {
        // Recovery drops already own the saved state; clearing this departing controller
        // must not empty crystals that remain in the world or in recovered block items.
        patternStorageReady = false;
        super.clearContent();
        wirelessLink.clear();
        retiredUploadCoreData = null;
        unfinishedPrimary = null;
        pendingPrimaryOutputs.clear();
        pendingByproducts.clear();
        reusableBatchRefunds.clear();
        autoCrafter.clear();
        activeReusableBatch = null;
        quarantinedReusableBatchTag = null;
        outputReadyTick = Long.MIN_VALUE;
    }

    private ItemStack createRemovalRecovery(HolderLookup.Provider registries) {
        var payload = new CompoundTag();
        savePatternShards(registries);
        payload.merge(MachineData.write(registries, getLogic()::writeToNBT));
        saveStoredContents(payload, registries);
        if (patternsInCrystals) {
            MolecularCenterPatternShards.takeFromController(payload);
            payload.putBoolean(PATTERNS_IN_CRYSTALS_TAG, true);
        }
        payload.putString(CONTROLLER_ANCHOR_TAG, controllerAnchor.name());
        return RetainedBlockContents.createDrop(this, payload);
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = MachineData.write(registries, super::saveAdditional);
        tag.putBoolean("molecular_center_formed", formed);
        tag.putBoolean("molecular_center_dismantling", dismantling);
        tag.putBoolean(CENTERED_CONTROLLER_TAG, controllerAnchor != ControllerAnchor.RIM);
        tag.putString(CONTROLLER_ANCHOR_TAG, controllerAnchor.name());
        if (dismantling) {
            tag.putString(DISMANTLE_LAYOUT_TAG, dismantleLayout.name());
            tag.putBoolean(DISMANTLE_UPGRADE_TAG, dismantleIncludesUpgrade);
            if (dismantlePlan != null) {
                tag.put(DISMANTLE_PLAN_TAG, dismantlePlan.save());
            }
        }
        if (lastKnownStructureLayout.isFormed()) {
            tag.putString(LAST_KNOWN_LAYOUT_TAG, lastKnownStructureLayout.name());
        }
        tag.putInt("molecular_center_work_cursor", workCursor);
        tag.putInt("molecular_center_work_total", workTotal);
        if (workOwner != null) {
            tag.store("molecular_center_work_owner", UUIDUtil.CODEC, workOwner);
        }
        saveStoredContents(tag, registries);
        // Keep the controller copy for legacy and in-progress structures. The
        // superclass writes this inventory too, but the migration path must
        // leave an explicit source copy until the CURRENT structure is formed.
        tag.merge(MachineData.write(registries, getLogic()::writeToNBT));
        savePatternShards(registries);
        if (patternsInCrystals) MolecularCenterPatternShards.takeFromController(tag);
        tag.putBoolean(PATTERNS_IN_CRYSTALS_TAG, patternsInCrystals);
        output.store(tag);
    }

    private void saveStoredContents(CompoundTag tag, HolderLookup.Provider registries) {
        if (unfinishedPrimary != null) {
            tag.put(UNFINISHED_PRIMARY_TAG, TagIo.writeStack(registries, unfinishedPrimary));
        } else {
            tag.remove(UNFINISHED_PRIMARY_TAG);
        }
        writeStacks(tag, AUTO_CRAFT_PRIMARY_ESCROW_TAG, pendingPrimaryOutputs, registries);
        writeStacks(tag, AUTO_CRAFT_REMAINDER_ESCROW_TAG, pendingByproducts, registries);
        writeStacks(tag, REUSABLE_BATCH_REFUNDS_TAG, reusableBatchRefunds, registries);
        if (activeReusableBatch != null) {
            tag.put(ACTIVE_REUSABLE_BATCH_TAG, activeReusableBatch.writeToTag(registries));
        } else if (quarantinedReusableBatchTag != null) {
            tag.put(ACTIVE_REUSABLE_BATCH_TAG, quarantinedReusableBatchTag.copy());
        }
        tag.putLong(OUTPUT_READY_TICK_TAG, outputReadyTick);
        autoCrafter.save(tag, registries);
        wirelessLink.save(tag);
        tag.remove(QUANTUM_INVENTORY_TAG);
        if (retiredUploadCoreData != null) tag.put(MATRIX_UPLOAD_CORE_TAG, retiredUploadCoreData.copy());
        else tag.remove(MATRIX_UPLOAD_CORE_TAG);
        tag.putBoolean(AUTOMATIC_PATTERN_UPLOAD_TAG, automaticPatternUpload);
        machineEffects.save(tag);
        writeVisualColors(tag);
    }

    @Override
    public void loadTag(ValueInput input) {
        var registries = input.lookup();
        var tag = MachineData.read(input);
        patternStorageReady = false;
        tag = RetainedBlockContents.unpack(tag);
        wirelessLink.load(tag);
        super.loadTag(TagIo.input(registries, tag));
        getLogic().invalidateUploadIndex();
        formed = tag.getBooleanOr("molecular_center_formed", false);
        patternsInCrystals = tag.getBooleanOr(PATTERNS_IN_CRYSTALS_TAG, false)
                || formed && !(tag.get(MolecularCenterPatternShards.PATTERNS_TAG) instanceof ListTag)
                && MolecularCenterStructure.StructureLayout.CURRENT.name().equals(tag.getStringOr(LAST_KNOWN_LAYOUT_TAG, ""));
        dismantling = tag.getBooleanOr("molecular_center_dismantling", false);
        lastKnownStructureLayout = MolecularCenterStructure.StructureLayout.fromSavedName(tag.getStringOr(LAST_KNOWN_LAYOUT_TAG, ""));
        dismantleIncludesUpgrade = tag.getBooleanOr(DISMANTLE_UPGRADE_TAG, false);
        dismantlePlan = dismantling && tag.get(DISMANTLE_PLAN_TAG) instanceof CompoundTag
                ? DismantlePlan.load(tag.getCompoundOrEmpty(DISMANTLE_PLAN_TAG)) : null;
        controllerAnchor = readEnum(tag.getStringOr(CONTROLLER_ANCHOR_TAG, ""), ControllerAnchor.RIM);
        dismantleLayout = MolecularCenterStructure.StructureLayout.fromSavedName(tag.getStringOr(DISMANTLE_LAYOUT_TAG, ""));
        if (dismantling) {
            workCursor = dismantlePlan == null ? 0 : dismantlePlan.completed();
            workTotal = dismantlePlan == null ? 0 : dismantlePlan.total();
        } else {
            workCursor = 0;
            workTotal = 0;
        }
        workOwner = tag.read("molecular_center_work_owner", UUIDUtil.CODEC).orElse(null);
        pendingPrimaryOutputs.clear();
        pendingByproducts.clear();
        reusableBatchRefunds.clear();
        var legacyCachedPrimary = new Object2LongOpenHashMap<AEKey>();
        var legacyCachedRemainders = new Object2LongOpenHashMap<AEKey>();
        boolean hasAutoCraftEscrow = tag.get(AUTO_CRAFT_PRIMARY_ESCROW_TAG) instanceof ListTag
                || tag.get(AUTO_CRAFT_REMAINDER_ESCROW_TAG) instanceof ListTag;
        if (hasAutoCraftEscrow) {
            readStacks(tag, AUTO_CRAFT_PRIMARY_ESCROW_TAG, pendingPrimaryOutputs, registries);
            readStacks(tag, AUTO_CRAFT_REMAINDER_ESCROW_TAG, pendingByproducts, registries);
        } else if (tag.get(PENDING_PRIMARY_TAG) instanceof ListTag) {
            readStacks(tag, PENDING_PRIMARY_TAG, pendingPrimaryOutputs, registries);
            readStacks(tag, PENDING_BYPRODUCT_TAG, pendingByproducts, registries);
        } else {
            readStacks(tag, LEGACY_OUTPUT_BUFFER_TAG, pendingPrimaryOutputs, registries);
            readStacks(tag, PENDING_BYPRODUCT_TAG, pendingByproducts, registries);
        }
        if (!hasAutoCraftEscrow) {
            readStacks(tag, CACHED_PRIMARY_TAG, legacyCachedPrimary, registries);
            readStacks(tag, CACHED_BYPRODUCT_TAG, legacyCachedRemainders, registries);
        }
        MolecularAutoCraftMath.mergeSaturated(pendingPrimaryOutputs, legacyCachedPrimary);
        MolecularAutoCraftMath.mergeSaturated(pendingByproducts, legacyCachedRemainders);
        unfinishedPrimary = tag.get(UNFINISHED_PRIMARY_TAG) instanceof CompoundTag
                ? GenericStack.readTag(TagIo.input(registries, tag.getCompoundOrEmpty(UNFINISHED_PRIMARY_TAG))) : null;
        readStacks(tag, REUSABLE_BATCH_REFUNDS_TAG, reusableBatchRefunds, registries);
        activeReusableBatch = null;
        quarantinedReusableBatchTag = null;
        if (tag.get(ACTIVE_REUSABLE_BATCH_TAG) instanceof CompoundTag) {
            var jobTag = tag.getCompoundOrEmpty(ACTIVE_REUSABLE_BATCH_TAG);
            activeReusableBatch = MolecularReusableBatchJob.readFromTag(jobTag, registries);
            if (activeReusableBatch == null) {
                quarantinedReusableBatchTag = jobTag.copy();
                com.atir.molecularmanipulator.diagnostics.RateLimitedLog.error(
                        "Invalid sequence-array reusable batch at {}; preserving its NBT and locking the controller",
                        getBlockPos());
            }
        }
        // Legacy pipeline routes are intentionally not restored. Every output now
        // returns to the controller's ME network.
        outputReadyTick = tag.get(OUTPUT_READY_TICK_TAG) instanceof LongTag
                ? tag.getLongOr(OUTPUT_READY_TICK_TAG, 0L)
                : Long.MIN_VALUE;
        // The functional slot is retired, but its real item belongs to the player. Known
        // items return via the durable output escrow; missing-mod/corrupt data stays raw.
        var legacyCoreData = tag.get(MATRIX_UPLOAD_CORE_TAG);
        retiredUploadCoreData = migrateRetiredUploadCore(legacyCoreData, registries, pendingPrimaryOutputs);
        automaticPatternUpload = tag.contains(AUTOMATIC_PATTERN_UPLOAD_TAG)
                ? tag.getBooleanOr(AUTOMATIC_PATTERN_UPLOAD_TAG, false)
                : legacyCoreData instanceof ListTag cores && !cores.isEmpty();
        machineEffects.load(tag);
        if (tag.contains(QUANTUM_INVENTORY_TAG)) {
            var legacyQuantum = new AppEngInternalInventory(1);
            legacyQuantum.readFromNBT(TagIo.input(registries, tag), QUANTUM_INVENTORY_TAG);
            var leftover = legacyQuantum.getStackInSlot(0);
            if (!leftover.isEmpty()) {
                var key = AEItemKey.of(leftover);
                if (key != null) pendingPrimaryOutputs.addTo(key, leftover.getCount());
            }
        }
        RetiredMatterRewriteContents.migrate(tag, registries, pendingPrimaryOutputs);
        fieldColor = readColor(tag, FIELD_COLOR_TAG, DEFAULT_FIELD_COLOR);
        coreColor = readColor(tag, CORE_COLOR_TAG, DEFAULT_CORE_COLOR);
        primaryRingColor = readColor(tag, PRIMARY_RING_COLOR_TAG, DEFAULT_PRIMARY_RING_COLOR);
        secondaryRingColor = readColor(tag, SECONDARY_RING_COLOR_TAG, DEFAULT_SECONDARY_RING_COLOR);
        latticeColor = readColor(tag, LATTICE_COLOR_TAG, DEFAULT_LATTICE_COLOR);
        autoCrafter.load(tag, registries);
    }

    /** Return only unclaimed legacy entries, without mutating the caller's saved payload. */
    static Tag migrateRetiredUploadCore(Tag saved, HolderLookup.Provider registries,
            Object2LongOpenHashMap<AEKey> outputs) {
        if (saved == null) return null;
        if (!(saved instanceof ListTag cores)) return saved.copy();
        var retained = new ListTag();
        for (var entry : cores) {
            boolean migrated = false;
            if (entry instanceof CompoundTag item && item.getIntOr("Slot", 0) == 0) {
                try {
                    var stack = MachineData.loadStack(registries, item);
                    var key = AEItemKey.of(stack);
                    if (key != null) {
                        outputs.put(key, Math.addExact(outputs.getLong(key), stack.getCount()));
                        migrated = true;
                    }
                } catch (RuntimeException invalidOrOverflowingItem) {
                    // A missing item registration, invalid component or full escrow is not item deletion.
                }
            }
            if (!migrated) retained.add(entry.copy());
        }
        return retained.isEmpty() ? null : retained;
    }

    private void writeVisualColors(CompoundTag tag) {
        tag.putInt(FIELD_COLOR_TAG, fieldColor);
        tag.putInt(CORE_COLOR_TAG, coreColor);
        tag.putInt(PRIMARY_RING_COLOR_TAG, primaryRingColor);
        tag.putInt(SECONDARY_RING_COLOR_TAG, secondaryRingColor);
        tag.putInt(LATTICE_COLOR_TAG, latticeColor);
    }

    private static int readColor(CompoundTag tag, String key, int fallback) {
        return tag.get(key) instanceof IntTag ? tag.getIntOr(key, 0) & 0xFFFFFF : fallback;
    }

    private static <E extends Enum<E>> E readEnum(String name, E fallback) {
        if (name == null || name.isEmpty()) {
            return fallback;
        }
        try {
            @SuppressWarnings("unchecked")
            var type = (Class<E>) fallback.getDeclaringClass();
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeInt(fieldColor);
        data.writeInt(coreColor);
        data.writeInt(primaryRingColor);
        data.writeInt(secondaryRingColor);
        data.writeInt(latticeColor);
        data.writeEnum(structureLayout);
        data.writeEnum(controllerAnchor);
        machineEffects.write(data);
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        int newFieldColor = data.readInt() & 0xFFFFFF;
        int newCoreColor = data.readInt() & 0xFFFFFF;
        int newPrimaryRingColor = data.readInt() & 0xFFFFFF;
        int newSecondaryRingColor = data.readInt() & 0xFFFFFF;
        int newLatticeColor = data.readInt() & 0xFFFFFF;
        var newLayout = data.readEnum(MolecularCenterStructure.StructureLayout.class);
        var newControllerAnchor = data.readEnum(ControllerAnchor.class);
        changed |= fieldColor != newFieldColor
                || coreColor != newCoreColor
                || primaryRingColor != newPrimaryRingColor
                || secondaryRingColor != newSecondaryRingColor
                || latticeColor != newLatticeColor
                || structureLayout != newLayout
                || controllerAnchor != newControllerAnchor;
        fieldColor = newFieldColor;
        coreColor = newCoreColor;
        primaryRingColor = newPrimaryRingColor;
        secondaryRingColor = newSecondaryRingColor;
        latticeColor = newLatticeColor;
        structureLayout = newLayout;
        controllerAnchor = newControllerAnchor;
        changed |= machineEffects.read(data);
        return changed;
    }

    private static void writeStacks(CompoundTag tag, String key, Object2LongOpenHashMap<AEKey> stacks,
            HolderLookup.Provider registries) {
        var list = new ListTag();
        for (var entry : stacks.object2LongEntrySet()) {
            if (entry.getKey() != null && entry.getLongValue() > 0) {
                list.add(TagIo.writeStack(registries,
                        new GenericStack(entry.getKey(), entry.getLongValue())));
            }
        }
        tag.put(key, list);
    }

    private static void readStacks(CompoundTag tag, String key, Object2LongOpenHashMap<AEKey> stacks,
            HolderLookup.Provider registries) {
        var list = tag.getListOrEmpty(key);
        for (var entryTag : list) {
            var stack = GenericStack.readTag(TagIo.input(registries, (CompoundTag) entryTag));
            if (stack != null && stack.amount() > 0) {
                try {
                    stacks.put(stack.what(), Math.addExact(stacks.getLong(stack.what()), stack.amount()));
                } catch (ArithmeticException ignored) {
                    stacks.put(stack.what(), Long.MAX_VALUE);
                }
            }
        }
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isOperational() {
        return formed && getMainNode().isActive()
                && !com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this);
    }

    boolean hasActiveBatch() {
        return unfinishedPrimary != null || activeReusableBatch != null
                || quarantinedReusableBatchTag != null;
    }

    public long getPendingOutputAmount() {
        return saturatedAdd(saturatedSum(pendingPrimaryOutputs, pendingByproducts),
                saturatedAdd(sumAmounts(reusableBatchRefunds), unfinishedPrimary == null ? 0 : unfinishedPrimary.amount()));
    }

    public boolean isPipelineBlocked() {
        return pipelineBlocked;
    }

    public int getActivePipelineRecipes() {
        return isRecentPipelineActivity() ? craftingEventsThisTick.size() : 0;
    }

    public long getActivePipelineCrafts() {
        return isRecentPipelineActivity() ? pipelineCrafts : 0;
    }

    public long getLastPipelineTransfer() {
        return lastPipelineTransfer;
    }

    long getRemainingAssemblerBudget() {
        return level == null || getMainNode().getGrid() == null ? 0
                : assemblerBudget.remaining(level.getGameTime(),
                        StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel());
    }

    private long craftsForItemBudget(long itemsPerCraft) {
        if (unfinishedPrimary != null || itemsPerCraft <= 0) return 0;
        long remaining = getRemainingAssemblerBudget();
        return Math.min(Math.ceilDiv(remaining, itemsPerCraft), Long.MAX_VALUE / itemsPerCraft);
    }

    long getDispatchBatchLimit(IPatternDetails pattern) {
        return craftsForItemBudget(pattern.getPrimaryOutput().amount());
    }

    long getBatchLimit(IPatternDetails patternDetails, KeyCounter unitOutputs) {
        if (!canAcceptPattern() || !(patternDetails instanceof IMolecularAssemblerSupportedPattern)
                || !RecipeLocks.allowedPattern(this, patternDetails)) {
            return 0;
        }
        return MolecularCraftingBatcher.outputCapacity(getDispatchBatchLimit(patternDetails), MAX_BUFFERED_TYPES,
                unitOutputs, pendingPrimaryOutputs, pendingByproducts);
    }

    ReusableValidation validateReusableBatch(IPatternDetails pattern, MolecularReusableBatchPlan plan, UUID jobId) {
        return canAcceptPattern() && plan.craftCount() <= getDispatchBatchLimit(pattern)
                ? craftingBatcher.validateReusable(this, pattern, plan, jobId) : ReusableValidation.PENDING;
    }

    private boolean canAcceptPattern() {
        return !assembling && !hasActiveBatch() && level != null && !level.isClientSide()
                && isOperational() && getMainNode().getGrid() != null && getLogic().getReturnInv().isEmpty();
    }

    private boolean consumeAssemblerBudget(long items) {
        return level != null && getMainNode().getGrid() != null
                && assemblerBudget.tryConsume(level.getGameTime(),
                        StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel(), items);
    }

    private long reservePrimaryOutput(Object2LongOpenHashMap<AEKey> primary, long crafts) {
        if (unfinishedPrimary != null || primary.size() != 1 || crafts <= 0) return 0;
        var output = primary.object2LongEntrySet().fastIterator().next();
        long total = output.getLongValue();
        long available = getRemainingAssemblerBudget();
        if (total <= 0 || total % crafts != 0 || crafts > Math.ceilDiv(available, total / crafts)) return 0;
        long produced = Math.min(total, available);
        if (!consumeAssemblerBudget(produced)) return 0;
        if (produced < total) {
            unfinishedPrimary = new GenericStack(output.getKey(), total - produced);
            output.setValue(produced);
        }
        return produced;
    }

    @Override
    public long getAutoCraftingBudget() {
        return getRemainingAssemblerBudget();
    }

    @Override
    public long getAutoCraftingBudget(long itemsPerCraft) {
        return craftsForItemBudget(itemsPerCraft);
    }

    @Override
    public boolean canRunAutoCrafting() {
        return !assembling && !pipelineBlocked && !hasActiveBatch() && isOperational()
                && getLogic().getReturnInv().isEmpty() && !hasBufferedOutputs();
    }

    @Override
    public boolean hasAutoCraftRecovery() {
        return hasBufferedOutputs();
    }

    @Override
    public MachineSource autoCraftActionSource() {
        return actionSource;
    }

    @Override
    public boolean canQueueAutoCraftOutputs(Object2LongOpenHashMap<AEKey> primary,
            Object2LongOpenHashMap<AEKey> remainders) {
        var totals = new Object2LongOpenHashMap<AEKey>();
        try {
            mergeChecked(totals, reusableBatchRefunds);
            mergeChecked(totals, primary);
            mergeChecked(totals, remainders);
            return totals.size() <= MAX_BUFFERED_TYPES;
        } catch (ArithmeticException exception) {
            return false;
        }
    }

    @Override
    public MolecularAutoCrafterHost.OutputDestination autoCraftOutputDestination() {
        return MolecularAutoCraftOutput.network(
                getMainNode().getGrid().getStorageService().getInventory(), actionSource);
    }

    @Override
    public boolean deliverAutoCraftOutputs(Object2LongOpenHashMap<AEKey> primary,
            Object2LongOpenHashMap<AEKey> remainders, long gameTime, long craftCount,
            MolecularAutoCrafterHost.OutputDestination destination) {
        if (assembling || level == null) return false;
        long produced = reservePrimaryOutput(primary, craftCount);
        if (produced == 0) return false;
        long reservationTick = level.getGameTime();
        assembling = true;
        try {
            var result = MolecularAutoCraftOutput.deliver(primary, remainders, destination);
            if (!result.committed()) {
                unfinishedPrimary = null;
                assemblerBudget.refund(reservationTick, produced);
                return false;
            }
            // Passive output no longer enters the CPU pipeline. The existing
            // persisted refund escrow retains only exceptional failed delivery.
            addOutputs(reusableBatchRefunds, result.recovery());
            long transferred = saturatedSum(primary, remainders) - sumAmounts(result.recovery());
            if (transferred > 0) lastPipelineTransfer = transferred;
            recordPipelineActivity(gameTime, produced);
            markOutputBufferChanged(gameTime);
            return true;
        } finally {
            assembling = false;
        }
    }

    @Override
    public void queueAutoCraftRefund(AEKey key, long amount) {
        if (key == null || amount <= 0) {
            return;
        }
        reusableBatchRefunds.put(key, saturatedAdd(
                reusableBatchRefunds.getLong(key), amount));
        if (level != null) {
            markOutputBufferChanged(level.getGameTime());
        } else {
            saveChanges();
        }
    }

    @Override
    public long getBufferedAutoCraftAmount(AEKey key) {
        if (key == null) {
            return 0;
        }
        long amount = saturatedAdd(pendingPrimaryOutputs.getLong(key),
                pendingByproducts.getLong(key));
        if (unfinishedPrimary != null && unfinishedPrimary.what().equals(key)) {
            amount = saturatedAdd(amount, unfinishedPrimary.amount());
        }
        return saturatedAdd(amount, reusableBatchRefunds.getLong(key));
    }

    @Override
    public long getAutoCraftOutputStock(AEKey key, long limit,
            MolecularAutoCrafter.OutputLimitMode mode) {
        if (key == null || limit <= 0) {
            return 0;
        }
        var grid = getMainNode().getGrid();
        if (grid == null) {
            return 0;
        }
        try {
            return grid.getStorageService().getInventory().extract(
                    key, limit, Actionable.SIMULATE, actionSource);
        } catch (RuntimeException exception) {
            return limit;
        }
    }

    @Override
    public void flushAutoCraftOutputsAfterControlChange() {
        if (level != null && !level.isClientSide() && !assembling) {
            flushBufferedOutputs(level.getGameTime(), true);
        }
    }

    public QuantumLinkState getQuantumLinkState() {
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
        if (!(level instanceof net.minecraft.server.level.ServerLevel)) {
            return;
        }
        quantumLinkState = wirelessLink.update(connectedQuantumLinkState());
    }

    private QuantumLinkState connectedQuantumLinkState() {
        return formed ? QuantumLinkState.CONNECTED : QuantumLinkState.STRUCTURE_INCOMPLETE;
    }

    public int getFieldColor() {
        return fieldColor;
    }

    public int getCoreColor() {
        return coreColor;
    }

    public int getPrimaryRingColor() {
        return primaryRingColor;
    }

    public int getSecondaryRingColor() {
        return secondaryRingColor;
    }

    public int getLatticeColor() {
        return latticeColor;
    }

    public int getVisualColor(int target) {
        return switch (target) {
            case 0 -> fieldColor;
            case 1 -> coreColor;
            case 2 -> primaryRingColor;
            case 3 -> secondaryRingColor;
            case 4 -> latticeColor;
            default -> 0xFFFFFF;
        };
    }

    public void adjustVisualColor(int target, int channel, int delta) {
        if (target < 0 || target > 4 || channel < 0 || channel > 2 || delta == 0) {
            return;
        }
        int color = getVisualColor(target);
        int shift = (2 - channel) * 8;
        int component = Math.max(0, Math.min(255, (color >> shift & 0xFF) + delta));
        setVisualColor(target, color & ~(0xFF << shift) | component << shift);
    }

    public void resetVisualColors() {
        fieldColor = DEFAULT_FIELD_COLOR;
        coreColor = DEFAULT_CORE_COLOR;
        primaryRingColor = DEFAULT_PRIMARY_RING_COLOR;
        secondaryRingColor = DEFAULT_SECONDARY_RING_COLOR;
        latticeColor = DEFAULT_LATTICE_COLOR;
        onVisualColorsChanged();
    }

    private void setVisualColor(int target, int color) {
        color &= 0xFFFFFF;
        switch (target) {
            case 0 -> fieldColor = color;
            case 1 -> coreColor = color;
            case 2 -> primaryRingColor = color;
            case 3 -> secondaryRingColor = color;
            case 4 -> latticeColor = color;
            default -> {
                return;
            }
        }
        onVisualColorsChanged();
    }

    private void onVisualColorsChanged() {
        saveChanges();
        markForUpdate();
    }

    private boolean isRecentPipelineActivity() {
        return level != null && pipelineActivityTick != Long.MIN_VALUE
                && level.getGameTime() - pipelineActivityTick <= 1;
    }

    public float sampleClientVisualAngle(float partialTick) {
        if (level == null) {
            return clientVisualAngle;
        }
        double sample = level.getGameTime() + partialTick;
        if (Double.isNaN(clientVisualSample)) {
            clientVisualSample = sample;
        } else {
            double elapsed = sample - clientVisualSample;
            if (elapsed >= 0.0 && elapsed <= 5.0) {
                float speed = switch (clientVisualMode) {
                    case 1 -> 2.6F;
                    case 2 -> 4.6F;
                    case 3 -> 7.2F;
                    case 4 -> 4.5F;
                    default -> 0.8F;
                };
                clientVisualAngle += (float) elapsed * speed;
                if (clientVisualAngle >= 3600.0F) {
                    clientVisualAngle %= 360.0F;
                }
            }
            clientVisualSample = sample;
        }
        return clientVisualAngle;
    }

    @Override
    public boolean triggerEvent(int id, int type) {
        if (id == CROWN_ACTIVITY_EVENT) {
            if (level != null && level.isClientSide()) {
                crownAnimation.receive((type & 1) != 0, (type & 2) != 0, level.getGameTime());
            }
            return true;
        }
        if (id == VISUAL_ACTIVITY_EVENT) {
            clientVisualMode = Math.max(0, Math.min(4, type));
            return true;
        }
        return super.triggerEvent(id, type);
    }

    public int getClientVisualMode() {
        return clientVisualMode;
    }

    public SequenceCrownAnimation sampleCrownAnimation(float partialTick) {
        if (level != null) crownAnimation.sample(level.getGameTime() + (double) partialTick);
        return crownAnimation;
    }

    @Override
    public boolean isVisibleInTerminal() {
        return formed && super.isVisibleInTerminal();
    }

    public void refreshStructure() {
        if (level == null || level.isClientSide()) {
            return;
        }
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        var newLayout = MolecularCenterStructure.detectLayout(level, worldPosition, facing);
        boolean newFormed = newLayout.isFormed();
        if (!newFormed) discardPatternMirror();
        boolean knownLayoutChanged = newFormed && lastKnownStructureLayout != newLayout;
        if (newFormed) {
            lastKnownStructureLayout = newLayout;
        }
        boolean anchorChanged = false;
        if (newFormed) {
            var newAnchor = controllerAnchorFor(newLayout);
            anchorChanged = controllerAnchor != newAnchor;
            controllerAnchor = newAnchor;
        }
        boolean layoutChanged = structureLayout != newLayout;
        if (layoutChanged && formed) {
            syncShellConnections(false);
        }
        structureLayout = newLayout;
        boolean stateChanged = anchorChanged || knownLayoutChanged;
        if (newFormed != formed) {
            formed = newFormed;
            level.setBlock(worldPosition, getBlockState().setValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, formed), 3);
            onGridConnectableSidesChanged();
            syncShellConnections(newFormed);
            getLogic().updatePatterns();
            stateChanged = true;
        }
        if (newFormed && (!patternStorageReady || patternShardsChanged())) loadPatternShards();
        if (stateChanged) {
            saveChanges();
        }
        if (layoutChanged || anchorChanged) {
            if (newFormed) {
                syncShellConnections(true);
            }
            markForUpdate();
        }
        MultiblockChunkLoading.maintain(this);
    }

    public Set<ChunkPos> getChunkLoadingChunks() {
        var result = new HashSet<ChunkPos>();
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        if (formed) result.addAll(MolecularCenterStructure.chunkFootprint(worldPosition, facing, structureLayout, structureLayout));
        if (dismantling) {
            var origin = getConstructionOriginLayout();
            result.addAll(MolecularCenterStructure.chunkFootprint(worldPosition, facing, origin, origin));
            if (dismantleIncludesUpgrade) {
                result.addAll(MolecularCenterStructure.chunkFootprint(worldPosition, facing,
                        MolecularCenterStructure.StructureLayout.CURRENT, origin));
            }
            if (dismantlePlan != null) result.addAll(dismantlePlan.remainingChunks());
        }
        return result;
    }

    public void serverTick() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        if (level == null || level.isClientSide()) {
            return;
        }
        if (dismantling) MultiblockChunkLoading.maintain(this);
        long gameTime = level.getGameTime();
        processWorkQueue();
        if (isRemoved()) {
            return;
        }
        processReusableBatch(gameTime);
        flushBufferedOutputs(gameTime);
        finishPrimaryOutput(gameTime);
        autoCrafter.tick(gameTime);
        syncVisualActivity(gameTime, false);
        if (structureCheckTick != gameTime && MachineScanSchedule.due(worldPosition, gameTime, 20)) {
            structureCheckTick = gameTime;
            refreshStructure();
            updateQuantumLink();
        }
    }

    private void syncVisualActivity(long gameTime, boolean force) {
        boolean working = isRecentPipelineActivity();
        boolean completed = visualSuccessTick != Long.MIN_VALUE && gameTime - visualSuccessTick <= 1
                && (visualPulseTick == Long.MIN_VALUE || gameTime - visualPulseTick >= 40);
        int work = working ? 1 : 0;
        if (force || work != crownWorkingAnnounced || completed || working && gameTime % 20 == 0) {
            crownWorkingAnnounced = work;
            if (completed) visualPulseTick = gameTime;
            level.blockEvent(worldPosition, getBlockState().getBlock(),
                    CROWN_ACTIVITY_EVENT, work | (completed ? 2 : 0));
        }
        int mode = working ? 4 : 0;
        if (force || mode != visualModeAnnounced || mode != 0 && gameTime % 20 == 0) {
            visualModeAnnounced = mode;
            level.blockEvent(worldPosition, getBlockState().getBlock(),
                    VISUAL_ACTIVITY_EVENT, mode);
        }
    }

    public boolean isDismantling() {
        return dismantling;
    }

    public MolecularCenterStructure.StructureLayout getStructureLayout() {
        return structureLayout;
    }

    public MolecularCenterStructure.StructureLayout getControllerAnchorLayout() {
        return controllerAnchor == ControllerAnchor.LOWERED ? MolecularCenterStructure.StructureLayout.CURRENT
                : MolecularCenterStructure.StructureLayout.LEGACY_1_3_9;
    }

    private static ControllerAnchor controllerAnchorFor(MolecularCenterStructure.StructureLayout layout) {
        return layout == MolecularCenterStructure.StructureLayout.LEGACY_1_3_9 ? ControllerAnchor.RIM : ControllerAnchor.LOWERED;
    }

    private enum ControllerAnchor {
        RIM,
        LOWERED
    }

    public MolecularCenterStructure.StructureLayout getConstructionOriginLayout() {
        if (dismantling) {
            return dismantleLayout;
        }
        return structureLayout.isFormed() ? structureLayout : getControllerAnchorLayout();
    }

    /** Reinterpret an unused pre-migration controller in place; never move world blocks. */
    public boolean normalizeIsolatedControllerAnchor() {
        if (level == null || level.isClientSide() || controllerAnchor == ControllerAnchor.LOWERED || formed
                || dismantling) {
            return false;
        }
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        if (MolecularCenterStructure.detectLayout(level, worldPosition, facing).isFormed()
                || !MolecularCenterStructure.isHistoricalAreaEmpty(level, worldPosition, facing,
                        getControllerAnchorLayout())) {
            return false;
        }
        controllerAnchor = ControllerAnchor.LOWERED;
        structureLayout = MolecularCenterStructure.StructureLayout.INCOMPLETE;
        lastKnownStructureLayout = MolecularCenterStructure.StructureLayout.INCOMPLETE;
        saveChanges();
        markForUpdate();
        return true;
    }

    /** New recovery requests seal the controller and actual members together, including the crystal library. */
    public void startDismantle(ServerPlayer player) {
        com.atir.molecularmanipulator.building.BuildingTransfer.seal(player, this);
    }

    private void processWorkQueue() {
        if (level == null || level.isClientSide() || !dismantling || workOwner == null) {
            return;
        }
        var player = level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(workOwner);
        if (player == null || !player.mayBuild()) {
            return;
        }
        processDismantleQueue(player);
    }

    private void savePatternShards(HolderLookup.Provider registries) {
        if (level == null || level.isClientSide() || !patternStorageReady || restoringPatternInventory
                || !usesPatternShards() || !allPatternCrystalsPresent() || patternShardsChanged()) return;
        writePatternShards(patternShards(registries), false);
    }

    private void loadPatternShards() {
        if (level == null || level.isClientSide() || !usesPatternShards() || !allPatternCrystalsPresent()) return;
        patternStorageReady = false;
        var inventory = getLogic().getFullPatternInventory();
        var local = MolecularCenterPatternShards.inventoryList(inventory, level.registryAccess());
        var shards = readPatternShards();
        var merged = patternsInCrystals || local.isEmpty() ? MolecularCenterPatternShards.merge(shards)
                : MolecularCenterPatternShards.combine(local, MolecularCenterPatternShards.merge(shards));
        // Keep both original stores intact when a prefilled controller and recovered
        // crystals together exceed capacity. Never overwrite either copy.
        if (merged == null) return;
        restoringPatternInventory = true;
        try {
            MolecularCenterPatternShards.applyList(inventory, merged, level.registryAccess());
            getLogic().invalidateUploadIndex();
            writePatternShards(MolecularCenterPatternShards.split(merged), false);
            patternsInCrystals = true;
            patternStorageReady = true;
        } finally {
            restoringPatternInventory = false;
        }
        getLogic().updatePatterns();
    }

    private boolean allPatternCrystalsPresent() {
        for (var pos : patternCrystalPositions()) {
            if (crystalAt(pos) == null) return false;
        }
        return true;
    }

    /**
     * One live pass over the 14 crystals: every crystal must exist, must still
     * be the exact block entity mirrored by the controller, and must not have
     * changed since the mirror consumed its revision. World lookups are never
     * deferred to a later tick.
     */
    private boolean patternCrystalsUnchanged() {
        if (!usesPatternShards()) return false;
        var positions = patternCrystalPositions();
        for (int shard = 0; shard < positions.length; shard++) {
            var crystal = crystalAt(positions[shard]);
            if (crystal == null
                    || crystal != patternCrystals[shard]
                    || crystal.patternRevision() != patternCrystalRevisions[shard]) {
                return false;
            }
        }
        return true;
    }

    /** Cache only the immutable world positions; crystals are always queried live. */
    private BlockPos[] patternCrystalPositions() {
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        var layout = structureLayout;
        if (patternCrystalPositions.length == MolecularCenterPatternShards.CRYSTAL_COUNT
                && patternCrystalPositionsFacing == facing
                && patternCrystalPositionsLayout == layout) {
            return patternCrystalPositions;
        }
        var parts = MolecularCenterPatternShards.crystals();
        var positions = new BlockPos[parts.size()];
        for (int shard = 0; shard < parts.size(); shard++) {
            positions[shard] = MolecularCenterStructure.worldPos(
                    worldPosition, facing, parts.get(shard), layout);
        }
        patternCrystalPositions = positions;
        patternCrystalPositionsFacing = facing;
        patternCrystalPositionsLayout = layout;
        return positions;
    }

    private void discardPatternMirror() {
        if (!patternsInCrystals || !patternStorageReady) return;
        patternStorageReady = false;
        restoringPatternInventory = true;
        try {
            MolecularCenterPatternShards.applyList(getLogic().getFullPatternInventory(), new ListTag(), level.registryAccess());
        } finally {
            restoringPatternInventory = false;
        }
    }

    private boolean patternShardsChanged() {
        if (!usesPatternShards()) return false;
        var positions = patternCrystalPositions();
        for (int i = 0; i < positions.length; i++) {
            var crystal = crystalAt(positions[i]);
            if (crystal != patternCrystals[i] || crystal != null && crystal.patternRevision() != patternCrystalRevisions[i]) return true;
        }
        return false;
    }

    private boolean usesPatternShards() {
        return formed && structureLayout == MolecularCenterStructure.StructureLayout.CURRENT;
    }

    private List<ListTag> patternShards(HolderLookup.Provider registries) {
        return MolecularCenterPatternShards.split(
                MolecularCenterPatternShards.inventoryList(getLogic().getFullPatternInventory(), registries));
    }

    private static List<ListTag> emptyPatternShards() {
        var shards = new ArrayList<ListTag>(MolecularCenterPatternShards.CRYSTAL_COUNT);
        for (int shard = 0; shard < MolecularCenterPatternShards.CRYSTAL_COUNT; shard++) shards.add(new ListTag());
        return shards;
    }

    private List<ListTag> readPatternShards() {
        var shards = emptyPatternShards();
        var crystals = MolecularCenterPatternShards.crystals();
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        for (int shard = 0; shard < crystals.size(); shard++) {
            var crystal = crystalAt(crystals.get(shard), facing);
            if (crystal != null) shards.set(shard, crystal.patterns().copy());
        }
        return shards;
    }

    private void writePatternShards(List<ListTag> shards, boolean clearControllerCopy) {
        var crystals = MolecularCenterPatternShards.crystals();
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        for (int shard = 0; shard < crystals.size() && shard < shards.size(); shard++) {
            var crystal = crystalAt(crystals.get(shard), facing);
            if (crystal != null) {
                crystal.setPatterns(shards.get(shard));
                patternCrystals[shard] = crystal;
                patternCrystalRevisions[shard] = crystal.patternRevision();
            }
        }
        if (clearControllerCopy) {
            MolecularCenterPatternShards.applyList(getLogic().getFullPatternInventory(), new ListTag(),
                    level.registryAccess());
        }
    }

    private MolecularCenterCrystalBlockEntity crystalAt(MolecularCenterStructure.Part part, Direction facing) {
        return crystalAt(MolecularCenterStructure.worldPos(worldPosition, facing, part, structureLayout));
    }

    private MolecularCenterCrystalBlockEntity crystalAt(BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        var blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof MolecularCenterCrystalBlockEntity crystal ? crystal : null;
    }

    private void syncShellConnections(boolean connected) {
        if (level == null) {
            return;
        }
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        for (var part : MolecularCenterStructure.parts(structureLayout)) {
            if (part.partType() != MolecularCenterStructure.PartType.CASING
                    || MolecularCenterStructure.isController(part, structureLayout)) {
                continue;
            }
            var partPos = MolecularCenterStructure.worldPos(worldPosition, facing, part, structureLayout);
            if (!level.hasChunkAt(partPos)) {
                continue;
            }
            var shell = level.getBlockEntity(partPos);
            if (shell instanceof MolecularCenterShellBlockEntity shellBlockEntity) {
                shellBlockEntity.setControllerPos(connected ? worldPosition : null);
            }
        }
    }

    private void processDismantleQueue(ServerPlayer player) {
        if (dismantlePlan == null) {
            var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
            dismantlePlan = MolecularCenterStructure.createDismantlePlan(level, worldPosition, facing,
                    dismantleLayout, dismantleIncludesUpgrade);
            if (dismantlePlan == null) {
                return;
            }
            workCursor = 0;
            workTotal = dismantlePlan.total();
        }
        if (!dismantlePlan.remainingChunksLoaded(level)) {
            return;
        }
        int budget = ModConfig.BUILD_BLOCKS_PER_TICK.get();
        while (budget > 0 && !dismantlePlan.isComplete()) {
            var entry = dismantlePlan.current();
            var state = level.getBlockState(entry.pos());
            var blockEntity = level.getBlockEntity(entry.pos());
            if (!entry.matches(state) || entry.pos().equals(worldPosition)
                    || blockEntity != null && !(blockEntity instanceof MolecularCenterShellBlockEntity)
                    && !(blockEntity instanceof MolecularCenterCrystalBlockEntity)) {
                dismantlePlan.advance();
                continue;
            }
            var item = blockEntity instanceof MolecularCenterCrystalBlockEntity crystal
                    ? crystal.createDrop() : new ItemStack(entry.block());
            if (!player.mayUseItemAt(entry.pos(), Direction.UP, ItemStack.EMPTY)
                    || item.isEmpty() || !canStoreDismantled(player, item)) {
                break;
            }
            if (!level.destroyBlock(entry.pos(), false, player)) {
                break;
            }
            storeDismantled(player, item);
            dismantlePlan.advance();
            budget--;
        }
        workCursor = dismantlePlan.completed();
        workTotal = dismantlePlan.total();
        if (dismantlePlan.isComplete()) {
            dismantling = false;
            refreshStructure();
        }
        setChanged();
    }

    private boolean canStoreDismantled(ServerPlayer player, ItemStack stack) {
        var grid = getMainNode().getGrid();
        var key = AEItemKey.of(stack);
        if (grid != null && key != null
                && grid.getStorageService().getInventory().insert(
                        key, stack.getCount(), Actionable.SIMULATE, actionSource) >= stack.getCount()) {
            return true;
        }
        for (var slot : player.getInventory().getNonEquipmentItems()) {
            if (slot.isEmpty() || ItemStack.isSameItemSameComponents(slot, stack)
                    && slot.getCount() < slot.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void storeDismantled(ServerPlayer player, ItemStack stack) {
        long remaining = stack.getCount();
        var grid = getMainNode().getGrid();
        var key = AEItemKey.of(stack);
        if (grid != null && key != null) {
            remaining -= grid.getStorageService().getInventory().insert(
                    key, remaining, Actionable.MODULATE, actionSource);
        }
        if (remaining <= 0) {
            return;
        }
        var remainder = stack.copyWithCount((int) remaining);
        if (!player.getInventory().add(remainder)) {
            player.drop(remainder, false);
        }
    }

    boolean acceptPattern(IPatternDetails patternDetails, KeyCounter[] inputs) {
        if (!canAcceptPattern() || !(patternDetails instanceof IMolecularAssemblerSupportedPattern pattern)) {
            return false;
        }
        assembling = true;
        try {
            var batchContext = MolecularBatchDispatchContext.current(
                    patternDetails, inputs);
            if (batchContext != null
                    && batchContext.reusablePlan() != null) {
                return acceptReusablePattern(
                        patternDetails, pattern, inputs, batchContext);
            }
            long batchLimit = getDispatchBatchLimit(patternDetails);
            if (batchLimit <= 0) {
                return false;
            }
            if (!craftingBatcher.prepareDispatch(this, patternDetails, inputs, batchLimit, batchContext)) {
                return false;
            }
            var primaryOutputs = craftingBatcher.getPrimaryOutputAmounts();
            var remainderOutputs = craftingBatcher.getRemainderOutputAmounts();
            if (!canQueueOutputs(primaryOutputs, remainderOutputs)) return false;
            long produced = reservePrimaryOutput(primaryOutputs, craftingBatcher.getCraftCount());
            if (produced == 0) return false;
            addOutputs(pendingPrimaryOutputs, primaryOutputs);
            addOutputs(pendingByproducts, remainderOutputs);
            // The output buffers now own the complete batch. No post-commit
            // hook may escape and make AE2 schedule the same work again.
            try {
                craftingBatcher.consumeInputs(inputs);
            } catch (RuntimeException exception) {
                logPostCommitFailure("input holder clear", exception);
            }
            try {
                fireCraftingEventOncePerTick(level, patternDetails, pattern);
            } catch (RuntimeException exception) {
                logPostCommitFailure("crafting event", exception);
            }
            recordPipelineActivity(level.getGameTime(), produced);
            scheduleOutputFlush(level.getGameTime());
            try {
                markOutputBufferChanged(level.getGameTime());
            } catch (RuntimeException exception) {
                logPostCommitFailure("dirty-state update", exception);
            }
            return true;
        } finally {
            assembling = false;
        }
    }

    private boolean acceptReusablePattern(IPatternDetails patternDetails,
            IMolecularAssemblerSupportedPattern pattern, KeyCounter[] inputs,
            MolecularBatchDispatchContext.Context context) {
        if (level == null || activeReusableBatch != null
                || context.craftCount() > getDispatchBatchLimit(patternDetails)) {
            return false;
        }

        var job = craftingBatcher.prepareReusable(this, patternDetails, inputs,
                context.craftingId(), context.reusablePlan());
        if (job == null
                || !canQueueOutputs(job.projectedPrimaryOutputs(),
                        job.projectedFinalRemainders())
                || !canQueueRefunds(job.cancellationRefunds())) {
            return false;
        }

        // Commit point: once the holders are cleared, this persisted job owns
        // every extracted input until completion or cancellation refund.
        activeReusableBatch = job;
        try {
            craftingBatcher.consumeInputs(inputs);
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable input holder clear", exception);
        }
        try {
            saveChanges();
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable dirty-state update", exception);
        }
        try {
            fireCraftingEventOncePerTick(level, patternDetails, pattern);
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable crafting event", exception);
        }
        return true;
    }

    private void logPostCommitFailure(String stage,
            RuntimeException exception) {
        com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn(
                "Molecular sequence array {} failed after batch ownership committed at {}",
                stage, getBlockPos(), exception);
    }

    private void fireCraftingEventOncePerTick(Level level, IPatternDetails details,
            IMolecularAssemblerSupportedPattern pattern) {
        long gameTime = level.getGameTime();
        if (craftingEventTick != gameTime) {
            craftingEventTick = gameTime;
            craftingEventsThisTick.clear();
        }
        if (craftingEventsThisTick.add(details)) {
            CraftingEvent.fireAutoCraftingEvent(level, pattern, craftingBatcher.getCraftedOutput().copy(),
                    craftingBatcher.getCraftingGrid());
        }
    }

    private void recordPipelineActivity(long gameTime, long craftCount) {
        if (craftCount > 0) visualSuccessTick = gameTime;
        if (pipelineActivityTick != gameTime) {
            pipelineActivityTick = gameTime;
            pipelineCrafts = 0;
        }
        try {
            pipelineCrafts = Math.addExact(pipelineCrafts, craftCount);
        } catch (ArithmeticException exception) {
            pipelineCrafts = Long.MAX_VALUE;
        }
    }

    private static void addOutputs(Object2LongOpenHashMap<AEKey> destination,
            Object2LongOpenHashMap<AEKey> outputs) {
        for (var entry : outputs.object2LongEntrySet()) {
            destination.put(entry.getKey(),
                    Math.addExact(destination.getLong(entry.getKey()), entry.getLongValue()));
        }
    }

    private boolean canQueueOutputs(Object2LongOpenHashMap<AEKey> primaryOutputs,
            Object2LongOpenHashMap<AEKey> remainderOutputs) {
        var totals = new Object2LongOpenHashMap<AEKey>();
        try {
            mergeChecked(totals, pendingPrimaryOutputs);
            mergeChecked(totals, pendingByproducts);
            mergeChecked(totals, primaryOutputs);
            mergeChecked(totals, remainderOutputs);
            return totals.size() <= MAX_BUFFERED_TYPES;
        } catch (ArithmeticException exception) {
            return false;
        }
    }

    boolean canQueueRefunds(KeyCounter refunds) {
        return MolecularCraftingBatcher.outputCapacity(1, MAX_BUFFERED_TYPES, refunds, reusableBatchRefunds, null) > 0;
    }

    private boolean canQueueRefunds(Object2LongOpenHashMap<AEKey> refunds) {
        var totals = new Object2LongOpenHashMap<AEKey>();
        try {
            mergeChecked(totals, reusableBatchRefunds);
            mergeChecked(totals, refunds);
            return totals.size() <= MAX_BUFFERED_TYPES;
        } catch (ArithmeticException exception) {
            return false;
        }
    }

    private void finishPrimaryOutput(long gameTime) {
        if (unfinishedPrimary == null || !isOperational() || assembling) return;
        var key = unfinishedPrimary.what();
        long remaining = unfinishedPrimary.amount();
        long produced = Math.min(remaining, getRemainingAssemblerBudget());
        if (produced <= 0 || produced > Long.MAX_VALUE - pendingPrimaryOutputs.getLong(key)
                - pendingByproducts.getLong(key) || !consumeAssemblerBudget(produced)) return;
        pendingPrimaryOutputs.addTo(key, produced);
        unfinishedPrimary = produced == remaining ? null : new GenericStack(key, remaining - produced);
        recordPipelineActivity(gameTime, produced);
        scheduleOutputFlush(gameTime);
        markOutputBufferChanged(gameTime);
    }

    private void processReusableBatch(long gameTime) {
        var job = activeReusableBatch;
        if (level == null || job == null || assembling) {
            return;
        }

        if (MolecularBatchCancellationData.isCanceled(level, job.craftingId())) {
            var refunds = job.cancellationRefunds();
            if (!canQueueRefunds(refunds)) {
                return;
            }
            addOutputs(reusableBatchRefunds, refunds);
            activeReusableBatch = null;
            markOutputBufferChanged(gameTime);
            return;
        }

        if (!isOperational()) {
            return;
        }

        long step = job.nextStep(craftsForItemBudget(sumAmounts(job.primaryOutputsFor(1))));
        if (step <= 0) {
            return;
        }
        var primary = job.primaryOutputsFor(step);
        boolean completes = step == job.totalCrafts() - job.completedCrafts();
        var remainders = completes
                ? job.projectedFinalRemainders()
                : new Object2LongOpenHashMap<AEKey>();
        if (!canQueueOutputs(primary, remainders)) return;
        long produced = reservePrimaryOutput(primary, step);
        if (produced == 0) return;

        job.advance(step);
        addOutputs(pendingPrimaryOutputs, primary);
        if (job.isComplete()) {
            addOutputs(pendingByproducts, job.completedRemainders());
            activeReusableBatch = null;
        }
        recordPipelineActivity(gameTime, produced);
        scheduleOutputFlush(gameTime);
        markOutputBufferChanged(gameTime);
    }

    private void scheduleOutputFlush(long gameTime) {
        outputReadyTick = MolecularOutputScheduling.scheduleNextTick(
                outputReadyTick, gameTime);
    }

    void flushOutputsAfterCpuAccounting() {
        if (level != null && !level.isClientSide()) {
            flushBufferedOutputs(level.getGameTime(), true);
        }
    }

    private static void mergeChecked(Object2LongOpenHashMap<AEKey> totals,
            Object2LongOpenHashMap<AEKey> source) {
        for (var entry : source.object2LongEntrySet()) {
            totals.put(entry.getKey(), Math.addExact(totals.getLong(entry.getKey()), entry.getLongValue()));
        }
    }

    private void markOutputBufferChanged(long gameTime) {
        bufferedOutputRetry.reset();
        if (bufferDirtyTick != gameTime) {
            bufferDirtyTick = gameTime;
            saveChanges();
        }
    }

    private void flushBufferedOutputs(long gameTime) {
        flushBufferedOutputs(gameTime, false);
    }

    private void flushBufferedOutputs(long gameTime,
            boolean cpuAccountingComplete) {
        if (assembling) {
            return;
        }
        if (!hasBufferedOutputs()) {
            pipelineBlocked = false;
            bufferedOutputRetry.reset();
            return;
        }
        if (!cpuAccountingComplete && !bufferedOutputRetry.ready(gameTime)) return;

        var grid = getMainNode().getGrid();
        if (grid == null) {
            pipelineBlocked = hasBufferedOutputs();
            return;
        }

        assembling = true;
        try {
            var storage = grid.getStorageService().getInventory();
            var craftingService = grid.getCraftingService();
            boolean changed = false;
            boolean blocked = false;
            long transferred = 0;
            var transferBudget = AEKeyTransferScheduler.defaultBudget();

            var refundResult = flushMapToNetwork(reusableBatchRefunds, storage,
                    reusableBatchRefundTransferScheduler, transferBudget);
            changed |= refundResult.changed();
            blocked |= refundResult.blocked();
            transferred = saturatedAdd(transferred, refundResult.transferred());

            if (cpuAccountingComplete || gameTime >= outputReadyTick) {
                var primaryResult = flushPending(pendingPrimaryOutputs,
                        storage, craftingService, pendingPrimaryTransferScheduler, transferBudget);
                changed |= primaryResult.changed();
                blocked |= primaryResult.blocked();
                transferred = saturatedAdd(transferred, primaryResult.transferred());

                var byproductResult = flushPending(pendingByproducts,
                        storage, craftingService, pendingByproductTransferScheduler, transferBudget);
                changed |= byproductResult.changed();
                blocked |= byproductResult.blocked();
                transferred = saturatedAdd(transferred, byproductResult.transferred());
            }

            pipelineBlocked = blocked;
            if (blocked && transferred == 0) {
                bufferedOutputRetry.blocked(gameTime);
            } else {
                bufferedOutputRetry.reset();
            }
            if (transferred > 0) {
                lastPipelineTransfer = transferred;
            }
            outputReadyTick = pendingPrimaryOutputs.isEmpty() && pendingByproducts.isEmpty()
                    ? Long.MIN_VALUE
                    : gameTime + 1;
            if (changed) {
                saveChanges();
            }
        } finally {
            assembling = false;
        }
    }

    private FlushResult flushPending(Object2LongOpenHashMap<AEKey> pending,
            MEStorage storage,
            appeng.api.networking.crafting.ICraftingService craftingService,
            AEKeyTransferScheduler scheduler, AEKeyTransferScheduler.TransferBudget transferBudget) {
        if (pending.isEmpty()) {
            return FlushResult.EMPTY;
        }

        var result = scheduler.flush(pending, transferBudget, (key, amount) -> {
            long remaining = amount;
            long requested = Math.min(remaining, craftingService.getRequestedAmount(key));
            if (requested > 0) {
                long delivered = storage.insert(key, requested, Actionable.MODULATE, actionSource);
                remaining -= delivered;
            }

            if (remaining > 0) {
                long inserted = storage.insert(key, remaining, Actionable.MODULATE, actionSource);
                remaining -= inserted;
            }
            return amount - remaining;
        });
        return new FlushResult(result.changed(), result.blocked(), result.transferred());
    }

    private FlushResult flushMapToNetwork(Object2LongOpenHashMap<AEKey> source, MEStorage storage,
            AEKeyTransferScheduler scheduler, AEKeyTransferScheduler.TransferBudget transferBudget) {
        var result = scheduler.flush(source, transferBudget,
                (key, amount) -> storage.insert(key, amount, Actionable.MODULATE, actionSource));
        return new FlushResult(result.changed(), result.blocked(), result.transferred());
    }

    private boolean hasBufferedOutputs() {
        return !reusableBatchRefunds.isEmpty()
                || !pendingPrimaryOutputs.isEmpty()
                || !pendingByproducts.isEmpty();
    }

    private static long saturatedSum(Object2LongOpenHashMap<AEKey> first,
            Object2LongOpenHashMap<AEKey> second) {
        return saturatedAdd(sumAmounts(first), sumAmounts(second));
    }

    private static long sumAmounts(Object2LongOpenHashMap<AEKey> stacks) {
        long total = 0;
        for (var entry : stacks.object2LongEntrySet()) {
            total = saturatedAdd(total, entry.getLongValue());
        }
        return total;
    }

    private static long saturatedAdd(long first, long second) {
        try {
            return Math.addExact(first, second);
        } catch (ArithmeticException exception) {
            return Long.MAX_VALUE;
        }
    }

    public boolean schedulePatternRebuild(Runnable rebuild) {
        if (level != null && !level.isClientSide() && level.getServer() != null) {
            // Server.execute may execute inline on its own thread. Queue through AE2
            // so one bulk import rebuilds the pattern list once, not once per slot.
            appeng.hooks.ticking.TickHandler.instance().addCallable(level, rebuild);
            return true;
        }
        return false;
    }

    public void openMenu(Player player, appeng.menu.locator.MenuHostLocator locator) {
        if (BuildingMenu.isAlreadyOpen(player, MolecularCenterMenu.TYPE, this, locator)) return;
        appeng.menu.MenuOpener.open(MolecularCenterMenu.TYPE, player, locator);
    }

    public void returnToMainMenu(Player player, appeng.menu.ISubMenu subMenu) {
        appeng.menu.MenuOpener.returnTo(MolecularCenterMenu.TYPE, player, subMenu.getLocator());
    }

    public static <T extends MolecularCenterBlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, be) -> be.serverTick();
    }

    public enum QuantumLinkState {
        EMPTY,
        STRUCTURE_INCOMPLETE,
        SEARCHING,
        REMOTE_MISSING,
        REMOTE_OFFLINE,
        WIRED_CONFLICT,
        CONNECTED,
        CONNECTION_ERROR,
        ACCESS_DENIED
    }

    private record FlushResult(boolean changed, boolean blocked, long transferred) {
        private static final FlushResult EMPTY = new FlushResult(false, false, 0);
    }

}
