"""Colour looks (post-processing chains), interface text, icon and sounds."""
import json, math, os, subprocess, sys
import numpy as np
from tex import *
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../..')); RES = ROOT + '/src/main/resources'; A = RES + '/assets/realitycraft'
# shadows tint, highlights tint, saturation, contrast, bloom, vignette, grain, fade (lifted blacks), base exposure
LOOKS = dict(natural_realism=((1, 1, 1), (1, .99, .97), .92, 1.04, .18, .18, 0, 0, 1.0), nostalgic_christmas=((1.05, .97, .9), (1.09, 1.0, .84), .97, 1.05, .5, .34, .03, .025, 1.02), cozy_winter=((.98, .99, 1.04), (1.06, 1.0, .91), .96, 1.06, .34, .24, 0, .008, 1.0),
    christmas_romance=((1.05, .95, .98), (1.08, .97, .93), 1.0, 1.0, .6, .34, 0, .03, 1.05), winter_wonderland=((.92, .98, 1.1), (.97, 1.0, 1.06), .82, 1.05, .45, .2, 0, .015, 1.06), cinematic_forest=((.92, 1.0, .98), (1.06, 1.01, .9), .88, 1.14, .24, .36, .01, 0, .97),
    summer_vacation=((1.0, 1.0, .98), (1.06, 1.02, .93), 1.12, 1.05, .28, .1, 0, 0, 1.07), underwater_dream=((.8, 1.0, 1.1), (.92, 1.04, 1.05), .95, 1.03, .65, .36, 0, .03, 1.03), urban_christmas=((.95, .98, 1.08), (1.1, 1.0, .85), 1.0, 1.14, .55, .4, .012, 0, .98),
    pinterest=((1.03, .99, .96), (1.04, 1.0, .94), .8, .94, .32, .14, 0, .05, 1.08), vintage_film=((.99, 1.0, .93), (1.08, 1.0, .82), .72, 1.02, .4, .48, .075, .06, 1.0),
    snowfall_night=((1.12, .98, 1.02), (1.1, .98, .86), .78, .98, .62, .24, .018, .08, 1.12))
