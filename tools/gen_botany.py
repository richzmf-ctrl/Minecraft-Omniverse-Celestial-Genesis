#!/usr/bin/env python3
"""BotanicalDNA + WitchcraftDNA + LivingStores content (V0.1.2): 30 garden plants, dried herbs, symbolic
blends, witchcraft supplies, preparation appliances, store price list, Java catalog and ORIGINAL pixel art.
Traditional associations are folklore/symbolism only and are labelled that way in game.
Run: python3 tools/gen_botany.py   (after gen_kitchen.py)"""
import json, os, math
import gen_kitchen as G
from gen_kitchen import w, rng, shade, canvas, disc, rect, outline, speckle, tex_item, tex_seeds, tex_crop_stage, tex_flat, box, A, D, NS, ROOT

# id, name, colour, real days to first harvest, sun (FULL/PARTIAL), water need 0..1, culinary, traditional association, seed price (cents)
HERBS = [
    ("basil", "Basil", (50, 150, 50), 60, "FULL", .6, True, "Italian and folk tradition: prosperity and good wishes", 299),
    ("mint", "Mint", (90, 200, 120), 90, "PARTIAL", .7, True, "Folk tradition: hospitality and freshness", 299),
    ("peppermint", "Peppermint", (70, 180, 110), 90, "PARTIAL", .7, True, "Folk tradition: renewal and clear thinking", 349),
    ("spearmint", "Spearmint", (110, 200, 100), 90, "PARTIAL", .7, True, "Folk tradition: freshness and welcome", 349),
    ("rosemary", "Rosemary", (60, 120, 90), 180, "FULL", .3, True, "Remembrance (Shakespeare's Ophelia: 'rosemary, that's for remembrance')", 399),
    ("lavender", "Lavender", (150, 120, 210), 150, "FULL", .3, False, "Folk tradition: calm, cleanliness and devotion", 399),
    ("thyme", "Thyme", (100, 140, 80), 90, "FULL", .3, True, "Medieval symbol of courage", 299),
    ("sage", "Sage", (140, 160, 130), 75, "FULL", .4, True, "Symbol of wisdom and long life", 349),
    ("lemon_balm", "Lemon Balm", (150, 210, 90), 70, "PARTIAL", .6, True, "Folk tradition: cheerfulness", 349),
    ("chamomile", "Chamomile", (250, 240, 200), 65, "FULL", .5, True, "Folk tradition: rest and patience; 'plant's physician' in garden lore", 299),
    ("parsley", "Parsley", (40, 140, 40), 75, "PARTIAL", .6, True, "Ancient Greek garlands for victory and celebration", 249),
    ("cilantro", "Cilantro", (80, 170, 70), 50, "FULL", .6, True, "Culinary herb; old associations with love charms in folklore", 249),
    ("oregano", "Oregano", (110, 150, 70), 90, "FULL", .3, True, "Greek name means 'joy of the mountains'", 299),
    ("dill", "Dill", (130, 190, 90), 60, "FULL", .5, True, "Medieval European folklore: protection of the home", 249),
    ("fennel", "Fennel", (170, 200, 110), 90, "FULL", .5, True, "Ancient Greek symbol of strength (Pheidippides' marathon)", 299),
    ("chives", "Chives", (60, 160, 60), 80, "PARTIAL", .6, True, "Folk tradition: hung in homes to ward off misfortune", 249),
    ("marjoram", "Marjoram", (140, 170, 110), 70, "FULL", .4, True, "Greek and Roman symbol of happiness", 299),
    ("lemon_verbena", "Lemon Verbena", (170, 220, 100), 120, "FULL", .5, True, "Victorian fragrance herb; symbol of enchantment", 449),
    ("calendula", "Calendula", (245, 160, 30), 55, "FULL", .5, False, "Called 'summer's bride'; associated with the sun", 249),
    ("rose", "Rose", (210, 40, 70), 300, "FULL", .6, False, "Love and friendship in many traditions", 599),
    ("jasmine", "Jasmine", (250, 250, 240), 240, "FULL", .6, False, "Night-blooming fragrance; symbol of love in Persian poetry", 599),
    ("lemongrass", "Lemongrass", (180, 210, 90), 100, "FULL", .7, True, "Southeast Asian kitchen staple; symbolic cleansing", 349),
    ("bay_laurel", "Bay Laurel", (60, 110, 50), 365, "FULL", .4, True, "Laurel wreaths for victory in ancient Greece and Rome", 699),
    ("catnip", "Catnip", (150, 180, 140), 75, "PARTIAL", .4, False, "Garden lore: delight of cats", 249),
    ("yarrow", "Yarrow", (240, 235, 220), 100, "FULL", .2, False, "Named for Achilles in Greek legend; courage", 299),
    ("echinacea", "Echinacea", (200, 90, 160), 120, "FULL", .3, False, "Prairie coneflower; garden symbol of strength", 349),
    ("hibiscus", "Hibiscus", (220, 40, 80), 120, "FULL", .7, True, "Tropical symbol of beauty and welcome", 449),
    ("violet", "Violet", (120, 70, 190), 90, "PARTIAL", .6, False, "Victorian language of flowers: modesty and faithfulness", 299),
    ("sunflower", "Sunflower", (250, 200, 30), 80, "FULL", .5, False, "Loyalty and the sun", 249),
    ("garlic", "Garlic", (235, 230, 215), 240, "FULL", .4, True, "European folklore: protection", 399),
]
EXISTING = {"basil", "mint", "garlic"}  # crops already registered by the World Kitchen

