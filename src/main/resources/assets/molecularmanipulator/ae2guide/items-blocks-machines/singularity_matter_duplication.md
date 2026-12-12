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

Put [Miniature Black Holes](black_and_white_holes.md) in an [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) or [Compact Singularity Hub](compact_singularity_hub.md) and supply power. The hub makes **Singularity Sequence Matter** and stores it in ME. Place an item in the sample slot to use the stored matter to copy it.

![Energy and black holes make Sequence Matter, ME fluid storage holds it, and sample copies enter ME item storage](../assets/diagrams/singularity-copy-en_us.png)

## Stage 1: Sequence Matter Generation

Place up to **64 Miniature Black Holes** (not consumed) in the **Matter Generation** slot and provide ME **fluid storage**:
- **Default yield:** **20 mB** per black hole per **20 ticks** (up to **1,280 mB / 20 ticks** with 64 black holes). Runs automatically whenever holes, energy, and ME fluid space are present (independent of Resource Collection).
- **Power sources:** By default, the hub uses FE first, then AE.
  - **FE:** **1,000 FE / mB** (drawn from adjacent 6-side FE sources; `20,000 FE` per hole per cycle).
  - **AE:** **256 AE / mB** (drawn from the connected ME network; `5,120 AE` per hole per cycle).
  - **Strict non-mixing:** Within one cycle, the hub **never combines FE and AE**. If the higher-priority source supplies *any* non-zero extractable energy (even less than 1 mB worth), the fallback source is skipped for that cycle.

## Stage 2: Sample Copying

Place 1 target item into the **Copy Sample** slot and provide ME **item storage**:
- **Cost & speed:** Consumes **1,000 mB** (1 bucket) of stored Sequence Matter per copy at up to **1 item/tick** (drawn from stored fluid without re-charging generation energy).
- **Sample limits:** The original stays in the slot. By default, the hub cannot copy renamed items, enchanted items, or items with stored data. If the server allows them, copies keep those details.
- **Blocked items:** Servers can block specific items. You can take a blocked sample back without spending matter. The hub still produces fluid and collects resources.
- **Full storage:** The hub holds copies and any matter it needs to return until ME has room again.

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Zero Sequence Matter despite item storage | Add ME **fluid storage** (e.g., Fluid Storage Cell) — item storage cannot hold Sequence Matter. |
| FE is low but the hub does not use AE | Each cycle uses one power source. Supply more FE or disconnect the FE cable to use AE. The server owner can also change which source the hub tries first. |
| Fluid stock does not rise | Remove the sample temporarily to test — copying may be consuming newly generated fluid as fast as it arrives. |
| Sample produces no copies | Check that ME has at least **1,000 mB** of matter and space for items. Make sure the server allows copying this sample. |
