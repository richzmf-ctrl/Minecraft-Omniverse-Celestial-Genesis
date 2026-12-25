package com.zmftech.realitycraft.show;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.core.show.Comp;
import com.zmftech.realitycraft.core.show.Guest;
import com.zmftech.realitycraft.core.show.Quiz;
import com.zmftech.realitycraft.core.show.Season;
import com.zmftech.realitycraft.core.show.Series;
import com.zmftech.realitycraft.core.show.View;
import com.zmftech.realitycraft.net.RcNetwork;

/** Runs the reality show in a world: saving, the houseguests' whereabouts, the competitions in the yard and what the screens may do. */
public final class ShowManager {
	/** The show has a small world of its own, so nothing is ever built over the player's own land. */
	public static final ResourceKey<Level> SET = ResourceKey.create(Registries.DIMENSION, RealityCraft.id("show_set"));

	private static final class File {
		Series series = new Series();
		int set;
		/** Where the player came from: dimension id, position and view. */
		String backLevel = "";
		double[] back = {};
	}

	private static ShowManager current;

	private final MinecraftServer server;
	private File file = new File();
	private final Map<Integer, HouseguestEntity> cast = new HashMap<>();
	private final Random random = new Random();
	private Live live;
	/** The screen competition the player is in, with the right answers. */
	private List<Quiz.Question> quiz;
	private Comp screenGame;
	private long screenStart;
	private int told;
	/** Players on set who already have the state, so that somebody who logs in there gets it too. */
	private final java.util.Set<UUID> informed = new java.util.HashSet<>();

	private ShowManager(MinecraftServer server) {
		this.server = server;
		load();
	}

