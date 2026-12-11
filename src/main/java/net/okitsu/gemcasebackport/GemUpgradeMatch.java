package net.okitsu.gemcasebackport;

import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.placebo.reload.DynamicHolder;

/** The two material slots and costs needed for one rarity upgrade. */
public record GemUpgradeMatch(DynamicHolder<LootRarity> source, DynamicHolder<LootRarity> target,
                              int dustSlot, int dustCost, int materialSlot, int materialCost) {}