def jw(p, o): os.makedirs(os.path.dirname(p), exist_ok=True); json.dump(o, open(p, 'w'), indent=None, separators=(',', ':'))
def looks():
    V = 'minecraft:core/screentriangle'; t = lambda n, tg, b=True: {'sampler_name': n, 'target': tg, 'bilinear': b}; f = lambda n, v: {'name': n, 'type': 'float', 'value': v}; v4 = lambda n, v: {'name': n, 'type': 'vec4', 'value': [round(x, 4) for x in v]}
    for k, (sh, hi, sat, con, blo, vig, gr, fade, ex) in LOOKS.items():
        for e in range(5):
            x = ex * 2 ** ((e - 2) * .42); blur = lambda d: {'BlurConfig': [{'name': 'BlurDir', 'type': 'vec2', 'value': d}]}
            jw(f'{A}/post_effect/{k}_{e}.json', {'targets': {'small_a': {'width': 480, 'height': 270}, 'small_b': {'width': 480, 'height': 270}, 'swap': {}}, 'passes': [
                {'vertex_shader': V, 'fragment_shader': 'realitycraft:post/soft_blur', 'inputs': [t('In', 'minecraft:main')], 'output': 'small_a', 'uniforms': blur([1.0, 0.0])},
                {'vertex_shader': V, 'fragment_shader': 'realitycraft:post/soft_blur', 'inputs': [t('In', 'small_a')], 'output': 'small_b', 'uniforms': blur([0.0, 1.0])},
                {'vertex_shader': V, 'fragment_shader': 'realitycraft:post/film_look', 'inputs': [t('In', 'minecraft:main', False), t('Soft', 'small_b')], 'output': 'swap', 'uniforms': {'LookConfig': [v4('Shadows', (*sh, sat)), v4('Highlights', (*hi, con)), v4('Lens', (blo, vig, gr, fade)), f('Exposure', round(x, 4))]}},
                {'vertex_shader': V, 'fragment_shader': 'minecraft:post/blit', 'inputs': [t('In', 'swap', False)], 'output': 'minecraft:main', 'uniforms': {'BlitConfig': [v4('ColorModulate', (1, 1, 1, 1))]}}]})
    os.makedirs(A + '/shaders/post', exist_ok=True)
    open(A + '/shaders/post/soft_blur.fsh', 'w').write('''#version 330
#extension GL_ARB_separate_shader_objects : require

// One direction of a wide blur, drawn at 480x270 so it stays cheap on small graphics cards.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurConfig {
    vec2 BlurDir;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = BlurDir / OutSize;
    vec3 c = texture(InSampler, texCoord).rgb * 0.19;
    c += (texture(InSampler, texCoord + px * 1.5).rgb + texture(InSampler, texCoord - px * 1.5).rgb) * 0.17;
    c += (texture(InSampler, texCoord + px * 3.5).rgb + texture(InSampler, texCoord - px * 3.5).rgb) * 0.12;
    c += (texture(InSampler, texCoord + px * 6.0).rgb + texture(InSampler, texCoord - px * 6.0).rgb) * 0.075;
    c += (texture(InSampler, texCoord + px * 9.0).rgb + texture(InSampler, texCoord - px * 9.0).rgb) * 0.04;
    fragColor = vec4(c, 1.0);
}
''')
    open(A + '/shaders/post/film_look.fsh', 'w').write('''#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D SoftSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 SoftSize;
};

layout(std140) uniform LookConfig {
    vec4 Shadows;    // rgb tint, a = saturation
    vec4 Highlights; // rgb tint, a = contrast
    vec4 Lens;       // bloom, vignette, grain, lifted blacks
    float Exposure;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec3 soft = texture(SoftSampler, texCoord).rgb;
    // glow only from bright, warm or coloured light sources
    float peak = max(soft.r, max(soft.g, soft.b));
    c += soft * smoothstep(0.78, 1.05, peak) * Lens.x * (1.0 - c * 0.7);
    c *= Exposure;
    // gentle film shoulder keeps snow and lamps from clipping
    c = mix(c, 1.0 - exp(-c * 2.2), smoothstep(0.85, 1.4, max(c.r, max(c.g, c.b))) * 0.6);
    float l = luma(c);
    c = mix(vec3(l), c, Shadows.a);
    // tint lamps and skin, but let snow and clouds stay white
    vec3 tint = mix(Shadows.rgb, Highlights.rgb, smoothstep(0.08, 0.7, l));
    c *= mix(tint, vec3(1.0), smoothstep(0.6, 0.98, l) * 0.7);
    c = (c - 0.42) * Highlights.a + 0.42;
    c = c * (1.0 - Lens.w) + Lens.w;
    vec2 d = (texCoord - 0.5) * vec2(1.0, 0.85);
    c *= 1.0 - Lens.y * smoothstep(0.12, 0.62, dot(d, d) * 1.6);
    float n = fract(sin(dot(floor(texCoord * OutSize / 1.5), vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    c += n * Lens.z;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
''')
def lang():
    L = {}
    L.update({f'itemGroup.realitycraft.{k}': v for k, v in dict(christmas='RealityCraft: Christmas', trees='RealityCraft: Christmas Trees', ornaments='RealityCraft: Ornaments', furniture='RealityCraft: Furniture', show='RealityCraft: Reality Show').items()})
    L.update({'key.category.realitycraft.main': 'RealityCraft', 'key.realitycraft.menu': 'Open RealityCraft Menu', 'key.realitycraft.photo': 'Photo Mode', 'key.realitycraft.dashboard': 'Performance Dashboard', 'entity.realitycraft.seat': 'Seat', 'entity.realitycraft.houseguest': 'Houseguest', 'key.realitycraft.show': 'Reality Show', 'dimension.realitycraft.show_set': 'Show Set'})
    L.update({f'screen.realitycraft.{k}': v for k, v in dict(home='Home', character='Character', graphics='Graphics', performance='Performance', environment='Environment', christmas='Workshop', photo='Photo Mode', accessibility='Accessibility', about='About', tree_editor='Decorate Tree', gift_wrap='Wrap a Present', show='Reality Show', show_talk='Talk', show_game='Competition').items()})
    L.update({f'profile.realitycraft.{k}': k.title() for k in ('potato', 'low', 'balanced', 'high', 'cinematic')}); L.update({f'look.realitycraft.{k}': k.replace('_', ' ').title() for k in LOOKS}); L['look.realitycraft.pinterest'] = 'Soft Lifestyle'
    L.update({f'preset.realitycraft.{k}': v for k, v in dict(traditional='Traditional', winter_wonderland='Winter Wonderland', christmas_romance='Romance', golden='Golden', nostalgic='Nostalgic', pride='Pride', rustic='Rustic', midnight='Midnight', home='Family Home', tinsel='Teal and Tinsel', velvet_bows='Velvet Bows').items()})
    M = dict(show_owner='Only an operator can run the show on this server', show_no_set='The show set could not be loaded in this world', show_go='GO!', show_fell='%s falls off the wall', show_finished='%s is finished', show_checkpoint='Checkpoint! Now back to the red button', show_wall='Hang Tight: %s left, %s s', show_race='Yard Dash: %s s', show_hunt='Token Hunt: %s of %s tokens, %s s',
        station_needs_box='Put a gift box on or next to the station first', advent_today='Merry Christmas! Every door is open today', advent='%s days until Christmas', tree_protected='Only the owner may decorate this tree', no_free_branch='No free branch here. Try another spot', no_room='There is not enough room, or an ornament would lose its branch',
        gift_empty='Put something in the box before you wrap it', gift_nested='Presents and shulker boxes cannot go inside a present', gift_not_yours='This present is for %s', gift_card='A card from %s: %s', design_missing='%s ornaments of this design were not in your inventory and were left out', auto_quality='Quality changed to %s to hold your target', wizard_done='Recommended profile: %s. Measured: %s')
    L.update({f'message.realitycraft.{k}': v for k, v in M.items()}); L['message.realitycraft.gift_locked.1'] = 'Not before Christmas Eve!'; L['message.realitycraft.gift_locked.2'] = 'Not before Christmas Day!'
    L.update({'gift.realitycraft.to': 'To: %s', 'gift.realitycraft.from': 'From: %s', 'gift.realitycraft.lock.1': 'Opens on Christmas Eve', 'gift.realitycraft.lock.2': 'Opens on Christmas Day'})
    U = dict(welcome='Welcome to the Christmas Edition', christmas_today='Merry Christmas!', days_left='%s days until Christmas', home_help='Right-click a Christmas tree to decorate it. Fill a gift box, then sneak and right-click it to wrap it.', quality='Quality', home_tips='Press J for the reality show, H for photo mode and F9 for the performance dashboard. All keys can be changed in Controls.', wizard='Find my best settings', open_photo='Photo mode',
        profile='Profile', apply_profile='Apply profile', materials='Materials', human_avatars='Human avatars', color_grade='Colour look', look='Look', realistic_hands='Human hands', tree_glow='Light glow', animate_joints='Natural movement', hair_motion='Hair motion', target_fps='Target', auto_quality='Auto quality', dashboard='Dashboard', start_wizard='Start test',
        wizard_need_world='Open a world first. The test then plays each profile for about ten seconds and measures it.', wizard_help='The test takes up to 40 seconds. Look at a busy scene and keep moving; it picks the best profile that really held your target.', winter_theme='Winter theme', drifting_snow='Drifting snow', snow_amount='Snow amount', cold_breath='Visible breath', winter_wind='Winter wind', wind_volume='Wind volume', ornament_sway='Ornament sway',
        environment_help='These effects are only visual. They never change blocks, biomes or the real weather, and warm biomes stay warm.', reduced_motion='Reduced motion', blinking='Eye blinking', accessibility_help='Reduced motion stops swaying ornaments, blinking tree lights, body bobbing and hair movement. All pages work with Tab, the arrow keys and Enter.', previous='Previous', next='Next',
        tab_face='Face', tab_hair='Hair', tab_clothes='Clothes', from_skin='Follow my skin', face='Face', body='Body', skin='Skin', eyes='Eyes', facial_hair='Beard', freckles='Freckles', height='Height %', hair_style='Style', hair_color='Colour', streaks='Streaks', hat='Hat', top='Top', top_color='Colour', bottom='Legs', bottom_color='Colour', shoes='Shoes', shoe_color='Colour', neck='Neck', gloves='Gloves', save_avatar='Save', reset_avatar='Automatic', need_world='Open a world to see your avatar here.', drag_to_turn='Drag to turn',
        workshop_help='Trees come in ten varieties and five sizes. Hang ornaments by right-clicking a branch. Sneak and right-click with an empty hand to take one off.', custom_images='Custom ornament pictures found: %s', open_ornaments='Open picture folder', reload_ornaments='Reload pictures', open_presets='Open design folder', custom_help='Put PNG files (up to 512x512, 1 MB) in the folder. Rename a Custom Image Ornament in an anvil to the file name to use it. Pictures stay on this computer.',
        tab_designs='Designs', tab_lights='Style', tab_ornaments='Ornaments', brightness='Lights', light_color='Colour', light_pattern='Pattern', garland='Garland', ribbon='Ribbon', topper='Topper', skirt='Skirt', size='Size', preset_name='Design name', save='Save', load='Load', my_designs='Mine', preset_saved='Design saved', preset_bad='Type a name first', preset_unreadable='This design file is damaged', done='Done', turn='Turn', lift='Height', ornament_size='Size', move='Next branch', take_off='Take off', no_ornaments='No ornaments yet. Hold one and right-click a branch, or pick a design.',
        paper='Paper', ribbon_color='Ribbon', gift_lock='Opens', gift_to='To (player name)', gift_message='Message', wrap='Wrap', cancel='Cancel', photo_keys='Space: take photo   Arrows: look and exposure   Scroll: zoom', photo_keys2='Drag: turn   V: view   G: guides   Esc: leave')
    U.update({'paper.0': 'Red Dots', 'paper.1': 'Green Trees', 'paper.2': 'Blue Snowflakes', 'paper.3': 'Cream Holly', 'paper.4': 'Gold Dots', 'paper.5': 'Kraft Snowflakes', 'ribbon.0': 'Red', 'ribbon.1': 'Gold', 'ribbon.2': 'White', 'ribbon.3': 'Blue', 'ribbon.4': 'Green', 'ribbon.5': 'Silver', 'lock.0': 'Any time', 'lock.1': 'Christmas Eve', 'lock.2': 'Christmas Day'})
    U.update({f'show_{k}': v for k, v in dict(tab_now='Now', tab_cast='Cast', tab_story='Story', tab_series='Series', new_season='New season', series_title='Series title', your_name='Your name', compete='Compete', host='Host', role='You', size='Houseguests', difficulty='Rivals', twists='Surprise twists', all_stars='All-stars return', start='Start season %s', start_note='The house is built in its own small world. Nothing in your world changes, and you can leave at any time.',
        enter='Go to the set', leave='Leave the set', next='Continue', next_watch='Skip to the result', watch='Watch it live', play='Play', throw_it='Lose on purpose', confirm='Confirm', end='End this season', end_sure='Really end it?', done='Close', energy='Talks left: %s', energy_host='Producer actions left: %s', cue='Host card', not_there='Go to the set to keep playing.', live_now='A competition is running in the yard.', players='Playing: %s',
        pick_nominees='Choose %s houseguests to nominate', pick_veto='You hold the veto. Save someone, or keep the nominations', pick_replacement='Name the replacement nominee', pick_vote='Vote to evict', pick_host_vote='The host votes to evict', pick_tie='Break the tie: who is evicted?', pick_final='Who do you take out in third place?', pick_jury='Vote for the winner', pick_speech='Your last words to the jury', keep_noms='Do not use the veto', speech_0='I was honest with you', speech_1='I played the best game', speech_2='This changed my life',
        hoh='Head of House', veto='Veto', nominated='Nominated', safe='Immune', jury='Jury', out='Evicted', winner='Winner', runner_up='Runner-up', you='You', ally='Ally', place='Place %s', wins='%s HoH, %s veto', returning='Returning', pacts='Alliances', no_story='The story of the season will appear here.', no_past='No finished seasons yet. Every winner is remembered here.', past_line='Season %s: %s won %s to %s against %s', past_you='Season %s: YOU won %s to %s against %s', past_fav='Fan favourite: %s', alumni='%s players can return for an all-stars season',
        twist='Twist', stir='Production', stir_0='Plant a rumour', stir_1='Dinner for two', stir_2='Secret mission', twist_0='Double eviction', twist_1='Third nominee', twist_2='Immunity', twist_3='Host gets a vote', twist_4='Comeback', pick_comp='Next competition', select_hint='Click a houseguest first', select_two='Click two houseguests first', about='About', feels='How they feel about you',
        talk_0='Small talk', talk_1='Heart to heart', talk_2='Offer an alliance', talk_3='Who is your target?', talk_4='How will you vote?', talk_5='Vote them out: %s', talk_6='Spread a rumour: %s', talk_7='Pick a fight', easy='Friendly', normal='Clever', hard='Ruthless', quiz_of='Question %s of 7', memory_watch='Watch the lights', memory_turn='Your turn: repeat it', memory_round='Round %s', buzz_wait='Wait for green...', buzz_now='NOW!', buzz_early='Too early!', buzz_round='Round %s of 5', buzz_help='Click anywhere or press Space', game_done='Finished! Sending your score...', begin='Begin', hud='Press J for the show menu. Right-click a houseguest to talk.', unavailable='The reality show needs RealityCraft on the server').items()})
    T = {'profile.tip': 'Cinematic is for screenshots and video, not for normal play on a small graphics card', 'materials.tip': 'Realistic block textures. Changing this reloads resources', 'human_avatars.tip': 'Shows players as people instead of block figures', 'color_grade.tip': 'Film colours and soft glow. Costs some performance', 'realistic_hands.tip': 'Human arm in first person', 'tree_glow.tip': 'Soft halo around tree lights', 'animate_joints.tip': 'Bends elbows and knees', 'hair_motion.tip': 'Long hair and tails sway', 'auto_quality.tip': 'Lowers or raises the profile when your target is missed or easily met', 'dashboard.tip': 'Frame rate, memory and detail readout', 'winter_theme.tip': 'Snow and breath in mild biomes too, not only in cold ones', 'drifting_snow.tip': 'Fine snowflakes around you outdoors', 'cold_breath.tip': 'Small clouds when players breathe out', 'winter_wind.tip': 'Occasional gusts outdoors', 'ornament_sway.tip': 'Hanging ornaments move slightly', 'show_twists.tip': 'Double evictions, a third nominee or a returning player can happen at any time', 'show_all_stars.tip': 'Fills the cast with the best players of your earlier seasons', 'show_role.tip': 'Compete as a houseguest, or host and produce the season', 'reduced_motion.tip': 'Turns decorative movement off', 'blinking.tip': 'Avatars close their eyes now and then', 'from_skin.tip': 'Takes skin, hair, eye and clothing colours from your Minecraft skin', 'freckles.tip': 'Adds freckles', 'gloves.tip': 'Knitted winter gloves'}
    L.update({f'ui.realitycraft.{k}': v for k, v in {**U, **T}.items()}); L.update({f'subtitles.realitycraft.{k}': v for k, v in dict(bells='Bells ring', unwrap='Present is opened', wrap='Paper rustles', ornament='Ornament chimes', fireplace='Fire crackles', music_box='Music box plays', snow_step='Snow crunches', winter_wind='Wind blows').items()})
    json.dump(L, open(os.path.join(os.path.dirname(__file__), 'lang_extra.json'), 'w'), indent=1)
