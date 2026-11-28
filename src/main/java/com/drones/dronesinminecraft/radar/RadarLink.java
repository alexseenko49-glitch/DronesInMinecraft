package com.drones.dronesinminecraft.radar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** A radar position (block + dimension id) stored on a linker tablet. */
public record RadarLink(BlockPos pos, Identifier dimension) {
	public static final Codec<RadarLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		BlockPos.CODEC.fieldOf("pos").forGetter(RadarLink::pos),
		Identifier.CODEC.fieldOf("dimension").forGetter(RadarLink::dimension)
	).apply(instance, RadarLink::new));

	public static final PacketCodec<RegistryByteBuf, RadarLink> PACKET_CODEC = PacketCodec.tuple(
		BlockPos.PACKET_CODEC, RadarLink::pos,
		Identifier.PACKET_CODEC, RadarLink::dimension,
		RadarLink::new
	);
}
