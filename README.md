# MythicPets

A modular pet collection and progression plugin for Paper 1.21.11 / Java 21.

## Features
- Eight collectible pet types with distinct passive abilities.
- Pet levels 1–100, steep XP progression and continuous visual scale growth.
- Evolution milestone effects at levels 25, 50, 75 and 100.
- Custom 3D item-display models supplied in the resource-pack folder.
- XP from travel and hostile-mob defeats, daily explorer/hunter quests, and consumable XP crystals.
- Collection GUI, pet profile/info, rename, summon and despawn.
- SQLite by default, optional MySQL configuration.
- Optional PlaceholderAPI expansion planned as a soft dependency.
- UUID-based ownership, async database operations and autosaved quest progress.

## Build
Run gradle clean build. The distributable shaded JAR is build/libs/MythicPets-1.0.0.jar.

## Install
1. Put the JAR in the server's plugins folder.
2. Start the server once.
3. Configure database and resource-pack URL in plugins/MythicPets/config.yml.
4. Restart the server.

## Player commands
- /pets — open collection
- /pets summon <pet> — summon an owned pet
- /pets despawn — dismiss active pet
- /pets info — active pet profile
- /pets rename <name> — rename active pet
- /pets abilities — show its passive ability
- /pets quests — daily quest progress
- /pets quests claim — claim completed quest XP
- /pets upgrade — progression guidance
- /pets settings — companion settings
- /pets storage — collection/storage GUI

## Admin commands
- /mpets give <player> <pet>
- /mpets xp <player> <amount>
- /mpets level <player> <level>
- /mpets xpitem <player> <amount>
- /mpets reload
- /mpets pack

## Database
SQLite is the default. Set database.type: mysql and fill in database.mysql to use MySQL. Back up the database before changing providers.

## Resource pack
The starter pack is in resource-pack/. Zip the contents of that folder so pack.mcmeta is at the ZIP root, upload it to HTTPS hosting, then set resource-pack.url and the matching SHA-1 in the plugin config. Players must accept the server pack. Models are cuboid starter meshes and can be replaced with Blockbench exports while keeping the item model IDs under assets/mythicpets/items/.

## Permissions
- mythicpets.use — default true
- mythicpets.summon — default true
- mythicpets.admin — default op

## Compatibility
Built for Paper 1.21.11 and Java 21. PlaceholderAPI is optional. The plugin does not require NMS or a paid model engine.
