package com.drones.dronesinminecraft.client.radar;

import com.drones.dronesinminecraft.radar.RadarContact;
import net.minecraft.client.render.entity.state.EntityRenderState;

import java.util.List;

public class RadarScreenRenderState extends EntityRenderState {
	/** Entity yaw in degrees; the screen faces this direction. */
	public float yaw;
	/** A fresh signal from a linked radar is available. */
	public boolean signal;
	public List<RadarContact> contacts = List.of();
}
