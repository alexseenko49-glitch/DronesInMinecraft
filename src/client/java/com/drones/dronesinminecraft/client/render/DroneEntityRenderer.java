package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.DroneEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public class DroneEntityRenderer extends EntityRenderer<DroneEntity, DroneEntityRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/drone.png");

	/** Propeller speed in radians per tick. */
	private static final float PROPELLER_SPEED_CONTROLLED = 1.5F;
	private static final float PROPELLER_SPEED_AIRBORNE = 0.8F;

	private final DroneEntityModel model;

	public DroneEntityRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new DroneEntityModel(context.getPart(DroneEntityModel.LAYER));
		this.shadowRadius = 0.25F;
	}

	@Override
	public DroneEntityRenderState createRenderState() {
		return new DroneEntityRenderState();
	}

	@Override
	public void updateRenderState(DroneEntity entity, DroneEntityRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.yaw = entity.getLerpedYaw(tickProgress);
		state.pitch = entity.getLerpedPitch(tickProgress);
		state.controlled = entity.isControlled();
		state.onGround = entity.isOnGround();
		float speed = state.controlled ? PROPELLER_SPEED_CONTROLLED : (state.onGround ? 0.0F : PROPELLER_SPEED_AIRBORNE);
		state.propellerAngle = (state.age * speed) % ((float) Math.PI * 2.0F);
	}

	@Override
	public void render(DroneEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		// Same transform chain as LivingEntityRenderer: face the entity yaw, flip the model space, put y = 24px on the ground.
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.scale(-1.0F, -1.0F, 1.0F);
		matrices.translate(0.0F, -1.501F, 0.0F);
		queue.submitModel(this.model, state, matrices, this.model.getLayer(TEXTURE), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
