# MythicPets

A modular pet collection and progression plugin for Paper 1.21.11 / Java 21.

## Features
- Eight collectible pet types with individual base stats and passive abilities.
- Pet levels 1–100, steep XP progression and continuous visual scale growth.
- Five visual model stages, changing at levels 1, 25, 50, 75 and 100.
- Custom 3D item-display models supplied in the resource-pack folder.
- XP from travel and hostile-mob defeats, daily explorer/hunter quests, and consumable XP crystals.
- Collection GUI, pet profile/info, rename, summon and despawn.
- Mythic Coins economy with persistent balances, admin controls and transaction history.
- Market GUI with buy/sell listings, dynamic level-and-rarity sale values and purchase confirmation.
- Pet gifts and player-to-player pet swaps with recipient acceptance and transactional ownership changes.
- Pet fusion: combine two different owned pets to create the next archetype above the higher-tier input.
- Three saved team slots for quick pet switching and persistent custom pet name colors.
- SQLite by default, optional MySQL configuration.
- Optional PlaceholderAPI expansion.
- Public Java integration facade.
- UUID-based ownership, asynchronous database operations and autosaved quest progress.

## Build
Run Gradle 8.14.3 with gradle clean build. The distributable shaded JAR is build/libs/MythicPets-1.0.0.jar.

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
- /pets market — open the Mythic Coins market
- /pets gift <player> <pet> — offer a pet gift; recipient uses /pets gift accept or /pets gift deny
- /pets trade <player> <your-pet> <their-pet> — offer a pet swap; recipient uses /pets trade accept or /pets trade deny
- /pets fusion <pet-one> <pet-two> — fuse two different owned pets into the next tier above the higher input
- /pets team set <1-3> <pet> — save a pet to a team slot
- /pets team summon <1-3> — summon a saved team pet
- /pets color <color> — set the active pet name color

## Admin commands
- /mpets give <player> <pet>
- /mpets xp <player> <amount>
- /mpets level <player> <level>
- /mpets xpitem <player> <amount>
- /mpets coins give <player> <amount>
- /mpets coins take <player> <amount>
- /mpets coins set <player> <amount>
- /mpets coins check <player>
- /mpets reload
- /mpets pack

## Database
SQLite is the default. Set database.type: mysql and fill in database.mysql to use MySQL. Mythic Coins, market history, team slots and pet cosmetic metadata are stored in the same database. Back up the database before changing providers.

## Resource pack
The starter pack is in resource-pack/. The GitHub Actions build creates MythicPets-ResourcePack.zip with pack.mcmeta at the ZIP root. Upload it to HTTPS hosting, then set resource-pack.enabled to true, resource-pack.url and the matching SHA-1 in the plugin config. Players must accept the server pack. Models are cuboid starter meshes and can be replaced with Blockbench exports while keeping the item model IDs under assets/mythicpets/items/.

## PlaceholderAPI
Available placeholders:
- %mythicpets_has_pet%
- %mythicpets_pet_name%
- %mythicpets_pet_type%
- %mythicpets_pet_level%
- %mythicpets_pet_xp%
- %mythicpets_pet_ability%
- %mythicpets_pet_evolution%

## Developer API
Use MythicPetsAPI from the plugin instance:
- getPets(UUID) returns CompletableFuture<List<PetData>>
- givePet(UUID, PetType) returns CompletableFuture<PetData>
- getActivePet(UUID) returns the active pet or null
- addExperience(Player, long) adds XP to the active pet

## Permissions
- mythicpets.use — default true
- mythicpets.summon — default true
- mythicpets.admin — default op

## Compatibility
Built for Paper 1.21.11 and Java 21. PlaceholderAPI is optional. The plugin does not require NMS or a paid model engine.

## Starter Pet & PvP Progression

- Every player receives the same **Basic Ember** starter pet when they first join.
- Basic Ember is intentionally weak and is rendered at **2.0 blocks** tall.
- Other pets scale from 2.25 blocks up to the configured maximum (default 4.5).
- All pet evolution models receive a flame-themed palette during resource-pack packaging.
- PvP progression is tracked separately for each killer/victim pair. Kills against different players never combine.
- After the same opponent has been defeated five qualifying times, the killer receives the defeated pet's accumulated lifetime XP.
- The defeated player's pet collection is reset to a fresh Basic Ember, which is summoned after respawn.
- A configurable per-pair cooldown helps reduce rapid kill farming.

Relevant configuration:

```yaml
settings:
  giant-max-scale: 4.5
  basic-pet-scale: 2.0
  other-pet-min-scale: 2.25
  pvp-kills-required: 5
  pvp-kill-cooldown-seconds: 15
progression:
  first-join-pet: BASIC
```

The resource-pack build step applies flame palettes using Minecraft's built-in fire, soul-fire, magma and themed block textures. Install the generated `MythicPets-ResourcePack.zip` for the updated visuals.
