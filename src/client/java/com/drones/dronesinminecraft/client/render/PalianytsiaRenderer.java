package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.PalianytsiaEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public class PalianytsiaRenderer extends EntityRenderer<PalianytsiaEntity, ShahedEntityRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/palianytsia.png");

	private final PalianytsiaModel model;
	/** A second copy of the nozzle, rendered full-bright while the engine runs. */
	private final ModelPart nozzle;

	public PalianytsiaRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new PalianytsiaModel(context.getPart(PalianytsiaModel.LAYER));
		this.nozzle = context.getPart(PalianytsiaModel.LAYER).getChild("nozzle");
		this.shadowRadius = 0.5F;
	}

	@Override
	public ShahedEntityRenderState createRenderState() {
		return new ShahedEntityRenderState();
	}

	@Override
	public void updateRenderState(PalianytsiaEntity entity, ShahedEntityRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.yaw = entity.getLerpedYaw(tickProgress);
		state.pitch = entity.getLerpedPitch(tickProgress);
		state.flying = entity.isControlled() || entity.isFlying() || !entity.isOnGround();
	}

	@Override
	public void render(ShahedEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.translate(0.0F, 0.25F, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.pitch));
		matrices.scale(-1.0F, -1.0F, 1.0F);
		matrices.translate(0.0F, -1.5F, 0.0F);
		var layer = this.model.getLayer(TEXTURE);
		queue.submitModel(this.model, state, matrices, layer, state.light, OverlayTexture.DEFAULT_UV, state.outlineColor, null);
		queue.submitModelPart(this.nozzle, matrices, layer,
			state.flying ? LightmapTextureManager.MAX_LIGHT_COORDINATE : state.light, OverlayTexture.DEFAULT_UV, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
