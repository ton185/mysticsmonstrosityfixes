# Mystic's  Fixes
Some fixes originally for Mystic's Monstrosity modpack

## 1.21.1 NeoForge port

This branch targets Minecraft 1.21.1 on NeoForge 21.1.268. The core infrastructure, the vanilla
fixes, the Atlas downscaling and AtlasViewer mip suites, the resource-cache experimental mixin, and
the integrations below have been ported to the 1.21.1 APIs:

- Atlas downscaling, AtlasViewer mip levels, and the VRAM F3 line
- Client reconnect/level/resource-reload leak cleanup
- Experience orb single-award and int-value persistence
- Remove-all-effects CME fix, Aether/vanilla game-event listener CME fix
- Placeable Plants soil rules
- Avaritia shapeless/catalyst recipe matching
- Everlasting Abilities permanent attribute modifiers and the uncap tweaks
- Apothic Attributes number formatting
- Dynamic Trees Plus huge-mushroom rot
- AtlasViewer, ModernFix bake-event iteration, FTB Library/JEI, FTB Essentials `/rtp` probing,
  Offgrid's Better Cubic Chunks bridge, Item Collectors, Capsule recall lag, Jade enum plugins,
  Mahou Tsukai shader double-close, Minecontrollers skull registration, Krypton
  VarInt size, FLib potion merge, Blood Magic Curios null check, BielGG weapon-slot and recursion
  fixes, GUI Scale Additions click fix, Soulslike Weaponry load check, and the Enchantment Level
  Break anvil tweak
- Better Cubic Chunks' layered Cubic preset generation band. The 0.1.9 data only generates
  Y -320..2367, while its own biome layers and noise settings describe an underdeep, a magma sea,
  caverns and sky islands from Y -16384..3584. The fix restores that full range, so the deep,
  cavern and sky biomes actually get terrain. Heightmap decoration now uses the cube being
  decorated, the surface climate sampler is cached instead of allocated per biome lookup, and
  `/locate biome` validates a bounded set of columns instead of freezing the server. Cubes are
  burst-sent for fast flight and short moves, while far teleports stream at the normal rate so
  they cannot bury the client in cube packets; cubic column sending is no longer clamped to a
  handful of columns per tick, and Unclaimed Chunks Regenerator is stopped from wiping only the
  vanilla half of a cubic column

### Cubic compatibility with large packs

The layered Cubic preset replaces the chunk scheduler's column generation with BCC's cube
scheduler. Mods that replace the same scheduler need a few guards:

- **C2ME** is the main conflict. BCC's density-function support can use C2ME's DFC compiler, but
  C2ME's rewritten chunk system, notickvd, scheduling, chunk I/O and threaded-lighting modules own
  the same `ChunkHolder` tickets and unload decisions. When MixinSquared (bundled by C2ME) is
  present and Better Cubic Chunks is installed, this mod disables those C2ME modules and leaves
  the DFC, aquifer and worldgen optimizations enabled. Start the JVM with
  `-Dmysticmonstrosityfixes.keepC2MEChunkSystem=true` to opt out.
- **Chunk Sending** clamps player column sending to 15 columns per tick. Cubic dimensions need
  columns before their cubes can be sent, so the cubic path uses a 64-column budget.
- **ModernFix**'s `mixin.perf.worldgen_allocation`, `mixin.perf.climate_column_cache` and
  `mixin.perf.optimize_surface_rules` groups assume a vanilla column is generated once and then
  decorated. BCC creates a noise chunk per cube and reuses column density functions across the
  full vertical range, which turns those caches into a multi-second cost per cube. The groups are
  disabled while BCC is installed; opt out with
  `-Dmysticmonstrosityfixes.keepModernFixWorldgenAllocation=true`.
- **Unclaimed Chunks Regenerator** deletes vanilla column data but cannot delete BCC's separate
  cube storage. Its queue processor now skips cubic dimensions, so it cannot leave a freshly
  generated column sitting on top of stale cubes.
- **Terralith, TerraFusion and similar terrain replacers** patch the vanilla
  `minecraft:overworld` noise settings or surface rules. The Cubic preset ships its own
  `bettercubicchunks:cubic_overworld` settings, so without help their biomes appear through the
  overworld biome preset but their terrain shape and biome surface rules do not reach the cubic
  generator. The mod splices the active overworld router and surface rule into the normal surface
  band (`minecraft:overworld` minY+5..maxY, normally -59..320); BCC keeps the cavern, underdeep and
  sky bands. This gives Terralith/TerraFusion their surface terrain while preserving the Cubic
  preset's sky islands. Opt out with
  `-Dmysticmonstrosityfixes.keepCubicOverworldNoise=true`.
- **Smoothchunk, Chunk Sending, FTB Chunks and ModernFix** do not need to be removed; they only
  touch column lifetime, packet batching or client rendering. BCC's own cube storage is separate.

### Cubic lighting fixes

