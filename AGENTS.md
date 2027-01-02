# AGENTS.md

Guidance for coding agents working in this repository.

## Project overview

Mystics Monstrosity Fixes is a Forge 1.20.1 mod written in Java 17 and built with ForgeGradle using official mappings.
The mod id is `mysticmonstrosityfixes`. The mod collects small fixes and opt-in tweaks for mods in the
Mystics Monstrosity modpack: crash fixes, compatibility bridges, lag reductions, and configurable behavior changes.
The project version comes from `mod_version` in `gradle.properties`; the built jar is written to `build/libs`.

Main source layout:

- `src/main/java/com/name/mysticmonstrosityfixes/MysticsMonstrosityFixes.java` - mod entry point.
- `src/main/java/com/name/mysticmonstrosityfixes/MysticMixinConfig.java` - authoritative list of every mixin switch.
  Its static block registers each option key, default, description, TOML path, and the simple names of the mixin
  classes the switch controls. The mixin plugin reads this before Forge loads its config system.
- `src/main/java/com/name/mysticmonstrosityfixes/MysticMixinConfigSpec.java` - Forge config spec generated from
  `MysticMixinConfig`; new options normally do not need edits here.
- `src/main/java/com/name/mysticmonstrosityfixes/mixin/MysticMonstrosityFixesMixinPlugin.java` - mixin config plugin.
  It checks the per-mixin switch, skips mixins whose optional target mod is absent, and validates mod-targeted
  mixin members against the installed target bytecode.
- `src/main/java/com/name/mysticmonstrosityfixes/mixin/fixes/` - default-enabled fixes.
- `src/main/java/com/name/mysticmonstrosityfixes/mixin/tweaks/` - opt-in tweaks behind the master `mixin.tweaks.enabled` switch.
- `src/main/resources/mysticmonstrosityfixes.fixes.mixins.json` and
  `src/main/resources/mysticmonstrosityfixes.tweaks.mixins.json` - mixin lists, package, refmap, and plugin wiring.
- Other packages contain feature-specific helpers and mod compatibility bridges.
- `README.md` documents the user-facing fixes and options.

## Mixin conventions

- Fixes default to enabled. Register a fix with `fix("mixin.fixes.snake_case", "Description.", "MixinClass")`.
  Tweaks use `option(...)` and are also gated by the default-off `mixin.tweaks` master switch.
- If several mixin classes must always switch together, register all of them in the same call so they share one key.
- Add each new mixin class to the correct array in the mixins JSON: common/server mixins under `mixins`, and
  client-only mixins under `client`. Register the class in `MysticMixinConfig`; the plugin uses that mapping to
  apply its switch. Unregistered fix classes stay enabled by default, while unregistered tweak classes fall back
  to the `mixin.tweaks` master switch.
- Gating happens before mixin application. Register the switch in `MysticMixinConfig`; do not depend on Forge
  config classes being available when the plugin runs. Mixin changes require a game restart.
- Mixins against optional mods use `compileOnly fg.deobf(...)` dependencies. Do not add runtime dependencies or
  bundle other mods. If the target mod is not installed, the mixin must be skipped rather than failing startup.
- Add every class needed to load a mod-targeted mixin to `REQUIRED_CLASSES` in
  `MysticMonstrosityFixesMixinPlugin`, keyed by the mixin simple name. Vanilla targets do not need an entry.
- The plugin validates hard references for mod targets: shadow fields and methods, accessors, invokers,
  overwrites, injector targets, and mod-owned `@At` members. A missing or changed member skips the mixin with a
  warning. Vanilla targets are accepted without this member validation.
- APIs that vary between supported versions of a target mod should be called through a reflection or
  `MethodHandle` bridge that no-ops cleanly when absent (for example `placeable/PlaceableBridge.java`). Do not
  bind a fix to one version's method signatures when multiple versions are supported.
- When another mod's mixin fails to resolve its own injector because of a shared or colliding refmap, keep the
  partner's behavior out of the jar and add our own mixin for the same target. Give it its own `@Inject` with a
  selector remapped by the mod's refmap plus a `@Unique` decoy with the exact name and descriptor the other mod
  expects. `PlaceableBambooSoilFix` and `PlaceableAzaleaGrowthFix` show this pattern.
- Prefer targeting vanilla or mod members by their official names so the annotation processor can remap the
  selectors. Do not use names from SRG or another mapping set in new fixes.

### Checklist for a new fix

1. Add the mixin class under `mixin/fixes` (or `mixin/tweaks` for an opt-in change), with a clear `...Fix` or
   `...Tweak` name and `@Mixin(Target.class)`. Put shared or reflection helpers in a feature-specific package.
2. Register the switch and all mixin class simple names in the `MysticMixinConfig` static block. Use `fix(...)`
   for fixes or `option(...)` for tweaks/sub-options.
3. Add the class to `mysticmonstrosityfixes.fixes.mixins.json` (or the tweaks JSON) under the appropriate list.
4. For a modded target, add a compile-only dependency to `build.gradle` and a `REQUIRED_CLASSES` entry.
5. Add a README bullet describing the user-visible behavior and any config option.
6. Bump `mod_version` in `gradle.properties`. The project convention is that each fix or feature commit increments
   the mod version.
7. Build and verify the result.

## Build and verification

- Run `./gradlew build` from the repository root (`./gradlew.bat build` on Windows without a POSIX shell).
- There is no test source set. Compilation and packaging are the main automated checks. Use `runClient` and
  `runServer` for manual smoke tests when relevant; their working directory is the ignored `run/` directory.
- After changing injections, verify the generated jar and its mixin refmap. Minecraft member selectors must
  appear in `mysticmonstrosityfixes.refmap.json` inside the built jar; a missing mapping means the annotation
  processor did not see the selector.
- Do not commit `build/`, `run/`, downloaded jars, or generated artifacts.

## Never push

Never run `git push`, force-push, or otherwise publish local work to a remote. Do not create remote branches,
tags, releases, or pull requests. Do not try to work around credential or sandbox failures to push. Leave all
pushing and remote publishing to the user. When the work is ready, report the local state and what remains for
the user to push.

## Never include personal or machine-specific information

Never include personal or machine-specific information in any tracked file, including source, comments,
documentation, configs, fixtures, tests, and commit messages. This includes real names, usernames, home
directories, absolute local paths, hostnames, email addresses, account identifiers, API keys, tokens, and
machine-specific log excerpts or config values. Use repository-relative paths and generic placeholders in
project files. If a value must vary per machine, derive it at runtime or keep it in an untracked local file.

Keep temporary probes, downloads, and logs in ignored directories such as `build/` or `run/`, remove them before
handoff when practical, and inspect `git status` and the final diff for accidental local paths or other private
data before reporting completion.
