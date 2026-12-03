---
navigation:
  parent: omnisequence-index.md
  title: "Omni Computation Core"
  icon: molecularmanipulator:omni_computation_controller
  position: 1020
item_ids:
- molecularmanipulator:omni_computation_controller
- molecularmanipulator:omni_computation_casing
- molecularmanipulator:omni_computation_glass
- molecularmanipulator:infinite_parallel_matrix
- molecularmanipulator:infinite_crafting_storage
- molecularmanipulator:universal_pattern_matrix
- molecularmanipulator:computation_data_entangler
- molecularmanipulator:computation_energy_stabilizer
- molecularmanipulator:computation_output_node
- molecularmanipulator:computation_crystal_pylon
---

# Omni Computation Core

The Omni Computation Core is a large crafting CPU. Place an order at a terminal and the core sends ingredients to your machines and waits for their products. One core can take several orders even without a Star Computation Engine.

<Row>
<ItemImage id="ae2:crafting_terminal" scale="4" />
<BlockImage id="molecularmanipulator:omni_computation_controller" scale="4" />
<BlockImage id="molecularmanipulator:molecular_manipulator" scale="4" />
</Row>

Left to right: a terminal for placing orders, the core for managing them and a rewrite machine for making items. Keep encoded patterns in a Sequence Array, rewrite machine or Pattern Provider, and store ingredients and products in ME.

![A terminal requests a job, the CPU plans its steps, a patterned machine uses ME ingredients, and products return to ME](../assets/diagrams/me-crafting-en_us.png)

Use the controller's projection to check building dimensions.

## Prepare

- Complete one round of **Tier III: Computation Architecture** in the [Fabrication Well](matter_fabrication_research.md), then fabricate the controller and structure parts. Some parts also come from the Sequence Engineering route; meet their listed well research requirements. This route uses materials from ExtendedAE and AdvancedAE.
- Clear **65 × 65 blocks, 35 blocks tall**. Facing the controller's front, allow **32 blocks to each side**, **17 above and below**, **22 in front** and **42 behind**. Check the projection after placement.
- An ME network with item storage, a terminal, at least one usable recipe and a machine that actually performs it.
- Enough ME power and **one free channel**, a network connection allowance for a device. Default base idle consumption is **8192 AE/t**, with additional energy needed for crafting.

Check JEI's structure page for the full quantities of these parts, then build at the positions shown by the projection.

<ItemGrid>
<ItemIcon id="molecularmanipulator:omni_computation_controller" />
<ItemIcon id="molecularmanipulator:omni_computation_casing" />
<ItemIcon id="molecularmanipulator:omni_computation_glass" />
<ItemIcon id="molecularmanipulator:infinite_parallel_matrix" />
<ItemIcon id="molecularmanipulator:infinite_crafting_storage" />
<ItemIcon id="molecularmanipulator:universal_pattern_matrix" />
<ItemIcon id="molecularmanipulator:computation_data_entangler" />
<ItemIcon id="molecularmanipulator:computation_energy_stabilizer" />
<ItemIcon id="molecularmanipulator:computation_output_node" />
<ItemIcon id="molecularmanipulator:computation_crystal_pylon" />
</ItemGrid>

<RecipeFor id="molecularmanipulator:omni_computation_controller" fallbackText="Check JEI for the controller's Fabrication Well recipe and the structure material list." />

## Build and try an order

1. Place the controller, open its interface and enable **Projection**. Clear conflicts and check that the structure fits within world height limits.
2. Gather the JEI material list in your inventory or an ME network connected to the controller. Select **Build**. Materials come from your inventory first, then ME.
3. Wait for construction to finish. Confirm formation and network connection. Put the terminal, ME storage and actual crafting machine on the **same network**.
4. Prepare an "oak log → oak planks" pattern in a rewrite machine or a Sequence Array's main library. Store at least **4 logs** in ME.
5. Request **16 planks** from the terminal. Select the Omni Computation Core as the CPU in crafting confirmation, then confirm.
6. Monitor the order in AE2 Crafting Status and retrieve the products from ME. Do not put ingredients or patterns into the CPU.

## What success looks like

- The crafting confirmation screen offers this core as a CPU.
- The order starts, finishes and returns planks to ME, with the actual crafting machine on the same network.
- A suitable Star Computation Engine raises the core's order-handling capacity.

### Crafting capacity and order limits