def sounds():
    sr = 44100; O = A + '/sounds'; os.makedirs(O, exist_ok=True); rn = np.random.default_rng(7)
    def lp(x, f): X = np.fft.rfft(x); fr = np.fft.rfftfreq(len(x), 1 / sr); return np.fft.irfft(X / (1 + (fr / f) ** 4) ** .5, len(x))
    def hp(x, f): return x - lp(x, f)
    def save(n, x, peak=.8):
        x = x / np.abs(x).max() * peak; k = 400; x[:80] *= np.linspace(0, 1, 80); x[-k:] *= np.linspace(1, 0, k)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(sr), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '3', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', f'{O}/{n}.ogg'], input=(x * 32767).astype('<i2').tobytes(), check=True)
    def bell(f, d, t0, n, a=1.0):
        t = np.arange(n) / sr - t0; on = t >= 0; t = np.maximum(t, 0); return a * on * sum(w * np.sin(2 * np.pi * f * r * t) * np.exp(-t * dr / d) for r, w, dr in ((1, 1, 3), (2.01, .6, 4.5), (2.76, .45, 6), (4.07, .25, 9), (5.43, .18, 13)))
    n = int(sr * 2.6); save('bells', sum(bell(f, 1.1, k * .17 + rn.uniform(0, .02), n, .8) for k, f in enumerate((1568, 1976, 2349, 1976, 2637, 2349))))
    n = int(sr * .9); save('ornament', bell(2960, .35, 0, n) + .5 * bell(4430, .25, .045, n), .55)
    # original eight-bar tune in 3/4
    tune = [(0, 72), (1, 76), (2, 79), (3, 84), (5, 83), (6, 81), (7, 79), (8, 76), (9, 77), (10, 81), (11, 79), (12, 76), (14, 74), (15, 72), (16, 74), (17, 76), (18, 79), (19, 76), (20, 72), (21, 71), (22, 74), (23, 71), (24, 72)]; n = int(sr * 10.5); x = np.zeros(n)
    for b, m in tune: x += bell(440 * 2 ** ((m + 12 - 69) / 12), .8, b * .36, n, .7)
    for b, m in ((0, 60), (3, 57), (6, 53), (9, 55), (12, 60), (15, 55), (18, 57), (21, 55), (24, 60)): x += bell(440 * 2 ** ((m + 12 - 69) / 12), 1.1, b * .36, n, .45)
    save('music_box', x, .6)
    def crackle(d, rate, f0, f1, am=1.0):
        n = int(sr * d); x = np.zeros(n)
        for _ in range(int(rate * d)): i = rn.integers(0, max(1, n - 2600)); L = int(rn.uniform(60, 1400)); g = rn.standard_normal(L) * np.exp(-np.arange(L) / (L * .18)); x[i:i + L] += g * rn.uniform(.1, 1) ** 2 * am
        return lp(hp(x, f0), f1)
    t = np.arange(int(sr * 2.6)) / sr; save('fireplace', crackle(2.6, 34, 700, 7000) + .10 * lp(rn.standard_normal(len(t)), 260) * (1 + .4 * np.sin(t * 7)), .6)
    n = int(sr * 1.3); e = np.interp(np.arange(n) / sr, [0, .1, .35, .5, .8, 1.0, 1.3], [.2, 1, .3, .9, .35, .6, 0]); save('unwrap', hp(rn.standard_normal(n), 2200) * e * (.55 + .45 * np.abs(lp(rn.standard_normal(n), 45)) * 18) + .8 * crackle(1.3, 120, 1500, 11000), .7)
    n = int(sr * 1.0); e = np.interp(np.arange(n) / sr, [0, .08, .3, .55, .7, 1.0], [.1, .8, .25, .8, .3, 0]); save('wrap', hp(rn.standard_normal(n), 2600) * e * .6 + .5 * crackle(1.0, 80, 1500, 10000), .55)
    for k in range(4): n = int(sr * .34); e = np.exp(-((np.arange(n) / sr - .075) / .07) ** 2) + .55 * np.exp(-((np.arange(n) / sr - .19) / .05) ** 2); save(f'snow_step{k + 1}', (crackle(.34, 420, 500, 5200) + .25 * lp(hp(rn.standard_normal(n), 300), 2400)) * e, .5)
    n = int(sr * 7); t = np.arange(n) / sr; e = np.sin(np.pi * t / 7) ** 1.5; w = lp(hp(rn.standard_normal(n), 180), 620) * (1 + .5 * np.sin(t * 1.3)) + .5 * lp(hp(rn.standard_normal(n), 700), 1300) * (np.sin(t * .9 + 1) ** 2); save('winter_wind', w * e, .5)
    S = {k: {'subtitle': f'subtitles.realitycraft.{k}', 'sounds': [f'realitycraft:{k}'] if k != 'snow_step' else [f'realitycraft:snow_step{i}' for i in range(1, 5)]} for k in ('bells', 'ornament', 'music_box', 'fireplace', 'unwrap', 'wrap', 'snow_step', 'winter_wind')}; jw(A + '/sounds.json', S)
    for s in (64, 128): jw(f'{RES}/resourcepacks/realitycraft_materials_{s}/assets/minecraft/sounds.json', {'block.snow.step': {'replace': True, 'subtitle': 'subtitles.block.generic.footsteps', 'sounds': [{'name': f'realitycraft:snow_step{i}', 'volume': .55} for i in range(1, 5)]}})
