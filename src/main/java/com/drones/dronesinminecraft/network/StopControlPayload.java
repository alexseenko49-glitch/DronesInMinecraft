package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** C2S: the player pressed the "exit drone camera" key. */
public record StopControlPayload() implements CustomPayload {
	public static final StopControlPayload INSTANCE = new StopControlPayload();
	public static final CustomPayload.Id<StopControlPayload> ID =
		new CustomPayload.Id<>(Identifier.of(DronesInMinecraft.MOD_ID, "stop_control"));
	public static final PacketCodec<RegistryByteBuf, StopControlPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
