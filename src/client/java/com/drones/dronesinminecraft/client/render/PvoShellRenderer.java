package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.PvoShellEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;

/** Renders the shell full-bright, pointing along its velocity. */
public class PvoShellRenderer extends EntityRenderer<PvoShellEntity, PvoShellRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/pvo_shell.png");

	private final PvoShellModel model;

	public PvoShellRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new PvoShellModel(context.getPart(PvoShellModel.LAYER));
		this.shadowRadius = 0.0F;
	}

	@Override
	public PvoShellRenderState createRenderState() {
		return new PvoShellRenderState();
	}

	@Override
	protected int getBlockLight(PvoShellEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	protected int getSkyLight(PvoShellEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public void updateRenderState(PvoShellEntity entity, PvoShellRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.yaw = entity.getLerpedYaw(tickProgress);
		state.pitch = entity.getLerpedPitch(tickProgress);
	}

	@Override
	public void render(PvoShellRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		matrices.translate(0.0F, 0.125F, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.yaw));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.pitch));
		queue.submitModel(this.model, state, matrices, this.model.getLayer(TEXTURE), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