def icon():
    p = Paint(256); p.col(0x12161D).poly([(0, 0), (1, 0), (1, 1), (0, 1)])
    for k in range(40): p.col(0x1E2A38, .06).oval(.5, .55, .5 * (1 - k / 40), .5 * (1 - k / 40))
    r = seed('icon')
    for layer in range(6):
        y0 = .2 + layer * .105; w = .1 + layer * .062
        for k in range(170): x = r.uniform(-1, 1); yy = y0 + r.uniform(0, .12); g = rgb([0x1C4A2A, 0x2A6A3C, 0x3F8752][int(r.integers(3))]) * r.uniform(.7, 1.15); q = 1.57 + x * .9; p.col(g).line([(.5 + x * w, yy), (.5 + x * w + math.cos(q) * .05, yy + math.sin(q) * .05)], .008)
    for k in range(26): t = k / 26; y = .24 + t * .55; w = (.03 + .36 * t); x = .5 + w * math.sin(k * 2.4); h = [0xFFD27A, 0xD0303A, 0xE9BE4E][k % 3]; p.col(h, .22).oval(x, y, .035, .035); p.col(h).oval(x, y, .015, .015)
    p.col(0xE9BE4E).poly([(.5 + (.085 if j % 2 == 0 else .036) * math.sin(j * math.pi / 5), .155 - (.085 if j % 2 == 0 else .036) * math.cos(j * math.pi / 5)) for j in range(10)]); [p.col(0xFFFFFF, .75).oval(*r.random(2), .006, .006) for _ in range(50)]; c, a = p.img(); out(c, a).convert('RGB').save(A + '/icon.png')
if __name__ == '__main__': (lang() if 'lang' in sys.argv else (looks(), sounds(), icon()))
