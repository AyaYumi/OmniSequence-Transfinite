package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.config.LockCraftingMode;
import appeng.api.config.Settings;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.helpers.patternprovider.PatternProviderTarget;
import appeng.parts.crafting.PatternProviderPart;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityAdmission;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityRequest;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityTarget;
import com.atir.molecularmanipulator.integration.ae2.PatternInputCapacity;
import com.atir.molecularmanipulator.integration.ae2.PatternProviderSendQueue;
import com.atir.molecularmanipulator.integration.extendedaeplus.ExtendedAEPlusVirtualCrafting;
import com.atir.molecularmanipulator.item.RecoveredPatternInputItem;
import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.glodblock.github.extendedae.common.parts.PartExPatternProvider;
import com.glodblock.github.extendedae.common.tileentities.TileExMolecularAssembler;
import com.glodblock.github.extendedae.common.tileentities.TileExPatternProvider;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

@Mixin(value = PatternProviderLogic.class, remap = false)
public abstract class PatternProviderLogicMixin implements OmniCapacityTarget, PatternProviderSendQueue {
    @Unique private static final Direction[] NEIGHBOR_SIDES = Direction.values();
    @Unique private static final String LEGACY_REFUND_TAG = "molecularmanipulatorLegacyBatchRefund";

    // AE2 now writes direction names. Only valid legacy ids may resume a queued transfer.
    @Unique private static final Codec<Direction> molecularmanipulator$sendSide = Codec.withAlternative(
            Direction.CODEC, Codec.intRange(0, 5).xmap(Direction::from3DDataValue, Direction::get3DDataValue));

    @Shadow @Final private List<GenericStack> sendList;
    @Shadow @Final private List<IPatternDetails> patterns;
    @Shadow @Final private IManagedGridNode mainNode;
    @Shadow @Final private IActionSource actionSource;
    @Shadow @Final private PatternProviderLogicHost host;
    @Shadow private Direction sendDirection;
    @Shadow public abstract void saveChanges();

    @Unique private @Nullable List<GenericStack> molecularmanipulator$legacyRefund;
    @Unique private long molecularmanipulator$sendQueueRevision;
    @Unique private IGrid molecularmanipulator$singleGrid;

    @Unique
    private List<GenericStack> molecularmanipulator$refunds() {
        return molecularmanipulator$legacyRefund == null ? List.of() : molecularmanipulator$legacyRefund;
    }

    @Shadow
    private PatternProviderTarget findAdapter(Direction direction) {
        throw new AssertionError();
    }

    @Shadow
    private Set<Direction> getActiveSides() {
        throw new AssertionError();
    }

    @Override
    public boolean omniDispatch$hasPendingSend(Direction direction) {
        return sendDirection == direction && !sendList.isEmpty();
    }

    @Unique
    private boolean molecularmanipulator$usesAdjacentTargets() {
        if (((Object) this).getClass() != PatternProviderLogic.class) return false;
        var type = host.getClass();
        return type == PatternProviderBlockEntity.class || type == PatternProviderPart.class
                || type == TileExPatternProvider.class || type == PartExPatternProvider.class;
    }

    @Override
    public boolean omniDispatch$withSingleGuard(ICraftingService source, BooleanSupplier push) {
        if (!molecularmanipulator$usesAdjacentTargets()) return push.getAsBoolean();
        var grid = mainNode.getGrid();
        if (grid == null || grid.getCraftingService() != source) return false;
        var previous = molecularmanipulator$singleGrid;
        molecularmanipulator$singleGrid = grid;
        try {
            return push.getAsBoolean();
        } finally {
            molecularmanipulator$singleGrid = previous;
        }
    }

    // AE2 has chosen a face and simulated one recipe. Returning false here keeps its
    // round-robin loop running. Draining a previously owned sendList never enters this hook.
    @ModifyExpressionValue(method = "pushPattern", at = @At(value = "INVOKE",
            target = "Lappeng/helpers/patternprovider/PatternProviderLogic;adapterAcceptsAll(Lappeng/helpers/patternprovider/PatternProviderTarget;[Lappeng/api/stacks/KeyCounter;)Z"))
    private boolean molecularmanipulator$singleFaceAvailable(boolean fits, @Local Direction direction,
            @Local BlockEntity machine) {
        if (!fits || molecularmanipulator$singleGrid == null) return fits;
        if (machine.isRemoved() || mainNode.getGrid() != molecularmanipulator$singleGrid
                || !(machine.getLevel() instanceof ServerLevel level)) return false;
        var pos = machine.getBlockPos().relative(direction);
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return !molecularmanipulator$destinationBusy(level, pos, state,
                molecularmanipulator$chestPartner(pos, state), new BlockPos.MutableBlockPos());
    }

