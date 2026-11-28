package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S from the pilot of a Palyanyk-2 plane: {@link #BOMB} (attack pressed) or {@link #EXIT} (exit key).
 * Throttle and steering need no packet: the server reads the pilot's vanilla movement input and look.
 */
public record PlaneActionPayload(int action) implements CustomPayload {
	public static final int BOMB = 0;
	public static final int EXIT = 1;

	public static final CustomPayload.Id<PlaneActionPayload> ID =
		new CustomPayload.Id<>(Identifier.of(DronesInMinecraft.MOD_ID, "plane_action"));

	public static final PacketCodec<RegistryByteBuf, PlaneActionPayload> CODEC = CustomPayload.codecOf(
		(value, buf) -> buf.writeByte(value.action),
		buf -> new PlaneActionPayload(buf.readByte())
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
