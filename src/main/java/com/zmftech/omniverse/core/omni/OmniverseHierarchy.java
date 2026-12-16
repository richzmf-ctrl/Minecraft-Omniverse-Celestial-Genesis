package com.zmftech.omniverse.core.omni;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Future-proof spatial hierarchy (Section 23): OMNIVERSE > MULTIVERSE > UNIVERSE > GALAXY >
 * STAR SYSTEM > PLANET OR REALM > GEOGRAPHIC REGION > CHUNK > BUILDING > HOUSEHOLD > CHARACTER.
 *
 * v0.1.0 status: these are the extension interfaces + a registry. Exactly ONE body is implemented:
 * Earth 2026 in the prime reality. Space, realms and the Multiverse are NOT implemented yet; nothing
 * here pretends otherwise. Astronomical positions are kept as metadata in SI units (metres, seconds)
 * relative to a parent frame — never as Minecraft block coordinates.
 */
public final class OmniverseHierarchy {
	public enum Level { OMNIVERSE, MULTIVERSE, UNIVERSE, GALAXY, STAR_SYSTEM, PLANET_OR_REALM, GEOGRAPHIC_REGION, CHUNK, BUILDING, HOUSEHOLD, CHARACTER }

	/** Stable persistent identifier, e.g. "omniverse:prime/universe:local/galaxy:milky_way/system:sol/planet:earth". */
	public record NodeId(String path) {
		public NodeId child(Level level, String name) {
			return new NodeId(path + "/" + level.name().toLowerCase() + ":" + name);
		}
	}

	/** Position of a body relative to its parent frame, in metres (double precision, SI units). */
	public record FramePosition(NodeId parentFrame, double x, double y, double z, double epochSeconds) {
	}

	/** A world-like body the player can stand on: a planet, moon or fictional realm. */
	public interface Body {
		NodeId id();

		String displayName();

		/** True for scientifically measured bodies; false for fictional realms (whose scale is a labelled design assumption). */
		boolean measured();

		/** Approximate mean radius in metres, or NaN for non-spherical realms. */
		double radiusMeters();

		Optional<FramePosition> position();

		/** Minecraft world-preset id that generates this body, if implemented. */
		Optional<String> worldPreset();

		boolean implemented();
	}

	/** A time system (Earth calendar, orbital epochs, realm-specific calendars). */
	public interface TimeSystem {
		String id();

		double secondsPerDay();
	}

	/** A travel link between two bodies (future: orbital transfer, portal, multiverse jump). */
	public interface TravelLink {
		NodeId from();

		NodeId to();

		String kind();
	}

	public record SimpleBody(NodeId id, String displayName, boolean measured, double radiusMeters, Optional<FramePosition> position, Optional<String> worldPreset, boolean implemented) implements Body {
	}

	private static final Map<NodeId, Body> BODIES = new ConcurrentHashMap<>();
	public static final NodeId PRIME = new NodeId("omniverse:zmf").child(Level.MULTIVERSE, "prime").child(Level.UNIVERSE, "local");
	public static final NodeId SOL = PRIME.child(Level.GALAXY, "milky_way").child(Level.STAR_SYSTEM, "sol");
	public static final NodeId EARTH_2026 = SOL.child(Level.PLANET_OR_REALM, "earth_2026");

	static {
		register(new SimpleBody(EARTH_2026, "Earth (2026)", true, 6_371_008.8, Optional.of(new FramePosition(SOL, 1.496e11, 0, 0, 0)),
				Optional.of("zmf_omniverse:earth_williamson"), true));
		// Declared but NOT implemented in v0.1.0 (placeholders for the expansion manager, clearly flagged):
		register(new SimpleBody(SOL.child(Level.PLANET_OR_REALM, "moon"), "The Moon", true, 1_737_400, Optional.empty(), Optional.empty(), false));
		register(new SimpleBody(SOL.child(Level.PLANET_OR_REALM, "mars"), "Mars", true, 3_389_500, Optional.empty(), Optional.empty(), false));
	}

	private OmniverseHierarchy() {
	}

	public static void register(Body b) {
		if (BODIES.putIfAbsent(b.id(), b) != null) throw new IllegalStateException("duplicate body id " + b.id());
	}

	public static List<Body> bodies() {
		return List.copyOf(BODIES.values());
	}

	public static Optional<Body> get(NodeId id) {
		return Optional.ofNullable(BODIES.get(id));
	}
}