    @Override
    public @Nullable OmniCapacityAdmission omniDispatch$prepareTarget(OmniCapacityRequest request) {
        var grid = mainNode.getGrid();
        return grid == null ? OmniCapacityAdmission.UNAVAILABLE : omniDispatch$prepareTarget(request, grid.getCraftingService());
    }

    @Override
    public @Nullable OmniCapacityAdmission omniDispatch$prepareTarget(OmniCapacityRequest request, ICraftingService source) {
        var provider = (PatternProviderLogic) (Object) this;
        if (request.provider() != provider || !molecularmanipulator$usesAdjacentTargets()) return null;
        var machine = host.getBlockEntity();
        var grid = mainNode.getGrid();
        if (!(machine.getLevel() instanceof ServerLevel level) || !(request.level() instanceof ServerLevel cpuLevel)
                || cpuLevel.getServer() != level.getServer() || machine.isRemoved()
                || grid == null || grid.getCraftingService() != source) {
            return OmniCapacityAdmission.UNAVAILABLE;
        }
        if (!molecularmanipulator$ready(provider, request.pattern())) return OmniCapacityAdmission.UNAVAILABLE;
        if (!molecularmanipulator$canBatch(provider) || request.unitRemainders() == null
                || !request.unitRemainders().isEmpty()
                || !(request.pattern() instanceof AEProcessingPattern processing)
                || processing.getClass() != AEProcessingPattern.class
                || !processing.supportsPushInputsToExternalInventory()) return null;

        var unitInputs = molecularmanipulator$unitInputs(processing, request);
        if (unitInputs == null) return null;
        if (!molecularmanipulator$allowedPattern(machine, processing, level)) return OmniCapacityAdmission.UNAVAILABLE;
        var requestedCopies = request.maximumCrafts();
        if (requestedCopies.signum() <= 0) return OmniCapacityAdmission.UNAVAILABLE;
        // EAEP's virtual crafting card hooks PatternProviderLogic.pushPattern on the final
        // push. Keep the last copy on the standard pushPattern path while still batching ahead.
        long boundedCopies = ExtendedAEPlusVirtualCrafting.batchCap(
                provider, requestedCopies, molecularmanipulator$queueableCopies(processing, requestedCopies));
        if (boundedCopies <= 0) return null;

        long bestCopies = 0;
        Direction bestSide = null;
        BlockPos bestPosition = null;
        BlockState bestState = null;
        BlockEntity bestEntity = null;
        boolean unproven = false;
        var origin = machine.getBlockPos();
        var activeSides = getActiveSides();
        var cursor = new BlockPos.MutableBlockPos();
        try (var scope = RecipeExecutionContext.open(machine)) {
            int dedicatedSides = molecularmanipulator$dedicatedSides(level, origin, activeSides, processing);
            if (dedicatedSides < 0) return null;
            for (var side : activeSides) {
                if ((dedicatedSides & (1 << side.ordinal())) != 0) continue;
                cursor.setWithOffset(origin, side);
                if (!level.hasChunkAt(cursor)) continue;
                var state = level.getBlockState(cursor);
                var partner = molecularmanipulator$chestPartner(cursor, state);
                if (partner != null && !level.hasChunkAt(partner)) {
                    unproven = true;
                    continue;
                }
                var target = findAdapter(side);
                if (target == null) continue;
                var position = cursor.immutable();
                if (molecularmanipulator$destinationBusy(level, position, state, partner, cursor)) continue;

                var entity = level.getBlockEntity(position);
                long copies = Math.min(boundedCopies, PatternInputCapacity.limit(level, position, side.getOpposite(),
                        entity, target, unitInputs, boundedCopies));
                if (copies < 0) {
                    unproven = true;
                } else if (copies > bestCopies) {
                    bestCopies = copies;
                    bestSide = side;
                    bestPosition = position;
                    bestState = state;
                    bestEntity = entity;
                    if (bestCopies == boundedCopies) break;
                }
            }
        }
        if (bestSide == null) return unproven ? null : OmniCapacityAdmission.UNAVAILABLE;

        var side = bestSide;
        var position = bestPosition;
        var targetState = bestState;
        var targetEntity = bestEntity;
        var maximum = BigInteger.valueOf(bestCopies);
        return new OmniCapacityAdmission() {
            private boolean submitted;

            @Override public BigInteger maximumCrafts() { return maximum; }

            @Override public boolean acceptsPartial() { return false; }

            @Override
            public BigInteger submit(BigInteger crafts) {
                if (submitted) return BigInteger.ZERO;
                submitted = true;
                if (crafts.signum() <= 0 || crafts.compareTo(maximum) > 0) return BigInteger.ZERO;
                return molecularmanipulator$enqueue(provider, processing, machine, level, grid, side, position,
                        targetState, targetEntity, unitInputs, crafts.longValue()) ? crafts : BigInteger.ZERO;
            }
        };
    }

