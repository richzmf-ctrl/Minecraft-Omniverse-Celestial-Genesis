package com.zmftech.omniverse.mc;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import com.zmftech.omniverse.core.geo.GeoAddress;
import com.zmftech.omniverse.core.geo.GeoProjection;
import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.plan.ChunkPlan;
import com.zmftech.omniverse.core.plan.ChunkPlanner;

/**
 * "zmf_omniverse:earth" chunk generator. Each chunk is generated on demand from real geographic
 * data for exactly that chunk; nothing else on the planet is touched. Chunks that the game unloads
 * are saved by vanilla Minecraft like any other chunk (player changes are never lost).
 */
public class EarthChunkGenerator extends ChunkGenerator {
	public static final MapCodec<EarthChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(EarthChunkGenerator::getBiomeSource),
			Codec.DOUBLE.fieldOf("origin_latitude").forGetter(g -> g.originLat),
			Codec.DOUBLE.fieldOf("origin_longitude").forGetter(g -> g.originLon),
			Codec.STRING.optionalFieldOf("origin_name", "").forGetter(g -> g.originName)
	).apply(instance, instance.stable(EarthChunkGenerator::new)));

	private static final ExecutorService WRITER = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors() / 2), r -> {
		Thread t = new Thread(r, "ZMF-Omniverse-ChunkWriter");
		t.setDaemon(true);
		return t;
	});

	private final double originLat, originLon;
	private final String originName;
	private final GeoProjection projection;

	public EarthChunkGenerator(BiomeSource biomeSource, double originLat, double originLon, String originName) {
		super(biomeSource);
		this.originLat = originLat;
		this.originLon = originLon;
		this.originName = originName;
		this.projection = new GeoProjection(originLat, originLon);
	}

	public GeoProjection projection() {
		return projection;
	}

	public String originName() {
		return originName;
	}

	public ChunkPlanner planner() {
		return Omniverse.planner(originLat, originLon);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		// v0.1: wildlife comes from the biome spawn tables through vanilla's periodic natural spawning.
	}

	@Override
	public int getGenDepth() {
		return VerticalScale.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return VerticalScale.SEA_LEVEL_Y;
	}

	@Override
	public int getMinY() {
		return VerticalScale.MIN_Y;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		ChunkPos pos = chunk.getPos();
		return planner().plan(pos.x(), pos.z()).thenApplyAsync(plan -> {
			write(chunk, plan);
			return chunk;
		}, WRITER);
	}

	static void write(ChunkAccess chunk, ChunkPlan plan) {
		BlockState[] pal = BlockPalette.states();
		Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		int minY = chunk.getMinY(), maxY = minY + chunk.getHeight() - 1;
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int[] runs = plan.runs[ChunkPlan.idx(lx, lz)];
				if (runs == null) continue;
				for (int i = 0; i < runs.length; i += 3) {
					BlockState st = pal[runs[i + 2]];
					int y0 = Math.max(minY, runs[i]), y1 = Math.min(maxY, runs[i + 1]);
					for (int y = y0; y <= y1; y++) set(chunk, lx, y, lz, st, ocean, surface);
				}
			}
		}
		int[] ex = plan.extras;
		for (int i = 0; i < ex.length; i += 4) {
			int y = ex[i + 1];
			if (y < minY || y > maxY) continue;
			set(chunk, ex[i], y, ex[i + 2], pal[ex[i + 3]], ocean, surface);
		}
	}

	private static void set(ChunkAccess chunk, int lx, int y, int lz, BlockState st, Heightmap ocean, Heightmap surface) {
		LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
		BlockState old = section.setBlockState(lx, y & 15, lz, st, false);
		if (st.isAir() && old.isAir()) return;
		ocean.update(lx, y, lz, st);
		surface.update(lx, y, lz, st);
	}

	/** Surface Y (top non-air block) for a world column, using cached data only (never downloads). */
	public int surfaceY(int x, int z) {
		ChunkPlan p = planner().recentPlan(x >> 4, z >> 4);
		if (p != null) {
			int t = p.top(x & 15, z & 15, false);
			if (t != Integer.MIN_VALUE) return t;
		}
		double[] g = projection.toGeo(x + 0.5, z + 0.5);
		if (!Double.isNaN(g[0])) {
			double e = Omniverse.elevation().ramSampler().sample(g[0], g[1]);
			if (!Double.isNaN(e)) return Math.max((int) Math.floor(VerticalScale.toY(e)), e <= 0 ? VerticalScale.SEA_LEVEL_Y : Integer.MIN_VALUE);
		}
		return VerticalScale.SEA_LEVEL_Y;
	}

	// Not annotated with @Override on purpose: tolerant to signature drift between 26.x releases.
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		return surfaceY(x, z) + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		int minY = level.getMinY();
		BlockState[] col = new BlockState[level.getHeight()];
		Arrays.fill(col, Blocks.AIR.defaultBlockState());
		int top = surfaceY(x, z);
		for (int y = minY; y <= Math.min(top, minY + col.length - 1); y++) col[y - minY] = Blocks.STONE.defaultBlockState();
		return new NoiseColumn(minY, col);
	}

	@Override
	public void addDebugScreenInfo(BiConsumer<String, String> addFact, RandomState randomState, BlockPos pos, SamplerContext samplerContext) {
		double[] g = projection.toGeo(pos.getX() + 0.5, pos.getZ() + 0.5);
		if (Double.isNaN(g[0])) {
			addFact.accept("ZMF Earth", "beyond the projected planet");
			return;
		}
		addFact.accept("ZMF Earth", String.format(Locale.ROOT, "%.6f, %.6f  elev %.1f m", g[0], g[1], VerticalScale.toElevation(pos.getY())));
		addFact.accept("ZMF Address", GeoAddress.of(g[0], g[1]).toString());
		ChunkPlan p = planner().recentPlan(pos.getX() >> 4, pos.getZ() >> 4);
		if (p != null && p.approximate) addFact.accept("ZMF Data", "APPROXIMATE chunk (no source data at generation time)");
	}
}
