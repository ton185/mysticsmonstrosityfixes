# Unported 1.20.1 sources

These files are kept for reference only and are not part of the 1.21.1 NeoForge build. They target
mods that do not have a 1.21.1 release yet, or whose 1.21.1 internals changed too much for a safe
port (for example the Embeddium block-atlas paging mixins, FastRecipes/Polymorph, Botany Pots, AE2
Crafting Optimizer, Faktocraft/Voltex, and Immersive Portals compatibility fixes).

The mixin plugin in the compiled mod only references classes that exist in `src/main/java`, so a
pack that is missing any of these optional mods starts normally. Move a file back into
`src/main/java` and add its class to the matching mixin JSON after porting it to the new APIs.
