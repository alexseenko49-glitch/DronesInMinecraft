package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.PalyanykBombEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** The bomb points its nose along its velocity (rotation computed by the server). */
public class PalyanykBombRenderer extends EntityRenderer<PalyanykBombEntity, ShahedEntityRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/palyanyk_bomb.png");

	private final PalyanykBombModel model;

	public PalyanykBombRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new PalyanykBombModel(context.getPart(PalyanykBombModel.LAYER));
		this.shadowRadius = 0.2F;
	}

	@Override
	public ShahedEntityRenderState createRenderState() {
		return new ShahedEntityRenderState();
	}

	@Override
	public void updateRenderState(PalyanykBombEntity entity, ShahedEntityRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.yaw = entity.getLerpedYaw(tickProgress);
		state.pitch = entity.getLerpedPitch(tickProgress);
	}

	@Override
	public void render(ShahedEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		matrices.translate(0.0F, 0.2F, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.pitch));
		matrices.scale(-1.0F, -1.0F, 1.0F);
		queue.submitModel(this.model, state, matrices, this.model.getLayer(TEXTURE), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