# symbolic blends made with the mortar and pestle (all in-game items, not for real use)
BLENDS = [
    ("remembrance_blend", "Remembrance Blend", ["rosemary", "sage"], (90, 130, 110)),
    ("calm_blend", "Calm Blend", ["lavender", "chamomile"], (190, 170, 220)),
    ("prosperity_blend", "Prosperity Blend", ["basil", "mint", "bay_laurel"], (80, 160, 80)),
    ("sunshine_blend", "Sunshine Blend", ["calendula", "sunflower"], (245, 190, 40)),
    ("courage_blend", "Courage Blend", ["thyme", "yarrow"], (170, 170, 120)),
    ("garden_blessing_blend", "Garden Blessing Blend", ["parsley", "dill", "chives"], (90, 170, 80)),
    ("cleansing_blend", "Cleansing Blend", ["lemongrass", "lemon_verbena", "peppermint"], (190, 220, 120)),
    ("friendship_blend", "Friendship Blend", ["rose", "violet", "jasmine"], (210, 120, 170)),
]
TEAS = [  # culinary herbal drinks for the existing World Kitchen tea kettle
    ("chamomile_tea", "Chamomile Tea", ["chamomile*2", "mc:glass_bottle"], (240, 220, 140)),
    ("peppermint_tea", "Peppermint Tea", ["peppermint*2", "mc:glass_bottle"], (150, 200, 140)),
    ("lemon_balm_tea", "Lemon Balm Tea", ["lemon_balm*2", "mc:glass_bottle"], (200, 220, 120)),
    ("hibiscus_tea", "Hibiscus Tea", ["hibiscus*2", "mc:glass_bottle"], (190, 30, 70)),
    ("lemongrass_tea", "Lemongrass Tea", ["lemongrass*2", "mc:glass_bottle"], (220, 220, 140)),
]
# witchcraft supplies (all purchasable). id, name, icon kind, colour, price cents
SUPPLIES = [
    ("mason_jar", "Mason Jar", "jar", (200, 225, 240), 199), ("cloth_pouch", "Cloth Pouch", "sack", (150, 110, 170), 149),
    ("ritual_bowl", "Ritual Bowl", "bowl", (150, 110, 80), 999), ("incense_stick", "Incense Stick", "stick", (120, 80, 60), 99),
    ("rose_quartz", "Rose Quartz", "crystal", (245, 170, 190), 499), ("clear_quartz", "Clear Quartz", "crystal", (235, 240, 250), 499),
    ("citrine", "Citrine", "crystal", (245, 190, 60), 599), ("moonstone", "Moonstone", "crystal", (215, 225, 245), 699),
    ("tarot_deck", "Tarot Deck", "cards", (90, 50, 130), 1999), ("oracle_deck", "Oracle Deck", "cards", (40, 110, 130), 1799),
    ("pendulum", "Pendulum", "pendulum", (160, 130, 220), 1299), ("wooden_wand", "Wooden Wand", "wand", (140, 95, 55), 1499),
    ("book_of_shadows", "Book of Shadows", "book", (40, 30, 50), 2499), ("spell_bottle", "Spell Bottle", "jar", (160, 120, 200), 0),
    ("herbal_sachet", "Herbal Sachet", "sack", (170, 140, 210), 0), ("herb_bundle", "Herb Bundle", "bundle", (110, 150, 100), 0),
    ("herb_dressed_candle", "Herb-Dressed Candle", "candle", (240, 230, 200), 0),
]
# gardening + interface items. id, name, icon kind, colour, price cents (0 = not sold)
TOOLS = [
    ("watering_can", "Watering Can", "can", (90, 150, 110), 1299), ("gardening_trowel", "Gardening Trowel", "trowel", (170, 170, 180), 899),
    ("herb_basket", "Herb Basket", "basket", (190, 140, 80), 1099), ("compost", "Compost", "sack", (90, 65, 40), 699),
    ("garden_fertilizer", "Garden Fertilizer", "sack", (130, 160, 90), 899), ("garden_soil", "Garden Soil", "sack", (110, 80, 50), 599),
    ("gardening_journal", "Gardening Journal", "book", (70, 120, 60), 999), ("seed_catalog", "Seed Catalog", "book", (200, 170, 70), 0),
    ("ritual_calendar", "Ritual Calendar", "calendar", (60, 70, 140), 1299), ("crystal_collection", "Crystal Collection", "crystal", (190, 160, 240), 0),
    ("virtual_wallet", "Virtual Wallet", "wallet", (120, 80, 40), 0), ("voice_dna_editor", "VoiceDNA Editor", "wave", (60, 200, 220), 0),
    ("storage_performance_manager", "Storage and Performance Manager", "gauge", (90, 200, 120), 0),
    ("earth_property_deed", "Earth Property Deed", "deed", (235, 225, 190), 0),
]
APPLIANCES = [("drying_rack", "Herb Drying Rack"), ("mortar_and_pestle", "Mortar and Pestle"),
              ("witchcraft_workstation", "Witchcraft Workstation"), ("spell_creation_table", "Spell Creation Table")]
