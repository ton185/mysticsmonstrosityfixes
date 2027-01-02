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

### Redirect clashes

- For a known `@Redirect` clash, declare the partner mixins and the redirect predicate with
  `mixincompat/RedirectClashFix` instead of duplicating startup plumbing:

  ```java
  RedirectClashFix.builder(OPTION, "ModA/ModB feature")
          .participant("ModA", MOD_A_MIXIN, MOD_A_CONFIG, Compat::matchesRedirect)
          .participant("ModB", MOD_B_MIXIN, MOD_B_CONFIG, Compat::matchesRedirect)
          .build();
  ```

  The helper owns option checks, mixin lookup/retry and synchronization state, missing
  `MixinInfo`/class handling, annotation detaching, and error containment. It checks only the
  named participant classes and their named mixin configs; do not add global mixin scans or log
  routine success. Startups that need custom fallback behavior can use the lower-level
  `mixincompat/RedirectConflictSupport` helpers directly.
- Keep the combined behavior in a separate runtime helper loaded only from the applied bridge mixin,
  and keep the startup compat class free of game and mod type references. Gate the bridge mixin in
  the plugin with `isConflictPresent()`, and call the compat class's `installIfEnabled()` from
  `acceptTargets`. Bridge mixins should use priority `1_000_000`, `require = 0`, and `expect = 0`.

### Robustness

- Every fix must be robust and crash-proof itself. Assume the target mod, mixin, class, or member may be
  absent, renamed, reobfuscated, or changed in a newer version. Detect that at runtime and skip the fix
  cleanly with a debug or warning log instead of throwing during startup or gameplay.
- Optional injections should use `require = 0`/`expect = 0` (or equivalent) with plugin validation so a
  changed selector leaves the fix unapplied rather than failing the game. Guard reflection and
  `MethodHandle` lookups and calls, and fall back to vanilla behavior when an expected helper is missing.
- When a fix disqualifies or detaches another mod's mixin, verify the expected selector is actually
  present and leave unrelated injectors intact. If the partner's mixin no longer matches, skip the bridge
  rather than blind-removing behavior.
- Keep startup detection helpers free of game and mod type references. Load the Minecraft-aware runtime
  half only from an applied mixin; probing while Mixin selects configs must not resolve target classes
  early.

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
- Do not add explicit sandbox escalation arguments (`sandbox_permissions` or `justification`) to Gradle
  commands. If the host has a tool allowlist for Gradle, use the standard command shape (for example
  `./gradlew.bat build --console=plain --offline`) and let the allowlist inject its own one-shot
  escalation. Caller-supplied escalation fields cannot be auto-approved and force a manual prompt. Do not
  change the session's sandbox or approval policy to avoid prompts.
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
