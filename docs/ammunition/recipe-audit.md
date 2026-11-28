# Recipe audit — 2026-11-19

The project packages 95 RecipeManager definitions and four additional CBC block recipes. The dedicated server loaded 79 of the 95 definitions in the base profile and 80 with Radars. Every absent definition has a loading condition. A missing conditional override is not evidence of a broken production path.

In the Radars profile, 14 representative crafting inputs selected the intended vanilla recipe and produced the same item, count and components through Create's Mechanical Crafter handler. Twelve rocket recipes also passed matching and assembly checks for all three payload layouts. These checks exercise the machine's recipe logic. Physical machine cycles, recipe-book discovery, costs across the full progression and arbitrary component combinations remain unverified.

| Item | Current Recipe | Loads Correctly | Manual Crafting | Create Automation | Additional Recipe Needed | Issue |
|---|---|---|---|---|---|---|
| cbc_at:apds_item ×2 | cbc_at:apds_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:apdsfs_item ×2 | cbc_at:apdsfs_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| dynamic | cbc_at:cluster_munition_assembly (cbc_at:cluster_munition_assembly) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbc_at:rocket_pod_breech_mould | cbc_at:cutting/rocket_pod_breech_cast_mould (create:cutting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:rocket_pod_rail_mould | cbc_at:cutting/rocket_pod_rail_cast_mould (create:cutting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:twin_autocannon_barrel_mould | cbc_at:cutting/twin_autocannon_barrel_cast_mould (create:cutting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:ha_ap_item ×2 | cbc_at:ha_ap_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:ha_apds_item ×2 | cbc_at:ha_apds_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:ha_apdsfs_item ×2 | cbc_at:ha_apdsfs_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| dynamic | cbc_at:ha_fuzing (cbc_at:ha_munition_fuzing) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:ha_he_item ×2 | cbc_at:ha_he_item (minecraft:crafting_shaped) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:ha_heat_item ×2 | cbc_at:ha_heat_item (minecraft:crafting_shaped) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:ha_hef_item ×2 | cbc_at:ha_hef_item (minecraft:crafting_shaped) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:ha_munition_assembly (createbigcannons:cartridge_assembly) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:ha_smoke_item ×2 | cbc_at:ha_smoke_item (minecraft:crafting_shaped) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:ha_tracer (createbigcannons:tracer_application) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:ha_tracer_removal (createbigcannons:tracer_removal) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:ha_unfuzing (cbc_at:ha_munition_unfuzing) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:he_item ×2 | cbc_at:he_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:heavy_autocannon_ammo_box ×1 | cbc_at:heavy_autocannon_ammo_box (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:heavy_autocannon_empty_cartridge ×2 | cbc_at:heavy_autocannon_empty_cartridge (minecraft:crafting_shaped) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:heavy_autocannon_munition_assembly (createbigcannons:cartridge_assembly) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:hei_item ×2 | cbc_at:hei_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:wrought_iron_medium_rocket_rail ×1 | cbc_at:medium_rocket_rail (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbc_at:wrought_iron_medium_rocket_rail_breech ×1 | cbc_at:medium_rocket_rail_breech (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| dynamic | cbc_at:munition/caseless_munition_assembly (cbc_at:caseless_munition_assembly) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:munition/cluster_munition_assembly (cbc_at:cluster_munition_assembly) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| dynamic | cbc_at:munition/grapeshot_cartridge (cbc_at:caseless_munition_assembly) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| dynamic | cbc_at:munition/grapeshot_caseless (cbc_at:caseless_munition_assembly) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| dynamic | cbc_at:munition/heavy_autocannon_munition/ha_fuzing (cbc_at:ha_munition_fuzing) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:munition/heavy_autocannon_munition/ha_unfuzing (cbc_at:ha_munition_unfuzing) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| dynamic | cbc_at:munition/rocket/medium_rocket_assembly (cbc_at:medium_rocket_assembly) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| dynamic | cbc_at:munition/rocket/rocket_assembly (cbc_at:rocket_assembly) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| dynamic | cbc_at:munition/rocket/rocket_fuzing (cbc_at:rocket_fuzing) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:big_rocket_rail ×1 | cbcatfix:big_rocket_rail (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbcatfix:big_rocket_rail_breech ×1 | cbcatfix:big_rocket_rail_breech (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbcatfix:large_rocket_propellant | cbcatfix:compacting/large_rocket_propellant (create:compacting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_rocket_propellant | cbcatfix:compacting/medium_rocket_propellant (create:compacting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:small_rocket_propellant | cbcatfix:compacting/small_rocket_propellant (create:compacting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:rapid_cycling_module_mould | cbcatfix:cutting/rapid_cycling_module_mould (create:cutting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:traverse_gear_module_mould | cbcatfix:cutting/traverse_gear_module_mould (create:cutting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:flak_shell ×1 | cbcatfix:flak_shell (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:ha_flak_item ×2 | cbcatfix:ha_flak_item (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbcatfix:heat_shell ×1 | cbcatfix:heat_shell (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:heavy_he_shell ×1 | cbcatfix:heavy_he_shell (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:cluster ×1 | cbcatfix:mechanical_crafting/cluster_he (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:cluster ×1 | cbcatfix:mechanical_crafting/cluster_heat (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:cluster ×1 | cbcatfix:mechanical_crafting/cluster_hef (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:cluster ×1 | cbcatfix:mechanical_crafting/cluster_smoke (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:ap_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/ap_rocket_item_double_payload (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbc_at:ap_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/ap_rocket_item_lightweight (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:ap_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/ap_rocket_item_long_range (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:big_ap_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/big_ap_rocket_double_payload (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:big_ap_rocket ×1 | cbcatfix:mechanical_crafting/rockets/big_ap_rocket_lightweight (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:big_ap_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/big_ap_rocket_long_range (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:big_cluster_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/big_cluster_rocket_double_payload (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:big_cluster_rocket ×1 | cbcatfix:mechanical_crafting/rockets/big_cluster_rocket_lightweight (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:big_cluster_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/big_cluster_rocket_long_range (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:big_flak_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/big_flak_rocket_double_payload (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:big_flak_rocket ×1 | cbcatfix:mechanical_crafting/rockets/big_flak_rocket_lightweight (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:big_flak_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/big_flak_rocket_long_range (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:big_he_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/big_he_rocket_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:big_he_rocket ×1 | cbcatfix:mechanical_crafting/rockets/big_he_rocket_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:big_he_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/big_he_rocket_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:big_heat_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/big_heat_rocket_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:big_heat_rocket ×1 | cbcatfix:mechanical_crafting/rockets/big_heat_rocket_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:big_heat_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/big_heat_rocket_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:flak_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/flak_rocket_item_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:flak_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/flak_rocket_item_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:flak_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/flak_rocket_item_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:he_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/he_rocket_item_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:he_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/he_rocket_item_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:he_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/he_rocket_item_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:hei_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/hei_rocket_item_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:hei_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/hei_rocket_item_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:hei_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/hei_rocket_item_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_ap_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/medium_ap_rocket_item_double_payload (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbc_at:medium_ap_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/medium_ap_rocket_item_lightweight (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:medium_ap_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/medium_ap_rocket_item_long_range (create:mechanical_crafting) | MISSING | NOT TESTED | NOT TESTED | NOT TESTED | conditional: [{"type":"neoforge:false"}] |
| cbcatfix:medium_flak_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/medium_flak_rocket_double_payload (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:medium_flak_rocket ×1 | cbcatfix:mechanical_crafting/rockets/medium_flak_rocket_lightweight (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:medium_flak_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/medium_flak_rocket_long_range (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:medium_he_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/medium_he_rocket_item_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:medium_he_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/medium_he_rocket_item_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_he_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/medium_he_rocket_item_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_heat_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/medium_heat_rocket_item_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:medium_heat_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/medium_heat_rocket_item_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_heat_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/medium_heat_rocket_item_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_hef_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/medium_hef_rocket_item_double_payload (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbc_at:medium_hef_rocket_item ×1 | cbcatfix:mechanical_crafting/rockets/medium_hef_rocket_item_lightweight (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:medium_hef_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/medium_hef_rocket_item_long_range (create:mechanical_crafting) | VERIFIED | NOT TESTED | NOT TESTED | NOT TESTED |  |
| cbcatfix:small_smoke_rocket_double_payload ×1 | cbcatfix:mechanical_crafting/rockets/small_smoke_rocket_double_payload (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:small_smoke_rocket ×1 | cbcatfix:mechanical_crafting/rockets/small_smoke_rocket_lightweight (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| cbcatfix:small_smoke_rocket_double_fuel ×1 | cbcatfix:mechanical_crafting/rockets/small_smoke_rocket_long_range (create:mechanical_crafting) | VERIFIED | — | VERIFIED | No | Recipe match and assembly |
| create_radar:guided_fuze ×1 | cbcatfix:radars_guided_fuze (minecraft:crafting_shaped) | VERIFIED | VERIFIED | AUTOMATABLE ALREADY | No |  |
| cbcatfix:unbored_rapid_cycling_module | cbcatfix:casting/rapid_cycling_module (createbigcannons:cannon_casting) | NOT TESTED | — | NOT TESTED | NOT TESTED | CBC block recipe manager |
| cbcatfix:unbored_traverse_gear_module | cbcatfix:casting/traverse_gear_module (createbigcannons:cannon_casting) | NOT TESTED | — | NOT TESTED | NOT TESTED | CBC block recipe manager |
| cbcatfix:unfinished_rapid_cycling_module | cbcatfix:drilling/rapid_cycling_module (createbigcannons:drill_boring) | NOT TESTED | — | NOT TESTED | NOT TESTED | CBC block recipe manager |
| cbcatfix:unfinished_traverse_gear_module | cbcatfix:drilling/traverse_gear_module (createbigcannons:drill_boring) | NOT TESTED | — | NOT TESTED | NOT TESTED | CBC block recipe manager |
