package com.atir.molecularmanipulator.integration.eco;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Binary contract checks against the actual AE2/ECO JARs used by this optional integration. */
class EcoOmniPlanWiringTest {
    private static final String MIXINS = "com/atir/molecularmanipulator/mixin/";
    private static final String CPU = "appeng/crafting/execution/CraftingCpuLogic";
    private static final String RUNTIME = "cn/dancingsnow/neoecoae/crafting/execution/ECOExecutionRuntime";

    @Test void bothAeExtractionsAndAllAcceptancePathsReachThePlanHooks() throws IOException {
        var base = type(CPU);
        var execute = method(base, "executeCrafting");
        assertEquals(2, calls(execute, "extractPatternInputs").size(), "AE2 extracts at task start and after acceptance");
        assertEquals(2, calls(execute, "insert").stream().filter(call -> call.owner.endsWith("ListCraftingInventory")).count());
        var nativeCpu = type(MIXINS + "CraftingCpuLogicMixin");
        var nativeExtraction = method(nativeCpu, "molecularmanipulator$extractNativeInputs");
        assertFalse(calls(nativeExtraction, "ecoOmni$guard").isEmpty());
        assertFalse(calls(nativeExtraction, "ecoOmni$extract").isEmpty());
        var nativePush = method(nativeCpu, "molecularmanipulator$pushNativeRecipe");
        assertFalse(calls(nativePush, "ecoOmni$pushProvider").isEmpty());
        assertEquals(1, calls(nativePush, "ecoOmni$accepted").size());
        assertFalse(calls(method(nativeCpu, "molecularmanipulator$nativeCandidates"), "ecoOmni$candidates").isEmpty());

        var capacity = type("com/atir/molecularmanipulator/crafting/dispatch/OmniCapacityDispatcher");
        var preview = method(capacity, "extract");
        assertFalse(calls(preview, "ecoOmni$guard").isEmpty());
        assertFalse(calls(preview, "ecoOmni$previewExtract").isEmpty());
        assertFalse(calls(preview, "ecoOmni$limit").isEmpty());
        assertFalse(calls(method(capacity, "prepare"), "ecoOmni$prepareBatch").isEmpty());
        assertTrue(capacity.methods.stream().anyMatch(value -> !calls(value, "ecoOmni$accepted").isEmpty()));

        var optional = type(MIXINS + "EcoCpuDispatchMixin");
        assertTrue(optional.methods.stream().allMatch(value -> calls(value, "executeCrafting").isEmpty()));
    }

    @Test void ecoWorkerRoutesRegularAndExactEjectionsButNotCancellationRefunds() throws IOException {
        var worker = type("cn/dancingsnow/neoecoae/crafting/execution/worker/ECOCraftingThread");
        var regular = calls(method(worker, "ejectAllAndCollectRemainder"), "insert");
        assertEquals(1, regular.size());
        assertEquals("appeng/api/storage/MEStorage", regular.getFirst().owner);
        assertEquals("(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)J",
                regular.getFirst().desc);
        var exact = calls(method(worker, "ejectOutputs"), "drainExact");
        assertEquals(1, exact.size());
        assertEquals("cn/dancingsnow/neoecoae/crafting/execution/worker/ECOExactVirtualLedger", exact.getFirst().owner);
        assertEquals("(ZLjava/util/function/BiFunction;Ljava/lang/Runnable;)Z", exact.getFirst().desc);
        var mixin = type(MIXINS + "EcoCpuDispatchOutputMixin");
        assertEquals(2, mixin.methods.stream()
                .mapToInt(method -> calls(method, "molecularmanipulator$routeEcoOutput").size()).sum());
    }

