package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.PvoEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class PvoEntityRenderer extends EntityRenderer<PvoEntity, PvoEntityRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/pvo.png");
	private static final float RADAR_SPEED = 0.12F;
	private static final float RADAR_SPEED_AUTO = 0.4F;

	private final PvoEntityModel model;

	public PvoEntityRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new PvoEntityModel(context.getPart(PvoEntityModel.LAYER));
		this.shadowRadius = 0.8F;
	}

	@Override
	public PvoEntityRenderState createRenderState() {
		return new PvoEntityRenderState();
	}

	@Override
	public void updateRenderState(PvoEntity entity, PvoEntityRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		Entity rider = entity.getFirstPassenger();
		if (rider != null) {
			// follow the rider's (locally predicted) look directly: no server round trip
			state.turretYaw = rider.getYaw(tickProgress);
			state.barrelPitch = MathHelper.clamp(rider.getPitch(tickProgress), PvoEntity.MIN_PITCH, PvoEntity.MAX_PITCH);
		} else {
			state.turretYaw = entity.getLerpedYaw(tickProgress);
			state.barrelPitch = entity.getLerpedPitch(tickProgress);
		}
		state.auto = entity.isAutoMode();
		boolean active = state.auto || rider != null;
		state.radarAngle = (state.age * (active ? RADAR_SPEED_AUTO : RADAR_SPEED)) % ((float) Math.PI * 2.0F);
	}

	@Override
	public void render(PvoEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		// The base never turns; the turret part carries the yaw (see PvoEntityModel#setAngles).
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
		matrices.scale(-1.0F, -1.0F, 1.0F);
		matrices.translate(0.0F, -1.501F, 0.0F);
		queue.submitModel(this.model, state, matrices, this.model.getLayer(TEXTURE), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