BCC marks a cube lit as soon as its light task finishes, but the light engine can still have no
sky-light layer for that cube. The client trusts server sky light in cubic dimensions, so the cube
arrives dark. The fix fills the open-sky part of such a cube from its highest solid block (and the
column's sky source), queues the layer, and sends a fallback layer in the cube payload if the
server still had none when the packet was built. Sky islands, high platforms and newly loaded
open-sky cubes now arrive lit; caves under the surface stay dark. Block light and existing
non-empty server layers are left alone.
<p>
Sky islands also used to cast a shadow down the entire cubic column, leaving the air between the
island and the ground black. Cube payloads for dark columns under an island now use a bounded
shadow instead: the island shades 12 Cubic cubes (192 blocks) below itself and the air below is lit
until the ground. Only the island's underside starts that long shadow, so a tree under the island
or a tree that merely pokes above the surface band does not get a whole-column shadow; leaves and
other light-filtering blocks below the island shade normally. Layers that already contain server
light are not rewritten, which keeps the island surface and tree canopies at their real BCC light
levels. The ground and everything below it keep BCC's normal light, so caves stay dark. The length
is `mixin.fixes.bettercubicchunks_sky_shadow_depth` in blocks; the default 192 is 12 Cubic cubes,
and 12 is 12 blocks.

Mod-specific fixes whose 1.21.1 target mods do not exist yet, or whose internals changed too much
for a safe port, are kept for reference under `src/unported/java` and are not compiled. The mixin
plugin skips every optional target that is absent, so a pack without those mods still starts
normally. Options for unported fixes remain in the config file as reserved keys.

## What?
Basically just a collection of hacky fixes or small changes to other mods, either for compatibility or to fix crashes that we decided to release to the public now.

## Mixin Config

Options live in `config/mysticmonstrosityfixes-common.toml`, which is a standard NeoForge config and can be edited in-game with a config screen mod. Each mixin has its own snake_case key under `[mixin.fixes]` unless it only works as part of a set; the generated file lists every option. `[mixin.experimental] enabled` starts false, so the experimental mixins stay off until it is set to true. `[mixin.tweaks] enabled` also starts false and gates every tweak. Mixins that have to stay enabled together share one key: `mixin.fixes.avaritia_recipe_lookup_hang`, `mixin.fixes.atlasviewer_mip_levels`, `mixin.fixes.bielgg_weapon_spell_slots`, `mixin.fixes.botany_pot_lookup`, `mixin.fixes.dimension_id`, `mixin.fixes.faktocraft_covers`, `mixin.fixes.fastrecipes_condition_context`, `mixin.fixes.flib_potion_effect_race`, `mixin.fixes.full_mob_effect_amplifier`, `mixin.fixes.huge_mushroom`, `mixin.fixes.illage_projectile_category`, `mixin.fixes.immersive_convergence`, `mixin.fixes.modernfix_bake_event_iteration`, `mixin.fixes.resource_reload_leak`, `mixin.fixes.voltex_covers`, `mixin.experimental.bootcache`, and `mixin.experimental.blockatlas`. For example, `mixin.fixes.gui_scale_click=false` disables only that fix. Mixin changes take effect on the next game restart. Existing `mysticmonstrosityfixes.properties` files are migrated automatically. The mixin classes are split across `mixin/fixes`, `mixin/experimental`, and `mixin/tweaks`.

### Fixes

- Correct Spartan Shields' `shield_patterns` atlas source, which points at the whole entity texture directory and copies every mod's entity textures into the shield atlas even though nothing there draws them. The source now reads only `entity/shield` [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/SpartanShieldsAtlasSourceFix.java)]
- Downscale oversized sprites before they are stitched into an atlas. Put one `"<sprite id regex>=<factor>"` entry per line in `config/mysticmonstrosityfixes_atlas_downscaling_entries.txt`; blank lines and lines starting with `#` are ignored. The regex must match the whole sprite id and the first matching entry wins. A factor of 1 halves both dimensions, 2 quarters them, and so on. Dimensions are floored and never drop below 1, and the sprite's maximum mip level falls with the new dimensions, stopping at 0. Entry changes apply after a resource reload (F3+T) [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AtlasDownscalingFix.java), [downscaler](src/main/java/com/name/mysticmonstrosityfixes/AtlasDownscaling.java), [entries](src/main/java/com/name/mysticmonstrosityfixes/AtlasDownscalingEntries.java)]
- Let AtlasViewer's mip sliders use each sprite's own mip ceiling, including odd-sized sprites: the atlas screen stops at the largest sprite's one-pixel level, while the sprite details screen stops at that sprite's one-pixel level. Missing levels are generated on demand for the atlas currently on screen and released when the slider returns to 0, the atlas is switched, or the viewer is closed. Applies to both the atlas screen and the sprite details screen [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AtlasViewerMipLevelsFix.java), [screens](src/main/java/com/name/mysticmonstrosityfixes/atlasviewer/AtlasViewerMipScreenEvents.java), [generator](src/main/java/com/name/mysticmonstrosityfixes/atlasviewer/AtlasMipLevels.java)]
- Stop Re:Avaritia's Extreme Crafting Table from freezing the server on a shapeless recipe lookup. Forge's `RecipeMatcher` backtracks over every possible input-to-ingredient pairing, which is exponential when many ingredients accept the same tagged items; a 9x9 lookup spent 360 seconds in `backtrack` and tripped the watchdog. Matching now uses a polynomial augmenting-path search with the same result [[matcher](src/main/java/com/name/mysticmonstrosityfixes/avaritia/FastRecipeMatcher.java), [shapeless recipe](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AvaritiaShapelessRecipeHangFix.java), [catalyst recipe](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AvaritiaCatalystRecipeHangFix.java)]
- Give FastRecipes' replacement recipe manager the server's real Forge condition context. Its no-arg constructor leaves `RecipeManager`'s context at `ICondition.IContext.EMPTY`, so Forge and KubeJS evaluate `forge:tag_empty` against empty tags and silently drop conditional recipes such as Iron Furnaces' copper furnace. The fix runs after FastRecipes installs its manager and before KubeJS captures the context, and leaves the fast recipe index and async loader untouched [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FastRecipesConditionContextFix.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/RecipeManagerConditionContextAccessor.java)]
- Let Polymorph choose recipes through FastRecipes' replacement recipe manager. FastRecipes overrides both `getRecipeFor` overloads and never calls the superclass method that Polymorph hooks, so block entities kept using FastRecipes' first match, Polymorph never built the list of matching recipes for the client, and selecting a different recipe did nothing. The fix applies Polymorph's own head hooks to `FastRecipeManager`; transient crafting containers are routed through their owning menu's player recipe data, so crafting tables and AE2-style terminals get the full selection list too. This also covers the FastWorkbench table because Polymorph's `polymorph-integrations` config declares `JAVA_16` while its FastBench integration mixin is Java 17, so Mixin rejects that mixin and the table falls back to `getRecipeFor`. Containers Polymorph does not handle still use the fast index [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FastRecipesPolymorphCompatFix.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/TransientCraftingContainerAccessor.java)]
- Cut Botany Pots tick cost by collapsing repeated sync packets, skipping empty pots, and skipping hopper lookups when a pot has nothing to export [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BotanyPotLagFix.java)]
- Spawn each XP award as one orb holding the whole amount instead of splitting it into pieces that each scan nearby orbs for merging. A single kill with this pack's XP multipliers could run that scan hundreds of times, and Clumps and ServerCore made each scan more expensive. Spawning directly also skips Clumps' spawn-time scan without depending on it, while its instant pickup still pays out the whole orb at once because it reads the orb's value; orbs merged after they spawn keep working as before. The orb value is stored as an int too, so one large orb survives a chunk save instead of being truncated by vanilla's short tag [[award](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ExperienceOrbSingleAwardFix.java), [persistence](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ExperienceOrbValuePersistenceFix.java)]
- Cache Botany Pots soil and crop recipe lookups instead of copying and scanning the full recipe list on every call [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BotanyPotLookupLagFix.java), [ingredient accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/IngredientAccessor.java), [recipe accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/RecipeManagerAccessor.java)]
- Disable Capsule's recall enchantment tick, which was a source of lag [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/CapsuleDisableRecallEnchantment.java)]
- Disable Eidolon Repraised's heart overlay. Rendering it lagged badly for players with a lot of health [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/EidolonRepraisedHeartLagFix.java)]
- Skip Embers world rendering while Immersive Portals is drawing a portal [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/EmbersMixin.java)]
- Wrap Faktocraft's coverable block models the first time they are requested. Looking each one up during the bake event bakes it, and that listener took 14.25 seconds on this boot [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FaktocraftCoverBakeFix.java), [dynamic lookup](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ModernFixCoverBakeFix.java)]
- Stop mods from forcing ModernFix to bake models outside their own namespace when they iterate the bake event registry. A listener that walked every entry forced the whole pack to bake in 5.4 minutes; entry and key iteration now only materializes the calling mod's own models plus models another listener already baked, and `replaceAll` uses the same view [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ModernFixBakeEventIterationFix.java), [view](src/main/java/com/name/mysticmonstrosityfixes/model/BakeEventModelView.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ModernFixDynamicModelProviderAccessor.java)]
- Bake Immersive Convergence split models from the machines it registered, including machines registered by addons in other namespaces, instead of walking every baked-model key [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ImmersiveConvergenceBakeFix.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/SplitModelHandlerAccessor.java)]
- Wrap Voltex cover and structural-glass models the first time they are requested. Looking up every coverable state during the bake event took 18.92 seconds on this boot [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/VoltexCoverBakeFix.java), [dynamic lookup](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/VoltexDynamicCoverFix.java)]
- Skip Lodestone's depth-buffer copy while Immersive Portals is drawing a portal [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/LodestoneMixin.java)]
- Cache Soulslike Weaponry's "is a combat mod loaded" check instead of repeating it every tick [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/MixinSoulslikeWeaponryLoadCheck.java)]
- Stop a concurrent modification crash in the game-event listener list, seen with Aether, by iterating a snapshot [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AetherCMEFixMixin.java)]
- Stop BielGG's Spells from stack-overflowing when a projectile's owner chain loops back on itself [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BielGGBrokenScriptRecursionFix.java)]
- Stop BielGG's Spells from adding an empty Iron's Spellbooks container and `BielGGSwordSpellSlot`/`BielGGAxeSpellSlot` NBT to every sword and axe; new items keep their original NBT [[swords](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/SwordSpellContainerFix.java), [axes](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AxeSpellContainerFix.java)]
- Fix a crash in Blood Magic when the player does not have a curios inventory [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BloodMagicNullCapabilityFix.java)]
- Fix a crash when Capsule tries to render a preview for improperly coded blocks [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/CapsulePreviewCrashFix.java)]
- Replace Dynamic Trees Plus's broken huge-mushroom rot with the normal Dynamic Trees rot behavior [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/HugeMushroomSpeciesMixin.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/SpeciesAccessor.java)]
- Fix a crash in FTB Library's JEI integration when the JEI runtime is null [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FTBLibraryNullFix.java)]
- Stop FTB Essentials' `/rtp` from generating a full chunk for every random candidate. The command loaded the candidate chunk with `Level.getChunkAt` so that `getHeightmapPos` could read its heightmap, which ran structure starts, features and lighting for locations that were usually discarded. One measured `/rtp` tried 71 candidates and took 7m45s; the hot chunk worker was inside Formations' structure placement. The probe now asks the chunk generator for the base height of the noise column, and only the destination chunk is generated by the teleport. With Better Cubic Chunks this stays inside BCC's active generation band instead of scanning the whole cubic column; a bounded height accessor guards the case where BCC's band metadata is missing [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FTBEssentialsRtpProbeFix.java)]
- Stop FTB Essentials' `/back` safety search from generating a chunk for every candidate. It walks a 33x33 spiral around the saved position and calls `ServerLevel.getBlockState` for each one; after a far `/rtp` the entire spiral is unloaded, so the search generated hundreds of chunks before the teleport started. Unloaded candidates now count as open air, which selects the saved position, and only the destination chunk is loaded by the teleport itself. Loaded chunks keep the normal suffocation check. Controlled by `mixin.fixes.ftb_essentials_back_probe_fast` [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FTBEssentialsBackProbeFix.java)]
- Stop Explorer's Compass and Nature's Compass teleport scans from generating the destination chunk just to find a safe Y. They scan up and down from sea level with `Level.getBlockState`; the destination is usually unloaded, so the first lookup generated the whole chunk. Unloaded destinations now use the noise-column surface height and only the teleport loads the chunk. Loaded destinations keep the original free-space scan. Controlled by `mixin.fixes.compass_teleport_probe_fast` [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/CompassTeleportProbeFix.java)]
- Stop FTB Chunks' map teleport from generating the destination chunk when the map does not know its Y. The packet called `ServerLevel.getChunkAt` and read the chunk heightmap; an unloaded destination now uses the noise-column height, and the water probe is skipped only for that synthetic path. Loaded chunks keep the normal heightmap and water adjustment. Controlled by `mixin.fixes.ftb_chunks_map_teleport_probe_fast` [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FTBChunksMapTeleportProbeFix.java)]
- Fix Mahou Tsukai's `ClipShaderInstance.close()` double-closing `MODEL_MATRIX` and `CLIP_PLANE`. The second close frees an already-freed native uniform buffer, corrupts jemalloc, and later crashes unrelated native allocations. Shader reloads now close each uniform once [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/MahouTsukaiShaderDoubleCloseFix.java)]
- Fix a rare crash in FLib's potion merge when an effect disappears between its `hasEffect` check and its `getEffect` lookup, seen with Cyclic's Venom enchant [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FLibPotionEffectRaceFix.java)]
- Send full-int mob effect amplifiers in `ClientboundUpdateMobEffectPacket` instead of truncating them to a signed byte, and use that value when the client creates the `MobEffectInstance`. Levels above 127 no longer wrap negative in client-side effect calculations; JEED's Health Boost shows `+604 Max Health` at amplifier 150 instead of `-420`. The packet format changes, so both sides must use the same setting [[packet](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ClientboundUpdateMobEffectPacketFullAmplifierFix.java), [client](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ClientPacketListenerFullEffectAmplifierFix.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/effect/FullEffectAmplifierPacket.java)]
- Stop Everlasting Abilities' attribute bonuses from being reapplied every tick as transient modifiers; they are now permanent, applied on level changes, and stale modifiers are removed [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/EverlastingAbilitiesAttributeFix.java)]
- Format large attribute values on Apothic Attributes' attribute screen. Values below one million keep locale grouping (`100,000`), values from one million to below one quadrillion use up to two decimals with `M`, `B`, or `T` suffixes (`1.23M`, `1B`, `1T`), and values at or above one quadrillion use scientific notation (`1.23e15`). Row values, tooltip current/base/min/max values, modifier values, and the modifier formula all use the same formatting [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ApothicAttributeNumberFormatFix.java), [format](src/main/java/com/name/mysticmonstrosityfixes/apothic/ApothicAttributeValueFormat.java)]
- Make Item Collectors insert new drops into the collector before they become item entities, so loot explosions do not spawn thousands of entities; the normal tick scan still handles items already in the world [[events](src/main/java/com/name/mysticmonstrosityfixes/itemcollectors/ItemCollectorsInstantPickupFix.java), [collector](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ItemCollectorBlockEntityMixin.java)]
- Release the translation cache on a language or resource reload. Each `TranslatableContents` keeps the `ClientLanguage` it last rendered with, and old chat history, the HUD overlay, the title and subtitle, and mod-held components pinned five stale language maps at about 24 MB each in the heap dump. Every live component weakly registers itself, and the cleanup clears `decomposedWith` and `decomposedParts` after `Language.inject`, so it covers components without knowing where a mod stores them [[cleanup](src/main/java/com/name/mysticmonstrosityfixes/leaks/LanguageReloadLeakCleanup.java), [reload hook](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/LanguageReloadLeakFix.java), [registration](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/TranslatableContentsLeakFix.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/TranslatableContentsCacheAccessor.java)]
- Stop the "has no attributes" error for Illage and Spillage's thrown axe and bone by tagging those projectiles as miscellaneous [[code](src/main/java/com/name/mysticmonstrosityfixes/illage/IllageProjectileCategoryFix.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/EntityTypeCategoryAccessor.java)]
- Give Applied Energistics 2's spatial storage dimension an Immersive Portals dimension id when the id record is missing it [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/DimensionIdManagementMixin.java), [accessor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/DimensionIdRecordAccessor.java)]
- Keep AE2 Lightning Tech's Tianshu pattern transfer working on JEI 15.74. The transfer button moved to `RecipeTransferButtonController`, so Lightning Tech's mixin missed its target and never recorded the recipe or held the recipe screen for a direct upload [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/Ae2ltJeiRecipeTransferFix.java)]
- Keep AE2 Crafting Optimizer's memoized pattern lookup and Insane AE2 Addons' provider-card filter working on the same `CraftingTreeNode.buildChildPatterns` query. Both mods redirect the same `ICraftingService.getCraftingFor` call, Mixin can only apply one redirect, and ACO's redirect is required, so the losing mixin aborted class transformation at server start. The bridge keeps ACO's redirect, detaches only InsaneAE2's duplicate redirect, and applies InsaneAE2's provider-card filter to the memoized candidate list. The metadata probe also respects ACO's own plugin, including its UELM detection, and leaves InsaneAE2's redirect alone when ACO is configured not to apply its mixin on that AE2 build; if ACO changes its handler shape, the fix keeps InsaneAE2's filter and detaches only ACO's competing redirect instead, and if Mixin's internals change it reduces to whichever single redirect is still safe [[bridge](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/Ae2CraftingTreeMixinConflictFix.java), [metadata](src/main/java/com/name/mysticmonstrosityfixes/ae2/Ae2CraftingTreeMixinCompat.java), [filter](src/main/java/com/name/mysticmonstrosityfixes/ae2/InsanePatternFilter.java)]
- Skip ACO's exact AE2 version requirement in its experimental audit, so the compiled crafting graph stays enabled on patch releases such as AE2 15.4.12 instead of stopping the server. ACO's other audit checks still run; a genuinely incompatible build will fail when the feature is used. All ACO-specific patches in this mod are gated to ACO 1.x, so an experimental ACO 2.x install skips them instead of touching changed internals [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AcoAe2VersionAuditBypassFix.java)]
- Keep ACO's exact BigInteger cell support working with ExtendedAE Plus 1.6.4's split Long/BigInteger storage. ACO 1.5.33's ExtendedAE Plus mixins shadow fields and methods that 1.6.4 removed, so they are detached and replaced by a live amount-map bridge that preserves ACO's exact snapshots, direct mutations, totals and save hooks. ACO 2.x skips these 1.x-specific patches and lets its own implementation apply [[access](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ExtendedAePlusBigIntegerCellAccessFix.java), [storage](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/InfinityDataStorageExactTotalFix.java), [bridge](src/main/java/com/name/mysticmonstrosityfixes/ae2/ExactAmountView.java)]
- Repair AQE 2.2.x's paused opaque host snapshot when an ACO big-crafting payload is paused, for example after ACO is removed. AQE built an overcommitted snapshot with reserved equal to capacity, which its own `AQEHostSnapshot` rejects, crashing crafting CPU loading; the fix returns a valid paused ledger while preserving the opaque payload for when ACO returns [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AqePausedHostSnapshotFix.java)]
- Fix a crash in Inventory Pets when the item's NBT is missing a required key [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/InventoryPetsNbtNullFix.java)]
- Let Jade load enum plugins, including Applied Quantum Inscriber's Jade plugin [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/JadeEnumPluginLoadFix.java)]
- Fix crashes in Journey Into the Light when the player's essence or stats capabilities are missing [[essence](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/JITLClientEssenceNullFix.java), [stats](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/JITLDeathCrashFix.java)]
- Fix a crash in Journey Into the Light when checking for updates while offline [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/JITLOfflineCrashFix.java)]
- Raise Krypton Reforged's VarInt byte limit to the size configured by Packet Fixer [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/KryptonReforgedVarIntFix.java)]
- Let There Be Atmosphere's sky shaders compile under EmberLens. Their vertex shaders use `packed`, a reserved GLSL word, and EmberLens was hiding the compile log behind "The call m_166612_ is not cancellable". Turning the experimental mixins off leaves this fix in place, and a missed hook does not stop the game from loading [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/AtmosphereShaderCompileFix.java)]
- Stop Minecontrollers from logging a skull-registration error for every unrelated field on the skull block entity [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/MinecontrollersSkullRegisterFix.java)]
- Stop MixinHelper from logging an error for every mixin config when it looks up MixinConfig fields that Mixin 0.8.5 does not have [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/MixinHelperMissingSideFieldFix.java)]
- Point Moving Elevators' cabin level at the real world so Colorful Lighting can light it [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/MovingElevatorsCabinCLCompat.java)]
- Keep Placeable Plants from crashing on startup when its `advanceTree`, `randomTick`, `canSurvive`, or `mayPlaceOn` injects cannot see the mapped method names, and still apply its soil rules [[sapling](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/PlaceableSaplingSoilFix.java), [bamboo](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/PlaceableBambooSoilFix.java), [big dripleaf](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/PlaceableBigDripleafSoilFix.java), [stem](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/PlaceableBigDripleafStemSoilFix.java), [dead bush](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/PlaceableDeadBushSoilFix.java), [bush](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/PlaceableBushSoilFix.java)]
- Fix a crash in Solar Craft when loading shaders with zero window dimensions [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/SolarCraftShaderLoadCrashFix.java)]
- Keep a left click in any menu. GUI scale is auto with a fine scale of 3.0, and the compact scale made GUI Scale Additions rebuild the open screen on every mouse release, which dropped the option or text box [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/GuiScaleClickFix.java)]
- Keep the block atlas off the top of a menu. Repeating GUI blits run U past 1, and those shaders were sampling a block-atlas page there. They now do that only while the block atlas itself is bound [[shader patch](src/main/java/com/name/mysticmonstrosityfixes/BlockAtlasShaderPatch.java)]
- Keep Fusion connected textures on the right tile. Paging replaces the block-atlas stitch, which skipped the swap from each sheet placeholder to its tiles and the step that attaches connection rules. Those tiles are expanded before the pages are packed, and the connection sprites are built on the page each tile was given. Dawn of Time masonry and Crystalix stained glass use that path. The atlas cache still does not save a sheet corner in place of a tile [[pages](src/main/java/com/name/mysticmonstrosityfixes/BlockAtlasPages.java), [cache](src/main/java/com/name/mysticmonstrosityfixes/BlockAtlasPageCache.java)]
- Keep a Tinkers' Construct potion visible in a JEI fluid slot, and stop the sprite finder stack overflow. JEI binds the block atlas and draws that slot with {@code position_tex_color}, which discarded the sample once U left the page-0 texture. The sprite finder split forever on sprites whose U was already on a later page [[shader patch](src/main/java/com/name/mysticmonstrosityfixes/BlockAtlasShaderPatch.java), [sprite finder](src/main/java/com/name/mysticmonstrosityfixes/mixin/experimental/blockatlas/SpriteFinderPageMixin.java)]
- Fix a crash in Spice of Life: Carrot Edition when the food blacklist list is null [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/SoLCarrotFoodsNullFix.java)]
- Restore Better Cubic Chunks' layered Cubic preset. Its data declares underdeep, magma, cavern,
  surface and sky biome layers across Y -16384..3584, but its generation band only covered Y
  -320..2367, so the underdeep, magma, cavern and sky biomes never received terrain and the sky
  islands at roughly Y 2700 could not generate. The band now uses the full dimension range with the
  lava floor at Y -2560, matching its `magma_depths` layer. The surface layer is also sampled with
  depth zero, so the vanilla overworld biome preset selects normal surface land/ocean biomes
  instead of underground parameters. Features placed by a heightmap now use the current cube
  window instead of the column's highest block, so sky and cavern decorations stay on their layer
  and a surface cube under a sky island still decorates the ground below it instead of trying to
  place on the island. `/locate biome` also snaps its result to actual generated terrain instead of the
  biome-layer boundary, and caps its horizontal search at 2048 blocks so a rare or absent biome
  does not scan the full 6400-block vanilla radius (raise it with
  `-Dmysticmonstrosityfixes.cubicBiomeSearchRadius=N`). Fast flight and short moves switch the cube sender into its burst mode;
  far teleports keep the normal budget so the client can keep ticking while the view streams in.
  Cubic columns get a 64-per-tick budget instead of Chunk Sending's 15
  [[band](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksCubicBandFix.java), [surface biomes](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksSurfaceBiomeFix.java), [heightmaps](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksHeightmapFix.java), [locate](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksLocateFix.java), [burst](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksBurstFix.java), [column speed](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksColumnSendSpeedFix.java), [chunk regen](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/UnclaimedChunkRegenCubicFix.java)]
