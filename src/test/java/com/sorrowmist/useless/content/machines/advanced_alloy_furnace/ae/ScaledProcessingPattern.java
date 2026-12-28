package com.sorrowmist.useless.content.machines.advanced_alloy_furnace.ae;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import java.util.List;
import net.minecraft.world.level.Level;

/** UselessMod encodes the multiplier in a distinct definition and can pin reusable inputs to one. */
public record ScaledProcessingPattern(IPatternDetails original, long operations, AEItemKey definition,
                                      boolean reusable) implements IPatternDetails {
    public IPatternDetails getOriginal() { return original; }
    public long getOperationsPerPush() { return operations; }
    public AEItemKey getDefinition() { return definition; }
    public IInput[] getInputs() {
        var inputs = original.getInputs().clone();
        for (int i = 0; i < inputs.length; i++) {
            var base = inputs[i];
            inputs[i] = new IInput() {
                public GenericStack[] getPossibleInputs() { return base.getPossibleInputs(); }
                public long getMultiplier() { return base.getMultiplier() * (reusable ? 1 : operations); }
                public boolean isValid(AEKey key, Level level) { return base.isValid(key, level); }
                public AEKey getRemainingKey(AEKey key) { return base.getRemainingKey(key); }
            };
        }
        return inputs;
    }
    public List<GenericStack> getOutputs() {
        return original.getOutputs().stream()
                .map(stack -> new GenericStack(stack.what(), stack.amount() * operations)).toList();
    }
}
