package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S from a player sitting in an air-defence turret.
 *
 * @param action {@link #FIRE} (sent every tick while attack is held; the server applies the cooldown) or {@link #EXIT}
 * @param yaw    the rider's current look yaw
 * @param pitch  the rider's current look pitch
 */
public record PvoActionPayload(int action, float yaw, float pitch) implements CustomPayload {
	public static final int FIRE = 0;
	public static final int EXIT = 1;

	public static final CustomPayload.Id<PvoActionPayload> ID =
		new CustomPayload.Id<>(Identifier.of(DronesInMinecraft.MOD_ID, "pvo_action"));

	public static final PacketCodec<RegistryByteBuf, PvoActionPayload> CODEC = CustomPayload.codecOf(
		(value, buf) -> {
			buf.writeByte(value.action);
			buf.writeFloat(value.yaw);
			buf.writeFloat(value.pitch);
		},
		buf -> new PvoActionPayload(buf.readByte(), buf.readFloat(), buf.readFloat())
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
