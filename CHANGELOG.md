# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Release 0.2.0-alpha](https://github.com/SoSly/VillageTale/releases/tag/0.2.0-alpha)

### Added

**Professions & Zones**
- Farmers, Foresters, and Herders prioritize supplies below the village’s production goals and skip those already stocked. Butchers can take adults for needed meat, hides, and other eligible products even below a Pen’s culling limit. They still leave at least two animals of each species.
- Crafters prioritize items below the village’s production goals and skip recipes when supplies are missing. They choose recipes only during working hours.
- Porters bring replacement tools to workplaces and carry surplus goods back to communal storage. They work across the village without an assigned workplace.
- Villagers look for supplies at their own workplace before visiting communal storage. Enable **Deposit Surplus Locally** in the Mayor’s Ledger to have them fill workplace containers first, too.
- Miners dig and expand Mineshafts, building stairs and lighting chambers with supplies from village storage. Choose the target Y-level, wood species, and stair direction at the Mine Entrance. These settings lock when Miners plan the first chamber.
- Smelters tend furnaces and blast furnaces in Foundries. Teach them blasting recipes and smelting recipes that don't produce food.
- Blacksmiths craft tools, armor, and metal goods at anvils and upgrade gear at smithing tables in Smithies.
- Set separate breeding and culling limits for each Pen in the Ledger. Herders check for room before breeding animals. When a Pen exceeds its culling limit, Butchers take only adults and leave at least two animals of each species.

**Villagers & the Mayor's Ledger**
- Villagers can climb up and down ladders, vines, and scaffolding to reach places without stairs.
- Residents choose their own beds and keep them across nights and world reloads. Right-click either half of a bed with the Mayor’s Ledger to assign it to someone in that Home.
- Sleep in a resident’s bed and you might wake up to a very pointed stare and a grumble.
- Choose **Replan Zone** at the top of a zone’s page to resize a Box or Cylinder, move a Point, or redraw a Route without losing assignments or filters. Shrinking a Pen lowers breeding and culling limits that exceed its new area.
- Right-click residents without the Ledger to chat, exchange items, or teach recipes. Demonstrations use ingredients from your inventory without consuming them or creating an item.
- Right-click a resident with the Ledger to open their Resident Record. Select **Log** to see their latest activities and spot problems such as missing supplies.
- The Ledger shows each villager's Physique, Intellect, and Endurance. Each stat starts between 1 and 4 and can reach 20.
- When villagers go to sleep, the day's work gives them a chance to gain one stat point. A chime and colored sparks mark the gain: red for Physique, blue for Intellect, and gold for Endurance.
- New settings let you adjust stat growth, carrying and recipe limits, work speed and difficulty, exhaustion, breaks, and activity log length.
- Added German translations for the Activity Log controls, recipe count, Smelter, Blacksmith, Foundry, and Smithy.

### Changed

- The entire village stays active when any part is within player simulation distance, in ticking spawn chunks, or kept active by a chunk loader. Even distant crops keep growing. Villagers stay inside the village when choosing paths, including when fleeing danger.
- **Physique** lets villagers carry more and perform physical tasks faster and more reliably. Accidents while chopping trees, mining, or handling animals can cause injuries.
- Villagers mine and chop trees faster with more effective tools. Harder blocks take longer to break, and villagers with 20 Physique work at about the same speed as a player using the same tool.
- **Intellect** increases crafting speed, success rates, and the number of recipes a villager can learn. Ask a resident **What can you make?** to check their recipe limit or ask them to forget a recipe.
- **Endurance** increases maximum health, reduces exhaustion, and lets villagers work longer between breaks. Miners return to the entrance for breaks.
- Crafting and hauling now make villagers hungry. Injured villagers seek food sooner and heal when well fed if natural regeneration is enabled.
- Villagers take damage when they starve. On Hard difficulty, starvation can kill them.
- Complex recipes take longer and are more likely to fail. A failed attempt costs one random ingredient.
- Changing a villager's profession clears all learned recipes. Villagers who know more recipes than their limit allows forget the excess at random.
- Learned recipes are now saved directly with each villager.
- Carpenters can now learn to make bows, crossbows, and fishing rods.

### Fixed

- Miners finish the entrance stairs before digging farther into a chamber and pause for missing stair supplies. They dig outward from each chamber’s entrance.
- Miners returning to work now descend the mine stairs instead of walking across the surface above their work spot.
- Villagers keep fetching available supplies when another item is missing from storage.
- Pressing Enter or Space no longer triggers buttons from a previous Ledger page or crashes the game after saving a zone.
- Crafters keep the ingredients they need instead of repeatedly returning them to storage.
- Tanners can now use crafting tables in Tanneries.
- Villagers only take as many items from storage and workstations as they can carry.
- Closing the Ledger ends the conversation so the villager can resume their routine.
- Route zones keep their waypoints when you reload the world.
- Fixed a crash when starting a dedicated server.
- Fixed an issue that prevented other mods from registering professions and zone types.

## [Release 0.1.0-alpha](https://github.com/SoSly/VillageTale/releases/tag/0.1.0-alpha)

### Added
**Items and Blocks**
- Ledger: Your town management interface; a book that tracks your villagers and the zones in your village
- Town Hall: The center of your town, and how you get started. Place a town hall to stake your claim in the world
- Added a recipe for the minecraft Bell.

**Management**
- Right-click a vanilla villager with the Ledger to hire them to your village
- Right-click your Town Hall with the Ledger after hiring to assign villagers to your village
- Use the ledger to create zones and manage villagers
- Press F3+V to see village and zone boundaries as an overlay

**Villagers**
- New custom Villager entity
- Villager profession system with many professions available:
    - Commoner (unemployed)
    - Butcher (processes meat and animal products)
    - Carpenter (crafts wooden items and tools)
    - Cook (creates foods from recipes)
    - Farmer (tills soil, plants seeds, harvests crops)
    - Fisher (catches fish and aquatic resources)
    - Forester (cuts trees, plants trees)
    - Herder (manages animals, brings them to pens)
    - Tanner (processes leather and hides)

**Villages & Zones**
- Villages must be at least 30 chunks apart
- Zone system for defining areas within villages
- Four zone shapes available: box, cylinder, point, or route
- New zone types: butchery, dock, farmland, forest, home, kitchen, pen, storage, tannery, townhall, woodshop
- Zones can be filtered to only accept specific items or entity types (e.g., wheat-only farms, sheep-only pens)
- Right-click air with the Ledger while linked to a village to manage zones
