package com.zmftech.omniverse.mc;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;

import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.core.witch.BookOfShadows;
import com.zmftech.omniverse.core.witch.Divination;
import com.zmftech.omniverse.core.witch.LunarCalendar;
import com.zmftech.omniverse.core.witch.Spell;

/**
 * WitchcraftDNA V1 + SpellCreator V1 in the world. Spells are fictional game mechanics; casting needs the
 * spell's tools carried, its ingredients (consumed), its place and cooldown. Cast by saying/typing the
 * incantation in chat while holding a Wooden Wand or Book of Shadows, or with the Book's Cast button.
 */
public final class WitchcraftService {
	private WitchcraftService() {
	}

	private static Path dir;
	private static final Map<UUID, BookOfShadows> BOOKS = new ConcurrentHashMap<>();
	private static final Map<UUID, Ritual> RITUALS = new ConcurrentHashMap<>();
	private static final Random RNG = new Random();

	record Ritual(Spell spell, double x, double y, double z, long endTick) {
	}

	public static void start(MinecraftServer server) {
		dir = server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse").resolve("books");
		BOOKS.clear();
		RITUALS.clear();
	}

	public static void stop(MinecraftServer server) {
		for (BookOfShadows b : BOOKS.values()) b.save();
	}

	public static BookOfShadows book(UUID player) {
		return BOOKS.computeIfAbsent(player, id -> new BookOfShadows(dir.resolve(id + ".json")));
	}

	public static void discoverHerb(ServerPlayer p, String herb) {
		BookOfShadows b = book(p.getUUID());
		if (!b.herbs.contains(herb)) {
			b.herbs.add(herb);
			b.save();
		}
	}

	static boolean holdsFocus(ServerPlayer p) {
		Item wand = OmniContent.ITEMS.get("wooden_wand"), book = OmniContent.ITEMS.get("book_of_shadows");
		return p.getMainHandItem().is(wand) || p.getOffhandItem().is(wand) || p.getMainHandItem().is(book) || p.getOffhandItem().is(book);
	}

	/** Chat / voice hook. Returns true if a spell was started. */
	public static boolean onChat(ServerPlayer p, String text) {
		if (dir == null || !holdsFocus(p)) return false;
		Spell s = book(p.getUUID()).matchIncantation(text, 0.6);
		if (s == null) return false;
		p.level().getServer().execute(() -> begin(p, s));
		return true;
	}