	public static ShowManager get(MinecraftServer s) {
		if (current == null || current.server != s) current = new ShowManager(s);
		return current;
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (current != null && current.server == s) current.tick();
			else if (s.getTickCount() % 40 == 0 && !s.getPlayerList().getPlayers().isEmpty()) get(s);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (current == null || current.server != s) return;
			current.stopLive();
			current.save();
			current = null;
		});
		// the set belongs to the production: only creative players may change it
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> level.dimension() != SET || player.hasInfiniteMaterials());
	}

	// ---- saving ----

	private Path path() {
		return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("realitycraft_show.json");
	}

	private void load() {
		Path p = path();
		if (!Files.exists(p)) return;
		try {
			File f = ShowNet.GSON.fromJson(Files.readString(p), File.class);
			if (f == null) return;
			// run the series through its own checks
			f.series = Series.load(f.series == null ? "" : f.series.save());
			if (f.back == null || f.back.length != 5) f.back = new double[0];
			if (f.backLevel == null) f.backLevel = "";
			file = f;
			if (series().season != null) told = series().season.log.size();
		} catch (IOException | RuntimeException e) {
			RealityCraft.LOG.warn("The show file {} is damaged; starting a new series. The old file is kept as .bad", p, e);
			try {
				Files.move(p, p.resolveSibling("realitycraft_show.json.bad"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException x) {
				RealityCraft.LOG.warn("Could not keep the damaged show file", x);
			}
		}
	}

	private void save() {
		if (series().season == null && series().past.isEmpty() && file.set == 0) return;
		Path p = path(), t = p.resolveSibling("realitycraft_show.json.tmp");
		try {
			Files.createDirectories(p.getParent());
			Files.writeString(t, ShowNet.GSON.toJson(file));
			Files.move(t, p, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			RealityCraft.LOG.warn("Could not save the show", e);
		}
	}

	public Series series() {
		return file.series;
	}

	public Season season() {
		return file.series.season;
	}

	private ServerLevel set() {
		return server.getLevel(SET);
	}

	/** On a shared server the show belongs to its operators. */
	private boolean allowed(ServerPlayer p) {
		return server.isSingleplayer() || RealityCraft.isOperator(p);
	}

	private boolean onSet(ServerPlayer p) {
		return p.level().dimension() == SET;
	}

	private List<ServerPlayer> audience() {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) if (onSet(p)) l.add(p);
		return l;
	}

	// ---- requests from the screens ----

	private void push(ServerPlayer p, ShowNet.Open open, int id, String extra) {
		ShowNet.send(p, open, id, ShowNet.GSON.toJson(View.of(series(), onSet(p), live != null)), extra);
	}

	void talkTo(ServerPlayer p, int guest) {
		if (allowed(p) && season() != null && live == null) push(p, ShowNet.Open.TALK, guest, "");
	}

	public void act(ServerPlayer p, ShowNet.ActionPayload m) {
		if (m.action() < 0 || m.action() >= ShowNet.Action.values().length || !RcNetwork.allow(p.getUUID(), System.currentTimeMillis(), 20)) return;
		if (!allowed(p)) {
			p.sendOverlayMessage(Component.translatable("message.realitycraft.show_owner"));
			return;
		}
		ShowNet.Action a = ShowNet.Action.values()[m.action()];
		Season s = season();
		switch (a) {
		case OPEN -> {
			push(p, ShowNet.Open.MAIN, 0, "");
			return;
		}
		case START -> {
			start(p, m.text());
			return;
		}
		case ENTER -> {
			if (s != null) enter(p);
			return;
		}
		case LEAVE -> {
			leave(p);
			return;
		}
		case RENAME -> {
			series().title = Guest.cleanTitle(m.text(), series().title);
			save();
			push(p, ShowNet.Open.UPDATE, 0, "");
			return;
		}
		case END_SEASON -> {
			if (s != null && live == null) {
				series().archive();
				series().season = null;
				clearCast();
				save();
				push(p, ShowNet.Open.MAIN, 0, "");
			}
			return;
		}
		default -> {
		}
		}
		// everything below plays the running season and needs the player on set
		if (s == null || !onSet(p) || live != null) return;
		switch (a) {
		case NEXT -> {
			if (s.advance()) after(p);
			else push(p, ShowNet.Open.MAIN, 0, "");
		}
		case DECIDE -> {
			if (s.decide(m.a(), m.b(), m.c())) after(p);
			else push(p, ShowNet.Open.UPDATE, 0, "");
		}
		case PLAY -> play(p, false);
		case JUMP -> play(p, true);
		case THROW -> {
			if (s.need() == Season.Need.COMP) finish(p, 0);
		}
		case RESULT -> result(p, m.text());
		case TALK -> {
			if (m.a() < 0 || m.a() >= Season.Talk.values().length) return;
			String r = s.talk(Season.Talk.values()[m.a()], m.b(), m.c());
			if (r != null) push(p, ShowNet.Open.REPLY, m.b(), r);
			tell(p, false);
			save();
		}
		case STIR -> {
			if (m.a() >= 0 && m.a() < Season.Stir.values().length) s.stir(Season.Stir.values()[m.a()], m.b(), m.c());
			tell(p, false);
			save();
			push(p, ShowNet.Open.UPDATE, 0, "");
		}
		case TWIST -> {
			if (m.a() >= 0 && m.a() < Season.Twist.values().length) s.twist(Season.Twist.values()[m.a()], m.b());
			tell(p, false);
			places(false);
			save();
			push(p, ShowNet.Open.UPDATE, 0, "");
		}
		case PICK_COMP -> {
			if (s.host && m.a() >= 0 && m.a() < Comp.values().length && s.comp != null && s.scores.length == s.players.size() && s.need() == Season.Need.NONE) s.pickComp(Comp.values()[m.a()]);
			push(p, ShowNet.Open.UPDATE, 0, "");
		}
		default -> {
		}
		}
	}

	private void start(ServerPlayer p, String json) {
		ShowNet.Setup u;
		try {
			u = ShowNet.GSON.fromJson(json, ShowNet.Setup.class);
		} catch (RuntimeException e) {
			return;
		}
		if (u == null || live != null || season() != null && season().phase != Season.Phase.FINISHED) return;
		begin(p, u, random.nextLong());
	}

	/** Starts a season with these settings and brings the player to the set. */
	public void begin(ServerPlayer p, ShowNet.Setup u, long seed) {
		if (set() == null) {
			p.sendSystemMessage(Component.translatable("message.realitycraft.show_no_set"));
			return;
		}
		series().archive();
		clearCast();
		Guest me = null;
		if (!u.host) {
			me = new Guest();
			me.name = Guest.cleanName(u.name, Guest.cleanName(p.getGameProfile().name(), "Player"));
			me.job = "Contestant";
			me.type = Guest.Type.UNDERDOG;
			String a = p.getAttached(RcNetwork.AVATAR);
			me.avatar = AvatarSpec.decode(a) != null ? a : new AvatarSpec().encode();
		}
		series().title = Guest.cleanTitle(u.title, series().title);
		series().season = Season.create(series().title, series().nextNumber(), u.size, me, u.allStars ? series().alumni : null, u.twists, u.difficulty, seed);
		told = 0;
		HouseBuilder.build(set());
		file.set = HouseBuilder.VERSION;
		enter(p);
		tell(p, true);
		save();
	}

	private void enter(ServerPlayer p) {
		ServerLevel set = set();
		if (set == null) return;
		if (!onSet(p)) {
			file.backLevel = p.level().dimension().identifier().toString();
			file.back = new double[]{p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()};
			if (file.set != HouseBuilder.VERSION) {
				HouseBuilder.build(set);
				file.set = HouseBuilder.VERSION;
			}
		}
		move(p, season().host ? HouseBuilder.HOST : HouseBuilder.ENTRANCE);
		p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		places(true);
		save();
		push(p, ShowNet.Open.MAIN, 0, "");
	}

	private void leave(ServerPlayer p) {
		if (!onSet(p)) return;
		stopLive();
		ServerLevel to = null;
		if (!file.backLevel.isEmpty() && Identifier.tryParse(file.backLevel) != null) to = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(file.backLevel)));
		if (to != null && to.dimension() != SET && file.back.length == 5) p.teleportTo(to, file.back[0], file.back[1], file.back[2], java.util.Set.of(), (float) file.back[3], (float) file.back[4], true);
		else p.teleport(net.minecraft.world.level.portal.TeleportTransition.createDefault(p, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
		save();
		push(p, ShowNet.Open.CLOSE, 0, "");
	}

	private void move(ServerPlayer p, HouseBuilder.Spot s) {
		p.stopRiding();
		p.teleportTo(set(), s.x(), s.floor(), s.z(), java.util.Set.of(), s.yaw(), 0, true);
	}

	/** After every step of the season: tell the story, move everybody, save and show the next decision. */
	private void after(ServerPlayer p) {
		tell(p, true);
		places(false);
		series().archive();
		save();
		push(p, ShowNet.Open.MAIN, 0, "");
	}

	private void tell(ServerPlayer p, boolean title) {
		Season s = season();
		if (s == null) return;
		Season.Entry big = null;
		for (int i = Math.max(0, Math.min(told, s.log.size())); i < s.log.size(); i++) {
			Season.Entry e = s.log.get(i);
			if (e.kind == Season.Kind.NEWS || e.kind == Season.Kind.COMP) big = e;
			Component c = switch (e.kind) {
			case DIARY -> Component.literal("[Diary Room] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(Component.literal(s.name(e.who) + ": \"" + e.text + "\"").withStyle(ChatFormatting.GRAY));
			case HOUSE -> Component.literal(e.text).withStyle(ChatFormatting.AQUA);
			case VOTE -> Component.literal(e.text).withStyle(ChatFormatting.WHITE);
			default -> Component.literal("[" + s.title + "] ").withStyle(ChatFormatting.GOLD).append(Component.literal(e.text).withStyle(ChatFormatting.YELLOW));
			};
			for (ServerPlayer q : audience()) q.sendSystemMessage(c);
		}
		told = s.log.size();
		if (title && big != null) title(s.phase.title, big.text);
	}

	private void title(String main, String sub) {
		for (ServerPlayer q : audience()) {
			q.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 16));
			q.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(ChatFormatting.WHITE)));
			q.connection.send(new ClientboundSetTitleTextPacket(Component.literal(main).withStyle(ChatFormatting.GOLD)));
		}
	}

	private void sound(net.minecraft.sounds.SoundEvent e, float pitch) {
		for (ServerPlayer q : audience()) q.level().playSound(null, q.getX(), q.getY(), q.getZ(), e, SoundSource.PLAYERS, .7f, pitch);
	}

	// ---- where everybody is ----

	private void clearCast() {
		for (HouseguestEntity e : cast.values()) e.discard();
		cast.clear();
	}

	public HouseguestEntity actor(int guest) {
		return cast.get(guest);
	}

	private HouseguestEntity actorFor(int i) {
		HouseguestEntity e = cast.get(i);
		if (e != null && e.isAlive() && e.level() == set()) return e;
		Season s = season();
		e = new HouseguestEntity(RcContent.HOUSEGUEST, set());
		e.setup(i, s.guest(i).avatar);
		e.setCustomName(Component.literal(s.name(i)));
		e.setCustomNameVisible(true);
		HouseBuilder.Spot at = HouseBuilder.ENTRANCE;
		e.snapTo(at.x(), at.floor(), at.z(), 0, 0);
		set().addFreshEntity(e);
		cast.put(i, e);
		return e;
	}

	/** Everyone who should be visible: the house, and for the finale the jury too. */
	private List<Integer> present() {
		Season s = season();
		List<Integer> l = s.house();
		if (s.phase == Season.Phase.JURY) l.addAll(s.jury());
		if (s.phase == Season.Phase.FINISHED) {
			l.clear();
			for (int i = 0; i < s.cast.size(); i++) l.add(i);
		}
		l.remove((Integer) s.me());
		return l;
	}

	/** Sends everybody where the current part of the show takes place. */
	private void places(boolean now) {
		Season s = season();
		if (s == null || set() == null) return;
		List<Integer> here = present();
		for (int i : new ArrayList<>(cast.keySet())) if (!here.contains(i)) cast.remove(i).discard();
		boolean meeting = switch (s.phase) {
		case PREMIERE, VETO_MEETING, EVICTION, FINAL_EVICT, JURY, FINISHED -> true;
		default -> false;
		};
		boolean block = !s.nominees.isEmpty() && (s.phase == Season.Phase.VETO_MEETING || s.phase == Season.Phase.EVICTION || s.phase == Season.Phase.JURY);
		boolean comp = s.phase == Season.Phase.HOH_COMP || s.phase == Season.Phase.VETO_COMP || s.phase == Season.Phase.FINAL_COMP;
		int seat = 0, line = 0;
		for (int i : here) {
			HouseguestEntity e = actorFor(i);
			e.release();
			int n = s.nominees.indexOf(i);
			if (block && n >= 0 && n < HouseBuilder.CHAIRS.size()) e.go(HouseBuilder.CHAIRS.get(n), now);
			else if (comp && s.players.contains(i)) e.go(HouseBuilder.LINE_UP.get(line++), now);
			else if (meeting) e.go(HouseBuilder.SOFA.get(seat++ % HouseBuilder.SOFA.size()), now);
			else {
				e.restless = random.nextInt(100);
				if (now) e.go(freeSpot(), true);
			}
		}
	}

	private HouseBuilder.Spot freeSpot() {
		for (int k = 0; k < 20; k++) {
			HouseBuilder.Spot s = HouseBuilder.ROAM.get(random.nextInt(HouseBuilder.ROAM.size()));
			if (cast.values().stream().noneMatch(e -> e.target() == s)) return s;
		}
		return HouseBuilder.ROAM.get(random.nextInt(HouseBuilder.ROAM.size()));
	}

	private void tick() {
		if (season() == null || set() == null) return;
		List<ServerPlayer> there = audience();
		for (ServerPlayer p : there) if (informed.add(p.getUUID())) push(p, ShowNet.Open.UPDATE, 0, "");
		if (informed.size() > there.size()) informed.removeIf(id -> there.stream().noneMatch(p -> p.getUUID().equals(id)));
		if (there.isEmpty()) {
			if (live != null) stopLive();
			return;
		}
		if (live != null) {
			live.tick();
			return;
		}
		if (server.getTickCount() % 20 == 0) {
			Season s = season();
			boolean roam = s.phase == Season.Phase.CAMPAIGN || s.phase == Season.Phase.NOMINATE;
			for (int i : present()) {
				HouseguestEntity e = actorFor(i);
				// between ceremonies the house simply lives
				if ((roam || e.target() == null) && (e.restless -= 20) <= 0) {
					e.go(freeSpot(), false);
					e.restless = 260 + random.nextInt(500);
				}
			}
			for (ServerPlayer p : there) if (p.getY() < HouseBuilder.F - 5) move(p, HouseBuilder.ENTRANCE);
		}
	}

	// ---- competitions ----

	private void play(ServerPlayer p, boolean watchOnly) {
		Season s = season();
		boolean comp = s.phase == Season.Phase.HOH_COMP || s.phase == Season.Phase.VETO_COMP || s.phase == Season.Phase.FINAL_COMP;
		if (!comp) return;
		boolean mine = s.need() == Season.Need.COMP;
		if (s.comp.world) {
			live = new Live(p, s.comp, mine && !watchOnly);
			push(p, ShowNet.Open.CLOSE, 0, "");
			return;
		}
		if (!mine) {
			if (s.advance()) after(p);
			return;
		}
		ShowNet.Game g = new ShowNet.Game();
		g.comp = s.comp.ordinal();
		g.seed = random.nextLong();
		if (s.comp == Comp.QUIZ) {
			quiz = Quiz.make(s, 7, g.seed);
			for (Quiz.Question q : quiz) {
				g.questions.add(q.text());
				g.answers.add(q.answers());
			}
		}
		screenGame = s.comp;
		screenStart = System.currentTimeMillis();
		push(p, ShowNet.Open.GAME, 0, ShowNet.GSON.toJson(g));
	}

	/** text: quiz "0,3,1,...;ms", memory "rounds", buzzer "average ms,faults". */
	private void result(ServerPlayer p, String text) {
		Season s = season();
		if (screenGame == null || s.comp != screenGame || s.need() != Season.Need.COMP) return;
		long took = System.currentTimeMillis() - screenStart;
		float score = 0;
		try {
			switch (screenGame) {
			case QUIZ -> {
				String[] h = text.split(";"), a = h[0].split(",");
				int right = 0;
				for (int i = 0; i < quiz.size() && i < a.length; i++) if (Integer.parseInt(a[i]) == quiz.get(i).right()) right++;
				score = right * 12.5f + (right == 0 ? 0 : Math.max(0, 12.5f - took / 5000f));
			}
			case MEMORY -> score = Math.max(0, Math.min(11, Integer.parseInt(text))) * 9;
			case BUZZER -> {
				String[] h = text.split(",");
				int ms = Math.max(120, Integer.parseInt(h[0])), faults = Math.max(0, Integer.parseInt(h[1]));
				score = 100 - (ms - 200) / 6f - faults * 12;
			}
			default -> {
			}
			}
		} catch (RuntimeException e) {
			score = 0;
		}
		finish(p, score);
	}

	private void finish(ServerPlayer p, float score) {
		screenGame = null;
		quiz = null;
		if (season().compete(score)) {
			sound(SoundEvents.PLAYER_LEVELUP, 1f);
			after(p);
		}
	}

	private void stopLive() {
		if (live == null) return;
		live.clean();
		live = null;
	}

	/** Used by tests: is a yard competition running? */
	public boolean running() {
		return live != null;
	}

	/** A competition that everybody plays in the yard at the same time. */
	private final class Live {
		final UUID player;
		final Comp comp;
		final boolean mine;
		final List<Integer> ids;
		final float[] end;
		final boolean[] done;
		final ServerBossEvent bar;
		final List<HouseBuilder.Spot> tokens = new ArrayList<>();
		int t = -80, found, nextPush = 60;
		boolean check;

		Live(ServerPlayer p, Comp c, boolean mine) {
			Season s = season();
			player = p.getUUID();
			comp = c;
			this.mine = mine;
			ids = new ArrayList<>(s.players);
			end = new float[ids.size()];
			done = new boolean[ids.size()];
			for (int i = 0; i < end.length; i++) end[i] = ids.get(i) == s.me() ? 1e9f : c.seconds(s.scores[i]);
			bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(c.title), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
			for (ServerPlayer q : audience()) bar.addPlayer(q);
			for (int i = 0; i < ids.size(); i++) if (ids.get(i) != s.me()) pose(i, 0);
			if (c == Comp.HUNT) for (HouseBuilder.Spot q : HouseBuilder.hide(random, 8)) {
				tokens.add(q);
				set().setBlock(BlockPos.containing(q.x(), q.floor(), q.z()), RcContent.BLOCKS.get("golden_token").defaultBlockState(), Block.UPDATE_ALL);
			}
			if (mine) move(p, switch (c) {
			case WALL -> HouseBuilder.LEDGES.get(ledge(ids.indexOf(s.me())));
			case RACE -> new HouseBuilder.Spot(12.5, HouseBuilder.F, 42.5, -90, 0);
			default -> HouseBuilder.PLAYER_YARD;
			});
			else move(p, c == Comp.WALL ? HouseBuilder.spot(17.5, 47, 0) : c == Comp.RACE ? new HouseBuilder.Spot(20.5, HouseBuilder.F, 38, 0, 0) : HouseBuilder.PLAYER_YARD);
			title(c.title, c.rules);
		}

		private int ledge(int i) {
			// spread a small field over the whole wall
			int n = ids.size(), first = (16 - n) / 2;
			return Math.max(0, Math.min(15, first + i));
		}

		/** Puts computer player i where it is after sec seconds. */
		private void pose(int i, float sec) {
			HouseguestEntity e = actorFor(ids.get(i));
			switch (comp) {
			case WALL -> {
				HouseBuilder.Spot s = HouseBuilder.LEDGES.get(ledge(i));
				float over = sec - end[i];
				if (over < 0) e.puppet(s.x(), s.floor(), s.z() + (over > -3 ? -.12 * (over + 3) : .05 * Math.sin(sec * 3 + i)), 180);
				else e.puppet(s.x(), Math.max(HouseBuilder.F, s.floor() - over * over * 9), s.z() - Math.min(1.6, .36 + over * 2.2), 180);
			}
			case RACE -> {
				double[][] c = HouseBuilder.COURSE;
				double total = 0, lane = (i % 3 - 1) * .55;
				for (int k = 1; k < c.length; k++) total += Math.hypot(c[k][0] - c[k - 1][0], c[k][2] - c[k - 1][2]);
				double at = Math.min(1, sec / end[i]) * total;
				int k = 1;
				while (k < c.length - 1) {
					double l = Math.hypot(c[k][0] - c[k - 1][0], c[k][2] - c[k - 1][2]);
					if (at <= l) break;
					at -= l;
					k++;
				}
				double l = Math.hypot(c[k][0] - c[k - 1][0], c[k][2] - c[k - 1][2]), f = l == 0 ? 1 : Math.min(1, at / l);
				double x = Mth.lerp(f, c[k - 1][0], c[k][0]), z = Mth.lerp(f, c[k - 1][2], c[k][2]), y = Mth.lerp(f, c[k - 1][1], c[k][1]);
				if (x > 22 && x < 28 && z < 44) lane *= .2; // everybody balances on the beam
				if (sec <= 0) x -= i / 3 * .5;
				if (sec >= end[i]) {
					e.puppet(13.5 + i % 8 * 1.3, HouseBuilder.F, 48.9, 180);
					return;
				}
				e.puppet(x, HouseBuilder.F + y, z + lane, (float) Math.toDegrees(Math.atan2(-(c[k][0] - c[k - 1][0]), c[k][2] - c[k - 1][2])));
			}
			default -> {
				// hunters walk between hiding places
				if (e.puppet) e.release();
				if (sec >= end[i]) e.go(HouseBuilder.LINE_UP.get(i), false);
				else if (sec > 0 && ((int) (sec * 20) + i * 17) % 90 == 0 || e.target() == null) e.go(HouseBuilder.TOKENS.get(random.nextInt(HouseBuilder.TOKENS.size())), false);
			}
			}
		}

		void tick() {
			t++;
			ServerPlayer p = server.getPlayerList().getPlayer(player);
			if (p == null || !onSet(p)) {
				stopLive();
				return;
			}
			if (t < 0) {
				if (t % 20 == 0) {
					p.sendOverlayMessage(Component.literal(String.valueOf(-t / 20)).withStyle(ChatFormatting.GOLD));
					sound(SoundEvents.EXPERIENCE_ORB_PICKUP, .7f);
				}
				hold(p);
				return;
			}
			if (t == 0) {
				p.sendOverlayMessage(Component.translatable("message.realitycraft.show_go").withStyle(ChatFormatting.GREEN));
				sound(SoundEvents.PLAYER_LEVELUP, 1.4f);
			}
			float sec = t / 20f;
			int left = 0;
			String last = null;
			for (int i = 0; i < ids.size(); i++) {
				if (ids.get(i) != season().me()) pose(i, sec);
				if (!done[i] && sec >= end[i]) {
					done[i] = true;
					last = season().name(ids.get(i));
				}
				if (!done[i]) left++;
			}
			if (last != null) {
				for (ServerPlayer q : audience()) q.sendSystemMessage(Component.translatable(comp == Comp.WALL ? "message.realitycraft.show_fell" : "message.realitycraft.show_finished", last).withStyle(ChatFormatting.GRAY));
				sound(comp == Comp.WALL ? SoundEvents.GENERIC_SPLASH : SoundEvents.EXPERIENCE_ORB_PICKUP, 1f);
			}
			bar.setProgress(Math.max(0, Math.min(1, left / (float) ids.size())));
			switch (comp) {
			case WALL -> {
				bar.setName(Component.translatable("message.realitycraft.show_wall", left, (int) sec));
				if (mine) {
					if (t >= nextPush) {
						// the pushes get stronger; walk back against them
						double k = .10 + Math.min(.34, sec * .0045);
						p.setDeltaMovement((random.nextDouble() - .5) * .08, .02, -k);
						p.connection.send(new ClientboundSetEntityMotionPacket(p));
						nextPush = t + 18 + random.nextInt(34) - Math.min(12, (int) (sec / 6));
						set().playSound(null, p.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, .5f, .7f);
					}
					if (p.getY() < HouseBuilder.F + 3.4) end(p, comp.score(sec));
					else if (left <= 1) end(p, 100);
				} else if (left <= 1) end(p, -1);
			}
			case RACE -> {
				bar.setName(Component.translatable("message.realitycraft.show_race", String.format(java.util.Locale.ROOT, "%.1f", sec)));
				if (mine) {
					if (p.getX() > HouseBuilder.CHECK_X && !check) {
						check = true;
						p.sendOverlayMessage(Component.translatable("message.realitycraft.show_checkpoint").withStyle(ChatFormatting.GREEN));
						sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3f);
					}
					// no shortcuts over the hedge
					if (p.getY() > HouseBuilder.F + 2.6 || p.getZ() < 40 || p.getZ() > 51 || !check && p.getZ() > 44.5 && p.getX() < 29) move(p, new HouseBuilder.Spot(12.5, HouseBuilder.F, 42.5, -90, 0));
					if (check && p.getX() < HouseBuilder.FINISH_X && p.getZ() > 45.5) end(p, comp.score(sec));
					else if (sec > 90) end(p, 0);
				} else if (left == 0) end(p, -1);
			}
			default -> {
				bar.setName(Component.translatable("message.realitycraft.show_hunt", found, tokens.size() + found, (int) sec));
				if (mine) {
					for (HouseBuilder.Spot q : new ArrayList<>(tokens)) if (p.distanceToSqr(q.x(), q.floor(), q.z()) < 2.4) {
						tokens.remove(q);
						found++;
						remove(q);
						sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f + found * .08f);
						set().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, q.x(), q.floor() + .5, q.z(), 12, .3, .3, .3, 0);
					}
					if (tokens.isEmpty()) end(p, Math.max(35, comp.score(sec)));
					else if (sec > 95) end(p, found * 4);
				} else if (left == 0 || sec > 20) end(p, -1);
			}
			}
		}

		/** Nobody may start before the count reaches zero. */
		private void hold(ServerPlayer p) {
			if (mine && comp == Comp.RACE && p.getX() > 13.4) move(p, new HouseBuilder.Spot(12.5, HouseBuilder.F, 42.5, -90, 0));
			if (mine && comp == Comp.WALL && p.getY() < HouseBuilder.F + 3.4) move(p, HouseBuilder.LEDGES.get(ledge(ids.indexOf(season().me()))));
			for (int i = 0; i < ids.size(); i++) if (ids.get(i) != season().me() && comp != Comp.HUNT) pose(i, 0);
		}

		private void remove(HouseBuilder.Spot q) {
			BlockPos b = BlockPos.containing(q.x(), q.floor(), q.z());
			if (set().getBlockState(b).is(RcContent.BLOCKS.get("golden_token"))) set().setBlock(b, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}

		void clean() {
			bar.removeAllPlayers();
			for (HouseBuilder.Spot q : tokens) remove(q);
			for (HouseguestEntity e : cast.values()) e.release();
		}

		private void end(ServerPlayer p, float score) {
			Season s = season();
			stopLive();
			if (mine && comp == Comp.WALL) p.teleportTo(p.getX(), HouseBuilder.F, 51.5);
			boolean ok;
			if (score >= 0 && s.need() == Season.Need.COMP) ok = s.compete(score);
			else ok = s.need() == Season.Need.COMP ? s.compete(0) : s.advance();
			sound(SoundEvents.PLAYER_LEVELUP, 1f);
			if (ok) {
				after(p);
				places(true);
			}
		}
	}
}
