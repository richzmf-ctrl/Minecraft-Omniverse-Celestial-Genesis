package com.zmftech.omniverse.mc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.human.HumanBrain;
import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.core.human.HumanStore;
import com.zmftech.omniverse.core.human.NameBank;

/**
 * LivingHumanDNA V1 on the server. Every human is a persistent record (identity, personality, memories).
 * Only humans near a player get a physical body (a vanilla mannequin with one of the default skins, using the
 * human's fixed UUID so it is never duplicated). Leaving the area removes the body; the record stays.
 * Nothing here loads or downloads chunks for distant humans.
 */
public final class HumanService {
	private static HumanStore store;
	public static final HumanBrain BRAIN = new HumanBrain();
	private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();
	private static final Map<UUID, double[]> TARGET = new ConcurrentHashMap<>();
	private static final Map<UUID, long[]> BUBBLES = new ConcurrentHashMap<>(); // bubble uuid -> {expireTick}
	private static long tick;
	private static final Random RNG = new Random();
	/** VoiceDNA hook: the client (singleplayer) registers a speaker; dedicated servers have none (text only). */
	public interface Speaker {
		void speak(HumanRecord h, String text, double x, double y, double z);
	}

	public static volatile Speaker SPEAKER = null;
	private static volatile long speakingUntil;
	private static final java.util.concurrent.ConcurrentLinkedQueue<Runnable> SAY_QUEUE = new java.util.concurrent.ConcurrentLinkedQueue<>();

	private HumanService() {
	}

	public static HumanStore store() {
		return store;
	}

