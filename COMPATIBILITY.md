# Compatibility

Minecraft 26.2, Fabric Loader 0.19.3, Fabric API 0.158.0+26.2, and Java 25 are the only built support matrix for this release.

Exact Fabric `ItemVariant` identity retains registered data components, damage, enchantments, names, potions, internal container contents, and nonstandard stack sizes. Serialized variants are byte-bounded by server configuration. Unknown modded component types still require their defining mod to remain installed when the world is loaded.

Optional discovery is centralized and classloading-safe for EMI, REI, Mod Menu, Trinkets, and Fabric Permissions API. Their absence is supported and logged once. No optional integration is a dependency, and common initialization does not reference client-only classes. Compatibility providers can register isolated adapters through the documented Java API.

The dedicated `runGameTest` configuration validates startup without optional mods. Where an optional mod is installed, repeat client smoke testing with its exact release and verify recipe/usage navigation or extra-slot display before claiming that combination for a server pack.