- Stop far Cubic teleports from stalling generation and the client. BCC builds a column's ground
  estimate by walking its density band before the column is even visible; with the layered preset
  that band reaches Y -16384..3584, so a teleport into new terrain can spend minutes in one scan
  and the destination column cannot be sent until it finishes. Unloaded columns now report an
  unknown ground instead, and the sampler is bounded to a normal
  surface window. On the client, unloading thousands of old cubes used to mark every cube and its
  neighbours for a Sodium rebuild, so the new view waited behind those offscreen jobs; unloads
  outside the current horizontal and vertical view now skip that rebuild. The ground estimate
  only controls BCC's buried-cube optimization, so unknown ground loads cubes normally instead
  of holding them back. Controlled by `mixin.fixes.bettercubicchunks_far_teleport_stall`
  [[scan](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksSurfaceScanFix.java), [cap](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksSurfaceScanCapFix.java), [unload](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/BetterCubicChunksUnloadRenderFix.java)]
- Bound Formations' structure placement probes to the cube being generated in Better Cubic
  Chunks. Formations locates surface, ceiling and underground structures by building a noise
  column and walking from the generation band's minimum Y to the surface. With BCC's cubic band
  that is a 20,000-block column scanned several times for every structure attempt, which froze
  the server when a long teleport generated a structure. The fix reuses the surface height
  Formations already probes and builds the inspection column in a window around it, so surface
  structures still see the real surface and underground placements still get a kilometre of rock.
  Controlled by
  `mixin.fixes.formations_cubic_structure_scan` [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FormationsStructurePlacementFix.java)]