APP_COLORS = {"drying_rack": ((160, 120, 75), (110, 150, 80)), "mortar_and_pestle": ((150, 150, 155), (95, 95, 100)),
              "witchcraft_workstation": ((80, 55, 40), (130, 90, 170)), "spell_creation_table": ((60, 45, 70), (200, 180, 90))}
APP_SHAPES = {
    "drying_rack": [box([1, 0, 7], [2, 15, 9], '#a'), box([14, 0, 7], [15, 15, 9], '#a'), box([1, 13, 7.5], [15, 14, 8.5], '#a'),
                    box([3, 8, 7.5], [5, 13, 8.5], '#b'), box([7, 9, 7.5], [9, 13, 8.5], '#b'), box([11, 8, 7.5], [13, 13, 8.5], '#b')],
    "mortar_and_pestle": [box([4, 0, 4], [12, 5, 12], '#a'), box([5, 5, 5], [11, 6, 11], '#b'), box([9, 4, 7], [11, 11, 9], '#a')],
    "witchcraft_workstation": [box([0, 12, 0], [16, 15, 16], '#a'), box([1, 0, 1], [3, 12, 3], '#a'), box([13, 0, 1], [15, 12, 3], '#a'),
                               box([1, 0, 13], [3, 12, 15], '#a'), box([13, 0, 13], [15, 12, 15], '#a'), box([5, 15, 5], [11, 16, 11], '#b')],
    "spell_creation_table": [box([0, 10, 0], [16, 14, 16], '#a'), box([2, 0, 2], [14, 10, 14], '#a'), box([3, 14, 4], [13, 15, 12], '#b')],
}
APP_RECIPES = {
    "drying_rack": (['S S', 'SWS', 'S S'], {'S': 'minecraft:stick', 'W': 'minecraft:string'}),
    "mortar_and_pestle": (['S', 'B'], {'S': 'minecraft:stick', 'B': 'minecraft:stone_slab'}),
    "witchcraft_workstation": (['PCP', 'L L'], {'P': 'minecraft:dark_oak_planks', 'C': 'minecraft:amethyst_shard', 'L': 'minecraft:dark_oak_log'}),
    "spell_creation_table": (['BBB', 'PPP'], {'B': 'minecraft:book', 'P': 'minecraft:dark_oak_planks'}),
}


