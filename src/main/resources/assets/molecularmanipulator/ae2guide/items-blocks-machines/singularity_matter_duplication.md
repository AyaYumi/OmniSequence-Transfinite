---
navigation:
  parent: items-blocks-machines/event_horizon_singularity_hub.md
  title: "Singularity Matter Duplication"
  icon: molecularmanipulator:singularity_sequence_matter_bucket
  position: 1
item_ids:
- molecularmanipulator:singularity_sequence_matter_bucket
---

# Singularity Matter Duplication

<Row>
<ItemImage id="molecularmanipulator:black_hole" scale="5" />
<ItemImage id="molecularmanipulator:singularity_sequence_matter_bucket" scale="5" />
<ItemImage id="minecraft:diamond" scale="5" />
</Row>

**Matter Duplication** on an [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) or [Compact Singularity Hub](compact_singularity_hub.md) runs in two independent stages: generating **Singularity Sequence Matter** fluid using [Miniature Black Holes](black_and_white_holes.md) + energy, and consuming stored Sequence Matter to copy any non-blacklisted sample item.

![Energy and black holes make Sequence Matter, ME fluid storage holds it, and sample copies enter ME item storage](../assets/diagrams/singularity-copy-en_us.png)

## Stage 1: Sequence Matter Generation

Place up to **64 Miniature Black Holes** (not consumed) in the **Matter Generation** slot and provide ME **fluid storage**:
- **Default yield:** **20 mB** per black hole per **20 ticks** (up to **1,280 mB / 20 ticks** with 64 black holes). Runs automatically whenever holes, energy, and ME fluid space are present (independent of Resource Collection).
- **Energy priority (`["fe", "ae"]` default):**
  - **FE:** **1,000 FE / mB** (drawn from adjacent 6-side FE sources; `20,000 FE` per hole per cycle).
  - **AE:** **256 AE / mB** (drawn from the connected ME network; `5,120 AE` per hole per cycle).
  - **Strict non-mixing:** Within one cycle, the hub **never combines FE and AE**. If the higher-priority source supplies *any* non-zero extractable energy (even less than 1 mB worth), the fallback source is skipped for that cycle.

## Stage 2: Sample Copying

Place 1 target item into the **Copy Sample** slot and provide ME **item storage**:
- **Cost & speed:** Consumes **1,000 mB** (1 bucket) of stored Sequence Matter per copy at up to **1 item/tick** (drawn from stored fluid without re-charging generation energy).
- **Data components:** The sample is kept. By default, `block_nbt_items = true` blocks samples with component changes such as custom names, enchantments, or stored data. If the server disables this setting, copies preserve those components.
- **Blacklist:** Servers can block items by exact ID, item tag, mod namespace, or registry ID regex. Blocked samples remain retrievable and spend no matter. Fluid generation and resource collection continue.
- **Safety:** Undelivered copies and partial fluid refunds are persisted and retried automatically once ME storage frees up.

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Zero Sequence Matter despite item storage | Add ME **fluid storage** (e.g., Fluid Storage Cell) — item storage cannot hold Sequence Matter. |
| FE is low and abundant AE does not take over | Cycles never mix sources; supply full FE, disconnect the weak FE cable so AE takes over, or adjust `energy_priority`. |
| Fluid stock does not rise | Remove the sample temporarily to test — copying may be consuming newly generated fluid as fast as it arrives. |
| Sample produces no copies | Check for **1,000 mB** of stored Sequence Matter and free ME item storage, then check the sample's data components and the server's duplication blacklist. |
