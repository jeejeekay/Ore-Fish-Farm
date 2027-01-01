# Ore Fish Farming and Pipes

Minecraft 1.20.6, NeoForge and Fabric. Ore fish you keep in tanks.

- **Fish Tank**: one fish + fish food. One piece of food feeds one fish for 4 minutes. Every 20 seconds of eating is a bite, and each bite rolls the fish's product chance (scales, teeth). One output slot: pipe it out.
- **Rarity tiers** (chance per bite): common 90% (Obsidmarlin), uncommon 75% (Ironpaima, Sturgzinc, Cuprum Eel), rare 60% (Dorado, Sea Brass). Rarer tiers for new fish: epic 45%, legendary 25%, mythic 10%.
- **Breeding** (switch in the tank screen): pairs sometimes breed on a bite. Same fish -> a baby (breed_chance); different fish -> a crossbreed if a breeding file pairs them (and their genes match it). A baby takes a free fish slot, shows `*` until you hover it, and only comes out when you click it holding its habitat's bucket (water bucket, lava bucket, or an empty bucket for void fish). No free slot, no baby.
- **Habitats**: a fish file's `"habitat"` is one habitat or a list (its own first). A fish with several is at home in any of those tanks and is caught, scooped and carried in any of their buckets (an Obsidmarlin in a lava bucket shows the lava bucket with the fish on top). A fish with a lava habitat is a lava fish: its mob does not burn, swims in lava like water, and a lava Fish Bucket pours lava with it. A void fish (a void habitat) lives only in void tanks and the Void Bucket.
- **Pearl-eye** (`orefishfarm:pearl_eye`): a barreleye of the void, the first void fish. Caught over the void with the Chorus Float (6%), lives in void tanks and the Void Bucket, drops ender pearls in a tank.
- **Void fishing**: a rod with void tackle (Chorus Float) fishes the open void in any dimension: cast off an edge, and once the bobber is 4 blocks below you with nothing at all below it, it hangs there and fishes. A cast that lands on something says so and reels in.
- **Stats** (each 0-1, shown as bars once a fish is in a bucket): Yield (product chance), Hunger (how fast it eats; the tank eats at all its fish's combined rate), Charge (FE). 0.5 is normal; 0 = half, 1 = 1.5x. Babies take each stat from a parent, nudged a little.
- **Growing up** (1.9.0): every 30 minutes in a tank or pipe (config `minutesPerLevel`, 0 = off) a fish gains 1 level in one random stat it uses that is below its potential. Fish that eat only grow while fed. The time is kept on the fish.
- **New fish** (1.10.0): Slime Snail (ordinary fishing), Debris Snail (Nether lava, 10x slower at everything but eating), Anglowfish (glowstone, Nether lava), Lazulionfish (lapis). With Ad Astra: Desh Snapper, Oarstrum and Calorcanth in the space around the Moon, Mars and Venus, and in water and lava on them unless the config's `planetLiquids` is false; the Shardine (ice shards) in the space around the Moon, Mars and Glacio. With Alex's Caves: the acid tank and the Sturganium, caught in acid with any rod.
- **Rubber Snail**: caught with the Shell Sinker, sheds rubber. Only there when another mod tags an item as rubber (`forge:rubber`, `forge:ingots/rubber`, `c:rubber`, `c:rubbers`, ...); it sheds a random item of `#orefishfarm:rubber`, which gathers those tags.
- **Snails** crawl over the floor and up the glass (`#orefishfarm:crawlers`). A fish file's `"slow": 10` makes a species that many times slower to drop, breed and grow.
- **Mutagenic** (1.10.0): each roll of a baby with a mutagenic parent gets up to 3 more or 3 fewer tries.
- **Genes** (at most 3, just names): only breeding files and recipes read them. A baby starts with its species' genes, then gets the parents' in turn (A1, B1, A2, B2, A3, B3) at 50% each until it has 3.
- **Power Tank**: one power fish (e.g. Cuprum Eel) + food -> Forge Energy every tick it eats, on every side.
- Hoppers, pipes and funnels: fish and food go in, only the output comes out.

## Adding fish with a datapack
- `data/<ns>/orefishfarm_fish/<name>.json`: `{"fish": id, "product": {"item": id, "count": n}, "breed_time": 180, "power": 0}` (a fish drops its product every growth timer while it eats: 20 seconds, or set per fish in the config's `[growth]` section)
- `data/<ns>/orefishfarm_breeding/<name>.json`: `{"parents": [a, {"species": b, "genes": ["orefishfarm:mutagenic"]}], "requires": [gene...], "result": {"item": id}, "chance": 0.04}` (a parent can be an id or an object that also needs genes; `requires`: genes either parent must have)
- **Genes:** a gene is an item tag in a `genes/` folder: `data/<ns>/tags/item/genes/<gene>.json` lists the species born with it (`orefishfarm:genes/mutagenic` ships empty). Optional colour: `data/<ns>/orefishfarm_gene/<gene>.json` `{"color": "#C040C0"}`; name: lang key `gene.<ns>.<gene>`.
- **Recipe ingredient** `{"type": "orefishfarm:fish", "fabric:type": "orefishfarm:fish", "species": id or "#tag", "genes": [...], "none_of": [...], "habitat": id}` (all optional): a live fish with those genes, in any recipe. Forge reads `"type"`, Fabric `"fabric:type"`; give both.
- **Fish models:** one shape per fish in `common/src/main/fishmodels/fish_category/` (groups front / body / tail; the build splits it), plus three plain shapes other mods can use (`ore`, `stone`, `alloy`; kept for Quicreate). A fish's `models/fish/<fish>.json` names its shape as the parent and gives its texture.
- `data/<ns>/orefishfarm_food/<name>.json`: `{"item": id, "ticks": 4800}` (how long one piece feeds one fish; chances are rolled per bite, every `biteTicks` of eating)
- Tags: `#orefishfarm:tank_fish` (fish with no file: breed only), `#orefishfarm:fish_food`, `#orefishfarm:power_fish` and `#orefishfarm:hybrid_fish` (tooltip lines).
- Ordinary fishing catches: `data/orefishfarm/loot_modifiers/fish_in_fishing.json`.
- Global multipliers, default food time and bite length (`biteTicks`): `config/orefishfarm-common.toml`.

## How the code is laid out (since 1.5.0)
- `common/`: everything that only uses Minecraft itself (code, art, data, and the Blockbench fish shapes in `common/src/main/fishmodels`). Both loader projects build it in through `common/common.gradle`.
- `neoforge/` and `fabric/`: one Gradle project each (`gradlew build` makes `build/libs/orefishfarmingandpipes-<loader>-mc1.20.6-<version>.jar`). Each holds only what its loader does its own way, behind `platform.Platform` / `platform.ClientPlatform` (registration, networking, inventories and power, loot changes, events, models).
- Recipes are read by both loaders: on this branch NeoForge's keys (`"neoforge:conditions"`) next to Fabric's (`"fabric:load_conditions"`), a fish in a bucket as the `orefishfarm:fish` ingredient (there is no partial-NBT ingredient any more), and `c:` tags. A stack's own data is the `minecraft:custom_data` component (`data/StackData`); a rod's tackle is `orefishfarm:tackle`.
- `src/selftest` (each loader, plus `common/src/selftest`): checks run on a real dedicated server by the GitHub build (`gradlew runSelftestServer -Pselftest`); never in the jar.
