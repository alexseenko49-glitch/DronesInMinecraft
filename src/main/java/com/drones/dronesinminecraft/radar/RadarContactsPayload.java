package com.drones.dronesinminecraft.radar;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** S2C: the contacts a radar screen (network entity id) should display; {@code linked = false} means no signal. */
public record RadarContactsPayload(int screenId, boolean linked, List<RadarContact> contacts) implements CustomPayload {
	public static final CustomPayload.Id<RadarContactsPayload> ID =
		new CustomPayload.Id<>(Identifier.of(DronesInMinecraft.MOD_ID, "radar_contacts"));

	public static final PacketCodec<RegistryByteBuf, RadarContactsPayload> CODEC = CustomPayload.codecOf(
		(value, buf) -> {
			buf.writeVarInt(value.screenId);
			buf.writeBoolean(value.linked);
			buf.writeVarInt(value.contacts.size());
			for (RadarContact contact : value.contacts) {
				buf.writeFloat(contact.dx());
				buf.writeFloat(contact.dy());
				buf.writeFloat(contact.dz());
				buf.writeByte(contact.type());
			}
		},
		buf -> {
			int id = buf.readVarInt();
			boolean linked = buf.readBoolean();
			int count = Math.min(buf.readVarInt(), 1024);
			List<RadarContact> list = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				list.add(new RadarContact(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte()));
			}
			return new RadarContactsPayload(id, linked, list);
		}
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