	public static void start(MinecraftServer server) {
		store = new HumanStore(server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse").resolve("humans.json"));
		ACTIVE.clear();
		applyConfig();
	}

	public static void applyConfig() {
		OmniConfig c = Omniverse.config();
		BRAIN.endpoint = c.aiEndpoint;
		BRAIN.model = c.aiModel;
		BRAIN.maxTokens = c.aiMaxTokens;
	}

	public static void stop(MinecraftServer server) {
		if (store != null) store.save();
	}

	static String uuidNbt(UUID u) {
		long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
		return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
	}

	static String esc(String s) {
		return s.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	public static void run(MinecraftServer server, String cmd) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
	}

	static double groundY(ServerLevel level, double x, double z) {
		EarthChunkGenerator g = TravelService.generator(level.getServer());
		if (g != null && level == level.getServer().overworld()) return g.surfaceY((int) Math.floor(x), (int) Math.floor(z)) + 1;
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
	}

	static Entity body(ServerLevel level, HumanRecord h) {
		return level.getEntity(h.id);
	}

	public static void spawn(ServerLevel level, HumanRecord h) {
		if (body(level, h) != null) {
			ACTIVE.add(h.id);
			return;
		}
		double y = h.homeY;
		long now = System.currentTimeMillis();
		if (h.lastSimulatedMillis > 0 && now - h.lastSimulatedMillis > 6L * 3600 * 1000) {
			long hours = (now - h.lastSimulatedMillis) / 3600000;
			h.remember("Over the last " + (hours >= 48 ? hours / 24 + " days" : hours + " hours") + " I was mostly " + h.activityAt(java.time.LocalTime.now().getHour()) + " (life went on while the player was away)");
		}
		h.lastSimulatedMillis = now;
		String name = esc(h.name());
		String base = String.format(Locale.ROOT, "summon minecraft:mannequin %.2f %.2f %.2f {UUID:%s,CustomName:\"%s\",CustomNameVisible:1b,Invulnerable:1b",
				h.homeX, y, h.homeZ, uuidNbt(h.id), name);
		String tex = "composed".equals(h.traits.get("customSkin")) && SkinPack.exists(h.id) ? "zmf_omniverse:entity/human/" + h.id : "entity/player/wide/" + h.skin;
		run(level.getServer(), base + ",profile:{texture:\"" + tex + "\"" + (com.zmftech.omniverse.core.human.Appearance.slim(h) ? ",model:\"slim\"" : "") + "}}");
		if (body(level, h) == null) run(level.getServer(), base + ",profile:{texture:\"" + tex + "\"}}");
		if (body(level, h) == null) run(level.getServer(), base + "}");
		if (body(level, h) != null) ACTIVE.add(h.id);
	}

	static void despawn(ServerLevel level, HumanRecord h) {
		h.lastSimulatedMillis = System.currentTimeMillis();
		Entity e = body(level, h);
		if (e != null) {
			h.homeX = e.getX();
			h.homeY = e.getY();
			h.homeZ = e.getZ();
			e.discard();
		}
		ACTIVE.remove(h.id);
		TARGET.remove(h.id);
	}

	public static HumanRecord create(ServerPlayer p, HumanRecord h) {
		h.homeX = p.getX() + 2;
		h.homeZ = p.getZ() + 2;
		h.homeY = groundY((ServerLevel) p.level(), h.homeX, h.homeZ);
		EarthChunkGenerator g = TravelService.generator(p.level().getServer());
		if (g != null) {
			double[] ll = g.projection().toGeo(h.homeX, h.homeZ);
			h.homeLat = ll[0];
			h.homeLon = ll[1];
		}
		store.put(h);
		spawn((ServerLevel) p.level(), h);
		store.save();
		p.sendSystemMessage(Component.literal("[HumanCreator] " + h.name() + " now exists (fictional AI simulation)."));
		return h;
	}

	/** Population Controller: create a few random fictional strangers around the player. */
	public static void populate(ServerPlayer p, int count) {
		ServerLevel level = (ServerLevel) p.level();
		double[] ll = geo(level, p.getX(), p.getZ());
		for (int i = 0; i < count; i++) {
			HumanRecord h = NameBank.stranger(RNG, ll[0], ll[1]);
			h.homeX = p.getX() + RNG.nextInt(31) - 15;
			h.homeZ = p.getZ() + RNG.nextInt(31) - 15;
			h.homeY = groundY(level, h.homeX, h.homeZ);
			h.homeLat = ll[0];
			h.homeLon = ll[1];
			store.put(h);
			spawn(level, h);
		}
		store.save();
		p.sendSystemMessage(Component.literal("[Population] " + count + " fictional strangers now live here. Talk to them in chat when nearby."));
	}

	public static double[] geo(ServerLevel level, double x, double z) {
		EarthChunkGenerator g = TravelService.generator(level.getServer());
		if (g == null) return new double[] {40, -75};
		double[] ll = g.projection().toGeo(x, z);
		return Double.isNaN(ll[0]) ? new double[] {0, 0} : ll;
	}

	public static void tick(MinecraftServer server) {
		if (store == null) return;
		tick++;
		ServerLevel level = server.overworld();
		List<ServerPlayer> players = level.players();
		if (tick % 100 == 0) autoPopulate(level, players);
		if (tick % 20 == 0) stream(level, players);
		if (tick % 1200 == 0) store.save();
		for (UUID id : ACTIVE) wander(level, store.get(id));
		if (!SAY_QUEUE.isEmpty() && System.currentTimeMillis() >= speakingUntil) {
			Runnable r = SAY_QUEUE.poll();
			if (r != null) r.run();
		}
		BUBBLES.entrySet().removeIf(e -> {
			if (e.getValue()[0] > tick) return false;
			Entity b = level.getEntity(e.getKey());
			if (b != null) b.discard();
			return true;
		});
	}

	/** OmniverseStream V2 for people: bodies only near players, limited count, records always kept. */
	static void stream(ServerLevel level, List<ServerPlayer> players) {
		int max = Omniverse.config().maxActiveHumans;
		List<HumanRecord> near = new ArrayList<>();
		for (HumanRecord h : store.all()) {
			double d = nearest(players, h.homeX, h.homeZ);
			if (d < 64 * 64) near.add(h);
			else if (ACTIVE.contains(h.id) && d > 96 * 96) despawn(level, h);
		}
		near.sort(Comparator.comparingDouble(h -> nearest(players, h.homeX, h.homeZ)));
		for (int i = 0; i < near.size(); i++) {
			HumanRecord h = near.get(i);
			if (i < max) {
				if (!ACTIVE.contains(h.id) && level.isLoaded(net.minecraft.core.BlockPos.containing(h.homeX, h.homeY, h.homeZ))) spawn(level, h);
			} else if (ACTIVE.contains(h.id)) despawn(level, h);
		}
	}

	static double nearest(List<ServerPlayer> players, double x, double z) {
		double best = Double.MAX_VALUE;
		for (ServerPlayer p : players) best = Math.min(best, (p.getX() - x) * (p.getX() - x) + (p.getZ() - z) * (p.getZ() - z));
		return best;
	}

	/** PopulationDNA: each 256-block cell gets a fixed set of strangers the first time a player visits it. */
	static void autoPopulate(ServerLevel level, List<ServerPlayer> players) {
		OmniConfig.PopulationMode mode = Omniverse.config().populationMode;
		if (mode == OmniConfig.PopulationMode.MANUAL) return;
		int per = switch (mode) {
			case SPARSE -> 1;
			case NORMAL -> 3;
			default -> 6;
		};
		for (ServerPlayer p : players) {
			int cx = (int) Math.floor(p.getX() / 256), cz = (int) Math.floor(p.getZ() / 256);
			long cell = ((long) cx << 32) ^ (cz & 0xffffffffL);
			boolean exists = store.all().stream().anyMatch(h -> h.cell == cell);
			if (exists) continue;
			Random r = new Random(cell * 6364136223846793005L + 1442695040888963407L);
			double[] ll = geo(level, p.getX(), p.getZ());
			for (int i = 0; i < per; i++) {
				HumanRecord h = NameBank.stranger(r, ll[0], ll[1]);
				h.cell = cell;
				h.homeX = cx * 256 + r.nextInt(256);
				h.homeZ = cz * 256 + r.nextInt(256);
				h.homeY = groundY(level, h.homeX, h.homeZ);
				h.homeLat = ll[0];
				h.homeLon = ll[1];
				store.put(h);
			}
		}
	}

	static void wander(ServerLevel level, HumanRecord h) {
		if (h == null) return;
		Entity e = body(level, h);
		if (e == null) {
			ACTIVE.remove(h.id);
			return;
		}
		if (System.currentTimeMillis() - h.lastSpokeMillis < 15000) return; // stand still while talking
		double[] t = TARGET.get(h.id);
		if (t == null || RNG.nextInt(400) == 0) {
			t = new double[] {h.homeX + RNG.nextInt(17) - 8, h.homeZ + RNG.nextInt(17) - 8};
			TARGET.put(h.id, t);
		}
		double dx = t[0] - e.getX(), dz = t[1] - e.getZ(), dist = Math.sqrt(dx * dx + dz * dz);
		if (dist < 0.3) return;
		double step = Math.min(dist, 0.07); // 1.4 m/s walking pace
		double nx = e.getX() + dx / dist * step, nz = e.getZ() + dz / dist * step;
		double ny = groundY(level, nx, nz);
		if (Math.abs(ny - e.getY()) > 1.2) {
			TARGET.remove(h.id);
			return;
		}
		e.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
		e.teleportTo(nx, ny, nz);
	}

	/** ProximityConnect text chat: the addressed (or nearest) human within range answers; one at a time. */
	public static void onChat(ServerPlayer sender, String text) {
		if (store == null) return;
		ServerLevel level = (ServerLevel) sender.level();
		int range = Omniverse.config().talkRange;
		HumanRecord best = null;
		double bestD = Double.MAX_VALUE;
		String lower = text.toLowerCase(Locale.ROOT);
		for (UUID id : ACTIVE) {
			HumanRecord h = store.get(id);
			Entity e = h == null ? null : body(level, h);
			if (e == null || h.muted) continue;
			double d = e.distanceToSqr(sender);
			if (d > range * range) continue;
			boolean named = lower.contains(h.first.toLowerCase(Locale.ROOT));
			double score = named ? d - 1e6 : d;
			if (score < bestD) {
				bestD = score;
				best = h;
			}
		}
		if (best == null) return;
		HumanRecord h = best;
		h.lastSpokeMillis = System.currentTimeMillis();
		Entity body = body(level, h);
		if (body != null) body.setYRot((float) Math.toDegrees(Math.atan2(-(sender.getX() - body.getX()), sender.getZ() - body.getZ())));
		double[] ll = geo(level, sender.getX(), sender.getZ());
		String place = String.format(Locale.ROOT, "%.4f, %.4f (Earth 2026)", ll[0], ll[1]);
		String weather = level.isThundering() ? "thunderstorm" : level.isRaining() ? "rain" : "clear";
		String time = java.time.LocalTime.now().withNano(0).withSecond(0).toString();
		String speaker = sender.getName().getString();
		MinecraftServer server = level.getServer();
		String activity = h.activityAt(java.time.LocalTime.now().getHour());
		BRAIN.reply(h, speaker, text, place, time + " (you were " + activity + ")", weather).thenAccept(r -> server.execute(() -> {
			HumanBrain.learn(h, speaker, text, r.text(), place);
			say(level, h, (r.fromModel() ? "" : "[offline dialogue] ") + r.text(), r.text(), range);
		}));
	}

	/** One speaker at a time: a reply waits until the previous character has finished talking. */
	static void say(ServerLevel level, HumanRecord h, String chatLine, String spoken, int range) {
		Runnable r = () -> {
			Entity b = body(level, h);
			Component msg = Component.literal("\u00a7e" + h.name() + "\u00a7r: " + chatLine);
			if (Omniverse.config().subtitles || SPEAKER == null)
				for (ServerPlayer p : level.players()) if (b == null || p.distanceToSqr(b) < (range + 12) * (range + 12)) p.sendSystemMessage(msg);
			bubble(level, h, spoken);
			speakingUntil = System.currentTimeMillis() + 600 + spoken.split("\\s+").length * 380L;
			Speaker sp = SPEAKER;
			if (sp != null && b != null) sp.speak(h, spoken, b.getX(), b.getY() + 1.6, b.getZ());
		};
		if (System.currentTimeMillis() >= speakingUntil && SAY_QUEUE.isEmpty()) r.run();
		else SAY_QUEUE.add(r);
	}

	/** Friendly AI humans with bodies within r blocks (fictional ritual companions). */
	public static List<HumanRecord> nearbyFriends(ServerPlayer p, int r) {
		List<HumanRecord> out = new ArrayList<>();
		if (store == null) return out;
		ServerLevel level = (ServerLevel) p.level();
		for (UUID id : ACTIVE) {
			HumanRecord h = store.get(id);
			Entity e = h == null ? null : body(level, h);
			if (e == null || e.distanceToSqr(p) > r * r) continue;
			if (h.relationship.contains("friend") || h.relationship.equals("family") || h.origin.equals("created") || h.trait("role", "").equals("coven")) out.add(h);
		}
		return out;
	}

	public static void companionJoined(ServerPlayer p, HumanRecord h, String spell) {
		h.remember("Joined " + p.getName().getString() + "'s fictional " + spell + " ritual");
		h.bump(2);
		String[] lines = {"That was lovely - I'll write it in my journal.", "Count me in next time too!", "The candles were a nice touch.", "Fun ritual! Just a game, but I enjoyed it."};
		say((ServerLevel) p.level(), h, lines[RNG.nextInt(lines.length)], lines[RNG.nextInt(lines.length)], 16);
	}

	/** LivingStores: a fictional employee for a store, created once and remembered. */
	public static HumanRecord employee(ServerLevel level, com.zmftech.omniverse.core.store.StoreLedger.Store s, double x, double z) {
		for (HumanRecord h : store.all()) if (s.id().equals(h.traits.get("storeId"))) {
			h.homeX = x;
			h.homeZ = z;
			h.homeY = groundY(level, x, z);
			if (!ACTIVE.contains(h.id)) spawn(level, h);
			return h;
		}
		HumanRecord h = NameBank.stranger(new Random(s.id().hashCode()), s.lat(), s.lon());
		h.occupation = s.type().label.toLowerCase(Locale.ROOT) + " employee";
		h.traits.put("storeId", s.id());
		h.traits.put("role", "employee");
		h.personality = "helpful and " + h.personality;
		h.biography = "A fictional employee at " + s.name() + ".";
		h.homeX = x;
		h.homeZ = z;
		h.homeY = groundY(level, x, z);
		h.homeLat = s.lat();
		h.homeLon = s.lon();
		store.put(h);
		spawn(level, h);
		store.save();
		return h;
	}

	/** Household: several fictional people sharing a surname and the player's home. */
	public static void household(ServerPlayer p, int n) {
		ServerLevel level = (ServerLevel) p.level();
		double[] ll = geo(level, p.getX(), p.getZ());
		String last = null;
		for (int i = 0; i < n; i++) {
			HumanRecord h = NameBank.stranger(RNG, ll[0], ll[1]);
			if (last == null) last = h.last;
			h.last = last;
			h.relationship = "family";
			h.origin = "created";
			h.traits.put("household", last + " household");
			if (i >= 2) {
				h.age = 6 + RNG.nextInt(12);
				h.occupation = "student";
			}
			h.homeX = p.getX() + RNG.nextInt(7) - 3;
			h.homeZ = p.getZ() + RNG.nextInt(7) - 3;
			h.homeY = groundY(level, h.homeX, h.homeZ);
			h.homeLat = ll[0];
			h.homeLon = ll[1];
			store.put(h);
			spawn(level, h);
			HomeService.addToHousehold(p, h);
		}
		store.save();
		p.sendSystemMessage(Component.literal("[HumanCreator] The fictional " + last + " household (" + n + " people) now lives here."));
	}

	public static java.util.Set<UUID> activeIds() {
		return ACTIVE;
	}

	public static int activeCount() {
		return ACTIVE.size();
	}

	static void bubble(ServerLevel level, HumanRecord h, String text) {
		Entity e = body(level, h);
		if (e == null) return;
		UUID id = UUID.randomUUID();
		String shown = text.length() > 120 ? text.substring(0, 117) + "..." : text;
		run(level.getServer(), String.format(Locale.ROOT, "summon minecraft:text_display %.2f %.2f %.2f {UUID:%s,billboard:\"center\",text:\"%s\",line_width:180,background:1610612736}",
				e.getX(), e.getY() + 2.35, e.getZ(), uuidNbt(id), esc(shown)));
		BUBBLES.put(id, new long[] {tick + 160});
	}

	public static HumanRecord byEntity(UUID entityId) {
		return store == null ? null : store.get(entityId);
	}

	public static void delete(ServerLevel level, UUID id) {
		HumanRecord h = store.get(id);
		if (h == null) return;
		despawn(level, h);
		store.remove(id);
		store.save();
	}
}