- Stop Repurposed Structures' structure processors from crashing cubic worlds. Its `AirProcessor`,
  `CloseOffAirSourcesProcessor` and `CloseOffFluidSourcesProcessor` write directly into a chunk
  section instead of going through `ChunkAccess.setBlockState`. In a cubic dimension that hits
  Better Cubic Chunks' unloaded-cube sentinel, which throws during feature placement (seen with
  ocean mineshafts). Sentinel writes now go through the chunk, so BCC materializes a section in the
  current cube window or drops an out-of-window write just like its normal template placement.
  Controlled by `mixin.fixes.repurposed_structures_cubic_section_write`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/RepurposedStructuresCubicSectionWriteFix.java)]
- Keep structure placement from crashing on detached block entities. `StructureTemplate.placeInWorld`
  clears the block entity already at a destination position before placing a block that carries NBT.
  In a proto chunk that block entity is restored from pending NBT by `WorldGenRegion.getBlockEntity`,
  which cannot attach a level. Create's smart fluid pipe, track observer and roller clear their
  filters through `FilteringBehaviour.setFilter`, and that callback reads `level.isClientSide`, so an
  overlapping structure piece that replaces one of them throws during feature decoration (seen with
  Blacksmith's parallel feature workers). Detached block entities are transient proto-chunk copies
  and are discarded by the following barrier and replacement block, so their contents are no longer
  cleared. Attached block entities still are. Controlled by
  `mixin.fixes.structure_template_detached_block_entity`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/StructureTemplateDetachedBlockEntityFix.java)]