def icon(kind, col, seed):
    r = rng(seed); col = tuple(col) + (255,); img = canvas(); p = img.load()
    dark = shade(col, .6)
    if kind == 'crystal':
        for y in range(2, 15):
            wdt = max(0, 4 - abs(y - 7) * .55) if y < 12 else 4 - (y - 11)
            rect(p, int(8 - wdt), y, int(8 + wdt) + 1, y + 1, col if y < 8 else shade(col, .85))
        p[7, 4] = p[7, 5] = (255, 255, 255, 255)
    elif kind == 'cards':
        rect(p, 3, 2, 12, 15, dark); rect(p, 4, 3, 11, 14, col); disc(p, 7.5, 8.5, 2.2, (245, 215, 100, 255))
        rect(p, 12, 4, 14, 15, shade(col, .8))
    elif kind == 'pendulum':
        rect(p, 8, 1, 9, 9, (200, 200, 210, 255))
        for y in range(9, 15): rect(p, 8 - (14 - y) // 2, y, 9 + (14 - y) // 2, y + 1, col)
    elif kind == 'wand':
        for i in range(12): disc(p, 3 + i, 13 - i, 1.1, col)
        disc(p, 14, 2, 1.4, (255, 240, 170, 255))
    elif kind == 'book':
        rect(p, 3, 2, 13, 15, col); rect(p, 3, 2, 5, 15, dark); rect(p, 12, 3, 13, 14, (235, 230, 215, 255))
        disc(p, 9, 8, 2.3, (220, 200, 120, 255)); disc(p, 9.6, 7.6, 1.6, col)
    elif kind == 'stick':
        for i in range(11): p[4 + i, 14 - i] = col
        p[14, 3] = (230, 110, 60, 255)
    elif kind == 'bundle':
        for k in range(-3, 4): rect(p, 8 + k, 2 + abs(k), 9 + k, 11, shade(col, 1 + k * .05))
        rect(p, 6, 10, 11, 12, (230, 220, 190, 255)); rect(p, 7, 12, 10, 15, (120, 90, 60, 255))
    elif kind == 'candle':
        rect(p, 6, 5, 11, 15, col); p[8, 3] = (250, 200, 60, 255); p[8, 4] = (40, 40, 40, 255)
        for x in (6, 8, 10): p[x, 9] = (90, 150, 80, 255)
    elif kind == 'can':
        rect(p, 4, 6, 12, 14, col); rect(p, 5, 4, 11, 6, dark)
        for i in range(4): p[12 + i, 8 - i] = dark
        disc(p, 2.5, 8.5, 2, dark)
    elif kind == 'trowel':
        disc(p, 6, 6, 3.5, col, 2.5); rect(p, 8, 8, 10, 15, (130, 85, 50, 255))
    elif kind == 'basket':
        rect(p, 2, 8, 14, 14, col)
        for x in range(2, 14, 2): rect(p, x, 8, x + 1, 14, dark)
        for x in range(3, 13): p[x, 4 + abs(x - 8) // 2] = dark
        disc(p, 6, 7, 1.6, (80, 160, 70, 255)); disc(p, 10, 7, 1.6, (150, 120, 210, 255))
    elif kind == 'calendar':
        rect(p, 2, 3, 14, 15, (240, 240, 235, 255)); rect(p, 2, 3, 14, 6, col)
        for y in range(7, 14, 3):
            for x in range(3, 13, 3): p[x, y] = dark
        disc(p, 11.5, 11.5, 1.8, (250, 230, 120, 255))
    elif kind == 'wallet':
        rect(p, 2, 4, 14, 13, col); rect(p, 9, 6, 15, 11, dark); disc(p, 12, 8.5, 1.1, (230, 200, 90, 255))
    elif kind == 'wave':
        rect(p, 1, 2, 15, 14, (25, 30, 40, 255))
        for x in range(2, 14):
            h = int(3.5 * abs(math.sin(x * .9)) + 1)
            rect(p, x, 8 - h, x + 1, 8 + h, col)
    elif kind == 'gauge':
        disc(p, 8, 9, 6, (35, 40, 45, 255)); disc(p, 8, 9, 5, (60, 65, 70, 255))
        for i in range(5): p[8 + i, 9 - i // 2 - (i > 2)] = col
        rect(p, 4, 12, 12, 13, col)
    elif kind == 'deed':
        rect(p, 3, 2, 13, 15, col);
        for y in range(4, 12, 2): rect(p, 5, y, 11, y + 1, (120, 110, 90, 255))
        disc(p, 10, 13, 1.8, (190, 40, 40, 255))
    elif kind == 'herb':
        stem = shade(col, .7)
        for k in range(3):
            a = math.radians(60 + k * 30)
            for t in range(10): disc(p, 8 - math.cos(a) * t * .5, 14 - t, 1.4 - t / 14, col if t > 3 else stem)
    elif kind == 'dried':
        for k in range(-2, 3): rect(p, 8 + k, 3 + abs(k), 9 + k, 11, shade(col, .75 + k * .04))
        rect(p, 6, 10, 11, 12, (200, 170, 120, 255)); rect(p, 7, 12, 10, 15, (110, 80, 50, 255))
    else:
        return tex_item(kind, col[:3], seed)
    speckle(p, r, col, .1, 6)
    return outline(img)


def model(it, icon_img):
    icon_img.save(f'{A}/textures/item/{it}.png')
    w(f'{A}/items/{it}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{it}'}})
    w(f'{A}/models/item/{it}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{it}'}})


