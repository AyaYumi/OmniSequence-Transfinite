package com.atir.molecularmanipulator.integration.megacells;

import appeng.api.config.Actionable;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityAdmission;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityRequest;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCpuDispatchHost;
import gripe._90.megacells.misc.DecompressionPattern;
import gripe._90.megacells.misc.DecompressionService;
import java.math.BigInteger;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

public final class MegaCellsDecompression {
    private static final boolean SUPPORTED = ModList.get() != null && ModList.get().getModContainerById("megacells")
            .filter(mod -> mod.getModInfo().getVersion().toString().equals("4.11.0")).isPresent();

    private MegaCellsDecompression() {}

    public static @Nullable OmniCapacityAdmission prepare(OmniCapacityRequest request, OmniCpuDispatchHost cpu) {
        if (!SUPPORTED || request.provider().getClass() != DecompressionService.class
                || request.pattern().getClass() != DecompressionPattern.class) return null;

        var pattern = request.pattern();
        var output = pattern.getPrimaryOutput();
        if (request.unitOutputs().size() != 1 || request.unitOutputs().get(output.what()) != output.amount()) return null;

        // In 4.11.0 this service converts an input solely by queuing its declared output.
        // Deliver a whole batch to the staged job so its stock and remaining work are saved together.
        return new OmniCapacityAdmission() {
            @Override public BigInteger maximumCrafts() { return request.maximumCrafts(); }
            @Override public boolean acceptsPartial() { return false; }

            @Override public BigInteger submit(BigInteger crafts) {
                if (!request.provider().getAvailablePatterns().contains(pattern)) return BigInteger.ZERO;
                var amount = BigInteger.valueOf(output.amount()).multiply(crafts);
                var accepted = cpu.omniDispatch$insertExact(request.jobId(), output.what(), amount, Actionable.MODULATE);
                if (accepted.signum() == 0) return BigInteger.ZERO;
                if (!accepted.equals(amount)) throw new IllegalStateException("Partial decompression output transfer");
                return crafts;
            }
        };
    }
}