- Stop Immersive Engineering's `blockstate` loot condition from deadlocking parallel feature
  decoration. Its global `trial_vault_blueprint` modifier tests the block at the loot origin for
  every loot table, including equipment generated while a structure spawns an entity. With
  Blacksmith decorating a proto chunk on a worker thread, that test asks `ServerLevel` for a block
  in the still-generating chunk, which queues a chunk request on the server thread and waits. The
  server thread is already waiting for the decoration future, so both sides stop; a thread dump
  shows the worker in `ServerChunkCache.getChunk` → `CompletableFuture.join` and the server thread
  in `managedBlock` → `waitForTasks`. The condition now fails without touching the level while it
  runs off-thread or the origin chunk is not fully loaded. Vault loot, which is generated later on
  the server thread from a loaded chunk, keeps its normal block check. Controlled by
  `mixin.fixes.immersiveengineering_loot_blockstate_chunk_load`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ImmersiveEngineeringLootBlockStateFix.java)]
- Stop Immersive Portals from logging its off-thread packet warning for Async's tick pool. Async
  intentionally ticks entities and runs natural spawning and tracking work on
  `Async-Tick-Pool-Thread-*` workers, so tracking packets sent by Twilight Forest's travellers
  gear, Relics, Goety, Amendments, Scholar and Async's spawning path all tripped the check. One
  19-minute server session logged 8,126 of these stack traces, which dominated the log. Immersive
  Portals' redirection is thread-local and still runs on the calling thread; only the diagnostic
  is skipped, and packets from real networking threads keep the warning. Controlled by
  `mixin.fixes.immersive_portals_async_tick_warning`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ImmersivePortalsAsyncTickWarningFix.java)]
