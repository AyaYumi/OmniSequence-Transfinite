package com.atir.molecularmanipulator.research;

import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.me.helpers.MachineSource;
import com.atir.molecularmanipulator.blockentity.MatterFabricationBlockEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;

/** Repeated research with live-stock, all-material admission and durable rollback ownership. */
public final class MatterResearchProgress {
    private final Map<Identifier, Integer> completions = new LinkedHashMap<>();
    private final Map<Identifier, Task> tasks = new LinkedHashMap<>();
    private final Map<Identifier, CompoundTag> unavailablePreparations = new LinkedHashMap<>();
    private final Map<Identifier, CompoundTag> unavailableTasks = new LinkedHashMap<>();
    private final Map<AEItemKey, Long> refunds = new LinkedHashMap<>();
    private final Set<Identifier> autoStart = new java.util.LinkedHashSet<>();
    private final Map<Identifier, Preparation> preparations = new LinkedHashMap<>();
    private final ListTag unavailableRefunds = new ListTag();
    private HolderLookup.Provider registries;
    private String lastError = "";
    private long visualCompletionSerial;
    private Identifier lastVisualCompletion;
    private int lastVisualRound;
    private long permissionRevision;
    private JsonObject cachedLive;
    private Identifier cachedLiveId;
    private Task cachedLiveTask;
    private Object cachedLiveIndex, cachedLiveGrid;
    private int cachedLiveRound;
    private long cachedLiveTick = Long.MIN_VALUE;
    private static final long SEED_FLOOR_CACHE_TICKS = 60L;
    private Map<AEItemKey,Long> preparationStock;
    private Map<net.minecraft.world.item.Item, List<AEItemKey>> preparationKeyIndex;
    private long preparationStockTick=Long.MIN_VALUE;
    private Object preparationStockGrid,preparationStockIndex;
    private Map<AEItemKey, Long> seedFloorCache;
    private long seedFloorCacheTick = Long.MIN_VALUE;
    private Object seedFloorCacheCrafting;
    public long permissionRevision() { return permissionRevision; }

    public Set<Identifier> completed() { return Set.copyOf(completions.keySet()); }
    public int completionCount(Identifier id) { return completions.getOrDefault(id, 0); }
    public boolean hasProgress() { return !completions.isEmpty() || !tasks.isEmpty() || !unavailableTasks.isEmpty()
            || !autoStart.isEmpty() || !preparations.isEmpty() || !unavailablePreparations.isEmpty() || hasRefunds(); }
    public boolean hasStoredMaterials() { return !tasks.isEmpty() || !unavailableTasks.isEmpty() || !autoStart.isEmpty() || !preparations.isEmpty() || !unavailablePreparations.isEmpty() || hasRefunds(); }
    /** Clears material ownership after it has been packed into a dismantled controller. */
    public void clearStoredMaterials() {
        tasks.clear(); unavailableTasks.clear(); refunds.clear(); unavailableRefunds.clear(); autoStart.clear(); preparations.clear(); unavailablePreparations.clear(); lastError = "";cachedLive=null;preparationStock=null;seedFloorCache=null;seedFloorCacheTick=Long.MIN_VALUE;seedFloorCacheCrafting=null;
    }
    private boolean hasRefunds() { return !refunds.isEmpty() || !unavailableRefunds.isEmpty(); }
    public boolean hasTask(Identifier id) { return tasks.containsKey(id); }
    public boolean isPaused(Identifier id) { return tasks.containsKey(id) && tasks.get(id).paused; }

    public boolean isPreparing(Identifier id) { return preparations.containsKey(id) || autoStart.contains(id) || unavailablePreparations.containsKey(id); }
    public boolean isOrderedResearch(Identifier id) { var task = tasks.get(id); return task != null && task.ordered; }