    @Test void sharedCpuAndHookDescriptorsHaveNoEcoImplementationClassDependency() throws IOException {
        for (var name : List.of(MIXINS + "CraftingCpuLogicMixin",
                "com/atir/molecularmanipulator/integration/eco/EcoOmniPlanCpuAccess")) {
            var reader = reader(name);
            for (int index = 1; index < reader.getItemCount(); index++) {
                if (reader.getItem(index) == 0 || reader.readByte(reader.getItem(index) - 1) != 7) continue;
                var dependency = reader.readUTF8(reader.getItem(index), new char[reader.getMaxStringLength()]);
                assertFalse(dependency.startsWith("cn/dancingsnow/neoecoae/"), name + " links " + dependency);
            }
        }
    }

    @Test void sharedCpuClassCanLoadWithAllEcoImplementationClassesUnavailable() throws Exception {
        com.atir.molecularmanipulator.WithoutEcoProbe.run(WithoutEco.class);
    }

    public static final class WithoutEco {
        public static void main(String[] args) throws Exception {
            var loader = WithoutEco.class.getClassLoader();
            var shared = Class.forName(MIXINS.replace('/', '.') + "CraftingCpuLogicMixin", false, loader);
            assertTrue(java.util.Arrays.stream(shared.getInterfaces()).anyMatch(type -> type.getSimpleName().equals("EcoOmniPlanCpuAccess")));
            assertThrows(ClassNotFoundException.class, () -> loader.loadClass(RUNTIME.replace('/', '.')));
        }
    }

    @Test void optionalWrapsAndRuntimeBindingsMatchTheInstalledBinarySignatures() throws IOException {
        var cpu = type(CPU);
        var optional = type(MIXINS + "EcoOmniCpuPlanMixin");
        int checkedWrappers = 0;
        for (var handler : optional.methods) {
            var annotations = new ArrayList<org.objectweb.asm.tree.AnnotationNode>();
            if (handler.invisibleAnnotations != null) annotations.addAll(handler.invisibleAnnotations);
            if (handler.visibleAnnotations != null) annotations.addAll(handler.visibleAnnotations);
            for (var annotation : annotations) {
                if (!annotation.desc.endsWith("/WrapMethod;")) continue;
                checkedWrappers++;
                for (int index = 0; index < annotation.values.size(); index += 2) {
                    if (!annotation.values.get(index).equals("method")) continue;
                    @SuppressWarnings("unchecked") var names = (List<String>) annotation.values.get(index + 1);
                    for (var name : names) assertNotNull(method(cpu, name));
                }
            }
        }
        assertTrue(checkedWrappers >= 6, "Every optional lifecycle wrapper must be checked");
        var runtime = type(RUNTIME);
        assertEquals("(ILjava/util/Map;)J", method(runtime, "taskRemaining").desc);
        assertEquals("(L" + RUNTIME + "$DispatchCandidate;Ljava/math/BigInteger;)Ljava/math/BigInteger;",
                method(runtime, "exactAllowance").desc);
        assertTrue(runtime.methods.stream().anyMatch(value -> value.name.equals("fromNBT")
                && value.desc.equals("(Lcn/dancingsnow/neoecoae/crafting/planner/result/ECOExecutionPlan;Ljava/util/Map;"
                        + "[Lcn/dancingsnow/neoecoae/crafting/execution/ExecutingCraftingJob$TaskProgress;"
                        + "Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)L" + RUNTIME + ";")));
    }

    private static List<MethodInsnNode> calls(MethodNode method, String name) {
        var result = new ArrayList<MethodInsnNode>();
        for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call && call.name.equals(name)) result.add(call);
        return result;
    }
    private static MethodNode method(ClassNode type, String name) {
        return type.methods.stream().filter(value -> value.name.equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError(type.name + "." + name + " is missing"));
    }
    private static ClassReader reader(String name) throws IOException {
        try (var resource = EcoOmniPlanWiringTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(resource, name);
            return new ClassReader(resource);
        }
    }
    private static ClassNode type(String name) throws IOException {
        var result = new ClassNode();
        reader(name).accept(result, 0);
        return result;
    }
}