- Keep YUNG's Better Mineshafts from climbing to Cubic sky islands. Its vertical entrance finds the
  surface with `SurfaceHelper.getSurfaceHeight`, which scans from the chunk's maximum build height
  down. In a cubic dimension that starts at the top of the whole column, so a sky island at Y 2300
  is treated as the surface and the entrance builds from the mineshaft start (Y -55..30) all the
  way up to it. The scan is now capped at Y 320, the top of the Cubic preset's normal surface
  layer, so the entrance stops at the real ground and ignores sky shells. The start Y, tunnels,
  decorations and pieces below the cap are unchanged. Controlled by
  `mixin.fixes.yungs_better_mineshafts_surface_height`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/YungsBetterMineshaftsSurfaceFix.java)]
- Stop structure generation points from freezing on height probes in cubic dimensions.
  `/locate structure`, Explorer's Compass and item effects such as Tombstone's villager gift call
  `findNearestMapStructure`, which checks many candidate chunks. During normal worldgen, Moog's
  Structure Lib's terrain-height checks call `findGenerationPoint` for every candidate, and each
  probe asks `NoiseBasedChunkGenerator.getBaseHeight` for a surface. A cubic height accessor makes
  it walk the whole generation band, so one structure can occupy a chunk worker for over a
  second; a profile of `extraSpawningChecks` spent 929 ms in `getCachedFreeHeight`, and one
  structure attempt took 1.4 s. A later Spark profile of a `/rtp` destination spent 93 s of
  structure starts in `findValidGenerationPoint`; 77 s of that was `iterateNoiseColumn`, 8.7 s
  was repeated biome-column sampling by the window helper, and Formations, Moog's Structure Lib,
  vanilla jigsaw structures and Valhelsia dominated the rest. Structure generation now gets an
  adaptive height window during normal worldgen, anchored to the structure's own biome layer by
  sampling the biome column from sea level outwards: 128 blocks below and 256 above for surface
  layers (the vanilla 384-block height), 128/512 for sky layers, and 384/256 for deep layers.
  The window is applied in `Structure.findValidGenerationPoint`, so it covers vanilla jigsaw and
  Lithostitched structures, Valhelsia's spawner-room height providers, Nether fossils, Spectrum,
  Formations and Moog's alike; the per-mod entries below only cover scans with a different shape.
  The biome samples are cached per chunk, so every structure in the chunk reuses one climate
  lookup per sampled Y instead of repeating the whole column. While a nearest search is active it uses the searched position's Y
  and a 256/512 window, and the cubic search radius is capped at 16 instead of walking hundreds
  of rings (override with `-Dmysticmonstrosityfixes.cubicStructureSearchRadius=N`). Normal
  dimensions are untouched. The normal-worldgen window can be disabled with
  `-Dmysticmonstrosityfixes.cubicStructureWindow=0` if a structure needs the full cubic band.
  Set `-Dmysticmonstrosityfixes.logSlowStructurePoints=true` to log any generation point that
  still takes 250 ms or more, with its structure class and window height.
  Controlled by `mixin.fixes.cubic_structure_search_height`
  [[anchor](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/CubicNearestStructureAnchorFix.java), [window](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/CubicStructureGenerationWindowFix.java)]
