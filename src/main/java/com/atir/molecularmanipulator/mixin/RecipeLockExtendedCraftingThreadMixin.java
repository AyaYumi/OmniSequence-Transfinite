package com.atir.molecularmanipulator.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.util.inv.AppEngInternalInventory;
import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Shared executor for ExtendedAE's extended molecular assembler and matrix craft core. */
@Mixin(targets = "com.glodblock.github.extendedae.common.me.CraftingThread", remap = false)
public abstract class RecipeLockExtendedCraftingThreadMixin {
    @Shadow @Final protected AEBaseBlockEntity host;
    @Shadow @Final protected AppEngInternalInventory gridInv;
    @Shadow protected IMolecularAssemblerSupportedPattern myPlan;
    @Shadow private ItemStack myPattern;
    @Shadow protected boolean isAwake;

    @Unique private static final String recipeLock$ADMITTED_CRAFT = "molecularmanipulator:admitted_craft";
    @Unique private IMolecularAssemblerSupportedPattern recipeLock$admittedPlan;
    @Unique private ItemStack recipeLock$restoringAdmission = ItemStack.EMPTY;

    @WrapMethod(method = "acceptJob")
    private boolean recipeLock$beforeAccept(IPatternDetails pattern, KeyCounter[] inputs, Direction side,
            Operation<Boolean> original) {
        var level = this.host.getLevel();
        if (level == null || level.isClientSide()) {
            return false;
        }
        if (RecipeLocks.hasRules(level) && !RecipeLocks.allowedPattern(this.host, pattern)) {
            return false;
        }
        try (var scope = RecipeExecutionContext.open(this.host)) {
            boolean accepted = original.call(pattern, inputs, side);
            if (accepted) {
                this.recipeLock$admittedPlan = this.myPlan;
                this.recipeLock$restoringAdmission = ItemStack.EMPTY;
                this.host.saveChanges();
            }
            return accepted;
        }
    }

    @WrapMethod(method = "tick")
    private TickRateModulation recipeLock$beforeCachedExecution(int cards, int elapsed,
            Operation<TickRateModulation> original) {
        var level = this.host.getLevel();
        if (level == null || level.isClientSide()) {
            return TickRateModulation.SLEEP;
        }
        if (this.recipeLock$admittedPlan != this.myPlan) {
            this.recipeLock$admittedPlan = null;
        }
        if (!this.gridInv.getStackInSlot(9).isEmpty()) {
            // The native early return ejects completed output/remainders without starting another job.
            this.recipeLock$admittedPlan = null;
            this.recipeLock$restoringAdmission = ItemStack.EMPTY;
        } else if (this.myPlan != null && this.isAwake && this.recipeLock$admittedPlan == null) {
            // Unmarked restored jobs still need live admission, before any power/progress change.
            if (RecipeLocks.hasRules(level) && !RecipeLocks.allowedPattern(this.host, this.myPlan)) {
                return TickRateModulation.SLOWER;
            }
            this.recipeLock$admittedPlan = this.myPlan;
            this.host.saveChanges();
        }
        try (var scope = RecipeExecutionContext.open(this.host)) {
            return original.call(cards, elapsed);
        }
    }

    // Matrix threads can use cached output, bypassing assemblePattern inside this virtual call.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/glodblock/github/extendedae/common/me/CraftingThread;onCraftingDone()Lappeng/api/networking/ticking/TickRateModulation;"))
    private TickRateModulation recipeLock$consumeAdmissionOnCompletion(@Coerce Object thread,
            Operation<TickRateModulation> original) {
        try {
            return original.call(thread);
        } finally {
            this.recipeLock$admittedPlan = null;
            this.recipeLock$restoringAdmission = ItemStack.EMPTY;
            this.host.saveChanges();
        }
    }

    @WrapMethod(method = "writeNBT")
    private void recipeLock$writeAdmission(ValueOutput data, Operation<Void> original) {
        this.recipeLock$bindRestoredAdmission();
        original.call(data);
        var pattern = this.recipeLock$admittedPlan != null && this.recipeLock$admittedPlan == this.myPlan
                ? this.myPlan.getDefinition().toStack() : this.recipeLock$restoringAdmission;
        if (!pattern.isEmpty() && this.gridInv.getStackInSlot(9).isEmpty()) {
            // Stored inside this thread's native #ctN/myPlan tag; the host saves its input grid alongside it.
            data.store(recipeLock$ADMITTED_CRAFT, ItemStack.CODEC, pattern);
        }
    }

    @WrapMethod(method = "readNBT")
    private void recipeLock$readAdmission(ValueInput data, Operation<Void> original) {
        this.recipeLock$admittedPlan = null;
        this.recipeLock$restoringAdmission = ItemStack.EMPTY;
        original.call(data);
        this.recipeLock$restoringAdmission = data.read(recipeLock$ADMITTED_CRAFT, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.recipeLock$bindRestoredAdmission();
    }

    @WrapMethod(method = "recalculatePlan")
    private void recipeLock$afterPlanChange(Operation<Void> original) {
        original.call();
        this.recipeLock$bindRestoredAdmission();
    }

    @Unique
    private void recipeLock$bindRestoredAdmission() {
        if (this.recipeLock$admittedPlan != this.myPlan) {
            this.recipeLock$admittedPlan = null;
        }
        if (this.recipeLock$restoringAdmission.isEmpty()) {
            return;
        }
        if (this.myPlan != null) {
            if (ItemStack.matches(this.recipeLock$restoringAdmission, this.myPlan.getDefinition().toStack())) {
                this.recipeLock$admittedPlan = this.myPlan;
            }
            this.recipeLock$restoringAdmission = ItemStack.EMPTY;
        } else if (this.host.getLevel() != null || !ItemStack.matches(this.recipeLock$restoringAdmission, this.myPattern)) {
            // readNBT can precede level attachment AND, in the matrix host, input-inventory restoration.
            // Only the exact still-pending saved plan can bind once; failed/replaced plans lose the marker.
            this.recipeLock$restoringAdmission = ItemStack.EMPTY;
        }
    }
}
