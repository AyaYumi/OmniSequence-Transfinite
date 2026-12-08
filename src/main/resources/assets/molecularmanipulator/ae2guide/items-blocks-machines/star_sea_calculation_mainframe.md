---
navigation:
  parent: omnisequence-index.md
  title: "Star Sea Calculation Mainframe"
  icon: molecularmanipulator:star_sea_calculation_mainframe
  position: 1215
item_ids:
- molecularmanipulator:star_sea_calculation_mainframe
---

# Star Sea Calculation Mainframe

<Row>
<ItemImage id="molecularmanipulator:star_sea_calculation_mainframe" scale="4" />
<ItemImage id="molecularmanipulator:star_signal_storage_cell" scale="4" />
<ItemImage id="ae2:fluix_glass_cable" scale="4" />
</Row>

The **Star Sea Calculation Mainframe** is a single-item deployable **5 × 5 × 9** building that generates [Star Signal Flow](star_signal_flow.md) directly into your [ME Network](ae2:ae2-mechanics/me-network-connections.md) for optional [Star Computation Engine](star_computation_engine.md) overclocking and Signal-Induced Crystallization.

## Placement & Wiring

- **Site:** Requires a flat, sturdy **5 × 5** foundation with **9 clear blocks** above. Hold the item facing the front center of the foundation; right-click when the ghost preview turns cyan.
- **ME socket:** Connect an ME cable **only** to the outward face of the **white socket at the bottom front center** (**1 AE2 channel**, **0 AE/t** idle power). Does not support wireless hub binding.
- **Storage required:** Insert a [Star Signal Storage Cell](star_signal_flow.md) into an ME Drive or ME Chest on the same network.
- **Status & removal:** Empty-hand right-click any part of the building to inspect status, output rate, and blocking conditions. Mining any solid part with an **iron pickaxe or better** cleanly dismantles the entire 5 × 5 × 9 building back into 1 item (leaving the foundation intact).

## Operating Conditions & Output Rates

| Environment | Time Requirement | Roof Light (`5 × 5` at `Y + 9`) | Default Output / Local Tick | Default Cost / Local Tick |
| --- | --- | --- | ---: | ---: |
| **Normal Skylit Dimension** (non-fixed time) | Night (`13000–22999` ticks) | All 25 blocks **≤ 7** | **128 bit** | **1,024 AE** |
| **Detached Signal Realm** ([Simulation Lantern](simulation_lantern.md)) | Anytime (eternal night) | All 25 blocks **≤ 7** | **1,024 bit** (**8×**) | **1,024 AE** |

> Both block light and night sky light count toward the `≤ 7` roof check. In the Detached Signal Realm, dimension time alternates between 0.5× and 2× every 5–15 seconds, scaling real-second throughput and AE draw proportionally.

## Recipe

<RecipeFor id="molecularmanipulator:star_sea_calculation_mainframe" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Preview stays red | Clear the entire 5 × 5 × 9 volume, check all 25 solid foundation blocks, height limits, and build permissions. |
| Not producing at night | Empty-hand right-click to read the exact blocker: verify ME cable on the front-bottom-center white socket, 1 channel, `1,024 AE/t`, Star Signal Storage Cell space, and roof light `≤ 7` on all 25 cells. |
| Signal stored but invisible in terminal | Enable **Star Signal Flow** under the terminal's **Configure Visible Types** sidebar. |