- Read only the surface block for Formations' surface placement instead of building its
  kilometre-deep inspection column, and check Moog's liquid footprints at the topmost non-air
  block instead of scanning the whole column. The same Spark profile spent 11.5 s in Formations'
  `findFromTop` and 4.1 s in Moog's `isColumnInLiquid`; both only need a single block. Controlled
  by `mixin.fixes.formations_cubic_structure_scan` and
  `mixin.fixes.moogs_structure_liquid_scan`
  [[Formations](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/FormationsStructurePlacementFix.java), [Moog's](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/MoogsStructureLiquidScanFix.java)]
- Build Valhelsia's spawner-room columns and Nether fossil columns only around the range they
  actually walk. Both providers built the full structure window and then read a small slice: the
  Valhelsia spawner rooms scan between their configured minimum and the surface, and Nether
  fossils scan from the sampled fossil height down to the lava sea. The column is now built from
  that range, clamped to the structure window. Controlled by
  `mixin.fixes.valhelsia_structure_column_scan` and
  `mixin.fixes.nether_fossil_column_scan`
  [[Valhelsia](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/ValhelsiaHeightScanFix.java), [Nether fossil](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/NetherFossilColumnScanFix.java)]
- Stop `/locate biome` from freezing when the level's biome source is a wrapper such as
  Lithostitched's injector. The wrapper inherits the vanilla `BiomeSource.findClosestBiome3d`
  instead of BCC's layered override, so the existing radius cap never ran; for a cubic level the
  base method samples the whole Y band for every column in a 6400-block spiral. The base method
  now caps its radius and has a wall-clock budget checked in the biome lookup, aborting with an
  empty result instead of blocking the server thread. Override the radius with
  `-Dmysticmonstrosityfixes.cubicBiomeSearchRadius=N` and the budget with
  `-Dmysticmonstrosityfixes.cubicBiomeLocateBudgetMs=N`. Controlled by
  `mixin.fixes.cubic_biome_locate_budget`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/CubicBiomeLocateSearchFix.java)]
- Make Offgrid work in Better Cubic Chunks dimensions. BCC sends its own cubic column payload and cancels vanilla's `PlayerChunkSender.sendChunk`, so Offgrid's TAIL cell-sync hook never ran and clients received no overlay cells. The attachment is now sent from BCC's `onColumnSent`, after the column packet. Offgrid also stores cells per column and ticks/renders every cell while the column exists, but BCC unloads individual cubes; overlay ticking, runtime cell edits and client rendering are limited to cubes that are actually loaded [[column sync](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridBccColumnSyncFix.java), [server guard](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridBccServerGuardFix.java), [cell guard](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridBccCellGuardFix.java), [light sources](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridBccLightSourceFix.java), [client render](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridBccClientRenderFix.java), [client tick](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridBccClientTickFix.java)]
- Keep Offgrid's block shape hooks from throwing when a shape-cache rebuild returns a null `VoxelShape`. MoreCulling's cache initialization passes null through `getShape`, and Offgrid's `offgrid$offsetShape` calls `isEmpty()` on it, producing a `NullPointerException` during resource reload. The guard supplies an empty shape before Offgrid's hook runs [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/OffgridShapeNullGuardFix.java)]
- Show a VRAM usage line on the F3 debug screen, directly below the heap allocation lines. Windows reads the GPU Adapter Memory performance counters for any vendor and takes the total from the display driver's 64-bit registry entry; macOS reads the IOAccelerator statistics, using Apple Silicon's unified-memory counters and physical memory as the total; other systems use the OpenGL memory-info extensions and DRM sysfs. The line is omitted when no source can read the values [[debug line](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/DebugScreenVramLineFix.java), [reader](src/main/java/com/name/mysticmonstrosityfixes/vram_usage/VramUsage.java), [Windows](src/main/java/com/name/mysticmonstrosityfixes/vram_usage/WindowsVram.java), [macOS](src/main/java/com/name/mysticmonstrosityfixes/vram_usage/MacVram.java)]
- Send Undergarden's Utheric infection sync packet on the server thread when the Async mod
  (`harimt`) ticks the entity on a worker thread. The packet distributor was walking
  `ChunkMap`'s tracking set and Immersive Portals' redirect hook from an `Async-Tick` thread,
  which logged the off-thread packet warning and raced the server thread's tracking-set changes.
  The infection values are still written by the worker tick; only the packet send is queued back.
  Controlled by `mixin.fixes.undergarden_utheric_infection_packet_thread`
  [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/UthericInfectionPacketThreadFix.java)]

