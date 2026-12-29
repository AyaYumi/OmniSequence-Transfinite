package com.atir.molecularmanipulator.blockentity;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.core.UUIDUtil;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.util.SettingsFrom;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.crafting.IPatternDetails;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.orientation.BlockOrientation;
import appeng.blockentity.grid.AENetworkedInvBlockEntity;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.me.helpers.MachineSource;
import appeng.util.inv.AppEngInternalInventory;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipe;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipeInput;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import com.atir.molecularmanipulator.research.MatterResearchProgress;
import com.atir.molecularmanipulator.research.ResearchMaterialOrderService;
import com.atir.molecularmanipulator.research.ResearchVisualState;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessHost;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessLink;
import com.atir.molecularmanipulator.integration.FtbTeamOwnership;
import com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity.QuantumLinkState;
import com.atir.molecularmanipulator.world.MultiblockChunkLoading;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MatterFabricationBlockEntity extends AENetworkedInvBlockEntity
        implements MachineEffectHost, SequenceWirelessHost {
    private final MachineEffectSettings machineEffects = new MachineEffectSettings();

    @Override
    public MachineEffectSettings getMachineEffects() {
        return machineEffects;
    }

    public static final int INPUT_SLOTS = 4;
    public static final int OUTPUT_SLOTS = 2;
    public static final double IDLE_POWER = 16.0;
    private static final String QUANTUM_INVENTORY_TAG = "fabrication_quantum_inventory";
    private static final int STRUCTURE_CHECK_INTERVAL = 20;
    private static final String PROGRESS_TAG = "fabrication_progress";
    private static final String ACTIVE_RECIPE_TAG = "fabrication_recipe";
    private static final String PATTERN_RECIPE_TAG = "fabrication_pattern_recipe";
    private static final String DISMANTLING_TAG = "fabrication_dismantling";
    private static final String BUILD_CURSOR_TAG = "fabrication_build_cursor";
    private static final String BUILD_OWNER_TAG = "fabrication_build_owner";
    private static final String TEAM_TAG = "fabrication_bound_team";
    private static final String TEAM_BOUND_TAG = "fabrication_team_bound";
    private static final String PENDING_SERVICE_BLOCKS_TAG = "fabrication_pending_service_blocks";
    private static final String DISMANTLE_PLAN_TAG = "fabrication_dismantle_plan";
    private static final String DISMANTLE_RECOVERY_TAG = "fabrication_dismantle_recovery";
    private static final String KNOWN_LAYOUT_TAG = "fabrication_known_layout";
    private static final String BLUEPRINT_VERSION_TAG = "fabrication_blueprint_version";
    private static final int BUILD_BLOCKS_PER_TICK = 64;

    private final AppEngInternalInventory inventory = new AppEngInternalInventory(this,
            INPUT_SLOTS + OUTPUT_SLOTS);
    private final MachineSource actionSource = new MachineSource(this);
    private static final String RESEARCH_TAG = "fabrication_research";
    private static final String RESEARCH_ORDERS_TAG = "fabrication_research_orders";
    private final MatterResearchProgress research = new MatterResearchProgress();
    private final ResearchMaterialOrderService researchOrders = new ResearchMaterialOrderService(this);
    private static final String BATCH_TAG = "fabrication_owned_batch";
    private final MatterFabricationBatch batch = new MatterFabricationBatch();
    private long manualCrafts = 1;
    private final SequenceWirelessLink wirelessLink = new SequenceWirelessLink(this, () -> IDLE_POWER);
    private long nextQuantumCheck;
    private QuantumLinkState quantumLinkState = QuantumLinkState.EMPTY;
    private MatterFabricationStructure.Inspection inspection =
            new MatterFabricationStructure.Inspection(MatterFabricationStructure.parts().size(), 0,
                    MatterFabricationStructure.parts().size(), 0);
    private boolean structureFormed;
    private boolean clientStructureFormed;
    private boolean clientRunning;
    private int clientRecipeProgress;
    private int clientRecipeDuration;
    private double clientProgressSample;
    private long completionTick = Long.MIN_VALUE;
    private long clientCompletionTick = Long.MIN_VALUE;
    private boolean clientVisualInitialized;
    private double clientPulseStarted = Double.NaN;
    private ResearchVisualState researchVisualState = ResearchVisualState.EMPTY;
    private ResearchVisualState clientResearchVisualState = ResearchVisualState.EMPTY;
    private double clientResearchPulseStarted = Double.NaN;
    private double clientResearchSample;
    private int progress;
    private Identifier activeRecipeId;
    private boolean manualAdmitted;
    private Identifier patternRecipeId;
    private BlockPos processingAssembly;
    private int nextAssembly;
    private long serviceCacheTick = Long.MIN_VALUE;
    private long serviceValidationTick = Long.MIN_VALUE;
    private Direction serviceCacheFacing;
    private final Map<net.minecraft.world.level.block.Block, MatterFabricationPortBlockEntity> servicePorts = new HashMap<>();
    private final List<MatterFabricationPatternAssemblyBlockEntity> serviceAssemblies = new ArrayList<>();
    private com.atir.molecularmanipulator.crafting.MatterRecipeIndex selectionIndex;
    private MatterFabricationPortBlockEntity selectionItems, selectionFluids;
    private long selectionItemRevision, selectionFluidRevision;
    private Identifier selectionPattern;
    // Structural matches only. Authorization is live and is never a cached result.
    private List<RecipeSelection> cachedSelections = List.of();
    private boolean selectionCached;
    private long catalystCacheTick = Long.MIN_VALUE;
    private long catalystRevision;
    private Map<AEItemKey, Long> sharedCatalysts = Map.of();
    private ProcessingState processingState = ProcessingState.STRUCTURE_INCOMPLETE;
    private int currentProcessingTime;
    private double currentAePerTick;
    private long nextStructureCheck;
    private Direction inspectionFacing;
    private List<BlockPos> inspectionPositions = List.of();
    private boolean dismantling;
    private int buildCursor;
    private UUID buildOwner;
    private UUID boundTeam;
    private boolean teamBindingInitialized;
    private MatterFabricationStructure.StructureLayout structureLayout =
            MatterFabricationStructure.StructureLayout.NONE;
    private final List<ItemStack> pendingMigrationServiceBlocks = new ArrayList<>();
    private DismantlePlan dismantlePlan;
    private ItemStack pendingDismantleRecovery = ItemStack.EMPTY;
    private MatterFabricationStructure.StructureLayout lastKnownLayout =
            MatterFabricationStructure.StructureLayout.NONE;

    public MatterFabricationBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MATTER_FABRICATION_CONTROLLER_BE.get(), pos, state);
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(IDLE_POWER)
                .addService(appeng.api.networking.crafting.ICraftingRequester.class, researchOrders);
    }

    /** Placement snapshots the current team, including when a portable controller is placed again. */
    public void bindToPlayerTeam(ServerPlayer player) {
        boundTeam = FtbTeamOwnership.forPlayer(player);
        teamBindingInitialized = true;
        saveChanges();
    }

    public UUID getBoundTeam() {
        migrateTeamBinding();
        return boundTeam;
    }

    private void migrateTeamBinding() {
        if (teamBindingInitialized || level == null || level.isClientSide()) return;
        var node = getMainNode().getNode();
        var placer = node == null ? null : node.getOwningPlayerProfileId();
        var team = FtbTeamOwnership.forPlayerId(placer);
        if (team != null) {
            boundTeam = team;
            teamBindingInitialized = true;
            saveChanges();
        }
    }

    @Override
    protected Item getItemFromBlockEntity() {
        return ModContent.MATTER_FABRICATION_CONTROLLER_ITEM.get();
    }

    @Override
    public EnumSet<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public InternalInventory getInternalInventory() {
        return inventory;
    }

    public InternalInventory getInputInventory() {
        return inventory.getSubInventory(0, INPUT_SLOTS);
    }

    public ResearchMaterialOrderService getResearchOrders() {
        return researchOrders;
    }

    public InternalInventory getOutputInventory() {
        return inventory.getSubInventory(INPUT_SLOTS, INPUT_SLOTS + OUTPUT_SLOTS);
    }

    @Override
    protected InternalInventory getExposedInventoryForSide(Direction side) {
        return InternalInventory.empty();
    }

    @Override
    public void onReady() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        super.onReady();
        migrateTeamBinding();
        scheduleStructureCheck();
        updateQuantumLink();
    }

    @Override
    public void onChunkUnloaded() {
        wirelessLink.disconnect();
        quantumLinkState = QuantumLinkState.SEARCHING;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        wirelessLink.disconnect();
        quantumLinkState = QuantumLinkState.SEARCHING;
        super.setRemoved();
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        if (hasRemovalRecovery()) drops.add(createRemovalRecovery(level.registryAccess()));
    }

    public boolean hasRemovalRecovery() {
        return wirelessLink.isBound() || !inventory.isEmpty() || batch.hasWork() || research.hasStoredMaterials()
                || researchOrders.hasPending() || !pendingMigrationServiceBlocks.isEmpty() || !pendingDismantleRecovery.isEmpty();
    }

    private ItemStack createRemovalRecovery(HolderLookup.Provider registries) {
        var payload = new CompoundTag();
        payload.merge(MachineData.write(registries, super::saveAdditional));
        // Only the inherited inventory belongs in the portable payload, not the AE grid node.
        var contents = new CompoundTag();
        contents.put("inv", payload.getCompoundOrEmpty("inv"));
        wirelessLink.save(contents);
        if (research.hasProgress()) contents.put(RESEARCH_TAG, research.save());
        if (researchOrders.hasPending()) contents.put(RESEARCH_ORDERS_TAG, researchOrders.save(registries, false));
        if (batch.hasWork()) contents.put(BATCH_TAG, batch.save(registries));
        if (!pendingDismantleRecovery.isEmpty()) contents.put(DISMANTLE_RECOVERY_TAG, MachineData.saveStack(registries, pendingDismantleRecovery));
        var services = new ListTag();
        for (var stack : pendingMigrationServiceBlocks) if (!stack.isEmpty()) services.add(MachineData.saveStack(registries, stack));
        contents.put(PENDING_SERVICE_BLOCKS_TAG, services);
        return RetainedBlockContents.createDrop(this, contents);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        wirelessLink.clear();
        batch.clear();
        research.clearStoredMaterials();
        researchOrders.clear();
        pendingMigrationServiceBlocks.clear();
        pendingDismantleRecovery = ItemStack.EMPTY;
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory changedInventory, int slot) {
        // Kept only so pre-redesign controller inventories deserialize safely.
        // The hidden legacy slots are evacuated to the service ports or network.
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
        if (!(level instanceof ServerLevel)) {
            return;
        }
        quantumLinkState = wirelessLink.update(connectedQuantumLinkState());
    }

    private QuantumLinkState connectedQuantumLinkState() {
        return structureFormed
                ? QuantumLinkState.CONNECTED
                : QuantumLinkState.STRUCTURE_INCOMPLETE;
    }

    public void openMenu(Player player) {
        var locator = MenuLocators.forBlockEntity(this);
        var type = ModContent.MATTER_FABRICATION_MENU.get();
        if (BuildingMenu.isAlreadyOpen(player, type, this, locator)) return;
        MenuOpener.open(type, player, locator);
    }

    public MatterResearchProgress getResearch() { return research; }

    public boolean consumeResearchPower(double amount) { return consumePower(amount); }

    double simulateBatchPower(double amount) {
        var grid = getMainNode().getGrid();
        return grid == null ? 0 : grid.getEnergyService().extractAEPower(amount, Actionable.SIMULATE, PowerMultiplier.CONFIG);
    }

    @Override
    public void exportSettings(SettingsFrom mode, DataComponentMap.Builder builder, Player player) {
        super.exportSettings(mode, builder, player);
        if (mode == SettingsFrom.DISMANTLE_ITEM
                && (wirelessLink.isBound() || research.hasProgress() || batch.hasWork() || researchOrders.hasPending())) {
            var tag = new CompoundTag();
            wirelessLink.save(tag);
            if (research.hasProgress()) tag.put(RESEARCH_TAG, research.save());
            if (batch.hasWork()) tag.put(BATCH_TAG, batch.save(level.registryAccess()));
            if (researchOrders.hasPending()) tag.put(RESEARCH_ORDERS_TAG, researchOrders.save(level.registryAccess(), false));
            builder.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public void importSettings(SettingsFrom mode, DataComponentMap input, Player player) {
        super.importSettings(mode, input, player);
        if (mode == SettingsFrom.DISMANTLE_ITEM && level != null && !level.isClientSide()) {
            var tag = input.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            // Full retained contents may already have restored the binding.
            if (!wirelessLink.isBound()) {
                wirelessLink.load(tag);
                if (wirelessLink.isBound()) {
                    updateQuantumLink();
                    saveChanges();
                }
            }
            if (tag.contains(BATCH_TAG)) batch.load(tag.getCompoundOrEmpty(BATCH_TAG), level.registryAccess());
            if (tag.contains(RESEARCH_TAG)) {
                research.load(tag.getCompoundOrEmpty(RESEARCH_TAG), level.registryAccess());
                saveChanges();
            }
            if (tag.contains(RESEARCH_ORDERS_TAG)) researchOrders.load(tag.getCompoundOrEmpty(RESEARCH_ORDERS_TAG), level.registryAccess());
        }
    }

    public Set<ChunkPos> getChunkLoadingChunks() {
        var result = new HashSet<ChunkPos>();
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        if (structureLayout.isFormed()) result.addAll(MatterFabricationStructure.chunkFootprint(worldPosition, facing, structureLayout));
        if (dismantling) {
            result.addAll(MatterFabricationStructure.chunkFootprint(worldPosition, facing, lastKnownLayout));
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
        if (gameTime >= nextQuantumCheck) {
            updateQuantumLink();
            nextQuantumCheck = MachineScanSchedule.next(worldPosition, gameTime, STRUCTURE_CHECK_INTERVAL);
        }
        evacuateLegacyControllerInventory();
        if (dismantling) {
            processDismantle();
            tickResearch();
            if (dismantling) {
                setState(ProcessingState.DISMANTLING);
            }
            updatePoweredState(false);
            return;
        }
        if (gameTime >= nextStructureCheck) {
            refreshStructure();
            nextStructureCheck = MachineScanSchedule.next(worldPosition, gameTime, STRUCTURE_CHECK_INTERVAL);
        }
        researchOrders.tick();
        tickResearch();
        if (batch.hasWork()) processBatch();
        else if (!processPatternBuffers()) processRecipe();
        updatePoweredState(structureFormed && getMainNode().isActive() && !dismantling);
    }

    public void scheduleStructureCheck() {
        invalidateCatalysts();
        nextStructureCheck = level == null ? 0 : Math.min(nextStructureCheck, level.getGameTime() + 1);
    }

    private void tickResearch() {
        research.tick(this);
        if (level.getGameTime() % 5 != 0) return;
        var next = researchVisualSnapshot();
        if (!next.equals(researchVisualState)) {
            researchVisualState = next;
            markForClientUpdate();
        }
    }

    private ResearchVisualState researchVisualSnapshot() {
        return research.visualState(worldPosition.asLong() ^ (level == null ? 0 : level.dimension().identifier().hashCode()));
    }

    public void refreshStructure() {
        if (level == null || level.isClientSide()) {
            return;
        }
        Direction facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        if (inspectionFacing != facing || inspectionPositions.isEmpty()) {
            inspectionFacing = facing;
            inspectionPositions = MatterFabricationStructure.parts().stream()
                    .map(part -> MatterFabricationStructure.worldPos(worldPosition, facing, part)).toList();
        }
        var nextInspection = MatterFabricationStructure.inspect(level, inspectionPositions);
        var nextLayout = nextInspection.formed()
                ? MatterFabricationStructure.StructureLayout.CURRENT
                : MatterFabricationStructure.StructureLayout.NONE;
        boolean changed = structureFormed != nextInspection.formed()
                || structureLayout != nextLayout;
        boolean inspectionChanged = !inspection.equals(nextInspection);
        inspection = nextInspection;
        structureFormed = nextInspection.formed();
        structureLayout = nextLayout;
        if (nextLayout.isFormed()) {
            lastKnownLayout = nextLayout;
        }
        updateOptionalLinks();
        updateQuantumLink();
        if (!structureFormed) {
            resetProgress();
        }
        if (changed) {
            onGridConnectableSidesChanged();
            markForClientUpdate();
        }
        if (changed || inspectionChanged) saveChanges();
        MultiblockChunkLoading.maintain(this);
    }

    private boolean isMigrationServiceBlock(BlockState state) {
        return state.is(ModContent.MATTER_FABRICATION_ITEM_INPUT.get())
                || state.is(ModContent.MATTER_FABRICATION_ITEM_OUTPUT.get())
                || state.is(ModContent.MATTER_FABRICATION_FLUID_INPUT.get())
                || state.is(ModContent.MATTER_FABRICATION_FLUID_OUTPUT.get())
                || state.is(ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY.get());
    }

    private ItemStack captureMigrationServiceBlock(BlockPos pos, BlockState state) {
        var recovered = new ItemStack(state.getBlock());
        var blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) {
            var output = TagIo.output(level.registryAccess());
                blockEntity.saveCustomOnly(output);
                blockEntity.removeComponentsFromTag(output);
                net.minecraft.world.item.BlockItem.setBlockEntityData(recovered, blockEntity.getType(), output);
                recovered.applyComponents(blockEntity.collectComponents());
        }
        return recovered;
    }

    /** New recovery requests use the same archive transaction as the calibrator. Old saved dismantles still resume below. */
    public void startDismantle(ServerPlayer player) {
        com.atir.molecularmanipulator.building.BuildingTransfer.seal(player, this);
    }

    private void processDismantle() {
        if (level == null || buildOwner == null || level.getServer() == null) {
            return;
        }
        var player = level.getServer().getPlayerList().getPlayer(buildOwner);
        if (player == null || !player.mayBuild()) {
            return;
        }
        if (!pendingDismantleRecovery.isEmpty() && (dismantlePlan == null || dismantlePlan.isComplete())) {
            pendingDismantleRecovery = storeDismantleRecovery(player, pendingDismantleRecovery);
            if (!pendingDismantleRecovery.isEmpty()) {
                saveChanges();
                return;
            }
        }
        if (dismantlePlan == null) {
            // Old saves used a reverse cursor into a historical union; that cursor has no spatial meaning.
            dismantlePlan = captureActualDismantlePlan(getBlockState().getValue(HorizontalDirectionalBlock.FACING));
            buildCursor = 0;
            if (dismantlePlan == null) {
                return;
            }
        }
        if (!dismantlePlan.remainingChunksLoaded(level)) {
            return;
        }
        int budget = BUILD_BLOCKS_PER_TICK;
        while (!dismantlePlan.isComplete() && budget > 0) {
            if (!pendingDismantleRecovery.isEmpty()) {
                pendingDismantleRecovery = storeDismantleRecovery(player, pendingDismantleRecovery);
                if (!pendingDismantleRecovery.isEmpty()) {
                    saveChanges();
                    return;
                }
                dismantlePlan.advance();
                buildCursor = dismantlePlan.completed();
                continue;
            }
            var entry = dismantlePlan.current();
            var current = level.getBlockState(entry.pos());
            if (entry.pos().equals(worldPosition) || !entry.matches(current)) {
                dismantlePlan.advance();
                buildCursor = dismantlePlan.completed();
                continue;
            }
            if (!player.mayUseItemAt(entry.pos(), Direction.UP, ItemStack.EMPTY)) {
                saveChanges();
                return;
            }
            boolean service = isMigrationServiceBlock(current);
            var recovered = service ? captureMigrationServiceBlock(entry.pos(), current)
                    : new ItemStack(current.getBlock());
            boolean returnMaterial = service || !player.getAbilities().instabuild;
            if (returnMaterial && !canStoreDismantleRecovery(player, recovered)) {
                saveChanges();
                return;
            }
            if (!removeDismantledBlock(entry.pos(), service)) {
                saveChanges();
                return;
            }
            budget--;
            if (returnMaterial) {
                // Keep any unexpected post-removal storage remainder in NBT, never drop or lose it.
                pendingDismantleRecovery = storeDismantleRecovery(player, recovered);
                if (!pendingDismantleRecovery.isEmpty()) {
                    saveChanges();
                    return;
                }
            }
            dismantlePlan.advance();
            buildCursor = dismantlePlan.completed();
        }
        if (dismantlePlan.isComplete()) {
            stopDismantle();
            refreshStructure();
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.molecularmanipulator.fabrication.dismantle_complete"));
        }
        saveChanges();
    }

    private DismantlePlan captureActualDismantlePlan(Direction facing) {
        var detected = MatterFabricationStructure.detectLayout(level, worldPosition, facing);
        var source = detected.isFormed() ? detected : lastKnownLayout;
        if (!source.isFormed()) {
            source = MatterFabricationStructure.inferDismantleLayout(level, worldPosition, facing);
        }
        if (source.isFormed()) {
            lastKnownLayout = source;
        }
        return MatterFabricationStructure.captureDismantlePlan(level, worldPosition, facing, source);
    }

    private boolean canStoreDismantleRecovery(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        long remaining = stack.getCount();
        var grid = getMainNode().getGrid();
        var key = AEItemKey.of(stack);
        if (grid != null && key != null) {
            remaining -= grid.getStorageService().getInventory().insert(
                    key, remaining, Actionable.SIMULATE, actionSource);
        }
        for (var slot : player.getInventory().getNonEquipmentItems()) {
            if (slot.isEmpty()) {
                remaining -= stack.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(slot, stack)) {
                remaining -= Math.max(0, slot.getMaxStackSize() - slot.getCount());
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return remaining <= 0;
    }

    private ItemStack storeDismantleRecovery(ServerPlayer player, ItemStack stack) {
        var remainder = insertIntoNetwork(stack);
        if (!remainder.isEmpty()) {
            player.getInventory().add(remainder);
        }
        return remainder;
    }

    private boolean removeDismantledBlock(BlockPos pos, boolean preserveServiceData) {
        var blockEntity = level.getBlockEntity(pos);
        CompoundTag snapshot = preserveServiceData && blockEntity != null
                ? blockEntity.saveWithFullMetadata(level.registryAccess()) : null;
        if (snapshot != null && blockEntity instanceof AEBaseBlockEntity aeBlockEntity) {
            // AEBaseEntityBlock.onRemove emits additional contents; they are already inside the saved item.
            aeBlockEntity.clearContent();
        }
        if (level.removeBlock(pos, false)) {
            return true;
        }
        if (snapshot != null) {
            blockEntity.loadWithComponents(TagIo.input(level.registryAccess(), snapshot));
            blockEntity.setChanged();
        }
        return false;
    }

    private void stopDismantle() {
        dismantling = false;
        buildCursor = 0;
        buildOwner = null;
        scheduleStructureCheck();
        saveChanges();
    }

    private ItemStack insertIntoNetwork(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        var grid = getMainNode().getGrid();
        var key = AEItemKey.of(stack);
        if (grid == null || key == null) {
            return stack.copy();
        }
        long inserted = grid.getStorageService().getInventory().insert(
                key, stack.getCount(), Actionable.MODULATE, actionSource);
        if (inserted <= 0) {
            return stack.copy();
        }
        var remainder = stack.copy();
        remainder.shrink((int) Math.min(inserted, remainder.getCount()));
        return remainder;
    }

    private void evacuateLegacyControllerInventory() {
        if (!dismantling) {
            evacuatePortableRecovery();
        }
        if (inventory.isEmpty()) {
            return;
        }
        boolean changed = false;
        for (int slot = 0; slot < inventory.size(); slot++) {
            var stored = inventory.getStackInSlot(slot);
            if (stored.isEmpty()) {
                continue;
            }
            var remainder = slot < INPUT_SLOTS
                    ? insertItemInput(stored)
                    : insertItemOutput(stored);
            remainder = insertIntoNetwork(remainder);
            if (remainder.getCount() != stored.getCount()) {
                inventory.setItemDirect(slot, remainder);
                changed = true;
            }
        }
        if (changed) {
            saveChanges();
        }
    }

    private void evacuatePortableRecovery() {
        boolean changed = false;
        if (!pendingDismantleRecovery.isEmpty()) {
            var remainder = insertIntoNetwork(insertItemOutput(pendingDismantleRecovery));
            changed = remainder.getCount() != pendingDismantleRecovery.getCount();
            pendingDismantleRecovery = remainder;
        }
        for (var iterator = pendingMigrationServiceBlocks.listIterator(); iterator.hasNext();) {
            var stored = iterator.next();
            var remainder = insertIntoNetwork(insertItemOutput(stored));
            if (remainder.getCount() != stored.getCount()) {
                changed = true;
                if (remainder.isEmpty()) iterator.remove();
                else iterator.set(remainder);
            }
        }
        if (changed) saveChanges();
    }

    private void processRecipe() {
        if (!structureFormed) {
            setState(ProcessingState.STRUCTURE_INCOMPLETE);
            return;
        }
        if (!getMainNode().isActive()) {
            setState(ProcessingState.NETWORK_OFFLINE);
            return;
        }

        var selection = findRecipe();
        if (selection == null) {
            resetProgress();
            setState(ProcessingState.NO_RECIPE);
            return;
        }

        var input = selection.input();
        var holder = selection.holder();
        var recipe = holder.value();
        if (!holder.id().identifier().equals(activeRecipeId)) {
            progress = 0;
            manualAdmitted = false;
            currentProcessingTime = 0;
            activeRecipeId = holder.id().identifier();
        }
        var profile = MatterResearchApi.productionProfile(this, holder);
        if (currentProcessingTime != profile.ticks()) {
            progress = MatterFabricationTiming.rescaleProgress(progress, currentProcessingTime, profile.ticks());
            currentProcessingTime = profile.ticks();
            saveChanges();
            markForClientUpdate();
        }
        if (!hasCatalysts(recipe)) {
            setState(ProcessingState.WAITING_CATALYST);
            return;
        }
        if (!manualAdmitted) manualCrafts = manualBatchLimit(recipe, input, profile.parallel());
        if (manualCrafts <= 0) {
            setState(outputsFit(recipe, 1) ? ProcessingState.WAITING_POWER : ProcessingState.OUTPUT_BLOCKED); return;
        }
        if (recipe.consumptionPlan(input, manualCrafts) == null) { resetProgress(); return; }
        currentAePerTick = recipe.aePerTick() * manualCrafts;

        if (!outputsFit(recipe, manualCrafts)) {
            setState(ProcessingState.OUTPUT_BLOCKED);
            return;
        }
        if (!Double.isFinite(currentAePerTick) || !consumePower(currentAePerTick)) {
            setState(ProcessingState.WAITING_POWER);
            return;
        }

        manualAdmitted = true;
        progress++;
        setState(ProcessingState.RUNNING);
        if (progress >= currentProcessingTime) {
            completeRecipe(recipe, input);
        }
        if (progress % 5 == 0) markForClientUpdate();
        saveChanges();
    }

    private RecipeSelection findRecipe() {
        var items = getPort(MatterFabricationStructure.ITEM_INPUT);
        var fluids = getPort(MatterFabricationStructure.FLUID_INPUT);
        long itemRevision = items == null ? 0 : items.contentsRevision();
        long fluidRevision = fluids == null ? 0 : fluids.contentsRevision();
        var index = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(level);
        if (selectionCached && selectionIndex == index && selectionItems == items && selectionFluids == fluids
                && selectionItemRevision == itemRevision && selectionFluidRevision == fluidRevision
                && java.util.Objects.equals(selectionPattern, patternRecipeId)) {
            return selectPermittedRecipe();
        }
        var matches = new ArrayList<RecipeSelection>();
        if (inputsAreEmpty()) {
            patternRecipeId = null;
        } else {
            for (var input : snapshotInputs()) {
                for (var holder : index.fabrication()) {
                    if ((patternRecipeId == null || holder.id().identifier().equals(patternRecipeId))
                            && holder.value().matches(input, level)) {
                        matches.add(new RecipeSelection(input, holder));
                    }
                }
            }
        }
        cachedSelections = List.copyOf(matches);
        selectionCached = true; selectionIndex = index; selectionItems = items; selectionFluids = fluids;
        selectionItemRevision = itemRevision; selectionFluidRevision = fluidRevision;
        selectionPattern = patternRecipeId;
        return selectPermittedRecipe();
    }

    private RecipeSelection selectPermittedRecipe() {
        if (manualAdmitted && activeRecipeId != null) {
            // The first processing tick admitted this exact manual batch. Finish
            // it after sharing expires, but never use that approval for a new one.
            return cachedSelections.stream().filter(selection -> selection.holder().id().identifier().equals(activeRecipeId))
                    .findFirst().orElse(null);
        }
        for (var selection : cachedSelections) {
            if (MatterResearchApi.canUseRecipe(this, selection.holder())) return selection;
        }
        return null;
    }

    private List<MatterFabricationRecipeInput> snapshotInputs() {
        var stacks = new ArrayList<ItemStack>(MatterFabricationPortBlockEntity.ITEM_SLOTS);
        var itemPort = getPort(MatterFabricationStructure.ITEM_INPUT);
        if (itemPort != null) {
            for (int slot = 0; slot < itemPort.getInventory().size(); slot++) {
                stacks.add(ItemUtil.getStack(itemPort.getInventory(), slot));
            }
        }
        var result = new ArrayList<MatterFabricationRecipeInput>();
        result.add(new MatterFabricationRecipeInput(stacks, FluidStack.EMPTY));
        var fluidPort = getPort(MatterFabricationStructure.FLUID_INPUT);
        if (fluidPort == null) {
            return result;
        }
        var fluids = new ArrayList<FluidStack>();
        for (int tank = 0; tank < MatterFabricationPortBlockEntity.FLUID_TANKS; tank++) {
            var fluid = FluidUtil.getStack(fluidPort.getInternalFluidHandler(), tank);
            if (fluid.isEmpty()) {
                continue;
            }
            FluidStack aggregate = null;
            for (var existing : fluids) {
                if (FluidStack.isSameFluidSameComponents(existing, fluid)) {
                    aggregate = existing;
                    break;
                }
            }
            if (aggregate == null) {
                fluids.add(fluid.copy());
            } else {
                long total = (long) aggregate.getAmount() + fluid.getAmount();
                aggregate.setAmount((int) Math.min(Integer.MAX_VALUE, total));
            }
        }
        for (var fluid : fluids) {
            result.add(new MatterFabricationRecipeInput(stacks, fluid));
        }
        return result;
    }

    private boolean consumePower(double amount) {
        if (amount <= 0.0) {
            return true;
        }
        var grid = getMainNode().getGrid();
        if (grid == null) {
            return false;
        }
        var energy = grid.getEnergyService();
        double simulated = energy.extractAEPower(amount, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        if (simulated < amount - 0.01) {
            return false;
        }
        return energy.extractAEPower(amount, Actionable.MODULATE, PowerMultiplier.CONFIG) >= amount - 0.01;
    }

    private long manualBatchLimit(MatterFabricationRecipe recipe, MatterFabricationRecipeInput input, long limit) {
        long upper = limit;
        for (var ingredient : recipe.ingredients()) {
            long available = 0;
            for (int slot = 0; slot < input.size(); slot++) if (ingredient.ingredient().test(input.getItem(slot))) available += input.getItem(slot).getCount();
            upper = Math.min(upper, available / ingredient.count());
        }
        if (!recipe.fluidInput().isEmpty()) upper = Math.min(upper, input.fluid().getAmount() / recipe.fluidInput().getAmount());
        for (var output : recipe.results()) upper = Math.min(upper, Integer.MAX_VALUE / output.getCount());
        if (!recipe.fluidResult().isEmpty()) upper = Math.min(upper, Integer.MAX_VALUE / recipe.fluidResult().getAmount());
        upper = MatterFabricationBatch.powerCapacity(this, recipe.aePerTick(), upper);
        long low = 0, high = upper;
        while (low < high) {
            long middle = low + (high - low) / 2 + 1;
            if (recipe.consumptionPlan(input, middle) != null && outputsFit(recipe, middle)) low = middle;
            else high = middle - 1;
        }
        return low;
    }

    private boolean outputsFit(MatterFabricationRecipe recipe, long crafts) {
        var additions = new ArrayList<ItemStack>();
        for (var stack : recipe.results()) {
            if (crafts > Integer.MAX_VALUE / stack.getCount()) return false;
            additions.add(stack.copyWithCount((int) (stack.getCount() * crafts)));
        }
        if (!insertIntoCopies(outputSlotCopies(), additions)) return false;
        if (recipe.fluidResult().isEmpty()) return true;
        if (crafts > Integer.MAX_VALUE / recipe.fluidResult().getAmount()) return false;
        var fluid = recipe.fluidResult().copy(); fluid.setAmount((int) (fluid.getAmount() * crafts));
        var port = getPort(MatterFabricationStructure.FLUID_OUTPUT);
        return port != null && port.fill(fluid, true) == fluid.getAmount();
    }

    private void completeRecipe(MatterFabricationRecipe recipe, MatterFabricationRecipeInput input) {
        int[] consumption = recipe.consumptionPlan(input, manualCrafts);
        if (consumption == null || !hasCatalysts(recipe) || !outputsFit(recipe, manualCrafts)) {
            resetProgress();
            return;
        }
        progress = 0;
        manualAdmitted = false;
        activeRecipeId = null;
        patternRecipeId = null;
        var inputPort = getPort(MatterFabricationStructure.ITEM_INPUT);
        if (inputPort != null) {
            for (int slot = 0; slot < inputPort.getInventory().size(); slot++) {
                if (slot < consumption.length && consumption[slot] > 0) {
                    inputPort.extractItem(slot, consumption[slot]);
                }
            }
        }
        if (!recipe.fluidInput().isEmpty()) {
            var fluidInput = getPort(MatterFabricationStructure.FLUID_INPUT);
            if (fluidInput != null) {
                fluidInput.drain(recipe.fluidInput().copyWithAmount((int) (recipe.fluidInput().getAmount() * manualCrafts)));
            }
        }
        for (var result : recipe.resultCopies()) {
            result.setCount((int) (result.getCount() * manualCrafts));
            var remainder = insertItemOutput(result);
            if (!remainder.isEmpty()) {
                // Output space was simulated immediately before insertion, so this is
                // only a defensive fallback for concurrent capability access.
                net.minecraft.world.Containers.dropItemStack(level,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
                        worldPosition.getZ() + 0.5, remainder);
            }
        }
        if (!recipe.fluidResult().isEmpty()) {
            var fluidOutput = getPort(MatterFabricationStructure.FLUID_OUTPUT);
            if (fluidOutput != null) {
                fluidOutput.fill(recipe.fluidResult().copyWithAmount((int) (recipe.fluidResult().getAmount() * manualCrafts)), false);
            }
        }
        completionTick = level.getGameTime();
        markForClientUpdate();
    }

    private boolean canAdmitBatch() {
        return level != null && !level.isClientSide() && structureFormed && getMainNode().isActive()
                && !dismantling && inputsAreEmpty()
                && (batch.hasWork() || !manualAdmitted && progress == 0);
    }

    boolean hasBatchWork() { return batch.hasWork(); }

    long batchCapacity(IPatternDetails pattern, Map<appeng.api.stacks.AEKey, Long> oneCraft) {
        if (!canAdmitBatch()) return 0;
        try {
            var holder = MatterFabricationBatch.match(this, pattern, oneCraft, 1);
            return holder == null ? 0 : batch.capacity(this, holder, oneCraft);
        } catch (ArithmeticException error) { return 0; }
    }

    boolean acceptBatch(IPatternDetails pattern, Map<appeng.api.stacks.AEKey, Long> input, long count,
            Map<appeng.api.stacks.AEKey, Long> expectedOutputs) {
        return canAdmitBatch() && batch.accept(this, pattern, input, count, expectedOutputs);
    }

    boolean acceptPattern(IPatternDetails patternDetails, KeyCounter[] inputs) {
        var supplied = new java.util.LinkedHashMap<appeng.api.stacks.AEKey, Long>();
        try {
            for (var counter : inputs) for (var entry : counter) {
                if (entry.getLongValue() <= 0) return false;
                supplied.merge(entry.getKey(), entry.getLongValue(), Math::addExact);
            }
        } catch (ArithmeticException error) { return false; }
        if (!acceptBatch(patternDetails, supplied, 1, null)) return false;
        for (var counter : inputs) counter.clear();
        return true;
    }

    private void processBatch() {
        var result = batch.tick(this);
        progress = result.progress(); currentProcessingTime = result.duration(); currentAePerTick = result.power();
        setState(result.state());
        if (result.completed()) { completionTick = level.getGameTime(); markForClientUpdate(); }
        else if (progress % 5 == 0) markForClientUpdate();
    }

    private boolean processPatternBuffers() {
        if (!structureFormed || !getMainNode().isActive()) { processingAssembly = null; return false; }
        // Do not interrupt a manual recipe that is already consuming processing time.
        if (processingAssembly == null && activeRecipeId != null && manualAdmitted) return false;
        refreshServiceCache();
        var assemblies = serviceAssemblies;
        if (assemblies.isEmpty()) { processingAssembly = null; return false; }
        int start = Math.floorMod(nextAssembly, assemblies.size());
        for (int i = 0; i < assemblies.size(); i++) if (assemblies.get(i).getBlockPos().equals(processingAssembly)) { start = i; break; }
        MatterFabricationBatch.Update waiting = null;
        for (int offset = 0; offset < assemblies.size(); offset++) {
            int index = (start + offset) % assemblies.size(); var assembly = assemblies.get(index);
            var update = assembly.getBuffer().process(this);
            if (update == null) continue;
            if (update.state() != ProcessingState.RUNNING && !update.completed()) { if (waiting == null) waiting = update; continue; }
            processingAssembly = update.completed() ? null : assembly.getBlockPos();
            nextAssembly = update.completed() ? index + 1 : index;
            activeRecipeId = null;
            progress = update.progress(); currentProcessingTime = update.duration(); currentAePerTick = update.power();
            setState(update.state());
            if (update.completed()) { completionTick = level.getGameTime(); markForClientUpdate(); }
            else if (progress % 5 == 0) markForClientUpdate();
            return true;
        }
        processingAssembly = null;
        if (waiting != null) {
            activeRecipeId = null; progress = waiting.progress(); currentProcessingTime = waiting.duration(); currentAePerTick = waiting.power();
            setState(waiting.state()); return true;
        }
        return false;
    }

    long offerBatchOutputToPort(appeng.api.stacks.AEKey key, long amount) {
        if (key instanceof AEItemKey item) {
            int requested = (int) Math.min(amount, MatterFabricationPortBlockEntity.ITEM_SLOTS * 64L);
            return requested - insertItemOutput(item.toStack(requested)).getCount();
        }
        if (key instanceof AEFluidKey fluid) {
            var port = getPort(MatterFabricationStructure.FLUID_OUTPUT);
            return port == null ? 0 : port.fill(fluid.toStack((int) Math.min(amount, Integer.MAX_VALUE)), false);
        }
        return 0;
    }

    private boolean inputsAreEmpty() {
        var itemPort = getPort(MatterFabricationStructure.ITEM_INPUT);
        if (itemPort != null) {
            for (int slot = 0; slot < itemPort.getInventory().size(); slot++) {
                if (!ItemUtil.getStack(itemPort.getInventory(), slot).isEmpty()) {
                    return false;
                }
            }
        }
        var fluidPort = getPort(MatterFabricationStructure.FLUID_INPUT);
        if (fluidPort != null) {
            for (int tank = 0; tank < MatterFabricationPortBlockEntity.FLUID_TANKS; tank++) {
                if (!FluidUtil.getStack(fluidPort.getInternalFluidHandler(), tank).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private ArrayList<ItemStack> outputSlotCopies() {
        var copies = new ArrayList<ItemStack>();
        var port = getPort(MatterFabricationStructure.ITEM_OUTPUT);
        if (port != null) {
            for (int slot = 0; slot < port.getInventory().size(); slot++) {
                copies.add(ItemUtil.getStack(port.getInventory(), slot));
            }
        }
        return copies;
    }

    private static boolean insertIntoCopies(List<ItemStack> slots, List<ItemStack> additions) {
        for (var addition : additions) {
            int remaining = addition.getCount();
            for (int slot = 0; slot < slots.size() && remaining > 0; slot++) {
                var existing = slots.get(slot);
                if (existing.isEmpty()) {
                    int inserted = Math.min(remaining, addition.getMaxStackSize());
                    slots.set(slot, addition.copyWithCount(inserted));
                    remaining -= inserted;
                } else if (ItemStack.isSameItemSameComponents(existing, addition)) {
                    int inserted = Math.min(remaining, existing.getMaxStackSize() - existing.getCount());
                    existing.grow(inserted);
                    remaining -= inserted;
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private ItemStack insertItemInput(ItemStack stack) {
        var port = getPort(MatterFabricationStructure.ITEM_INPUT);
        if (port == null || stack.isEmpty()) {
            return stack.copy();
        }
        return ItemUtil.insertItemReturnRemaining(port.getInventory(), stack, false, null);
    }

    private ItemStack insertItemOutput(ItemStack stack) {
        var port = getPort(MatterFabricationStructure.ITEM_OUTPUT);
        if (port == null) {
            return stack.copy();
        }
        return ItemUtil.insertItemReturnRemaining(port.getInventory(), stack, false, null);
    }

    /** Catalyst quantities are prerequisites for the whole well, independent of batch size. */
    public boolean hasCatalysts(MatterFabricationRecipe recipe) {
        if (recipe.catalysts().isEmpty()) return true;
        var available = getSharedCatalysts();
        return com.atir.molecularmanipulator.research.ResearchMaterialAllocator.plan(
                recipe.catalysts().stream().map(value -> (long) value.count()).toList(), available,
                (index, key) -> recipe.catalysts().get(index).ingredient().test(key.toStack())) != null;
    }

    public Map<AEItemKey, Long> getSharedCatalysts() {
        if (level == null || !structureFormed) return Map.of();
        long now = level.getGameTime();
        refreshServiceCache();
        if (catalystCacheTick == Long.MIN_VALUE || now < catalystCacheTick || now - catalystCacheTick >= STRUCTURE_CHECK_INTERVAL) {
            var amounts = new HashMap<AEItemKey, Long>();
            for (var assembly : serviceAssemblies) {
                if (assembly.isRemoved() || !level.hasChunkAt(assembly.getBlockPos())
                        || level.getBlockEntity(assembly.getBlockPos()) != assembly || assembly.getController() != this) continue;
                for (var stack : assembly.getCatalystInventory()) {
                    if (!stack.isEmpty()) amounts.merge(AEItemKey.of(stack), (long) stack.getCount(), Math::addExact);
                }
            }
            if (!sharedCatalysts.equals(amounts)) {
                sharedCatalysts = Map.copyOf(amounts);
                catalystRevision++;
            }
            catalystCacheTick = now;
        }
        return sharedCatalysts;
    }

    public void invalidateCatalysts() {
        catalystRevision++;
        catalystCacheTick = Long.MIN_VALUE;
        serviceCacheTick = Long.MIN_VALUE;
        selectionCached = false;
    }

    long catalystRevision() { return catalystRevision; }

    private void refreshServiceCache() {
        if (level == null) return;
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        long now = level.getGameTime();
        if (serviceCacheTick != Long.MIN_VALUE && serviceCacheFacing == facing && now >= serviceCacheTick
                && now - serviceCacheTick < STRUCTURE_CHECK_INTERVAL) {
            if (serviceValidationTick == now) return;
            serviceValidationTick = now;
            if (assembliesStillLinked()) return;
        }
        catalystCacheTick = Long.MIN_VALUE;
        serviceValidationTick = serviceCacheTick = now; serviceCacheFacing = facing;
        servicePorts.clear(); serviceAssemblies.clear();
        for (var bay : MatterFabricationStructure.patternAssemblyBays()) {
            var pos = MatterFabricationStructure.worldPos(worldPosition, facing, bay);
            if (!level.hasChunkAt(pos)) continue;
            var entity = level.getBlockEntity(pos);
            if (entity instanceof MatterFabricationPortBlockEntity port && port.isLinkedTo(worldPosition)) {
                servicePorts.putIfAbsent(port.getBlockState().getBlock(), port);
            } else if (entity instanceof MatterFabricationPatternAssemblyBlockEntity assembly && assembly.getController() == this) {
                serviceAssemblies.add(assembly);
            }
        }
    }

    private boolean assembliesStillLinked() {
        for (var assembly : serviceAssemblies) {
            if (assembly.isRemoved() || !level.hasChunkAt(assembly.getBlockPos())
                    || level.getBlockEntity(assembly.getBlockPos()) != assembly || assembly.getController() != this) return false;
        }
        return true;
    }

    private MatterFabricationPortBlockEntity getPort(MatterFabricationStructure.OptionalPart part) {
        refreshServiceCache();
        var port = servicePorts.get(part.block());
        if (port != null && (port.isRemoved() || !port.isLinkedTo(worldPosition) || !level.hasChunkAt(port.getBlockPos())
                || level.getBlockEntity(port.getBlockPos()) != port)) {
            serviceCacheTick = Long.MIN_VALUE;
            refreshServiceCache();
            port = servicePorts.get(part.block());
        }
        return port;
    }

    private void updateOptionalLinks() {
        serviceCacheTick = Long.MIN_VALUE;
        catalystCacheTick = Long.MIN_VALUE;
        if (level == null) {
            return;
        }
        var facing = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        for (var part : MatterFabricationStructure.patternAssemblyBays()) {
            var blockEntity = level.getBlockEntity(
                    MatterFabricationStructure.worldPos(worldPosition, facing, part));
            if (blockEntity instanceof MatterFabricationPortBlockEntity port) {
                port.setControllerPos(structureFormed ? worldPosition : null);
            } else if (blockEntity instanceof MatterFabricationPatternAssemblyBlockEntity assembly) {
                assembly.setControllerPos(structureFormed ? worldPosition : null);
            }
        }
    }

    private void resetProgress() {
        progress = 0;
        manualAdmitted = false;
        activeRecipeId = null;
        currentProcessingTime = 0;
        currentAePerTick = 0.0;
    }

    private void setState(ProcessingState next) {
        if (processingState != next) {
            processingState = next;
            markForClientUpdate();
        }
    }

    private void updatePoweredState(boolean powered) {
        var state = getBlockState();
        if (state.hasProperty(BlockStateProperties.POWERED)
                && state.getValue(BlockStateProperties.POWERED) != powered) {
            level.setBlock(worldPosition, state.setValue(BlockStateProperties.POWERED, powered), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            markForClientUpdate();
        }
    }

    public boolean isStructureFormed() {
        return structureFormed;
    }

    public MatterFabricationStructure.StructureLayout getStructureLayout() {
        return structureLayout;
    }

    public boolean isNetworkOnline() {
        return structureFormed && getMainNode().isActive();
    }

    public boolean isClientStructureFormed() {
        return clientStructureFormed;
    }

    public boolean isClientRunning() {
        return clientRunning;
    }

    public ResearchVisualState getClientResearchVisualState() {
        return clientResearchVisualState;
    }

    public double sampleClientResearchElapsed(float partialTick) {
        return level == null ? 0 : Math.clamp(level.getGameTime() + partialTick - clientResearchSample, 0, 5);
    }

    public float sampleClientResearchCompletionPulse(float partialTick) {
        if (Double.isNaN(clientResearchPulseStarted) || level == null) return 0;
        return (float) Math.clamp(1 - (level.getGameTime() + partialTick - clientResearchPulseStarted) / 32.0, 0, 1);
    }

    public float sampleClientCompletionPulse(float partialTick) {
        if (Double.isNaN(clientPulseStarted)) return 0;
        double sample = level == null ? clientProgressSample : level.getGameTime() + partialTick;
        return (float)Math.clamp(1 - (sample - clientPulseStarted) / 20.0, 0, 1);
    }

    public float sampleClientRecipeProgress(float partialTick) {
        if (clientRecipeDuration <= 0) return 0;
        double elapsed = clientRunning && level != null
                ? Math.clamp(level.getGameTime() + partialTick - clientProgressSample, 0, 5) : 0;
        return (float)Math.clamp((clientRecipeProgress + elapsed) / clientRecipeDuration, 0, 1);
    }

    public MatterFabricationStructure.Inspection getInspection() {
        return inspection;
    }

    public int getProgress() {
        return progress;
    }

    public int getCurrentProcessingTime() {
        return currentProcessingTime;
    }

    public double getCurrentAePerTick() {
        return currentAePerTick;
    }

    public ProcessingState getProcessingState() {
        return processingState;
    }

    public boolean isDismantling() {
        return dismantling;
    }

    public int getOperationProgress() {
        return !dismantling || dismantlePlan == null ? 0 : dismantlePlan.completed();
    }

    public int getOperationTotal() {
        return !dismantling || dismantlePlan == null ? MatterFabricationStructure.parts().size() : dismantlePlan.total();
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = new CompoundTag();
        wirelessLink.save(tag);
        machineEffects.save(tag);
        tag.putBoolean(TEAM_BOUND_TAG, teamBindingInitialized);
        if (boundTeam != null) tag.store(TEAM_TAG, UUIDUtil.CODEC, boundTeam); else tag.remove(TEAM_TAG);
        tag.remove(QUANTUM_INVENTORY_TAG);
        if (research.hasProgress()) tag.put(RESEARCH_TAG, research.save());
        else tag.remove(RESEARCH_TAG);
        if (researchOrders.hasPending()) tag.put(RESEARCH_ORDERS_TAG, researchOrders.save(registries));
        else tag.remove(RESEARCH_ORDERS_TAG);
        if (batch.hasWork()) tag.put(BATCH_TAG, batch.save(registries)); else tag.remove(BATCH_TAG);
        tag.putLong("fabrication_manual_crafts", manualCrafts);
        tag.putBoolean("fabrication_manual_admitted", manualAdmitted);
        tag.putInt(PROGRESS_TAG, progress);
        tag.putInt("fabrication_processing_duration", currentProcessingTime);
        if (activeRecipeId != null) {
            tag.putString(ACTIVE_RECIPE_TAG, activeRecipeId.toString());
        }
        if (patternRecipeId != null) tag.putString(PATTERN_RECIPE_TAG, patternRecipeId.toString());
        else tag.remove(PATTERN_RECIPE_TAG);
        tag.putBoolean(DISMANTLING_TAG, dismantling);
        tag.putString(KNOWN_LAYOUT_TAG, lastKnownLayout.name());
        tag.putInt(BLUEPRINT_VERSION_TAG, 4);
        if (dismantlePlan != null) {
            tag.put(DISMANTLE_PLAN_TAG, dismantlePlan.save());
        }
        if (!pendingDismantleRecovery.isEmpty()) {
            tag.put(DISMANTLE_RECOVERY_TAG, MachineData.saveStack(registries, pendingDismantleRecovery));
        } else tag.remove(DISMANTLE_RECOVERY_TAG);
        tag.putInt(BUILD_CURSOR_TAG, buildCursor);
        if (buildOwner != null) {
            tag.store(BUILD_OWNER_TAG, UUIDUtil.CODEC, buildOwner);
        }
        if (!pendingMigrationServiceBlocks.isEmpty()) {
            var list = new ListTag();
            for (var stack : pendingMigrationServiceBlocks) {
                if (!stack.isEmpty()) {
                    list.add(MachineData.saveStack(registries, stack));
                }
            }
            tag.put(PENDING_SERVICE_BLOCKS_TAG, list);
        } else tag.remove(PENDING_SERVICE_BLOCKS_TAG);
        output.store(tag);
    }

    @Override
    public void loadTag(ValueInput input) {
        var registries = input.lookup();
        var tag = MachineData.read(input);
        invalidateCatalysts();
        tag = RetainedBlockContents.unpack(tag);
        wirelessLink.load(tag);
        super.loadTag(TagIo.input(registries, tag));
        machineEffects.load(tag);
        boundTeam = tag.read(TEAM_TAG, UUIDUtil.CODEC).orElse(null);
        teamBindingInitialized = tag.getBooleanOr(TEAM_BOUND_TAG, false) || boundTeam != null;
        research.load(tag.getCompoundOrEmpty(RESEARCH_TAG), registries);
        researchOrders.load(tag.getCompoundOrEmpty(RESEARCH_ORDERS_TAG), registries);
        batch.load(tag.getCompoundOrEmpty(BATCH_TAG), registries);
        manualCrafts = Math.max(1, tag.getLongOr("fabrication_manual_crafts", 0L));
        progress = Math.max(0, tag.getIntOr(PROGRESS_TAG, 0));
        currentProcessingTime = Math.max(0, tag.getIntOr("fabrication_processing_duration", 0));
        activeRecipeId = Identifier.tryParse(tag.getStringOr(ACTIVE_RECIPE_TAG, ""));
        // Keep admission independent from rounded/rescaled progress (which may be zero).
        manualAdmitted = activeRecipeId != null && (tag.contains("fabrication_manual_admitted")
                ? tag.getBooleanOr("fabrication_manual_admitted", false) : progress > 0);
        patternRecipeId = Identifier.tryParse(tag.getStringOr(PATTERN_RECIPE_TAG, ""));
        dismantling = tag.getBooleanOr(DISMANTLING_TAG, false);
        try {
            lastKnownLayout = MatterFabricationStructure.StructureLayout.valueOf(tag.getStringOr(KNOWN_LAYOUT_TAG, ""));
        } catch (IllegalArgumentException exception) {
            lastKnownLayout = MatterFabricationStructure.StructureLayout.NONE;
        }
        lastKnownLayout = remapSavedCurrentLayout(lastKnownLayout, tag.getIntOr(BLUEPRINT_VERSION_TAG, 0));
        dismantlePlan = dismantling && tag.get(DISMANTLE_PLAN_TAG) instanceof CompoundTag
                ? DismantlePlan.load(tag.getCompoundOrEmpty(DISMANTLE_PLAN_TAG)) : null;
        if (dismantling && dismantlePlan == null) dismantling = false;
        pendingDismantleRecovery = tag.get(DISMANTLE_RECOVERY_TAG) instanceof CompoundTag
                ? MachineData.loadStack(registries, tag.getCompoundOrEmpty(DISMANTLE_RECOVERY_TAG)) : ItemStack.EMPTY;
        buildCursor = dismantling && dismantlePlan != null ? dismantlePlan.completed() : 0;
        buildOwner = tag.read(BUILD_OWNER_TAG, UUIDUtil.CODEC).orElse(null);
        pendingMigrationServiceBlocks.clear();
        for (var entry : tag.getListOrEmpty(PENDING_SERVICE_BLOCKS_TAG)) {
            var stack = MachineData.loadStack(registries, (CompoundTag) entry);
            if (!stack.isEmpty()) {
                pendingMigrationServiceBlocks.add(stack);
            }
        }
        if (tag.contains(QUANTUM_INVENTORY_TAG)) {
            var legacyQuantum = new AppEngInternalInventory(1);
            legacyQuantum.readFromNBT(TagIo.input(registries, tag), QUANTUM_INVENTORY_TAG);
            var leftover = legacyQuantum.getStackInSlot(0);
            if (!leftover.isEmpty()) pendingMigrationServiceBlocks.add(leftover.copy());
        }
    }

    private static MatterFabricationStructure.StructureLayout remapSavedCurrentLayout(
            MatterFabricationStructure.StructureLayout saved, int version) {
        return saved == MatterFabricationStructure.StructureLayout.CURRENT && version < 4
                ? MatterFabricationStructure.StructureLayout.NONE : saved;
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(structureFormed);
        data.writeBoolean(processingState == ProcessingState.RUNNING);
        data.writeVarInt(Math.max(0, progress));
        data.writeVarInt(Math.max(0, currentProcessingTime));
        data.writeLong(completionTick);
        researchVisualSnapshot().write(data);
        machineEffects.write(data);
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean nextFormed = data.readBoolean();
        boolean nextRunning = data.readBoolean();
        int nextProgress = Math.max(0, data.readVarInt());
        int nextDuration = Math.max(0, data.readVarInt());
        long nextCompletion = data.readLong();
        var nextResearch = ResearchVisualState.read(data);
        double now = level == null ? 0 : level.getGameTime();
        if (clientVisualInitialized && nextFormed
                && nextResearch.completionSerial() > clientResearchVisualState.completionSerial()
                && (Double.isNaN(clientResearchPulseStarted) || now - clientResearchPulseStarted >= 32)) {
            clientResearchPulseStarted = now;
        }
        changed |= !nextResearch.equals(clientResearchVisualState);
        if (!nextResearch.equals(clientResearchVisualState)) clientResearchSample = now;
        clientResearchVisualState = nextResearch;
        if (clientVisualInitialized && nextFormed && nextCompletion > clientCompletionTick
                && (Double.isNaN(clientPulseStarted) || now - clientPulseStarted >= 20)) clientPulseStarted = now;
        changed |= clientRecipeProgress != nextProgress || clientRecipeDuration != nextDuration
                || clientCompletionTick != nextCompletion;
        clientRecipeProgress = nextProgress;
        clientRecipeDuration = nextDuration;
        clientProgressSample = now;
        clientCompletionTick = nextCompletion;
        clientVisualInitialized = true;
        changed |= clientStructureFormed != nextFormed || clientRunning != nextRunning;
        clientStructureFormed = nextFormed;
        clientRunning = nextRunning;
        changed |= machineEffects.read(data);
        return changed;
    }

    private record RecipeSelection(MatterFabricationRecipeInput input,
            RecipeHolder<MatterFabricationRecipe> holder) {
    }

    public enum ProcessingState {
        IDLE,
        STRUCTURE_INCOMPLETE,
        NETWORK_OFFLINE,
        NO_RECIPE,
        OUTPUT_BLOCKED,
        WAITING_POWER,
        DISMANTLING,
        RUNNING,
        WAITING_CATALYST
    }
}