def main():
    lp = f'{A}/lang/en_us.json'; lang = json.load(open(lp))
    assert len(HERBS) == 30 and len({h[0] for h in HERBS}) == 30
    new = [h for h in HERBS if h[0] not in EXISTING]
    for hid, name, col, *_ in new:
        lang[f'item.{NS}.{hid}'] = name; lang[f'item.{NS}.{hid}_seeds'] = f'{name} Seeds'; lang[f'block.{NS}.{hid}_crop'] = f'{name} Plant'
        model(hid, icon('herb', col, hid)); model(f'{hid}_seeds', tex_seeds(hid, col))
        for s in range(4):
            tex_crop_stage(hid, col, s).save(f'{A}/textures/block/{hid}_stage{s}.png')
            w(f'{A}/models/block/{hid}_stage{s}.json', {'parent': 'minecraft:block/crop', 'textures': {'crop': f'{NS}:block/{hid}_stage{s}'}})
        stage_of = [0, 0, 1, 1, 2, 2, 2, 3]
        w(f'{A}/blockstates/{hid}_crop.json', {'variants': {f'age={a}': {'model': f'{NS}:block/{hid}_stage{stage_of[a]}'} for a in range(8)}})
        mature = {'type': 'minecraft:match_block', 'blocks': f'{NS}:{hid}_crop', 'state': {'age': '7'}}
        w(f'{D}/loot_table/blocks/{hid}_crop.json', {'type': 'minecraft:block', 'pools': [
            {'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
                {'type': 'minecraft:item', 'name': f'{NS}:{hid}', 'condition': mature,
                 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}}]},
                {'type': 'minecraft:item', 'name': f'{NS}:{hid}_seeds'}]}]},
            {'rolls': 1, 'condition': mature, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{hid}_seeds',
                'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 2}}]}]}],
            'random_sequence': f'{NS}:blocks/{hid}_crop'})
    for hid, name, col, *_ in HERBS:
        lang[f'item.{NS}.dried_{hid}'] = f'Dried {name}'
        model(f'dried_{hid}', icon('dried', col, 'd' + hid))
    for bid, name, ings, col in BLENDS:
        lang[f'item.{NS}.{bid}'] = name; model(bid, tex_item('jar', col, bid))
    for tid, name, ings, col in TEAS:
        lang[f'item.{NS}.{tid}'] = name; model(tid, G.tex_drink(col, tid))
    for sid, name, kind, col, price in SUPPLIES + TOOLS:
        lang[f'item.{NS}.{sid}'] = name; model(sid, icon(kind, col, sid))
    for aid, name in APPLIANCES:
        lang[f'block.{NS}.{aid}'] = name
        c1, c2 = APP_COLORS[aid]
        tex_flat(c1, aid + 'a', 'wood').save(f'{A}/textures/block/{aid}_a.png'); tex_flat(c2, aid + 'b').save(f'{A}/textures/block/{aid}_b.png')
        w(f'{A}/models/block/{aid}.json', {'textures': {'a': f'{NS}:block/{aid}_a', 'b': f'{NS}:block/{aid}_b', 'particle': f'{NS}:block/{aid}_a'}, 'elements': APP_SHAPES[aid]})
        w(f'{A}/blockstates/{aid}.json', {'variants': {'': {'model': f'{NS}:block/{aid}'}}})
        w(f'{A}/items/{aid}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/{aid}'}})
        w(f'{D}/loot_table/blocks/{aid}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{aid}'}],
            'condition': {'type': 'minecraft:survives_explosion'}}], 'random_sequence': f'{NS}:blocks/{aid}'})
        pat, key = APP_RECIPES[aid]
        w(f'{D}/recipe/{aid}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pat, 'key': key, 'result': {'id': f'{NS}:{aid}'}})
    lang['itemGroup.zmf_omniverse.garden'] = 'ZMF Garden and Witchcraft'
    json.dump(lang, open(lp, 'w'), indent=2, ensure_ascii=False)

    # ---------------- Java catalog
    def js(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'
    def ing(lst): return 'List.of(' + ', '.join(f'new KitchenCatalog.Ing({js(G.parse(i)[0])}, {G.parse(i)[1]})' for i in lst) + ')'
    recipes = []
    for hid, name, *_ in HERBS:
        recipes.append(f'new KitchenCatalog.Recipe("{NS}:dried_{hid}", 1, "drying_rack", {ing([hid + "*2"])}, "PREP", {js("Dried " + name)}, "", 0, 0f)')
    for bid, name, ings, col in BLENDS:
        recipes.append(f'new KitchenCatalog.Recipe("{NS}:{bid}", 1, "mortar_and_pestle", {ing(["dried_" + x for x in ings])}, "PREP", {js(name)}, "", 0, 0f)')
    ws = [("spell_bottle", "Spell Bottle", ["mason_jar", "sea_salt", "dried_rosemary"]), ("herbal_sachet", "Herbal Sachet", ["cloth_pouch", "dried_lavender*2"]),
          ("herb_bundle", "Herb Bundle", ["dried_rosemary", "dried_sage", "dried_lavender", "mc:string"]), ("herb_dressed_candle", "Herb-Dressed Candle", ["mc:candle", "dried_calendula"])]
    for oid, name, ings in ws:
        recipes.append(f'new KitchenCatalog.Recipe("{NS}:{oid}", 1, "witchcraft_workstation", {ing(ings)}, "PREP", {js(name)}, "", 0, 0f)')
    for tid, name, ings, col in TEAS:
        recipes.append(f'new KitchenCatalog.Recipe("{NS}:{tid}", 1, "tea_kettle", {ing(ings)}, "DRINK", {js(name)}, "Herbal", 2, 0.3f)')
    herbs = ',\n\t\t\t'.join(f'new Herb({js(h[0])}, {js(h[1])}, {h[3]}, {js(h[4])}, {h[5]}, {str(h[6]).lower()}, {js(h[7])}, {h[8]}, {str(h[0] in EXISTING).lower()})' for h in HERBS)
    priced = ',\n\t\t\t'.join(f'new Priced({js(s[0])}, {js(s[1])}, {s[4]})' for s in SUPPLIES + TOOLS if s[4] > 0)
    java = f'''package com.zmftech.omniverse.core.garden;

import java.util.List;

import com.zmftech.omniverse.core.food.KitchenCatalog;

/** GENERATED by tools/gen_botany.py — do not edit by hand. Traditional associations are folklore/symbolism, not medical or magical fact. */
public final class BotanyCatalog {{
	private BotanyCatalog() {{
	}}

	/** sun: FULL or PARTIAL; water: 0..1 moisture need; existingCrop: registered earlier by the World Kitchen. */
	public record Herb(String id, String name, int realDaysToHarvest, String sun, double water, boolean culinary, String tradition, int seedPriceCents, boolean existingCrop) {{
	}}

	public record Priced(String id, String name, int priceCents) {{
	}}

	public static final List<Herb> HERBS = List.of(
			{herbs});
	public static final List<String> APPLIANCES = List.of({", ".join(js(a[0]) for a in APPLIANCES)});
	public static final List<String> BLENDS = List.of({", ".join(js(b[0]) for b in BLENDS)});
	public static final List<String> TEAS = List.of({", ".join(js(t[0]) for t in TEAS)});
	public static final List<String> SUPPLY_ITEMS = List.of({", ".join(js(s[0]) for s in SUPPLIES)});
	public static final List<String> TOOL_ITEMS = List.of({", ".join(js(s[0]) for s in TOOLS)});
	public static final List<Priced> PRICED = List.of(
			{priced});
	public static final List<KitchenCatalog.Recipe> RECIPES = List.of(
			{(",\n\t\t\t").join(recipes)});

	public static Herb herb(String id) {{
		for (Herb h : HERBS) if (h.id().equals(id)) return h;
		return null;
	}}
}}
'''
    out = f'{ROOT}/src/main/java/com/zmftech/omniverse/core/garden/BotanyCatalog.java'
    os.makedirs(os.path.dirname(out), exist_ok=True)
    open(out, 'w').write(java)
    print('herbs', len(HERBS), 'new crops', len(new), 'recipes', len(recipes), 'supplies', len(SUPPLIES), 'tools', len(TOOLS))


if __name__ == '__main__':
    main()