    /** Keep one durable target while repeatedly re-evaluating live stock and CPU requests. */
    public boolean orderMissing(MatterFabricationBlockEntity machine, Identifier id) { return orderMissing(machine,id,false); }
    public boolean orderMissing(MatterFabricationBlockEntity machine, Identifier id, boolean toMaximum) {
        if (!ready(machine) || tasks.containsKey(id) || unavailableTasks.containsKey(id) || unavailablePreparations.containsKey(id) || hasRefunds()) return false;
        var holder = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel()).research(id);
        if (holder == null || !prerequisitesMet(machine, holder.value())) return false;
        int completed = completionCount(id);
        if (completed >= holder.value().depths().size()) return false;
        try {
            registries = machine.getLevel().registryAccess();
            if (!preparations.containsKey(id)) {
                var prep = new Preparation(holder.value(),encode(holder.value(),registries),completed+1,
                        toMaximum ? holder.value().depths().size() : completed+1);
                preparations.put(id,prep); autoStart.add(id); cachedLive = null;
                preparationStock = null;
                seedFloorCache = null;
                machine.saveChanges();
            }
            replenish(machine,id);
            return true;
        } catch(ArithmeticException error) { lastError = "cost_overflow"; return false; }
    }

    private Map<AEItemKey, Long> preparationStock(MatterFabricationBlockEntity machine) {
        long tick = machine.getLevel().getGameTime();
        var grid = machine.getMainNode().getGrid();
        var index = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel());
        if (preparationStock == null || tick != preparationStockTick || grid != preparationStockGrid || index != preparationStockIndex) {
            var matchers = preparations.values().stream().map(prep -> prep.matcher).toList();
            preparationStock = ResearchIngredientIndex.candidateStock(grid.getStorageService().getCachedInventory(), matchers);
            preparationKeyIndex = ResearchIngredientIndex.indexStock(preparationStock);
            preparationStockTick = tick;
            preparationStockGrid = grid;
            preparationStockIndex = index;
        }
        return preparationStock;
    }
    private Map<AEItemKey, Long> orderedSeedFloors(MatterFabricationBlockEntity machine,
            appeng.api.networking.crafting.ICraftingService crafting, Set<AEItemKey> keys) {
        long tick = machine.getLevel().getGameTime();
        if (seedFloorCache == null || seedFloorCacheCrafting != crafting
                || tick < seedFloorCacheTick || tick - seedFloorCacheTick >= SEED_FLOOR_CACHE_TICKS) {
            seedFloorCache = new LinkedHashMap<>();
            seedFloorCacheTick = tick;
            seedFloorCacheCrafting = crafting;
        }
        var result = new LinkedHashMap<AEItemKey, Long>();
        for (var key : keys) {
            long floor = seedFloorCache.computeIfAbsent(key,
                    candidate -> ResearchCycleSeedFloors.seedFloor(crafting, candidate));
            if (floor > 0) result.put(key, floor);
        }
        return result;
    }

    static Map<AEItemKey, Long> deductSeedFloors(Map<AEItemKey, Long> stock, Map<AEItemKey, Long> seedFloors) {
        if (seedFloors == null || seedFloors.isEmpty()) return stock;
        var adjusted = new LinkedHashMap<AEItemKey, Long>(stock.size());
        stock.forEach((key, available) -> {
            long floor = seedFloors.getOrDefault(key, 0L);
            long usable = available > floor ? available - floor : 0L;
            if (usable > 0) adjusted.put(key, usable);
        });
        return adjusted;
    }

    private void replenish(MatterFabricationBlockEntity machine, Identifier id) {
        var prep = preparations.get(id);
        if (prep == null || !ready(machine) || hasRefunds()) return;
        var current = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel()).research(id);
        if (current == null || !prerequisitesMet(machine, current.value())) return;
        var crafting = machine.getMainNode().getGrid().getCraftingService();
        var sharedStock = preparationStock(machine);
        var costs = prep.costs;
        var matches = prep.matcher.matches(sharedStock, preparationKeyIndex);
        var seedFloors = orderedSeedFloors(machine, crafting, matches.keySet());
        var stock = deductSeedFloors(amountsFor(sharedStock, matches.keySet()), seedFloors);
        var reservedMatches = prep.matcher.matches(prep.reserved);
        reservedMatches.forEach((key, rows) -> {
            matches.put(key, rows); stock.merge(key, prep.reserved.get(key), MatterResearchProgress::saturatedAdd);
        });
        var deficits = ResearchMaterialAllocator.deficits(costs.stream().map(MatterResearchRecipe.Cost::count).toList(),
                stock, (row, key) -> matches.get(key).get(row));
        var requested = new LinkedHashMap<AEItemKey,Long>();
        var failures=new LinkedHashMap<AEItemKey,Long>();
        boolean uncraftable=false;
        for(int index=0;index<costs.size();index++) {
            if(deficits.get(index)<=0)continue;
            AEItemKey selected=null;
            for(var example:costs.get(index).ingredient().items().map(net.minecraft.world.item.ItemStack::new).toArray(net.minecraft.world.item.ItemStack[]::new)) {
                var key=AEItemKey.of(example);if(key!=null && crafting.isCraftable(key)){selected=key;break;}
            }
            if(selected==null) {
                var examples=costs.get(index).ingredient().items().map(net.minecraft.world.item.ItemStack::new).toArray(net.minecraft.world.item.ItemStack[]::new);
                if(examples.length>0)failures.merge(AEItemKey.of(examples[0]),deficits.get(index),Math::addExact);
                uncraftable=true;
            } else requested.merge(selected,deficits.get(index),Math::addExact);
        }
        machine.getResearchOrders().reconcile(id,requested);
        failures.forEach((key,amount)->machine.getResearchOrders().reportUncraftable(id,key,amount));
        lastError=uncraftable ? "not_craftable" : "orders_submitted";
        // Pay only after all requirements can be allocated simultaneously, including reserved output.
        if (deficits.stream().allMatch(amount -> amount == 0)) start(machine, id, stock, seedFloors);
    }

    public long acceptOrderedMaterial(MatterFabricationBlockEntity machine, Identifier id, AEItemKey key,
            long amount, Actionable mode) {
        var prep=preparations.get(id);
        if(prep==null || amount<=0)return 0;
        boolean matches=prep.costs.stream().anyMatch(cost -> cost.ingredient().test(key.toStack()));
        if(!matches)return 0;
        long accepted=Math.min(amount,Long.MAX_VALUE-prep.reserved.getOrDefault(key,0L));
        if(mode==Actionable.MODULATE && accepted>0) {
            prep.reserved.merge(key,accepted,Math::addExact); cachedLive=null;machine.saveChanges();
        }
        return accepted;
    }

    public boolean stopPreparation(MatterFabricationBlockEntity machine, Identifier id) {
        if(tasks.containsKey(id) || !isPreparing(id))return false;
        autoStart.remove(id);var prep=preparations.remove(id);
        var unavailable = unavailablePreparations.remove(id);
        if (unavailable != null) unavailable.getListOrEmpty("reserved").forEach(value -> unavailableRefunds.add(value.copy()));
        machine.getResearchOrders().cancel(id);
        if(prep!=null)prep.reserved.forEach((key,amount)->refunds.merge(key,amount,Math::addExact));
        lastError="";cachedLive=null;preparationStock=null;refund(machine);machine.saveChanges();return true;
    }

    public boolean start(MatterFabricationBlockEntity machine, Identifier id) {
        return start(machine, id, null, null);
    }

    private boolean start(MatterFabricationBlockEntity machine, Identifier id, Map<AEItemKey, Long> preparedStock,
            Map<AEItemKey, Long> orderedSeedFloors) {
        if (tasks.containsKey(id)) return resume(machine, id);
        if (!ready(machine) || unavailableTasks.containsKey(id) || unavailablePreparations.containsKey(id) || hasRefunds()) return false;
        var definition = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel()).research(id);
        if (definition == null || !prerequisitesMet(machine, definition.value())) return false;
        int count = completionCount(id);
        if (count >= definition.value().depths().size()) return false;
        try {
            registries = machine.getLevel().registryAccess();
            var prep=preparations.get(id);
            var task=prep==null ? new Task(definition.value(),encode(definition.value(),registries),count+1)
                    :new Task(prep.definition,prep.terms,prep.firstRound,prep.round,true);
            task.legacyStageTerms = prep != null && prep.legacyStageTerms;
            if (!pay(machine, task, prep, preparedStock, orderedSeedFloors)) return false;
            tasks.put(id, task);
            autoStart.remove(id);
            preparations.remove(id);
            if(prep!=null)machine.getResearchOrders().cancel(id);
            cachedLive = null;
            if (preparedStock == null) preparationStock = null;
            lastError = "";
            machine.saveChanges();
            return true;
        } catch (ArithmeticException error) { lastError = "cost_overflow"; return false; }
    }

    public boolean resume(MatterFabricationBlockEntity machine, Identifier id) {
        var task = tasks.get(id);
        if (task == null || task.ordered || !task.paused || !ready(machine) || hasRefunds()) return false;
        var definition = MatterResearchApi.definitions(machine.getLevel()).stream().filter(holder -> holder.id().identifier().equals(id)).findFirst().orElse(null);
        if (definition == null || !prerequisitesMet(machine, definition.value())) return false;
        if (!task.supplied() && !pay(machine, task)) return false;
        refunds.clear(); task.paused = false; lastError = ""; machine.saveChanges(); return true;
    }

    public boolean setPaused(Identifier id, boolean paused) {
        var task = tasks.get(id);
        if (task == null || task.ordered || task.paused == paused || !paused && !task.supplied()) return false;
        task.paused = paused; return true;
    }

    private boolean ready(MatterFabricationBlockEntity machine) {
        return machine.getLevel() != null && !machine.getLevel().isClientSide() && machine.isStructureFormed()
                && !machine.isDismantling() && machine.getMainNode().isActive();
    }
    private boolean prerequisitesMet(MatterFabricationBlockEntity machine, MatterResearchRecipe definition) {
        var index = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel());
        for (var id : definition.prerequisites()) {
            var prerequisite = index.research(id);
            if (prerequisite == null || completionCount(id) < MatterResearchApi.requiredPrerequisiteLevel(definition, prerequisite)) return false;
        }
        return true;
    }

    /** Administrative replacement: end this research's active attempt so it cannot overwrite the assigned count. */
    void setCompletionCount(MatterFabricationBlockEntity machine, Identifier id, int count) {
        if (count == 0) completions.remove(id); else completions.put(id, count);
        permissionRevision++;
        cachedLive = null;
        machine.getResearchOrders().cancel(id);
        preparationStock = null;
        tasks.remove(id);
        autoStart.remove(id);var prep=preparations.remove(id);
        if(prep!=null)prep.reserved.forEach((key,amount)->refunds.merge(key,amount,Math::addExact));
        unavailableTasks.remove(id);
        lastError = "";
    }

    private static Map<AEItemKey, Long> plan(List<MatterResearchRecipe.Cost> costs, ResearchIngredientIndex matcher,
            long[] paid, Map<AEItemKey, Long> stock) {
        var required = new java.util.ArrayList<Long>();
        for (int i = 0; i < costs.size(); i++) required.add(costs.get(i).count() - paid[i]);
        var matches = matcher.matches(stock);
        var relevant = amountsFor(stock, matches.keySet());
        return ResearchMaterialAllocator.plan(required, relevant, (index, key) -> matches.get(key).get(index));
    }

    private static Map<AEItemKey, Long> amountsFor(Map<AEItemKey, Long> stock, Set<AEItemKey> keys) {
        var amounts = new LinkedHashMap<AEItemKey, Long>();
        for (var key : keys) amounts.put(key, stock.get(key));
        return amounts;
    }

    private boolean pay(MatterFabricationBlockEntity machine, Task task) { return pay(machine, task, null, null, null); }
    private boolean pay(MatterFabricationBlockEntity machine, Task task, Preparation prep, Map<AEItemKey, Long> preparedStock,
            Map<AEItemKey, Long> orderedSeedFloors) {
        registries = machine.getLevel().registryAccess();
        var service = machine.getMainNode().getGrid().getStorageService();
        var storage = service.getInventory();
        var source = new MachineSource(machine);
        var matcher = prep == null ? new ResearchIngredientIndex(task.costs) : prep.matcher;
        var sharedStock = preparedStock == null ? null : preparationStock;
        Payment payment;
        try {
            var stock = preparedStock;
            if (stock == null) {
                var candidates = ResearchIngredientIndex.candidateStock(service.getCachedInventory(), List.of(matcher));
                if (prep != null) prep.reserved.forEach((key, amount) -> candidates.merge(key, amount, MatterResearchProgress::saturatedAdd));
                stock = candidates;
            }
            payment = preparePayment(task, prep, matcher, stock, orderedSeedFloors, storage, source);
            if (payment == null) return false;
            preparationStock = null;
            for (var entry : payment.withdrawals.entrySet()) {
                long taken = storage.extract(entry.getKey(), entry.getValue(), Actionable.MODULATE, source);
                if (taken > 0) { refunds.put(entry.getKey(), taken); machine.saveChanges(); }
                if (taken != entry.getValue()) { lastError = "stock_changed"; refund(machine); return false; }
            }
        } catch (RuntimeException error) {
            preparationStock = null;
            lastError = "stock_changed";
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn("Research inventory changed during admission at {}", machine.getBlockPos(), error);
            refund(machine); return false;
        }
        refunds.clear();
        if (sharedStock != null) {
            payment.withdrawals.forEach((key, amount) -> sharedStock.computeIfPresent(key,
                    (ignored, available) -> available - Math.min(available, amount)));
            // Keys stay in the index until the next live read; zero amounts no longer match.
            preparationStock = sharedStock;
        }
        if(prep!=null) {
            var allocated = payment.allocated;
            prep.reserved.forEach((key,amount)-> {long extra=amount-Math.min(amount,allocated.getOrDefault(key,0L));if(extra>0)refunds.merge(key,extra,Math::addExact);});
            prep.reserved.clear();
        }
        for (int i = 0; i < task.paid.length; i++) task.paid[i] = task.costs.get(i).count();
        return true;
    }

    private record Payment(Map<AEItemKey, Long> allocated, Map<AEItemKey, Long> withdrawals) {}

    private Payment preparePayment(Task task, Preparation prep, ResearchIngredientIndex matcher,
            Map<AEItemKey, Long> stock, Map<AEItemKey, Long> orderedSeedFloors, MEStorage storage, MachineSource source) {
        var allocated = plan(task.costs, matcher, task.paid, stock);
        if (allocated == null) { lastError = "insufficient"; return null; }
        var withdrawals = new LinkedHashMap<AEItemKey, Long>();
        for (var entry : allocated.entrySet()) {
            var key = entry.getKey();
            long reserved = prep == null ? 0 : prep.reserved.getOrDefault(key, 0L);
            long needed = entry.getValue() - Math.min(reserved, entry.getValue());
            if (needed == 0) continue;
            long seedFloor = orderedSeedFloors == null ? 0L : orderedSeedFloors.getOrDefault(key, 0L);
            long requiredLive = saturatedAdd(needed, seedFloor);
            if (storage.extract(key, requiredLive, Actionable.SIMULATE, source) < requiredLive) {
                preparationStock = null;
                lastError = "stock_changed";
                return null;
            }
            withdrawals.put(key, needed);
        }
        return new Payment(allocated, withdrawals);
    }

    private void refund(MatterFabricationBlockEntity machine) {
        var grid = machine.getMainNode().getGrid();
        if (grid == null || refunds.isEmpty()) return;
        var storage = grid.getStorageService().getInventory(); var source = new MachineSource(machine);
        var iterator = refunds.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            long returned;
            try { returned = storage.insert(entry.getKey(), entry.getValue(), Actionable.MODULATE, source); }
            catch (RuntimeException error) { continue; } // Keep ownership until a compatible provider accepts it.
            if (returned > 0) {
                preparationStock = null;
                cachedLive = null;
                long left = entry.getValue() - returned;
                if (left == 0) iterator.remove(); else entry.setValue(left);
                machine.saveChanges();
            }
        }
    }

    public void tick(MatterFabricationBlockEntity machine) {
        if (machine.getLevel().getGameTime() % 20 == 0) refund(machine);
        if (!autoStart.isEmpty() && machine.getLevel().getGameTime()%20==0 && ready(machine)) {
            for (var id : List.copyOf(autoStart)) {
                if (machine.getLevel().getGameTime() % 20 == 0) {
                    if(!preparations.containsKey(id)) {
                        if (autoStart.size() == 1) machine.getResearchOrders().adoptLegacyOwner(id);
                        else machine.getResearchOrders().cancel(null);
                        orderMissing(machine,id,false);
                    }
                    else replenish(machine, id);
                }
            }
        }
        if (tasks.isEmpty()) return;
        var available = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel());
        var iterator = tasks.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next(); var task = entry.getValue();
            var holder = available.research(entry.getKey());
            if (holder == null) { task.status = "unavailable"; continue; }
            if (!task.supplied()) { task.paused = true; task.status = "legacy_materials"; continue; }
            if (task.paused) { task.status = "paused"; continue; }
            if (!prerequisitesMet(machine, holder.value())) { task.status = "prerequisite"; continue; }
            if (!machine.isStructureFormed() || machine.isDismantling()) { task.status = "structure"; continue; }
            if (!machine.getMainNode().isActive()) { task.status = "network"; continue; }
            if (!machine.consumeResearchPower(task.definition.aePerTick())) { task.status = "power"; continue; }
            task.status = "running"; task.progress++; machine.saveChanges();
            if (task.progress >= task.definition.duration()) {
                completions.merge(entry.getKey(), task.round, Math::max); iterator.remove();
                if (task.legacyStageTerms) ResearchStageMigration.completedLegacyTask(completions, entry.getKey(), task.round);
                permissionRevision++;
                cachedLive = null;
                visualCompletionSerial++;
                lastVisualCompletion = entry.getKey();
                lastVisualRound = task.round;
            }
        }
    }

    public CompoundTag save() {
        var tag = new CompoundTag(); var done = new ListTag(); var counts = new CompoundTag();
        completions.forEach((id, count) -> { done.add(StringTag.valueOf(id.toString())); counts.putInt(id.toString(), count); });
        tag.put("completed", done); tag.put("completions", counts);
        tag.putInt("stage_version", ResearchStageMigration.VERSION);
        var active = new ListTag();
        tasks.forEach((id, task) -> {
            var value = new CompoundTag(); value.putString("id", id.toString()); value.putString("terms", task.terms);
            value.putLongArray("paid", task.paid); value.putInt("progress", task.progress); value.putBoolean("paused", task.paused);
            value.putInt("round", task.round);value.putInt("first_round",task.firstRound);value.putBoolean("ordered",task.ordered); active.add(value);
            value.putBoolean("legacy_stage_terms", task.legacyStageTerms);
        });
        unavailableTasks.values().forEach(value -> active.add(value.copy())); tag.put("tasks", active);
        var pending = new ListTag(); refunds.forEach((key, amount) -> pending.add(TagIo.writeStack(registries, new GenericStack(key, amount))));
        unavailableRefunds.forEach(value -> pending.add(value.copy()));
        tag.put("refunds", pending);
        var queued = new ListTag();
        autoStart.forEach(id -> queued.add(StringTag.valueOf(id.toString())));
        tag.put("auto_start", queued);
        var preparing=new ListTag();
        preparations.forEach((id,prep)-> {
            var value=new CompoundTag();value.putString("id",id.toString());value.putString("terms",prep.terms);
            value.putInt("first_round",prep.firstRound);value.putInt("round",prep.round);
            value.putBoolean("legacy_stage_terms", prep.legacyStageTerms);
            var reserved=new ListTag();prep.reserved.forEach((key,amount)->reserved.add(TagIo.writeStack(registries,new GenericStack(key,amount))));
            value.put("reserved",reserved);preparing.add(value);
        });
        unavailablePreparations.values().forEach(value->preparing.add(value.copy()));tag.put("preparations",preparing);
        return tag;
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.registries = registries;
        completions.clear(); tasks.clear(); unavailableTasks.clear(); unavailablePreparations.clear(); preparations.clear(); refunds.clear(); unavailableRefunds.clear(); autoStart.clear(); lastError = "";
        preparationStock=null;preparationStockTick=Long.MIN_VALUE;
        seedFloorCache=null;seedFloorCacheTick=Long.MIN_VALUE;seedFloorCacheCrafting=null;
        permissionRevision++;
        cachedLive = null;
        var counts = tag.getCompoundOrEmpty("completions");
        for (var key : counts.keySet()) {
            var id = Identifier.tryParse(key); int count = counts.getIntOr(key, 0);
            if (id != null && count > 0) completions.put(id, count);
        }
        for (var value : tag.getListOrEmpty("completed")) {
            var id = Identifier.tryParse(value.asString().orElse(""));
            if (id != null) completions.putIfAbsent(id, 1);
        }
        for (var value : tag.getListOrEmpty("auto_start")) {
            var id = Identifier.tryParse(value.asString().orElse(""));
            if (id != null) autoStart.add(id);
        }
        for(var raw:tag.getListOrEmpty("preparations")) {
            var value=(CompoundTag)raw;var id=Identifier.tryParse(value.getStringOr("id", ""));if(id==null)continue;
            try {
                String terms=value.getStringOr("terms", "");
                var definition=MatterResearchRecipe.CODEC.codec().parse(registries.createSerializationContext(JsonOps.INSTANCE),JsonParser.parseString(terms)).getOrThrow();
                var prep=new Preparation(definition,terms,value.getIntOr("first_round", 0),value.getIntOr("round", 0));
                prep.legacyStageTerms = tag.getIntOr("stage_version", 0) < ResearchStageMigration.VERSION || value.getBooleanOr("legacy_stage_terms", false);
                for(var stored:value.getListOrEmpty("reserved")) {var stack=GenericStack.readTag(TagIo.input(registries, (CompoundTag)stored));if(stack!=null && stack.what() instanceof AEItemKey key && stack.amount()>0)prep.reserved.merge(key,stack.amount(),Math::addExact);}
                preparations.put(id,prep);autoStart.add(id);
            } catch(RuntimeException error) {
                unavailablePreparations.put(id,value.copy());autoStart.remove(id);
                com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn("Keeping unavailable research preparation {}: {}",id,error.getMessage());
            }
        }
        var active = tag.getListOrEmpty("tasks");
        for (int i = 0; i < active.size(); i++) {
            var value = active.getCompoundOrEmpty(i); var id = Identifier.tryParse(value.getStringOr("id", ""));
            int round = value.contains("round") ? value.getIntOr("round", 0) : 1;
            if (id == null || completionCount(id) >= round) continue;
            try {
                String terms = value.getStringOr("terms", "");
                var definition = MatterResearchRecipe.CODEC.codec().parse(registries.createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(terms)).getOrThrow();
                var task = new Task(definition, terms,value.contains("first_round")?value.getIntOr("first_round", 0):round, round,value.getBooleanOr("ordered", false)); var paid = value.getLongArray("paid").orElseThrow();
                task.legacyStageTerms = tag.getIntOr("stage_version", 0) < ResearchStageMigration.VERSION || value.getBooleanOr("legacy_stage_terms", false);
                if (paid.length != task.paid.length) throw new IllegalArgumentException("Research cost snapshot length changed");
                for (int j = 0; j < paid.length; j++) task.paid[j] = Math.max(0, Math.min(paid[j], task.costs.get(j).count()));
                task.progress = Math.max(0, Math.min(value.getIntOr("progress", 0), definition.duration() - 1));
                task.paused = value.getBooleanOr("paused", false) || !task.supplied(); tasks.put(id, task);
            } catch (RuntimeException error) {
                unavailableTasks.put(id, value.copy());
                com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn("Keeping unavailable research task {} for a later compatible load: {}", id, error.getMessage());
            }
        }
        var pending = tag.getListOrEmpty("refunds");
        for (int i = 0; i < pending.size(); i++) {
            var raw = pending.getCompoundOrEmpty(i);
            try {
                var stack = GenericStack.readTag(TagIo.input(registries, raw));
                if (stack == null || !(stack.what() instanceof AEItemKey key) || stack.amount() <= 0)
                    throw new IllegalArgumentException("Unavailable research refund");
                refunds.merge(key, stack.amount(), Math::addExact);
            } catch (RuntimeException error) { unavailableRefunds.add(raw.copy()); }
        }
        ResearchStageMigration.migrate(completions, tag.getIntOr("stage_version", 0));
    }

    public String clientState() { return state().toString(); }

    /** Bounded presentation snapshot, independent of whether a controller menu is open. */
    public ResearchVisualState visualState(long machineSalt) {
        var visible = tasks.entrySet().stream()
                .sorted(java.util.Comparator.<Map.Entry<Identifier, Task>, Boolean>comparing(
                        entry -> !entry.getValue().paused && entry.getValue().status.equals("running"))
                        .reversed().thenComparing(entry -> entry.getKey().toString()))
                .limit(ResearchVisualState.MAX_VISIBLE_TASKS)
                .map(entry -> {
                    var task = entry.getValue();
                    long identity = ResearchVisualState.identity(entry.getKey(), task.round, machineSalt);
                    return new ResearchVisualState.Task(identity, ResearchVisualState.style(entry.getKey(), identity),
                            task.round, task.progress, task.definition.duration(),
                            !task.paused && task.supplied() && task.status.equals("running"));
                }).toList();
        int completionStyle = lastVisualCompletion == null ? 0 : ResearchVisualState.style(lastVisualCompletion,
                ResearchVisualState.identity(lastVisualCompletion, lastVisualRound, machineSalt));
        return new ResearchVisualState(visible, visualCompletionSerial, completionStyle);
    }

    public String clientState(MatterFabricationBlockEntity machine, Identifier selected) {
        var root = state();
        root.add("orders", machine.getResearchOrders().clientState(machine.getLevel().registryAccess()));
        if (selected == null) return root.toString();
        var holder = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel()).research(selected);
        if (holder == null) return root.toString();
        var live = new JsonObject(); live.addProperty("id", selected.toString());
        live.addProperty("online", machine.getMainNode().isActive());
        int count = completionCount(selected); var task = tasks.get(selected);
        var preparation=preparations.get(selected);
        int round = task != null ? task.round : preparation!=null ? preparation.round : count >= holder.value().depths().size() ? holder.value().depths().size() : count + 1;
        long now = machine.getLevel().getGameTime();
        var index = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(machine.getLevel());
        var grid = machine.getMainNode().getGrid();
        // Progress still syncs every five ticks; the stock-only presentation is sampled once a second.
        if (cachedLive != null && selected.equals(cachedLiveId) && cachedLiveTask == task
                && cachedLiveRound == round && cachedLiveIndex == index && cachedLiveGrid == grid
                && now >= cachedLiveTick && now - cachedLiveTick < 20) {
            live = cachedLive.deepCopy();
            live.addProperty("online", machine.getMainNode().isActive());
            if (hasRefunds()) live.addProperty("affordable", false);
            root.add("live", live); return root.toString();
        }
        try {
            var costs = task != null ? task.costs : preparation!=null ? preparation.costs : holder.value().costsFor(round);
            long[] paid = task == null ? new long[costs.size()] : task.paid;
            var matcher = preparation == null ? new ResearchIngredientIndex(costs) : preparation.matcher;
            List<MatterResearchRecipe.Cost> batchCosts = null;
            if (preparation == null && task == null && count < holder.value().depths().size()) {
                try {
                    batchCosts = ResearchBatch.costs(holder.value(), count + 1, holder.value().depths().size());
                } catch (ArithmeticException overflow) {
                    live.addProperty("error", "cost_overflow");
                }
            }
            var batchMatcher = batchCosts == null ? null : new ResearchIngredientIndex(batchCosts);
            Map<AEItemKey, Long> stock;
            if (preparation != null && preparationStock != null && now - preparationStockTick < 20
                    && preparationStockGrid == grid && preparationStockIndex == index) {
                var keys = matcher.matches(preparationStock, preparationKeyIndex).keySet();
                stock = amountsFor(preparationStock, keys);
            } else if (grid == null) {
                stock = new LinkedHashMap<>();
            } else {
                // The remaining-round costs include this round and all later replacement ingredients.
                var query = batchMatcher == null ? matcher : batchMatcher;
                stock = ResearchIngredientIndex.candidateStock(grid.getStorageService().getCachedInventory(), List.of(query));
            }
            var matching = matcher.matches(stock);
            var amounts = new JsonArray();
            for (int row = 0; row < costs.size(); row++) {
                long amount = 0;
                for (var entry : matching.entrySet()) if (entry.getValue().get(row)) {
                    amount = saturatedAdd(amount, stock.get(entry.getKey()));
                }
                amounts.add(amount);
            }
            live.add("available", amounts);
            live.add("batch_available",amounts.deepCopy());
            if(preparation!=null) {
                preparation.reserved.forEach((key,amount)->stock.merge(key,amount,MatterResearchProgress::saturatedAdd));
                var reserved=new JsonArray();
                for(var cost:costs) {long amount=0;for(var entry:preparation.reserved.entrySet())if(cost.ingredient().test(entry.getKey().toStack()))amount=saturatedAdd(amount,entry.getValue());reserved.add(amount);}
                live.add("reserved",reserved);
            } else if (batchMatcher != null) {
                var batchMatches = batchMatcher.matches(stock);
                var batchAvailable = new JsonArray();
                for (int row = 0; row < batchCosts.size(); row++) {
                    long amount = 0;
                    for (var entry : batchMatches.entrySet()) if (entry.getValue().get(row)) amount = saturatedAdd(amount, stock.get(entry.getKey()));
                    batchAvailable.add(amount);
                }
                live.add("batch_available", batchAvailable);
            }
            live.addProperty("affordable", !live.has("error") && !hasRefunds() && plan(costs, matcher, paid, stock) != null);
        } catch (ArithmeticException error) { live.addProperty("affordable", false); live.addProperty("error", "cost_overflow"); }
        cachedLive = live.deepCopy(); cachedLiveId = selected; cachedLiveTask = task;
        cachedLiveRound = round; cachedLiveIndex = index; cachedLiveGrid = grid; cachedLiveTick = now;
        root.add("live", live); return root.toString();
    }

    private JsonObject state() {
        var root = new JsonObject(); var done = new JsonArray(); var counts = new JsonObject();
        completions.forEach((id, count) -> { done.add(id.toString()); counts.addProperty(id.toString(), count); });
        root.add("completed", done); root.add("counts", counts); root.addProperty("notice", hasRefunds() ? "refund_pending" : lastError);
        var active = new JsonObject();
        tasks.forEach((id, task) -> {
            var value = new JsonObject(); value.addProperty("progress", task.progress); value.addProperty("round", task.round);
            value.addProperty("first_round",task.firstRound);value.addProperty("ordered",task.ordered);
            value.addProperty("paused", task.paused); value.addProperty("status", !task.supplied() ? "legacy_materials" : task.paused ? "paused" : task.status);
            var paid = new JsonArray(); for (long amount : task.paid) paid.add(amount); value.add("paid", paid);
            value.add("terms", JsonParser.parseString(task.terms)); active.add(id.toString(), value);
        });
        root.add("tasks", active);
        var preparing=new JsonObject();preparations.forEach((id,prep)-> {var value=new JsonObject();
            value.addProperty("first_round",prep.firstRound);value.addProperty("round",prep.round);
            value.add("terms",JsonParser.parseString(prep.terms));preparing.add(id.toString(),value);});
        root.add("preparations",preparing);return root;
    }

    private static String encode(MatterResearchRecipe recipe, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var json = MatterResearchRecipe.CODEC.codec().encodeStart(ops, recipe).getOrThrow().getAsJsonObject();
        json.add("depths", ResearchDepth.CODEC.listOf().encodeStart(ops, recipe.depths()).getOrThrow());
        return json.toString();
    }
    private static long saturatedAdd(long first, long second) {
        if (second > 0 && first > Long.MAX_VALUE - second) return Long.MAX_VALUE;
        return first + second;
    }
    private static final class Preparation {
        boolean legacyStageTerms;
        final MatterResearchRecipe definition; final String terms; final int firstRound,round;
        final List<MatterResearchRecipe.Cost> costs;
        final ResearchIngredientIndex matcher;
        final Map<AEItemKey,Long> reserved=new LinkedHashMap<>();
        Preparation(MatterResearchRecipe definition,String terms,int firstRound,int round) {
            this.definition=definition;this.terms=terms;this.firstRound=firstRound;this.round=round;
            this.costs=ResearchBatch.costs(definition,firstRound,round);
            this.matcher = new ResearchIngredientIndex(costs);
        }
    }
    private static final class Task {
        boolean legacyStageTerms;
        final MatterResearchRecipe definition; final String terms; final int firstRound,round; final boolean ordered;
        final List<MatterResearchRecipe.Cost> costs; final long[] paid;
        int progress; boolean paused; String status = "running";
        Task(MatterResearchRecipe definition,String terms,int round) {this(definition,terms,round,round,false);}
        Task(MatterResearchRecipe definition,String terms,int firstRound,int round,boolean ordered) {
            this.definition=definition;this.terms=terms;this.firstRound=firstRound;this.round=round;this.ordered=ordered;
            this.costs=ordered ? ResearchBatch.costs(definition,firstRound,round) : definition.costsFor(round);
            this.paid=new long[costs.size()];
        }
        boolean supplied() {for(int i=0;i<paid.length;i++)if(paid[i]<costs.get(i).count())return false;return true;}
    }
}
