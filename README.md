# MythicPets

Advanced pet collection, progression and visual companion plugin for Paper 1.21.11 / Java 21.

## Build
Run `gradle clean build`. The plugin JAR is generated in `build/libs/`.

## Install
1. Copy the JAR into the server's `plugins` directory.
2. Start the server once to generate configuration and SQLite storage.
3. Grant `mythicpets.use` to players; administrators need `mythicpets.admin`.

## Player commands
- `/pets` — open pet collection
- `/pets summon <pet>` — summon an owned pet
- `/pets despawn` — dismiss the active pet
- `/pets info` — show active pet details
- `/pets rename <name>` — rename the active pet
- `/pets abilities` — show pet abilities
- `/pets storage` — open pet collection
- `/pets settings` — show companion settings

## Admin commands
- `/mpets give <player> <pet>`
- `/mpets xp <player> <amount>`
- `/mpets level <player> <level>`
- `/mpets reload`
- `/mpets pack`

## Pets
Fire Dragon, Frost Wolf, Phoenix, Stone Golem, Shadow Panther, Thunder Dragon, Celestial and Void Beast.

## Visual models and resource pack
The plugin includes a companion display pipeline and a bundled starter resource pack. Set the public HTTPS resource-pack URL and SHA-1 in `config.yml` if you host the pack externally. Clients must accept the server resource pack to see custom item models. The included pack is a starter template; replace its model geometry/textures with production Blockbench exports before public release.

## Data and safety
SQLite is the default persistent store. Player-owned pet records are keyed by UUID. Pet display entities are removed on logout, chunk/world cleanup and plugin shutdown; persistent ownership remains in the database. Pet abilities respect owner protection and the PvP setting.

## Notes
This project targets the Paper Bukkit API and avoids NMS. PlaceholderAPI is optional and is not required to run the plugin.