    @Unique
    private boolean molecularmanipulator$enqueue(PatternProviderLogic provider, IPatternDetails pattern,
            BlockEntity machine, ServerLevel level, IGrid grid, Direction side, BlockPos position, BlockState targetState,
            @Nullable BlockEntity targetEntity, List<GenericStack> unitInputs, long crafts) {
        if (machine.isRemoved() || machine.getLevel() != level || mainNode.getGrid() != grid || !molecularmanipulator$ready(provider, pattern)
                || !molecularmanipulator$canBatch(provider) || !molecularmanipulator$allowedPattern(machine, pattern, level)
                || !molecularmanipulator$sameTarget(level, position, targetState, targetEntity)) return false;

        var activeSides = getActiveSides();
        if (!activeSides.contains(side)) return false;
        var partner = molecularmanipulator$chestPartner(position, targetState);
        var cursor = new BlockPos.MutableBlockPos();
        if (molecularmanipulator$destinationBusy(level, position, targetState, partner, cursor)) return false;
        try (var scope = RecipeExecutionContext.open(machine)) {
            int dedicatedSides = molecularmanipulator$dedicatedSides(level, machine.getBlockPos(), activeSides, pattern);
            if (dedicatedSides < 0 || (dedicatedSides & (1 << side.ordinal())) != 0) return false;
            var target = findAdapter(side);
            if (target == null || PatternInputCapacity.limit(level, position, side.getOpposite(),
                    targetEntity, target, unitInputs, crafts) != crafts) return false;
        }
        // Capability callbacks can run code from other mods before the queue transfer.
        if (machine.isRemoved() || mainNode.getGrid() != grid || !molecularmanipulator$ready(provider, pattern) || !molecularmanipulator$canBatch(provider)
                || !molecularmanipulator$sameTarget(level, position, targetState, targetEntity)
                || molecularmanipulator$destinationBusy(level, position, targetState, partner, cursor)) return false;

        // Publish the whole reservation to AE2's durable queue before invoking save or tick callbacks.
        for (int i = 0; i < unitInputs.size(); i++) {
            var stack = unitInputs.get(i);
            sendList.add(crafts == 1 ? stack : new GenericStack(stack.what(), stack.amount() * crafts));
        }
        sendDirection = side;
        saveChanges();
        mainNode.ifPresent((currentGrid, node) -> currentGrid.getTickManager().alertDevice(node));
        return true;
    }

    @Unique
    private boolean molecularmanipulator$ready(PatternProviderLogic provider, IPatternDetails pattern) {
        return sendList.isEmpty() && molecularmanipulator$refunds().isEmpty() && mainNode.isActive()
                && patterns.contains(pattern) && provider.getCraftingLockedReason() == LockCraftingMode.NONE;
    }

    @Unique
    private static boolean molecularmanipulator$canBatch(PatternProviderLogic provider) {
        return !provider.isBlocking()
                && provider.getConfigManager().getSetting(Settings.LOCK_CRAFTING_MODE) == LockCraftingMode.NONE;
    }