## Tweaks

Tweaks are optional gameplay changes rather than fixes. They live under `[mixin.tweaks]`, and the master switch `enabled` starts false, so nothing here applies until it is turned on.

- Disable Alltheimbaium supply points. Playtime and achievement rewards no longer grant points or send the achievement message, and every supply point read reports 0, so the supply crate shows nothing to spend [[data](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/AllTheImbaiumSupplyDataTweak.java), [events](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/AllTheImbaiumSupplyEventsTweak.java)]
- Make Avaritia's Delight's infinity catalyst cookie consume one item when eaten instead of leaving the stack untouched. Its effect extension, consume trigger, and stat stay the same, and creative players keep the cookie [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/AvaritiaCatalystCookieConsumeTweak.java)]
- Let Everlasting Abilities keep leveling past an ability's max level when that max level is above one, including attribute abilities whose bonuses are precomputed per level. Abilities with a max level of one, such as Flight, stay at one because extra levels do nothing, and Resistance keeps its normal cap because higher levels were too strong. The ability screen drops the `/ max` part of the level line for uncapped abilities, so neither an infinity marker nor a level fraction is shown [[store](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/EverlastingAbilitiesUncapTweak.java), [command](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/EverlastingAbilitiesCommandUncapTweak.java), [attributes](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/EverlastingAbilitiesAttributeTweak.java), [tooltip](src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/EverlastingAbilitiesTooltipTweak.java)]
- Disable Enchantment Level Break's anvil mixin, restoring vanilla's anvil combining rules while leaving the mod's other mixins in place. The runtime tweak removes `com.prizowo.enchantmentlevelbreak.mixin.AnvilMenuMixin` before `AnvilMenu` is transformed; if the mixin cannot be detached, it removes the inject instead [[code](src/main/java/com/name/mysticmonstrosityfixes/tweaks/EnchantmentLevelBreakAnvilMixinTweak.java)]

## Experimental

- Cache boot reads of text and JSON from mod jars and resource packs, including namespace lists and directory listings. A changed jar is read again because the cache key includes its size and modified time. Packs inside a world save are left uncached [[code](src/main/java/com/name/mysticmonstrosityfixes/mixin/experimental/bootcache/BootResourceCacheMixin.java), [store](src/main/java/com/name/mysticmonstrosityfixes/BootResourceCache.java)]
- Stitch the block texture atlas into 16384×16384 pages with the vanilla stitcher. A sprite that does not fit opens another page of the same size, and the page index travels in the sprite's U coordinate. ModernFix's fast stitcher still reports that overflow by throwing, and that error line is not logged while the page split is handling it. The stitched pages are saved under `mysticmonstrosityfixes_cache/atlas` and reused on the next boot. Adding or changing a sprite, mod, or resource pack deletes that cache and rebuilds the pages. Page 0 stays a normal 2D texture and lists only the sprites stitched onto it. The block atlas returns every sprite by name as soon as the stitch finishes, so ModernFix dynamic resources can bake a model before the pages are uploaded. A chunk mesh keeps that page in the sprite's U coordinate. With no Iris shader pack, Embeddium stores the vanilla-like float UV, so the page is not packed into a 16-bit texture coordinate. The encoder's clamp back under 1 is undone, and the chunk shader reads floor of that U as the array layer. The menu stage shader keeps Sampler0 as a 2D texture. It draws a chest's own paint and the chest atlas with the same shader as the block meshes, and those textures are not the block atlas. A block sprite on a later page, where U is at least 1, is read from the page array. textureSize stays the bound 2D texture, so the chest texture is not sampled as a page. Binding the block atlas page-0 view also binds the page array. Entity, item, cutout, translucent, and GUI shaders keep Sampler0 as a 2D texture, so a mob skin, a chest atlas, a fluid sheet, a gas texture, and a JEI icon sample the texture that was bound. A shared shader reads a later page only while the block atlas is bound, so a repeating strip at the top of a screen keeps wrapping its own texture when U runs past 1. JEI binds the block atlas and then draws a fluid slot with position_tex_color, so a fluid sprite on a later page, including a Tinkers' Construct potion, is not discarded. Mantle's fluid shader does that same read. A sprite finder covers U from 0 to 1 and skips a sprite that is already on a later page, instead of splitting that cell until the stack overflows. A chest-sheet sprite keeps its own coordinates when a block sprite shares its name, including chest, trapped chest, and ender chest textures that were stitched onto a later block-atlas page. A decorated-pot sheet sprite does the same, so the pot side is not read from that block page. Let There Be Atmosphere's solid ground litter stores the paged U and samples it from the page array, because its own shader binds the block atlas as a 2D texture. A block sprite on a later page, where U is at least 1, is read from a second array sampler. The page array's filter is set on the array itself, so a filter change for one of those other textures is not applied to the array and does not leave that texture incomplete. The layer does not come from another mod's material bits. Turning Embeddium, ModernFix, or Atmosphere off leaves paging on the vanilla sampler, which reads the same U. A sprite on page 0 whose U would be exactly 1 is held just under 1 so it stays on page 0. Solid block fragment shaders, including rendertype shaders added later, are patched in place so Sampler0 is the page array. Cutout and translucent draws keep the bound texture, as described above. Embeddium chunk shaders are patched the same way, including the vertex shaders substituted by Colorful Lighting 2.7.0 and by its feature/modcompat branch. Colorful Lighting replaces the vanilla-like chunk encoder, and the page still rides in the float U that encoder stores. Its block_lit shader samples the page carried in U. While an Iris shader pack is active the atlas stays one 2D texture, because those packs sample a single sampler [[stitch](src/main/java/com/name/mysticmonstrosityfixes/mixin/experimental/blockatlas/BlockAtlasStitchMixin.java), [pages](src/main/java/com/name/mysticmonstrosityfixes/BlockAtlasPages.java), [shader patch](src/main/java/com/name/mysticmonstrosityfixes/BlockAtlasShaderPatch.java), [overflow log](src/main/java/com/name/mysticmonstrosityfixes/AtlasOverflowLogFilter.java)]
