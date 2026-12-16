# World Kitchen & Vehicles (added in this preview)

## Vehicles: house → friend's house → Rochester airport → Paris → Eiffel Tower
1. Craft (or take from the **ZMF Vehicles** creative tab) a set of keys: **Sedan, Taxi, SUV, Sports Car**, **Private Jet** or **Airliner**.
2. Right-click the keys to get in. A real-scale 3D model appears around you (sedan 4.7 m long, airliner 37.6 m). Right-click the keys again to get out.
3. **Car controls:** W accelerates, S brakes or reverses, A/D steer, Space is the handbrake. Speed is real (1 block per tick = 72 km/h). Paved roads are about twice as fast as off-road.
4. **Bring a friend:** another player right-clicks you while you're driving to get in (4 seats in a car, 8 in a plane) and sneaks to get out. Passengers stay with the vehicle, including on flights.
5. Drive to **Rochester Airport (ROC)** (Earth Atlas → Airports) and switch to a plane on the runway.
6. **Flying:** W/S set the throttle and the mouse steers and pitches. Pull up once you pass take-off speed (~144 km/h for the airliner). The HUD shows speed, throttle and altitude.
7. While airborne, open the **Earth Atlas**, pick **Paris Charles de Gaulle (CDG)** and press TRAVEL. A flight screen draws the real great-circle route over the globe (Rochester to Paris is ~6,100 km; a real flight takes ~7.5 h, compressed here to 20 s). You arrive in the air above CDG with your passengers.
8. Land, switch to the **Taxi**, and drive to the **Eiffel Tower** (Atlas landmark).

Honest notes:
* The models are Minecraft-style cuboid models (bodies, cabins, windows, wheels, lights, wings, engines, tails), scaled to real dimensions. They are not photoreal meshes.
* Driving moves your own player body, so it's smooth with no lag. The model follows you on the server.
* Long-distance flights are time-compressed. Flying manually is limited to about 320 km/h so the world can generate around you.
* Not tested in-game yet. Compilation and the build pass on CI; runtime behaviour such as model orientation and handling feel still needs a play test.

## World Kitchen
* **27 new crops**: rice, tomato, coffee, tea, grapes, corn, soybean, chili pepper, garlic, onion, lettuce, cabbage, basil, strawberry, cucumber, bell pepper, ginger, mint, lemon, lime, banana, avocado, chickpea, pineapple, vanilla, mango and orange. Each has seeds, 8 growth stages, a harvest drop and a seeds recipe (1 produce → 2 seeds). Plant them on farmland like wheat.
* **Getting seeds:** craft a **World Seed Pouch** (2 wheat seeds + bone meal + leather) and right-click it for 3 random seeds.
* **10 appliances (craftable blocks):** Cutting Board, Blender, Stove, Oven, Juicer, Coffee Machine, Tea Kettle, Stand Mixer, Grill and Deep Fryer.
  * Right-click to open the appliance's menu. Dishes you can make now are shown in green; click to cook.
  * Sneak + right-click quick-cooks the first dish you can make, which also works on multiplayer servers.
* **17 prepared ingredients:** flour, dough, pasta, noodles, tortilla, cooked rice, tofu, soy sauce, sea salt, cheese, butter, cream, tomato sauce, curry paste, roasted and ground coffee, and chocolate.
* **100 foods from 40+ countries** and **30 drinks** (non-alcoholic). Each has a real recipe made from the crops, the prepared ingredients and vanilla items. Buckets, honey bottles, bowls and glasses are handed back.
* All textures are original procedural pixel art.