    @Unique
    private static boolean molecularmanipulator$allowedPattern(BlockEntity machine, IPatternDetails pattern,
            ServerLevel level) {
        return !RecipeLocks.hasRules(level) || RecipeLocks.allowedPattern(machine, pattern);
    }

    @Unique
    private static @Nullable List<GenericStack> molecularmanipulator$unitInputs(AEProcessingPattern pattern,
            OmniCapacityRequest request) {
        var holders = request.unitInputs();
        var inputs = pattern.getInputs();
        var outputs = request.unitOutputs();
        if (holders == null || holders.length == 0 || holders.length != inputs.length || outputs == null) return null;
        for (var output : pattern.getOutputs()) {
            if (outputs.get(output.what()) <= 0) return null;
        }

        var sparse = pattern.getSparseInputs();
        if (holders.length == 1) {
            var key = molecularmanipulator$matchHolder(inputs[0], holders[0], outputs);
            if (key == null) return null;
            long amount = inputs[0].getMultiplier();
            long remaining = amount;
            GenericStack first = null;
            for (var stack : sparse) {
                if (stack == null) continue;
                if (!key.equals(stack.what()) || stack.amount() <= 0 || stack.amount() > remaining) return null;
                if (first == null) first = stack;
                remaining -= stack.amount();
            }
            if (first == null || remaining != 0) return null;
            return List.of(first.amount() == amount ? first : new GenericStack(key, amount));
        }

        // AE2 uses the holder order when there are no holes or repeated keys and the sparse slots otherwise.
        var remaining = sparse.size() == holders.length ? null : new Object2LongOpenHashMap<AEKey>(holders.length);
        var ordered = new ArrayList<GenericStack>(sparse.size());
        for (int i = 0; i < holders.length; i++) {
            var key = molecularmanipulator$matchHolder(inputs[i], holders[i], outputs);
            if (key == null) return null;
            long amount = inputs[i].getMultiplier();
            if (remaining == null) {
                var stack = sparse.get(i);
                if (stack == null || !key.equals(stack.what()) || stack.amount() != amount) return null;
                ordered.add(stack);
            } else if (remaining.put(key, amount) != 0) {
                return null;
            }
        }
        if (remaining == null) return ordered;
        for (var stack : sparse) {
            if (stack == null) continue;
            var key = stack.what();
            long available = remaining.getLong(key);
            long amount = stack.amount();
            if (amount <= 0 || amount > available) return null;
            if (amount == available) remaining.removeLong(key);
            else remaining.put(key, available - amount);
            ordered.add(stack);
        }
        return remaining.isEmpty() ? ordered : null;
    }

    @Unique
    private static @Nullable AEKey molecularmanipulator$matchHolder(@Nullable IPatternDetails.IInput input,
            @Nullable KeyCounter holder, KeyCounter outputs) {
        if (input == null || holder == null || holder.size() != 1) return null;
        var possible = input.getPossibleInputs();
        if (possible == null || possible.length != 1 || possible[0] == null || possible[0].amount() != 1) return null;
        var actual = holder.getFirstEntry();
        if (actual == null || actual.getLongValue() <= 0 || actual.getLongValue() != input.getMultiplier()) return null;
        var key = actual.getKey();
        return possible[0].what().equals(key) && outputs.get(key) == 0 && input.getRemainingKey(key) == null
                ? key : null;
    }

    @Unique
    private static long molecularmanipulator$queueableCopies(AEProcessingPattern pattern, BigInteger requested) {
        // AE2 combines repeated occurrences of a key in one input. Each scaled amount must fit in a long.
        long largestInput = 1;
        for (var input : pattern.getInputs()) largestInput = Math.max(largestInput, input.getMultiplier());
        long queueLimit = Long.MAX_VALUE / largestInput;
        return requested.bitLength() > 63 ? queueLimit : Math.min(requested.longValue(), queueLimit);
    }

    @Unique
    private static int molecularmanipulator$dedicatedSides(ServerLevel level, BlockPos origin,
            Set<Direction> sides, IPatternDetails pattern) {
        int dedicatedSides = 0;
        for (var side : sides) {
            var position = origin.relative(side);
            if (!level.hasChunkAt(position)) continue;
            var target = ICraftingMachine.of(level, position, side.getOpposite());
            if (target == null || !target.acceptsPlans()) continue;
            // Both assemblers reject a processing pattern before touching its inputs. AE2 then skips
            // that face, including its inventory, and still tries the other external targets.
            if (pattern instanceof IMolecularAssemblerSupportedPattern
                    || target.getClass() != MolecularAssemblerBlockEntity.class && target.getClass() != TileExMolecularAssembler.class) {
                return -1;
            }
            dedicatedSides |= 1 << side.ordinal();
        }
        return dedicatedSides;
    }

