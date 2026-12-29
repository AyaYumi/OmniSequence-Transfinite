package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.building.BuildingTransferGameTests;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID)
public final class MachineGameTests {
    private MachineGameTests() {}

    record TestCase(String batch, String name, String template, int timeout, Consumer<GameTestHelper> function) {
        Identifier id() { return Identifier.fromNamespaceAndPath(MolecularManipulator.MOD_ID, name); }
    }

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            for (var test : tests()) registry.register(test.id(), test.function());
        });
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        var environments = new HashMap<String, Holder<TestEnvironmentDefinition<?>>>();
        for (var test : tests()) {
            var environment = environments.computeIfAbsent(test.batch(), name -> event.registerEnvironment(
                    Identifier.fromNamespaceAndPath(MolecularManipulator.MOD_ID, name.toLowerCase(Locale.ROOT))));
            event.registerTest(test.id(), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, test.id()),
                    new TestData<>(environment, Identifier.parse(test.template()), test.timeout(), 0, true)));
        }
    }

    private static List<TestCase> tests() {
        var tests = new ArrayList<TestCase>();
        tests.add(new TestCase("default", "fabricationportretainslegacycontents", "molecularmanipulator:legacy_regression_empty", 100,
                MatterFabricationPortGameTests::retainsLegacyContents));
        tests.add(new TestCase("default", "realmisemptyandhasoneanchorandanindependentvariableclock", "molecularmanipulator:legacy_regression_empty", 200,
                DetachedSignalRealmGameTests::realmIsEmptyAndHasOneAnchorAndAnIndependentVariableClock));
        tests.add(new TestCase("default", "entitiesmachinesandscheduledblockticksfollowbothtimerates", "molecularmanipulator:legacy_regression_empty", 750,
                DetachedSignalRealmGameTests::entitiesMachinesAndScheduledBlockTicksFollowBothTimeRates));
        tests.add(new TestCase("default", "chunkgenerationticketskeepthenormalserverlifetime", "molecularmanipulator:legacy_regression_empty", 200,
                DetachedSignalRealmGameTests::chunkGenerationTicketsKeepTheNormalServerLifetime));
        tests.add(new TestCase("default", "lanternvoidentryworksfromoverworldnetherandendwithoutvoiddamage", "molecularmanipulator:legacy_regression_empty", 250,
                DetachedSignalRealmGameTests::lanternVoidEntryWorksFromOverworldNetherAndEndWithoutVoidDamage));
        tests.add(new TestCase("default", "ordinaryvoidfallremainsavailabletoforgivingvoid", "molecularmanipulator:legacy_regression_empty", 100,
                DetachedSignalRealmGameTests::ordinaryVoidFallRemainsAvailableToForgivingVoid));
        tests.add(new TestCase("default", "signallossrechecksremovedfootingandinterceptsfastvoiddamage", "molecularmanipulator:legacy_regression_empty", 100,
                DetachedSignalRealmGameTests::signalLossRechecksRemovedFootingAndInterceptsFastVoidDamage));
        tests.add(new TestCase("quantum_recovery", "pendingrefundsurvivesresavesandcancelleddrop", "molecularmanipulator:legacy_regression_empty", 100,
                LegacyQuantumRecoveryGameTests::pendingRefundSurvivesResavesAndCancelledDrop));
        tests.add(new TestCase("default", "proliferationloadsrealsignalandwaterandencodesonlyconsumedresources", "researchregression:empty", 100,
                MatterResearchStagesGameTests::proliferationLoadsRealSignalAndWaterAndEncodesOnlyConsumedResources));
        tests.add(new TestCase("default", "completedlegacymachineimportstillrequiresboththirdcompletions", "researchregression:empty", 100,
                MatterResearchStagesGameTests::completedLegacyMachineImportStillRequiresBothThirdCompletions));
        tests.add(new TestCase("default", "retiredboardbatchreturnsitscrystalandkeepsfinishedoutput", "researchregression:empty", 100,
                MatterResearchStagesGameTests::retiredBoardBatchReturnsItsCrystalAndKeepsFinishedOutput));
        tests.add(new TestCase("default", "rapidrightclickskeepmachineandterminalmenusopen", "molecularmanipulator:legacy_regression_empty", 100,
                MolecularCenterRegressionGameTests::rapidRightClicksKeepMachineAndTerminalMenusOpen));
        tests.add(new TestCase("default", "arraymenuinitialsyncandduplicateopenarestable", "molecularmanipulator:legacy_regression_empty", 800,
                MolecularCenterRegressionGameTests::arrayMenuInitialSyncAndDuplicateOpenAreStable));
        tests.add(new TestCase("default", "menumigratesphysicalproviderssegmentsandfinitecellexactlyonce", "molecularmanipulator:legacy_regression_empty", 800,
                MolecularCenterRegressionGameTests::menuMigratesPhysicalProvidersSegmentsAndFiniteCellExactlyOnce));
        tests.add(new TestCase("default", "partialmigrationandsametickcrystallossdonotspendremainingsource", "molecularmanipulator:legacy_regression_empty", 800,
                MolecularCenterRegressionGameTests::partialMigrationAndSameTickCrystalLossDoNotSpendRemainingSource));
        tests.add(new TestCase("default", "nativeencodingactionuploadscraftingstonecuttingandsmithing", "molecularmanipulator:legacy_regression_empty", 800,
                MolecularCenterRegressionGameTests::nativeEncodingActionUploadsCraftingStonecuttingAndSmithing));
        tests.add(new TestCase("default", "nativeuploadtoggleduplicatescapacityandcrystalownershipconserveitems", "molecularmanipulator:legacy_regression_empty", 800,
                MolecularCenterRegressionGameTests::nativeUploadToggleDuplicatesCapacityAndCrystalOwnershipConserveItems));
        tests.add(new TestCase("default", "nativeuploadcannotuseorrecycleagainstanotherpoweredgrid", "molecularmanipulator:legacy_regression_empty", 800,
                MolecularCenterRegressionGameTests::nativeUploadCannotUseOrRecycleAgainstAnotherPoweredGrid));
        tests.add(new TestCase("default", "jointitemandfluidcapacity", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderFluidGameTests::jointItemAndFluidCapacity));
        tests.add(new TestCase("default", "mixedbatchusesallslotsanddeliversbulkfluid", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderFluidGameTests::mixedBatchUsesAllSlotsAndDeliversBulkFluid));
        tests.add(new TestCase("default", "extendedinterfaceusesitsfilteredandsharedslots", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderFluidGameTests::extendedInterfaceUsesItsFilteredAndSharedSlots));
        tests.add(new TestCase("default", "fluidbatchstopsatthesignedlongboundary", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderFluidGameTests::fluidBatchStopsAtTheSignedLongBoundary));
        tests.add(new TestCase("default", "customproviderhostusesitsowndispatch", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderQueueGameTests::customProviderHostUsesItsOwnDispatch));
        tests.add(new TestCase("default", "finitecelladmitsitsfullroomandreloadstheremainder", "molecularmanipulator:legacy_regression_empty", 300,
                PatternProviderQueueGameTests::finiteCellAdmitsItsFullRoomAndReloadsTheRemainder));
        tests.add(new TestCase("default", "mixedcellbatchreservesbytesandskipsunrelatedassemblers", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderQueueGameTests::mixedCellBatchReservesBytesAndSkipsUnrelatedAssemblers));
        tests.add(new TestCase("default", "capacityselectsonesideandkeepsitspartialremainder", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderQueueGameTests::capacitySelectsOneSideAndKeepsItsPartialRemainder));
        tests.add(new TestCase("default", "jointcapacitypreservessparseorderandadmittedside", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderQueueGameTests::jointCapacityPreservesSparseOrderAndAdmittedSide));
        tests.add(new TestCase("default", "differentfacesandchesthalvesrespectownedbacklog", "molecularmanipulator:legacy_regression_empty", 200,
                PatternProviderQueueGameTests::differentFacesAndChestHalvesRespectOwnedBacklog));
        tests.add(new TestCase("default", "blockingmodeusesnativepatternpush", "molecularmanipulator:legacy_regression_empty", 100,
                PatternProviderQueueGameTests::blockingModeUsesNativePatternPush));
        tests.add(new TestCase("default", "dismantledproviderreturnswholeinputsacrosspartialdeposits", "molecularmanipulator:legacy_regression_empty", 100,
                PatternProviderQueueGameTests::dismantledProviderReturnsWholeInputsAcrossPartialDeposits));
        tests.add(new TestCase("default", "oldqueuespreserveownedstockanddropitonce", "molecularmanipulator:legacy_regression_empty", 100,
                PatternProviderQueueGameTests::oldQueuesPreserveOwnedStockAndDropItOnce));
        tests.add(new TestCase("recipe_lock_execution_inventory", "inventoryresultslotandquickmoverevalidatestaleoutputafterrulereload", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockExecutionGameTests::inventoryResultSlotAndQuickMoveRevalidateStaleOutputAfterRuleReload));
        tests.add(new TestCase("recipe_lock_execution_workbench", "craftingtableresultslotandquickmoverevalidatestaleoutputafterrulereload", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockExecutionGameTests::craftingTableResultSlotAndQuickMoveRevalidateStaleOutputAfterRuleReload));
        tests.add(new TestCase("recipe_lock_execution_furnace", "furnaceservertickpreservesdeniedfuelandresumesafterunlock", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockExecutionGameTests::furnaceServerTickPreservesDeniedFuelAndResumesAfterUnlock));
        tests.add(new TestCase("recipe_lock_execution_name_press", "dynamicnamepressisdefaultopenandhonorsitsvirtualrecipeid", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockExecutionGameTests::dynamicNamePressIsDefaultOpenAndHonorsItsVirtualRecipeId));
        tests.add(new TestCase("recipe_lock_execution_assembler_offline", "assemblerfinishesadmittedpatternaftersharedresearchgoesoffline", "molecularmanipulator:legacy_regression_empty", 300,
                RecipeLockExecutionGameTests::assemblerFinishesAdmittedPatternAfterSharedResearchGoesOffline));
        tests.add(new TestCase("recipe_lock_execution_assembler_reload", "assemblerfinishesadmittedpatternafterlockrulereload", "molecularmanipulator:legacy_regression_empty", 300,
                RecipeLockExecutionGameTests::assemblerFinishesAdmittedPatternAfterLockRuleReload));
        tests.add(new TestCase("recipe_lock_admission", "crafterdenialpreservesmaterialsandteamunlocksnevercrossowners", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockGameTests::crafterDenialPreservesMaterialsAndTeamUnlocksNeverCrossOwners));
        tests.add(new TestCase("recipe_lock_reload", "cachedlookupandrecipeobjectreferencesrevalidateaftersamemanagerreload", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockGameTests::cachedLookupAndRecipeObjectReferencesRevalidateAfterSameManagerReload));
        tests.add(new TestCase("recipe_lock_fallback", "adeniedcachedfirstmatchdoesnothidealateropenmatchingrecipe", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockGameTests::aDeniedCachedFirstMatchDoesNotHideALaterOpenMatchingRecipe));
        tests.add(new TestCase("machine_import", "crystalassemblerkeepsfluidanditemcosts",
                "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockImportedGameTests::crystalAssemblerKeepsFluidAndItemCosts));
        if (net.neoforged.fml.ModList.get().isLoaded("advanced_ae")) {
            tests.add(new TestCase("machine_import", "reactionchamberkeepsfluidanditemcosts",
                    "molecularmanipulator:legacy_regression_empty", 100,
                    RecipeLockImportedGameTests::reactionChamberKeepsFluidAndItemCosts));
        }
        if (net.neoforged.fml.ModList.get().isLoaded("neoecoae")) {
            tests.add(new TestCase("machine_import", "ecoworkstationkeepsfluidanditemcosts",
                    "molecularmanipulator:legacy_regression_empty", 100,
                    RecipeLockImportedGameTests::ecoWorkstationKeepsFluidAndItemCosts));
        }
        tests.add(new TestCase("recipe_lock_imported_source", "exactsourcelockcannotbebypassedbythebridgeinternalid", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockImportedGameTests::exactSourceLockCannotBeBypassedByTheBridgeInternalId));
        tests.add(new TestCase("recipe_lock_imported_type", "fabricationtypelockcoversbridgeholdersevenafterimportdeclarationrename", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockImportedGameTests::fabricationTypeLockCoversBridgeHoldersEvenAfterImportDeclarationRename));
        tests.add(new TestCase("recipe_lock_imported_namespace", "namespacelockcoversbridgeholdersevenafterimportdeclarationrename", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockImportedGameTests::namespaceLockCoversBridgeHoldersEvenAfterImportDeclarationRename));
        tests.add(new TestCase("recipe_lock_imported_regex", "regexlockcoversbridgeholdersevenafterimportdeclarationrename", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockImportedGameTests::regexLockCoversBridgeHoldersEvenAfterImportDeclarationRename));
        tests.add(new TestCase("recipe_lock_imported_same_generation", "samemanagerreplacementrebuildslocksresearchandbridgewithoutnotification", "molecularmanipulator:legacy_regression_empty", 100,
                RecipeLockImportedGameTests::sameManagerReplacementRebuildsLocksResearchAndBridgeWithoutNotification));
        tests.add(new TestCase("recipe_lock_network_shared", "liveengineunionlicensescraftingbutnevermergespermanentteamprogress", "molecularmanipulator:legacy_regression_empty", 300,
                RecipeLockNetworkGameTests::liveEngineUnionLicensesCraftingButNeverMergesPermanentTeamProgress));
        tests.add(new TestCase("recipe_lock_network_disconnect", "losingthelastfacingproviderrevokesthenextcachedadmissionwithoutpersistingborrowedresearch", "molecularmanipulator:legacy_regression_empty", 300,
                RecipeLockNetworkGameTests::losingTheLastFacingProviderRevokesTheNextCachedAdmissionWithoutPersistingBorrowedResearch));
        tests.add(new TestCase("default", "olditemstackskeeptheirflameandsavewiththenewid", "molecularmanipulator:legacy_regression_empty", 20,
                SimulationLanternGameTests::oldItemStacksKeepTheirFlameAndSaveWithTheNewId));
        tests.add(new TestCase("default", "oldblockstatesandentitieskeeptheirpropertiesandsavewiththenewid", "molecularmanipulator:legacy_regression_empty", 20,
                SimulationLanternGameTests::oldBlockStatesAndEntitiesKeepTheirPropertiesAndSaveWithTheNewId));
        tests.add(new TestCase("default", "realmenusendsboundedauthoritativesnapshotsindependentlyofscalarstate", "molecularmanipulator:legacy_regression_empty", 200,
                SingularityCollectionRegressionGameTests::realMenuSendsBoundedAuthoritativeSnapshotsIndependentlyOfScalarState));
        tests.add(new TestCase("default", "collectionrunswithticketsdisabledandresumesafteranactualchunkunload", "molecularmanipulator:legacy_regression_empty", 800,
                SingularityMotionRegressionGameTests::collectionRunsWithTicketsDisabledAndResumesAfterAnActualChunkUnload));
        tests.add(new TestCase("default", "missingchunksrejectactivationandfreezerestoredrunninganddockingclocks", "molecularmanipulator:legacy_regression_empty", 200,
                SingularityMotionRegressionGameTests::missingChunksRejectActivationAndFreezeRestoredRunningAndDockingClocks));
        tests.add(new TestCase("orrery_upgrade", "fourthringupgradepreservescreditandcertification", "molecularmanipulator:legacy_regression_empty", 600,
                StarComputationUpgradeGameTests::fourthRingUpgradePreservesCreditAndCertification));
        tests.add(new TestCase("orrery_auto_assembly", "automaticassemblyusesrealslotsandrollsbackfailures", "molecularmanipulator:legacy_regression_empty", 300,
                StarOrreryAutoAssemblyGameTests::automaticAssemblyUsesRealSlotsAndRollsBackFailures));
        tests.add(new TestCase("orrery_auto_assembly_network", "fourthringspendsbackpackfirstandonlytheremainderfromafinitemecell", "molecularmanipulator:legacy_regression_empty", 400,
                StarOrreryAutoAssemblyNetworkGameTests::fourthRingSpendsBackpackFirstAndOnlyTheRemainderFromAFiniteMeCell));
        tests.add(new TestCase("orrery_overclock", "savedoverclockresumesafterstructureandnetworkstartup", "molecularmanipulator:legacy_regression_empty", 300,
                StarOrreryOverclockGameTests::savedOverclockResumesAfterStructureAndNetworkStartup));
        tests.add(new TestCase("orrery_repair", "incompleteshellopensanduseswirelessstorageonlyforrepairs", "molecularmanipulator:legacy_regression_empty", 400,
                StarOrreryRepairGameTests::incompleteShellOpensAndUsesWirelessStorageOnlyForRepairs));
        tests.add(new TestCase("orrery_repair", "alignmentandfullcreativeinventoryrollback", "molecularmanipulator:legacy_regression_empty", 300,
                StarOrreryRepairGameTests::alignmentAndFullCreativeInventoryRollback));
        tests.add(new TestCase("orrery_repair", "alignmentrecoversrotatedcoreevenwithlitinnerrings", "molecularmanipulator:legacy_regression_empty", 100,
                StarOrreryRepairGameTests::alignmentRecoversRotatedCoreEvenWithLitInnerRings));
        tests.add(new TestCase("orrery_repair", "certifiedringsandatomicbatches", "molecularmanipulator:legacy_regression_empty", 300,
                StarOrreryRepairGameTests::certifiedRingsAndAtomicBatches));
        tests.add(new TestCase("default", "oneitemplaces225cellsandoneblockentityineveryfacing", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::oneItemPlaces225CellsAndOneBlockEntityInEveryFacing));
        tests.add(new TestCase("default", "onlythebottomcenterfrontsocketconnectsrealmecablesinallfourfacings", "molecularmanipulator:legacy_regression_empty", 600,
                StarSeaCalculationGameTests::onlyTheBottomCenterFrontSocketConnectsRealMeCablesInAllFourFacings));
        tests.add(new TestCase("default", "fartopobstructionrejectsthewholeplacementwithoutitemloss", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::farTopObstructionRejectsTheWholePlacementWithoutItemLoss));
        tests.add(new TestCase("default", "oneunsupportedfarfoundationcellrejectsplacementwithoutitemloss", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::oneUnsupportedFarFoundationCellRejectsPlacementWithoutItemLoss));
        tests.add(new TestCase("default", "canceledneoforgemultiplacerestoreseverycellandtheitemwithoutdrops", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::canceledNeoForgeMultiPlaceRestoresEveryCellAndTheItemWithoutDrops));
        tests.add(new TestCase("default", "survivalironpickaxememberbreakdropsexactlyonewholebuilding", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::survivalIronPickaxeMemberBreakDropsExactlyOneWholeBuilding));
        tests.add(new TestCase("default", "creativememberbreakremovesthewholebuildingwithoutdrops", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::creativeMemberBreakRemovesTheWholeBuildingWithoutDrops));
        tests.add(new TestCase("default", "commandremovalofthecorecleanseverytransformedmember", "molecularmanipulator:legacy_regression_empty", 200,
                StarSeaCalculationGameTests::commandRemovalOfTheCoreCleansEveryTransformedMember));
        tests.add(new TestCase("star_sea_status", "realservertimeandskyandblocklightgatestatusbeforenetworkreadiness", "molecularmanipulator:legacy_regression_empty", 800,
                StarSeaCalculationGameTests::realServerTimeAndSkyAndBlockLightGateStatusBeforeNetworkReadiness));
        tests.add(new TestCase("star_sea_live_production", "liveaecellproductionstopsatdayandateachof25roofsamples", "molecularmanipulator:legacy_regression_empty", 3_000,
                StarSeaCalculationGameTests::liveAeCellProductionStopsAtDayAndAtEachOf25RoofSamples));
        tests.add(new TestCase("star_sea_running_sync", "actualproductionsyncsinitialandchangedrunningstatewithoutstatusprobesideeffects", "molecularmanipulator:legacy_regression_empty", 800,
                StarSeaCalculationGameTests::actualProductionSyncsInitialAndChangedRunningStateWithoutStatusProbeSideEffects));
        tests.add(new TestCase("star_sea_realm_bonus", "detachedsignalrealmproduceseightfoldandusesconfiguredoutputandenergy", "molecularmanipulator:legacy_regression_empty", 800,
                StarSeaCalculationGameTests::detachedSignalRealmProducesEightfoldAndUsesConfiguredOutputAndEnergy));
        tests.add(new TestCase("default", "sealedwelldeploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedWellDeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedarraydeploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedArrayDeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedomnideploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOmniDeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl0deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL0DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl1deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL1DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl2deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL2DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl3deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL3DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl4deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL4DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl5deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL5DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl6deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL6DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl7deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL7DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl8deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL8DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "sealedorreryl9deploysformsandcanbereclaimedagain", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::sealedOrreryL9DeploysFormsAndCanBeReclaimedAgain));
        tests.add(new TestCase("default", "upgradedfreshorreryreclaimstheservergradeafterlateringdamage", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::upgradedFreshOrreryReclaimsTheServerGradeAfterLateRingDamage));
        tests.add(new TestCase("default", "legacygenericorreryarchivedeploysandreclaimsatitsactualgrade", "molecularmanipulator:transfer_site_wide", 2000,
                BuildingTransferGameTests::legacyGenericOrreryArchiveDeploysAndReclaimsAtItsActualGrade));
        tests.add(new TestCase("default", "freshorreryl1packagebuildscompletecentralbodyafterrotation", "molecularmanipulator:transfer_site", 1000,
                BuildingTransferGameTests::freshOrreryL1PackageBuildsCompleteCentralBodyAfterRotation));
        tests.add(new TestCase("default", "freshorreryl2packagebuildscompletecentralbodyafterrotation", "molecularmanipulator:transfer_site", 1000,
                BuildingTransferGameTests::freshOrreryL2PackageBuildsCompleteCentralBodyAfterRotation));
        tests.add(new TestCase("default", "freshorreryl3packagebuildscompletecentralbodyafterrotation", "molecularmanipulator:transfer_site", 1000,
                BuildingTransferGameTests::freshOrreryL3PackageBuildsCompleteCentralBodyAfterRotation));
        tests.add(new TestCase("default", "freshsingularitypackagepreservesthefullblueprintandformsafterrotation", "molecularmanipulator:transfer_site_tall", 2000,
                BuildingTransferGameTests::freshSingularityPackagePreservesTheFullBlueprintAndFormsAfterRotation));
        tests.add(new TestCase("default", "unfinishedsingularitypackagerollsbackanddeploysagainwithoutextramaterials", "molecularmanipulator:transfer_site_tall", 2500,
                BuildingTransferGameTests::unfinishedSingularityPackageRollsBackAndDeploysAgainWithoutExtraMaterials));
        tests.add(new TestCase("default", "sealedsingularitypreservesnativecontentsthroughtworotatedreclaims", "molecularmanipulator:transfer_site_tall", 4000,
                BuildingTransferGameTests::sealedSingularityPreservesNativeContentsThroughTwoRotatedReclaims));
        tests.add(new TestCase("default", "sealedlegacysingularitypreservesitsnativelayoutandcontents", "molecularmanipulator:transfer_site_tall", 4000,
                BuildingTransferGameTests::sealedLegacySingularityPreservesItsNativeLayoutAndContents));
        tests.add(new TestCase("default", "sealedembeddedsingularitypreservesitsnativelayoutandcontents", "molecularmanipulator:transfer_site_tall", 4000,
                BuildingTransferGameTests::sealedEmbeddedSingularityPreservesItsNativeLayoutAndContents));
        tests.add(new TestCase("default", "stoppedsingularitysealresumespendingdockingafternativereload", "molecularmanipulator:transfer_site_tall", 3000,
                BuildingTransferGameTests::stoppedSingularitySealResumesPendingDockingAfterNativeReload));
        tests.add(new TestCase("default", "singularitymenucancelafternativereloadkeepsdockingwithoutarchiving", "molecularmanipulator:transfer_site_tall", 3000,
                BuildingTransferGameTests::singularityMenuCancelAfterNativeReloadKeepsDockingWithoutArchiving));
        tests.add(new TestCase("default", "foldingassemblerpublishessevencompletebillswithunclampedcounts", "molecularmanipulator:transfer_site", 100,
                BuildingTransferGameTests::foldingAssemblerPublishesSevenCompleteBillsWithUnclampedCounts));
        tests.add(new TestCase("default", "legacycubecannotgrantbenefitsandmigrateswithoutdeletingcontents", "molecularmanipulator:transfer_site", 400,
                BuildingTransferGameTests::legacyCubeCannotGrantBenefitsAndMigratesWithoutDeletingContents));
        tests.add(new TestCase("default", "orrerycentralmembersarerequiredandrepairsreformautomatically", "molecularmanipulator:transfer_site", 600,
                BuildingTransferGameTests::orreryCentralMembersAreRequiredAndRepairsReformAutomatically));
        tests.add(new TestCase("default", "orreryneedsitscentralbodyandonlylegalmembersproxythecore", "molecularmanipulator:transfer_site", 500,
                BuildingTransferGameTests::orreryNeedsItsCentralBodyAndOnlyLegalMembersProxyTheCore));
        tests.add(new TestCase("default", "nativeairisemptybutblueprintairstillrequiresanunobstructedcell", "molecularmanipulator:transfer_site", 100,
                BuildingTransferGameTests::nativeAirIsEmptyButBlueprintAirStillRequiresAnUnobstructedCell));
        tests.add(new TestCase("default", "dimensionbuildlimitsrejectvoidairbeforereservinganypackage", "molecularmanipulator:transfer_site", 100,
                BuildingTransferGameTests::dimensionBuildLimitsRejectVoidAirBeforeReservingAnyPackage));
        tests.add(new TestCase("default", "panelstatusandsurveypayloadsroundtripwithrealregistries", "molecularmanipulator:transfer_site", 100,
                BuildingTransferGameTests::panelStatusAndSurveyPayloadsRoundTripWithRealRegistries));
        tests.add(new TestCase("default", "obstructionbeforereservationdoesnotstrandpackage", "molecularmanipulator:transfer_site", 1000,
                BuildingTransferGameTests::obstructionBeforeReservationDoesNotStrandPackage));
        tests.add(new TestCase("default", "midbuildobstructioncanbeclearedandresumesautomatically", "molecularmanipulator:transfer_site", 1000,
                BuildingTransferGameTests::midBuildObstructionCanBeClearedAndResumesAutomatically));
        tests.add(new TestCase("default", "sealedrollbackreplaysafterrecoveryandpreservesnativecontents", "molecularmanipulator:transfer_site", 1500,
                BuildingTransferGameTests::sealedRollbackReplaysAfterRecoveryAndPreservesNativeContents));
        tests.add(new TestCase("default", "freshrollbackbeforeandafterplacementdoesnotmintarchivepackages", "molecularmanipulator:transfer_site", 500,
                BuildingTransferGameTests::freshRollbackBeforeAndAfterPlacementDoesNotMintArchivePackages));
        tests.add(new TestCase("contentsrollback", "rollbackafternativeinventoryloadretainsonecompletearchive", "molecularmanipulator:transfer_site", 1500,
                BuildingTransferGameTests::rollbackAfterNativeInventoryLoadRetainsOneCompleteArchive));
        tests.addAll(PatternProviderFluidGameTests.appliedMekanisticsTests());
        return tests;
    }
}