	static int count(Player p, Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (st.is(item)) n += st.getCount();
		}
		return n;
	}

	static void take(Player p, Item item, int n) {
		for (int i = 0; i < p.getInventory().getContainerSize() && n > 0; i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (st.is(item)) {
				int k = Math.min(n, st.getCount());
				st.shrink(k);
				n -= k;
			}
		}
	}

	/** Why the spell cannot be cast right now, or null. */
	public static String blocker(ServerPlayer p, Spell s) {
		BookOfShadows b = book(p.getUUID());
		long until = b.cooldownUntil.getOrDefault(s.id, 0L);
		if (until > System.currentTimeMillis()) return s.name + " is recharging for " + (until - System.currentTimeMillis()) / 1000 + " s.";
		for (String t : s.tools) {
			Item it = OmniContent.byId(t);
			if (it == null || count(p, it) < 1) return "You need to carry: " + t.substring(t.indexOf(':') + 1).replace('_', ' ');
		}
		if (!p.getAbilities().instabuild) for (Map.Entry<String, Integer> e : s.ingredients.entrySet()) {
			Item it = OmniContent.byId(e.getKey());
			if (it == null || count(p, it) < e.getValue()) return "Missing ingredient: " + e.getValue() + " x " + e.getKey().substring(e.getKey().indexOf(':') + 1).replace('_', ' ');
		}
		switch (s.place) {
			case HOME -> {
				if (!HomeService.registry().near(p.getUUID().toString(), (int) p.getX(), (int) p.getZ(), 48)) return "This spell must be cast at your home (claim one with the Earth Property Deed).";
			}
			case GARDEN -> {
				if (!GardenService.nearGarden(p, 12)) return "This spell must be cast in a garden.";
			}
			case OUTDOORS -> {
				if (!p.level().canSeeSky(p.blockPosition().above())) return "This spell must be cast under the open sky.";
			}
			case AT_NIGHT -> {
				int h = LocalTime.now().getHour();
				if (h >= 6 && h < 20) return "This spell is set to be cast at (your real local) night.";
			}
			default -> {
			}
		}
		return null;
	}

	/** Starts a spell: instant, or a ritual that completes after its ritual duration if the caster stays put. */
	public static void begin(ServerPlayer p, Spell s) {
		String why = blocker(p, s);
		if (why != null) {
			p.sendSystemMessage(Component.literal("[Spell] " + why));
			return;
		}
		if (s.ritualSeconds > 0) {
			RITUALS.put(p.getUUID(), new Ritual(s, p.getX(), p.getY(), p.getZ(), p.level().getGameTime() + s.ritualSeconds * 20L));
			p.sendSystemMessage(Component.literal("[Spell] Ritual started: stay within 3 blocks for " + s.ritualSeconds + " s."));
			return;
		}
		complete(p, s);
	}

	public static void tick(MinecraftServer server) {
		if (RITUALS.isEmpty()) return;
		for (Map.Entry<UUID, Ritual> e : RITUALS.entrySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Ritual r = e.getValue();
			if (p == null || p.distanceToSqr(r.x(), r.y(), r.z()) > 9) {
				RITUALS.remove(e.getKey());
				if (p != null) p.sendSystemMessage(Component.literal("[Spell] Ritual broken - you moved away."));
				continue;
			}
			ServerLevel level = (ServerLevel) p.level();
			if (level.getGameTime() % 10 == 0) level.sendParticles(ParticleTypes.ENCHANT, r.x(), r.y() + 1, r.z(), 20, 1, 0.5, 1, 0.5);
			if (level.getGameTime() >= r.endTick()) {
				RITUALS.remove(e.getKey());
				complete(p, r.spell());
			}
		}
	}

	static Holder<MobEffect>[] effects(Spell.Effect e) {
		@SuppressWarnings("unchecked")
		Holder<MobEffect>[] none = new Holder[0];
		return switch (e) {
			case PROTECTION -> arr(MobEffects.RESISTANCE);
			case LUCK -> arr(MobEffects.LUCK);
			case PROSPERITY -> arr(MobEffects.HERO_OF_THE_VILLAGE);
			case CONFIDENCE -> arr(MobEffects.STRENGTH, MobEffects.SPEED);
			case PEACEFUL_HOME -> arr(MobEffects.REGENERATION);
			case LIGHT -> arr(MobEffects.NIGHT_VISION, MobEffects.GLOWING);
			case WATER_BREATHING -> arr(MobEffects.WATER_BREATHING, MobEffects.DOLPHINS_GRACE);
			case FIRE_WARD -> arr(MobEffects.FIRE_RESISTANCE);
			case SLOW_FALL -> arr(MobEffects.SLOW_FALLING);
			default -> none;
		};
	}

	@SafeVarargs
	static Holder<MobEffect>[] arr(Holder<MobEffect>... h) {
		return h;
	}

	static void complete(ServerPlayer p, Spell s) {
		String why = blocker(p, s);
		if (why != null) {
			p.sendSystemMessage(Component.literal("[Spell] " + why));
			return;
		}
		if (!p.getAbilities().instabuild) for (Map.Entry<String, Integer> e : s.ingredients.entrySet()) take(p, OmniContent.byId(e.getKey()), e.getValue());
		ServerLevel level = (ServerLevel) p.level();
		int phase = LunarCalendar.phaseIndex(Instant.now());
		double moon = s.moonFactor(phase, Omniverse.config().moonAffectsSpells);
		// fictional coven bonus: friendly AI companions nearby join the ritual
		List<HumanRecord> coven = HumanService.nearbyFriends(p, 8);
		double coveBonus = 1 + 0.25 * Math.min(4, coven.size());
		int ticks = (int) Math.round(s.effectSeconds * 20 * moon * coveBonus);
		List<ServerPlayer> targets = s.target == Spell.Target.AREA ? level.getPlayers(q -> q.distanceToSqr(p) <= 64) : List.of(p);
		String result;
		switch (s.effect) {
			case CLEANSING -> {
				for (ServerPlayer t : targets) t.removeAllEffects();
				result = "cleansed all status effects";
			}
			case CLEAR_SKIES -> {
				HumanService.run(level.getServer(), "weather clear " + Math.max(60, ticks / 20));
				result = "the clouds part";
			}
			case SUMMON_RAIN -> {
				HumanService.run(level.getServer(), "weather rain " + Math.max(60, ticks / 20));
				result = "rain begins to fall (gardens are watered)";
			}
			case GARDEN_GROWTH -> result = GardenService.boost(p, 16, 0.25 * moon) + " garden plants grew";
			case PLANT_GROWTH -> {
				int n = GardenService.boost(p, 6, 0.15 * moon);
				BlockPos c = p.blockPosition();
				for (BlockPos q : BlockPos.betweenClosed(c.offset(-5, -2, -5), c.offset(5, 2, 5))) {
					BlockState st = level.getBlockState(q);
					if (st.hasProperty(BlockStateProperties.AGE_7) && GardenService.store().get(q.getX(), q.getY(), q.getZ()) == null && st.getValue(BlockStateProperties.AGE_7) < 7) {
						level.setBlock(q, st.setValue(BlockStateProperties.AGE_7, Math.min(7, st.getValue(BlockStateProperties.AGE_7) + 2)), 3);
						n++;
					}
				}
				result = n + " plants grew";
			}
			default -> {
				for (ServerPlayer t : targets) for (Holder<MobEffect> h : effects(s.effect)) t.addEffect(new MobEffectInstance(h, ticks, 0));
				result = s.effect.description + " for " + ticks / 20 + " s";
			}
		}
		level.sendParticles(s.particles.equals("flame") ? ParticleTypes.FLAME : s.particles.equals("heart") ? ParticleTypes.HEART : s.particles.equals("glow") ? ParticleTypes.GLOW
				: ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 60, 1, 1, 1, 0.6);
		level.playSound(null, p.blockPosition(), s.sound.equals("bell") ? SoundEvents.BELL_BLOCK : SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1);
		BookOfShadows b = book(p.getUUID());
		b.cooldownUntil.put(s.id, System.currentTimeMillis() + s.cooldownSeconds * 1000L);
		String line = java.time.LocalDateTime.now().withNano(0) + " cast " + s.name + " (" + LunarCalendar.PHASES[phase] + (moon != 1 ? ", moon x" + moon : "") + (coven.isEmpty() ? "" : ", with " + coven.size() + " companions") + "): " + result;
		b.log(line, b.history, 200);
		b.save();
		p.sendSystemMessage(Component.literal("§d[Spell] " + s.name + "§r - " + result + ". §7(fictional game magic)"));
		for (HumanRecord h : coven) HumanService.companionJoined(p, h, s.name);
	}

	public static String draw(String kind) {
		return switch (kind) {
			case "tarot" -> Divination.tarot(RNG);
			case "oracle" -> Divination.oracle(RNG);
			default -> Divination.pendulum(RNG);
		};
	}

	/** Book screen: save a spell designed in the Spell Creation Table. */
	public static List<String> saveSpell(ServerPlayer p, Spell s) {
		List<String> errs = s.validate();
		if (!errs.isEmpty()) return errs;
		BookOfShadows b = book(p.getUUID());
		Spell old = b.byId(s.id);
		if (old != null) b.spells.remove(old);
		b.addSpell(s);
		b.save();
		return List.of();
	}
}
