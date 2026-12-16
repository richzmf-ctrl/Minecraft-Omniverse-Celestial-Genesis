package com.zmftech.omniverse.mc;

import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.NoiseBiomeResolver;

import com.zmftech.omniverse.core.geo.GeoProjection;

/**
 * Latitude-band climate zones (polar / boreal / temperate / subtropical / tropical). The biomes used
 * are the mod's own copies of vanilla biomes with NO vanilla features, carvers or structures, so
 * vanilla villages, random trees and caves never get stamped onto the real-world terrain.
 */
public class EarthBiomeSource extends BiomeSource {
	public static final MapCodec<EarthBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			Codec.DOUBLE.fieldOf("origin_latitude").forGetter(s -> s.lat0),
			Biome.CODEC.fieldOf("polar").forGetter(s -> s.polar),
			Biome.CODEC.fieldOf("boreal").forGetter(s -> s.boreal),
			Biome.CODEC.fieldOf("temperate").forGetter(s -> s.temperate),
			Biome.CODEC.fieldOf("subtropical").forGetter(s -> s.subtropical),
			Biome.CODEC.fieldOf("tropical").forGetter(s -> s.tropical)
	).apply(instance, instance.stable(EarthBiomeSource::new)));

	private final double lat0;
	private final Holder<Biome> polar, boreal, temperate, subtropical, tropical;

	public EarthBiomeSource(double lat0, Holder<Biome> polar, Holder<Biome> boreal, Holder<Biome> temperate, Holder<Biome> subtropical, Holder<Biome> tropical) {
		this.lat0 = lat0;
		this.polar = polar;
		this.boreal = boreal;
		this.temperate = temperate;
		this.subtropical = subtropical;
		this.tropical = tropical;
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return Stream.of(polar, boreal, temperate, subtropical, tropical);
	}

	@Override
	public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
		return (qx, qy, qz) -> getNoiseBiome(qx, qy, qz, sampler);
	}

	public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
		double lat = Math.abs(lat0 - Math.toDegrees((quartZ * 4.0 + 2) / GeoProjection.R));
		if (lat > 66.5) return polar;
		if (lat > 50) return boreal;
		if (lat > 35) return temperate;
		if (lat > 23.4) return subtropical;
		return tropical;
	}
}