    @Unique
    private static boolean molecularmanipulator$sameTarget(ServerLevel level, BlockPos position, BlockState state,
            @Nullable BlockEntity entity) {
        return level.hasChunkAt(position) && level.getBlockState(position) == state
                && level.getBlockEntity(position) == entity;
    }

    @Unique
    private static @Nullable BlockPos molecularmanipulator$chestPartner(BlockPos position, BlockState state) {
        return (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                        ? position.relative(ChestBlock.getConnectedDirection(state)) : null;
    }

    @Unique
    private boolean molecularmanipulator$destinationBusy(ServerLevel level, BlockPos position, BlockState state,
            @Nullable BlockPos partner, BlockPos.MutableBlockPos cursor) {
        if (molecularmanipulator$neighborQueue(level, position, cursor)) return true;
        if (partner == null) return false;
        if (!level.hasChunkAt(partner)) return true;
        var other = level.getBlockState(partner);
        return other.is(state.getBlock()) && other.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE).getOpposite()
                && other.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING)
                && molecularmanipulator$neighborQueue(level, partner, cursor);
    }

    @Unique
    private boolean molecularmanipulator$neighborQueue(ServerLevel level, BlockPos destination,
            BlockPos.MutableBlockPos cursor) {
        for (var outward : NEIGHBOR_SIDES) {
            cursor.setWithOffset(destination, outward);
            if (!level.hasChunkAt(cursor)) continue;
            var neighbor = level.getBlockEntity(cursor);
            if (neighbor == null || neighbor.isRemoved()) continue;
            var toward = outward.getOpposite();
            if (neighbor instanceof PatternProviderLogicHost peer && molecularmanipulator$peerSending(peer, toward)) {
                return true;
            }
            if (neighbor instanceof CableBusBlockEntity cable
                    && cable.getPart(toward) instanceof PatternProviderLogicHost peer
                    && molecularmanipulator$peerSending(peer, toward)) return true;
        }
        return false;
    }

    @Unique
    private boolean molecularmanipulator$peerSending(PatternProviderLogicHost peer, Direction toward) {
        return peer != host && peer.getLogic() instanceof PatternProviderSendQueue queue
                && queue.omniDispatch$hasPendingSend(toward);
    }

    @Inject(method = "sendStacksOut", at = {
            @At(value = "INVOKE", target = "Ljava/util/ListIterator;remove()V", shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = "Ljava/util/ListIterator;set(Ljava/lang/Object;)V", shift = At.Shift.AFTER)
    })
    private void molecularmanipulator$observeQueueReduction(CallbackInfoReturnable<Boolean> callback) {
        ++molecularmanipulator$sendQueueRevision;
    }

    @WrapMethod(method = "sendStacksOut")
    private boolean molecularmanipulator$persistQueueReduction(Operation<Boolean> original) {
        if (sendList.isEmpty()) return original.call();
        long revision = molecularmanipulator$sendQueueRevision;
        try (var scope = RecipeExecutionContext.open(host.getBlockEntity())) {
            return original.call();
        } finally {
            // Mark partial progress even if a later entry's target throws.
            if (molecularmanipulator$sendQueueRevision != revision) saveChanges();
        }
    }

    @ModifyArg(method = "readFromNBT", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/ValueInput;read(Ljava/lang/String;Lcom/mojang/serialization/Codec;)Ljava/util/Optional;"))
    private Codec<Direction> molecularmanipulator$readSendSide(Codec<Direction> codec) {
        return codec == Direction.CODEC ? molecularmanipulator$sendSide : codec;
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"))
    private void molecularmanipulator$loadLegacyQueue(ValueInput input, CallbackInfo callback) {
        var tag = TagIo.read(input, "molecularmanipulatorSmartQueueVersion", "molecularmanipulatorBatchRecipe",
                LEGACY_REFUND_TAG);
        var registries = input.lookup();
        // The old recipe list stores per-craft metadata. Only AE2's sendList and the
        // separate refund list contain owned materials. Version 2 committed its sendList.
        boolean oldAdaptiveQueue = ((Object) this).getClass() == PatternProviderLogic.class
                && tag.getIntOr("molecularmanipulatorSmartQueueVersion", 0) < 2
                && !tag.getListOrEmpty("molecularmanipulatorBatchRecipe").isEmpty();
        boolean recoverQueue = !sendList.isEmpty() && (oldAdaptiveQueue || sendDirection == null);
        var savedRefund = tag.getListOrEmpty(LEGACY_REFUND_TAG);
        if (savedRefund.isEmpty() && !recoverQueue) {
            molecularmanipulator$legacyRefund = null;
            return;
        }

        var refund = new ArrayList<GenericStack>(savedRefund.size() + (recoverQueue ? sendList.size() : 0));
        for (int index = 0; index < savedRefund.size(); index++) {
            var stack = GenericStack.readTag(TagIo.input(registries, savedRefund.getCompoundOrEmpty(index)));
            if (stack != null && stack.amount() > 0) refund.add(stack);
        }
        if (recoverQueue) {
            refund.addAll(sendList);
            sendList.clear();
            sendDirection = null;
        }
        if (refund.isEmpty()) {
            molecularmanipulator$legacyRefund = null;
        } else {
            molecularmanipulator$legacyRefund = refund;
            mainNode.ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
        }
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"))
    private void molecularmanipulator$saveLegacyRefund(ValueOutput output, CallbackInfo callback) {
        if (molecularmanipulator$refunds().isEmpty()) {
            output.discard(LEGACY_REFUND_TAG);
            return;
        }
        var refund = output.childrenList(LEGACY_REFUND_TAG);
        for (var stack : molecularmanipulator$refunds()) GenericStack.writeTag(refund.addChild(), stack);
    }

    @Inject(method = "hasWorkToDo", at = @At("RETURN"), cancellable = true)
    private void molecularmanipulator$keepTickingForRefund(CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ() && !molecularmanipulator$refunds().isEmpty()) callback.setReturnValue(true);
    }

    @Inject(method = "doWork", at = @At("RETURN"), cancellable = true)
    private void molecularmanipulator$refundLegacyStock(CallbackInfoReturnable<Boolean> callback) {
        if (molecularmanipulator$refunds().isEmpty()) return;
        var grid = mainNode.getGrid();
        if (grid == null) return;
        var storage = grid.getStorageService().getInventory();
        boolean moved = false;
        try {
            for (var it = molecularmanipulator$refunds().listIterator(); it.hasNext();) {
                var stack = it.next();
                long amount = storage.insert(stack.what(), stack.amount(), Actionable.MODULATE, actionSource);
                if (amount >= stack.amount()) {
                    it.remove();
                    moved = true;
                } else if (amount > 0) {
                    it.set(new GenericStack(stack.what(), stack.amount() - amount));
                    moved = true;
                }
            }
        } finally {
            if (moved) saveChanges();
        }
        if (molecularmanipulator$refunds().isEmpty()) molecularmanipulator$legacyRefund = null;
        if (moved && !callback.getReturnValueZ()) callback.setReturnValue(true);
    }

    @WrapOperation(method = "addDrops", at = @At(value = "INVOKE",
            target = "Lappeng/api/stacks/AEKey;addDrops(JLjava/util/List;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void molecularmanipulator$dropQueuedInput(AEKey key, long amount, List<ItemStack> drops,
            Level level, BlockPos pos, Operation<Void> original) {
        RecoveredPatternInputItem.addDrop(key, amount, drops);
    }

    @Inject(method = "addDrops", at = @At("TAIL"))
    private void molecularmanipulator$dropLegacyStock(List<ItemStack> drops, CallbackInfo callback) {
        for (var input : molecularmanipulator$refunds()) {
            RecoveredPatternInputItem.addDrop(input.what(), input.amount(), drops);
        }
    }

    @Inject(method = "clearContent", at = @At("TAIL"))
    private void molecularmanipulator$clearLegacyStock(CallbackInfo callback) {
        molecularmanipulator$legacyRefund = null;
    }
}
