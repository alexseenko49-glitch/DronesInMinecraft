package com.drones.dronesinminecraft.client.radar;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.radar.RadarBlockEntity;
import com.drones.dronesinminecraft.radar.RadarContact;
import com.drones.dronesinminecraft.radar.RadarScreenEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/**
 * Renders the stand + frame (model) and the live radar picture over the screen area.
 *
 * <p>The scope is drawn with flat full-bright quads (debug-quads layer: position + colour, no lighting) in "screen
 * pixels" of the front face: x to the right, y up, origin at the frame centre. The picture is NORTH-UP (not
 * relative to the screen's facing): contact (dx east, dz south) is drawn at (dx, -dz) * scale, 100 blocks = the
 * scope radius.
 */
public class RadarScreenRenderer extends EntityRenderer<RadarScreenEntity, RadarScreenRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/radar_screen.png");

	/** Scope radius in pixels (inner screen 36 x 28 px: the disc fits the height). */
	private static final float R = 13.5F;
	private static final float INNER_HALF_W = 18.0F;
	private static final float INNER_HALF_H = 14.0F;
	/** Distance of the first picture layer in front of the frame face (z = -2 px) and between layers, in px. */
	private static final float Z0 = 0.45F;
	private static final float Z_STEP = 0.15F;
	private static final float SWEEP_SPEED = 0.12F;

	private final RadarScreenModel model;

	public RadarScreenRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new RadarScreenModel(context.getPart(RadarScreenModel.LAYER));
		this.shadowRadius = 0.0F;
	}

	@Override
	public RadarScreenRenderState createRenderState() {
		return new RadarScreenRenderState();
	}

	@Override
	public void updateRenderState(RadarScreenEntity entity, RadarScreenRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.yaw = entity.getLerpedYaw(tickProgress);
		RadarContactStore.Snapshot snapshot = RadarContactStore.get(entity.getId());
		long now = MinecraftClient.getInstance().world != null ? MinecraftClient.getInstance().world.getTime() : 0L;
		if (snapshot != null && snapshot.linked() && now - snapshot.receivedTime() <= RadarContactStore.STALE_TICKS) {
			state.signal = true;
			state.contacts = snapshot.contacts();
		} else {
			state.signal = false;
			state.contacts = java.util.List.of();
		}
	}

	@Override
	public void render(RadarScreenRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.scale(-1.0F, -1.0F, 1.0F);
		matrices.translate(0.0F, -1.501F, 0.0F);
		queue.submitModel(this.model, state, matrices, this.model.getLayer(TEXTURE), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		queue.submitCustom(matrices, RenderLayers.debugQuads(), (entry, vertices) -> drawScope(entry, vertices, state));
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}

	// ------------------------------------------------------------------ scope drawing

	private static void drawScope(MatrixStack.Entry entry, VertexConsumer vc, RadarScreenRenderState state) {
		Quads q = new Quads(entry, vc);
		float time = state.age;

		// 0: dark background over the whole inner screen
		q.layer = 0;
		q.rect(-INNER_HALF_W, -INNER_HALF_H, INNER_HALF_W, INNER_HALF_H, state.signal ? 0xFF040A06 : 0xFF050505);

		if (!state.signal) {
			drawNoSignal(q, time);
			return;
		}

		// 1: scope disc
		q.layer = 1;
		q.disc(0.0F, 0.0F, R, 0xFF0A2A14, 48);

		// 2: range rings (1/3, 2/3, 1) and faint cross hair
		q.layer = 2;
		for (int ring = 1; ring <= 3; ring++) {
			q.ring(R * ring / 3.0F, 0.18F, ring == 3 ? 0xFF2FA04A : 0xFF1B6A30, 48);
		}
		q.line(-R, 0.0F, R, 0.0F, 0.12F, 0xFF16552A);
		q.line(0.0F, -R, 0.0F, R, 0.12F, 0xFF16552A);

		// 3: sweep trail (fading wedge behind the line), 4: sweep line
		float sweep = (time * SWEEP_SPEED) % ((float) Math.PI * 2.0F);
		q.layer = 3;
		int steps = 10;
		float trail = 1.1F;
		for (int i = 0; i < steps; i++) {
			float a0 = sweep - trail * (i + 1) / steps;
			float a1 = sweep - trail * i / steps;
			int alpha = (int) (110.0F * (1.0F - (float) i / steps));
			q.wedge(R, a0, a1, (alpha << 24) | 0x2CFF60);
		}
		q.layer = 4;
		q.line(0.0F, 0.0F, (float) Math.sin(sweep) * R, (float) Math.cos(sweep) * R, 0.28F, 0xFF7CFF98);

		// 5: contact glow, 6: contact blips
		float scale = R / (float) RadarBlockEntity.RANGE;
		for (RadarContact contact : state.contacts) {
			float x = contact.dx() * scale;
			float y = -contact.dz() * scale;
			float len = (float) Math.sqrt(x * x + y * y);
			if (len > R - 0.8F) {
				float k = (R - 0.8F) / len;
				x *= k;
				y *= k;
			}
			int color = RadarContact.color(contact.type());
			q.layer = 5;
			q.rect(x - 1.5F, y - 1.5F, x + 1.5F, y + 1.5F, (0x60 << 24) | (color & 0xFFFFFF));
			q.layer = 6;
			q.rect(x - 0.9F, y - 0.9F, x + 0.9F, y + 0.9F, color);
		}

		// 7: north marker ("N" glyph + tick) and centre dot
		q.layer = 7;
		drawN(q, 0.0F, R - 3.6F);
		q.line(0.0F, R - 1.4F, 0.0F, R, 0.2F, 0xFFB8FFC8);
		q.rect(-0.6F, -0.6F, 0.6F, 0.6F, 0xFFD8FFE0);
	}

	/** Dark screen, scan lines, a red cross and a blinking red dot. */
	private static void drawNoSignal(Quads q, float time) {
		q.layer = 1;
		for (float y = -INNER_HALF_H + 1.0F; y < INNER_HALF_H; y += 2.0F) {
			q.rect(-INNER_HALF_W, y, INNER_HALF_W, y + 0.5F, 0xFF0B0F0C);
		}
		q.layer = 2;
		q.line(-4.0F, -4.0F, 4.0F, 4.0F, 0.35F, 0xFF4A1010);
		q.line(-4.0F, 4.0F, 4.0F, -4.0F, 0.35F, 0xFF4A1010);
		if ((int) (time / 10.0F) % 2 == 0) {
			q.layer = 3;
			q.disc(0.0F, 0.0F, 1.6F, 0xFFFF2020, 12);
		}
	}

	/** Small "N" glyph, about 3 x 4 px, centred at (cx, cy). */
	private static void drawN(Quads q, float cx, float cy) {
		int color = 0xFFB8FFC8;
		q.rect(cx - 1.5F, cy - 2.0F, cx - 1.0F, cy + 2.0F, color);
		q.rect(cx + 1.0F, cy - 2.0F, cx + 1.5F, cy + 2.0F, color);
		q.line(cx - 1.25F, cy + 2.0F, cx + 1.25F, cy - 2.0F, 0.2F, color);
	}

	/**
	 * Flat quad helper working in screen pixels. Each {@code layer} is pushed a little further in front of the
	 * frame face so that overlapping quads never z-fight.
	 */
	private static final class Quads {
		private final MatrixStack.Entry entry;
		private final VertexConsumer vc;
		int layer;

		Quads(MatrixStack.Entry entry, VertexConsumer vc) {
			this.entry = entry;
			this.vc = vc;
		}

		private void v(float sx, float sy, int color) {
			// screen (right, up) -> model (x, -y); the front face is at z = -2 px, "in front" is -z
			float z = -(2.0F + Z0 + this.layer * Z_STEP);
			this.vc.vertex(this.entry, sx / 16.0F, -sy / 16.0F, z / 16.0F).color(color);
		}

		void quad(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int color) {
			this.v(x1, y1, color);
			this.v(x2, y2, color);
			this.v(x3, y3, color);
			this.v(x4, y4, color);
		}

		void rect(float x1, float y1, float x2, float y2, int color) {
			this.quad(x1, y1, x2, y1, x2, y2, x1, y2, color);
		}

		/** Thick line from (x1, y1) to (x2, y2). */
		void line(float x1, float y1, float x2, float y2, float halfWidth, int color) {
			float dx = x2 - x1;
			float dy = y2 - y1;
			float len = (float) Math.sqrt(dx * dx + dy * dy);
			if (len < 1.0E-4F) {
				return;
			}
			float nx = -dy / len * halfWidth;
			float ny = dx / len * halfWidth;
			this.quad(x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, color);
		}

		/** Filled circle as a fan of degenerate quads (triangles). */
		void disc(float cx, float cy, float radius, int color, int segments) {
			for (int i = 0; i < segments; i++) {
				float a0 = (float) (Math.PI * 2.0 * i / segments);
				float a1 = (float) (Math.PI * 2.0 * (i + 1) / segments);
				this.triangle(cx, cy, cx + (float) Math.sin(a0) * radius, cy + (float) Math.cos(a0) * radius,
					cx + (float) Math.sin(a1) * radius, cy + (float) Math.cos(a1) * radius, color);
			}
		}

		/** Pie slice from the centre between two angles (radians, clockwise from up). */
		void wedge(float radius, float a0, float a1, int color) {
			this.triangle(0.0F, 0.0F, (float) Math.sin(a0) * radius, (float) Math.cos(a0) * radius,
				(float) Math.sin(a1) * radius, (float) Math.cos(a1) * radius, color);
		}

		void triangle(float x1, float y1, float x2, float y2, float x3, float y3, int color) {
			this.quad(x1, y1, x2, y2, x3, y3, x3, y3, color);
		}

		void ring(float radius, float halfWidth, int color, int segments) {
			float inner = radius - halfWidth;
			float outer = radius + halfWidth;
			for (int i = 0; i < segments; i++) {
				float a0 = (float) (Math.PI * 2.0 * i / segments);
				float a1 = (float) (Math.PI * 2.0 * (i + 1) / segments);
				float s0 = (float) Math.sin(a0);
				float c0 = (float) Math.cos(a0);
				float s1 = (float) Math.sin(a1);
				float c1 = (float) Math.cos(a1);
				this.quad(s0 * inner, c0 * inner, s0 * outer, c0 * outer, s1 * outer, c1 * outer, s1 * inner, c1 * inner, color);
			}
		}
	}
}
