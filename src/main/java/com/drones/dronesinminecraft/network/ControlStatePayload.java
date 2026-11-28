package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C: tells the client to start ({@code active = true}) or stop controlling the drone with the given network entity id.
 */
public record ControlStatePayload(int entityId, boolean active) implements CustomPayload {
	public static final CustomPayload.Id<ControlStatePayload> ID =
		new CustomPayload.Id<>(Identifier.of(DronesInMinecraft.MOD_ID, "control_state"));

	public static final PacketCodec<RegistryByteBuf, ControlStatePayload> CODEC = CustomPayload.codecOf(
		(value, buf) -> {
			buf.writeVarInt(value.entityId);
			buf.writeBoolean(value.active);
		},
		buf -> new ControlStatePayload(buf.readVarInt(), buf.readBoolean())
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