**Crafting storage** is workspace for orders, not ME item-storage capacity. **Recipe parallelism** is how much crafting work can advance within orders. How many independent orders can run is a separate limit.

| Star Computation Engine on the same network | Order and work limits |
| --- | --- |
| No active, valid engine (L0) | All orders share **1 MiB of crafting storage** and a rolling allowance of **16 native AE2 operations**. |
| L1 to L6 | AE2 sends one craft per push. The rolling allowance ranges from 512 to 16,384 operations, doubling each level. AE2 subtracts operations used in the previous three ticks. |
| L7 to L9 | The CPU submits as many complete crafts as the target face can accept. All three tiers can send an entire order in the first batch. |
| L9 with sustained overclock | Also removes the fixed crafting storage limit. |

Overclocking doubles crafting storage at L1 to L8 and the native AE2 operation allowance at L1 to L6. From L7, orders share the work available for probing targets and submitting batches each tick. The target's capacity, remaining order, ingredients and power determine each batch size. The strongest valid engine on the network determines the tier. Running out of Star Signal Flow restores normal benefits.

## Troubleshooting

| What you see | What to do |
| --- | --- |
| The terminal cannot find this CPU | Check formation, same-network connection, power and channel. First make sure you can sustain its base idle consumption. |
| A CPU is available, but the recipe is not | Put its encoded pattern in a Sequence Array, rewrite machine or Pattern Provider. The core does not store recipes. |
| Not enough crafting storage | Split the order, wait for current orders to finish, or raise the connected engine's level. More ordinary storage cells do not enlarge CPU crafting storage. |
| An order stalls at an external machine | Check missing ingredients, Pattern Providers and machine input/output. Cyclic recipes also need an initial supply of the ingredient that starts the cycle. |
| Products are made, but the order is waiting | Free space in ME and machine outputs. Check that output returns to the same network, with room for tools and returned containers too. |
| L9 suddenly has finite limits again | Check the overclock switch and star signal flow balance. Reaching L9 does not automatically grant unlimited capabilities. |

Point a standard AE2 Pattern Provider at the machine's input face. From L7, it can batch processing patterns with no returned inputs when the complete recipe fits through that face. Supported targets include inventories with shared item slots and machines with verified independent input channels. If a machine takes only part of an accepted batch, the remaining materials stay in the provider's send queue until that side can take them.

When you dismantle a provider, queued items that fit in one stack drop loose. Larger item stacks, fluids and chemicals drop as **Recovered Pattern Inputs**. Use one on an ME interface or ME chest to deposit its contents. Any amount that does not fit stays in the parcel.

From L7, blocking mode and crafting locks still check each craft individually. Providers that cannot verify a target's capacity can send single crafts within the shared server allowance. If the CPU has ingredients and power for several crafts, search the server log for the output name to see which provider used single-craft dispatch.

Machines such as the Molecular Sequence Rewrite Array accept the tools physically needed for the batch. One tool can cover many crafts. The machine may spend several ticks checking the products and remainders at different wear states before it takes the batch from the CPU.

### When using machines from other mods

- **ECO** autocrafting integration supports **21.3.1-beta3 and later**.
- Research-permission integration for **AdvancedAE** Quantum Crafters and Reaction Chambers targets **1.6.12-1.21.1**. That is the supported integration version for those machines. Fabricating this core requires the AdvancedAE materials in its recipes, not that integration-specific version condition.

## Next steps

For wireless ME access, bind the core through Remote connection in the right sidebar. See [Sequence Wireless Hub setup](sequence_array_controller.md).

A paired Quantum Entangled Singularity is another remote option while the wireless hub is disconnected. Put one in the quantum slot and its partner in a powered AE2 quantum bridge. It needs an additional **512 AE/t and one channel**.

Before relocating, finish or cancel and settle orders, then use Reclaim Package. The package retains machine contents and the wireless binding; see [Folded Buildings and Relocation](folded_buildings.md). If the wireless hub was moved or replaced, rebind the core. Structure damage or chunk unloading retains tasks and materials; restore operating conditions to continue. When enabled by the server, multiblock chunk loading keeps the required operation and construction chunks loaded.

For the same CPU functions in one block, continue to the [Transfinite Compute Nexus](transfinite_compute_nexus.md). To keep supplies stocked without terminal orders, use a [Sequence Auto Crafter](molecular_auto_crafter.md).
