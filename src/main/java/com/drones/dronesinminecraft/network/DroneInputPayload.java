package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S, sent every client tick while the player controls a drone.
 *
 * @param forward  -1..1 (W = +1, S = -1)
 * @param strafe   -1..1 (A = +1, D = -1, same convention as vanilla movement input)
 * @param up       jump key held
 * @param down     sneak key held
 * @param boost    sprint key held
 * @param detonate attack key pressed this tick
 * @param yaw      drone yaw (mouse look happens on the client)
 * @param pitch    drone camera pitch
 */
public record DroneInputPayload(
	float forward, float strafe, boolean up, boolean down, boolean boost, boolean detonate, float yaw, float pitch
) implements CustomPayload {
	public static final CustomPayload.Id<DroneInputPayload> ID =
		new CustomPayload.Id<>(Identifier.of(DronesInMinecraft.MOD_ID, "drone_input"));

	private static final int FLAG_UP = 1, FLAG_DOWN = 2, FLAG_BOOST = 4, FLAG_DETONATE = 8;

	public static final PacketCodec<RegistryByteBuf, DroneInputPayload> CODEC = CustomPayload.codecOf(
		(value, buf) -> {
			buf.writeFloat(value.forward);
			buf.writeFloat(value.strafe);
			int flags = (value.up ? FLAG_UP : 0) | (value.down ? FLAG_DOWN : 0)
				| (value.boost ? FLAG_BOOST : 0) | (value.detonate ? FLAG_DETONATE : 0);
			buf.writeByte(flags);
			buf.writeFloat(value.yaw);
			buf.writeFloat(value.pitch);
		},
		buf -> {
			float forward = buf.readFloat();
			float strafe = buf.readFloat();
			int flags = buf.readByte();
			float yaw = buf.readFloat();
			float pitch = buf.readFloat();
			return new DroneInputPayload(forward, strafe, (flags & FLAG_UP) != 0, (flags & FLAG_DOWN) != 0,
				(flags & FLAG_BOOST) != 0, (flags & FLAG_DETONATE) != 0, yaw, pitch);
		}
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
