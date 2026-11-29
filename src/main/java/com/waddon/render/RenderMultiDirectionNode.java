package com.waddon.render;

import com.waddon.WAddon;
import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import com.waddon.blocks.BlockMultiDirectionNode;
import org.mtr.mapping.holder.ClientPlayerEntity;
import org.mtr.mapping.holder.Direction;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mapping.holder.MinecraftClient;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.mapper.BlockEntityRenderer;
import org.mtr.mapping.mapper.GraphicsHolder;
import org.mtr.mod.client.IDrawing;
import org.mtr.mod.render.MoreRenderLayers;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the model of a universal direction node (the same models as in FangSu MTR Addon, MIT license, 596wjr):
 * an arrow plate that points in the direction of the node, is moved by its offset and is tilted by its pitch and roll.
 * A node that is not connected to a rail is drawn (and spins while its direction is not set),
 * a connected node is only drawn while the player holds a rail tool, so that the rail is not hidden by the plate.
 */
public class RenderMultiDirectionNode extends BlockEntityRenderer<BlockEntityMultiDirectionNode> {

	private static ObjModel defaultModel;
	private static ObjModel connectedModel;
	private static boolean loaded;

	public RenderMultiDirectionNode(Argument dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(BlockEntityMultiDirectionNode entity, float tickDelta, GraphicsHolder graphicsHolder, int light, int overlay) {
		final World world = entity.getWorld2();
		if (world == null) {
			return;
		}
		entity.tickPendingRefresh();
		ensureModelsLoaded();

		final ObjModel model;
		final double rotation;
		if (entity.isConnected()) {
			if (!isHoldingRailTool()) {
				return;
			}
			model = connectedModel;
			rotation = -Math.toRadians(entity.getDirectionDegrees()) + Math.PI / 2;
		} else {
			model = defaultModel;
			rotation = entity.isDirectionBonded() ? -Math.toRadians(entity.getDirectionDegrees()) + Math.PI / 2 : (System.currentTimeMillis() % 2000) / 2000.0 * (Math.PI * 2);
		}
		if (model == null) {
			return;
		}

		graphicsHolder.push();
		graphicsHolder.translate(0.5 + entity.getOffsetX(), entity.getOffsetY(), 0.5 + entity.getOffsetZ());
		graphicsHolder.rotateYDegrees((float) Math.toDegrees(rotation));
		if (entity.hasTilt()) {
			graphicsHolder.rotateZDegrees((float) -entity.getRollDegrees());
			graphicsHolder.rotateXDegrees((float) -entity.getPitchDegrees());
		}
		model.draw(graphicsHolder, light);
		graphicsHolder.pop();
	}

	@Override
	public boolean rendersOutsideBoundingBox2(BlockEntityMultiDirectionNode entity) {
		return true;
	}

	private static boolean isHoldingRailTool() {
		final ClientPlayerEntity player = MinecraftClient.getInstance().getPlayerMapped();
		if (player == null) {
			return false;
		}
		return isRailTool(player.data.getMainHandStack()) || isRailTool(player.data.getOffHandStack());
	}

	private static boolean isRailTool(net.minecraft.item.ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		final net.minecraft.item.Item item = stack.getItem();
		if (item instanceof org.mtr.mod.item.ItemNodeModifierBase || item instanceof org.mtr.mod.item.ItemBrush) {
			return true;
		}
		if (item instanceof net.minecraft.item.BlockItem) {
			final net.minecraft.block.Block block = ((net.minecraft.item.BlockItem) item).getBlock();
			return block instanceof org.mtr.mod.block.BlockNode || block instanceof BlockMultiDirectionNode;
		}
		return false;
	}

	private static void ensureModelsLoaded() {
		if (!loaded) {
			loaded = true;
			defaultModel = ObjModel.load("node");
			connectedModel = ObjModel.load("node_connected");
		}
	}

	/**
	 * A very small reader of the OBJ files of the node: vertices, texture coordinates, faces and the textures from the material file.
	 */
	private static final class ObjModel {

		private final Map<Identifier, List<float[]>> facesByTexture = new LinkedHashMap<>();

		private static ObjModel load(String name) {
			try {
				final Map<String, String> materialTextures = new HashMap<>();
				try (final BufferedReader reader = open("/assets/" + WAddon.MOD_ID + "/models/obj/" + name + ".mtl")) {
					String material = null;
					String line;
					while ((line = reader.readLine()) != null) {
						line = line.trim();
						if (line.startsWith("newmtl ")) {
							material = line.substring(7).trim();
						} else if (line.startsWith("map_Kd ") && material != null) {
							materialTextures.put(material, line.substring(7).trim());
						}
					}
				}

				final ObjModel model = new ObjModel();
				final List<float[]> vertices = new ArrayList<>();
				final List<float[]> uvs = new ArrayList<>();
				Identifier texture = null;
				try (final BufferedReader reader = open("/assets/" + WAddon.MOD_ID + "/models/obj/" + name + ".obj")) {
					String line;
					while ((line = reader.readLine()) != null) {
						final String[] parts = line.trim().split("\\s+");
						if (parts.length == 0) {
							continue;
						}
						switch (parts[0]) {
							case "v":
								vertices.add(new float[]{Float.parseFloat(parts[1]), Float.parseFloat(parts[2]), Float.parseFloat(parts[3])});
								break;
							case "vt":
								uvs.add(new float[]{Float.parseFloat(parts[1]), Float.parseFloat(parts[2])});
								break;
							case "usemtl":
								final String file = materialTextures.get(parts[1]);
								texture = file == null ? null : new Identifier(WAddon.MOD_ID, "textures/block/node_" + file);
								break;
							case "f":
								if (texture != null && parts.length >= 4) {
									// A face is a quad of 12 position numbers and 4 texture coordinates (a triangle repeats its last point)
									final float[] face = new float[20];
									for (int i = 0; i < 4; i++) {
										final String[] indices = parts[1 + Math.min(i, parts.length - 2)].split("/");
										final float[] vertex = vertices.get(Integer.parseInt(indices[0]) - 1);
										final float[] uv = indices.length > 1 && !indices[1].isEmpty() ? uvs.get(Integer.parseInt(indices[1]) - 1) : new float[]{0, 0};
										face[i * 3] = vertex[0];
										face[i * 3 + 1] = vertex[1];
										face[i * 3 + 2] = vertex[2];
										face[12 + i * 2] = uv[0];
										face[12 + i * 2 + 1] = 1 - uv[1];
									}
									model.facesByTexture.computeIfAbsent(texture, key -> new ArrayList<>()).add(face);
								}
								break;
							default:
								break;
						}
					}
				}
				return model;
			} catch (Exception e) {
				WAddon.LOGGER.warn("[Node] could not load the model {}", name, e);
				return null;
			}
		}

		private static BufferedReader open(String path) {
			final InputStream inputStream = RenderMultiDirectionNode.class.getResourceAsStream(path);
			if (inputStream == null) {
				throw new IllegalStateException("Missing " + path);
			}
			return new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
		}

		private void draw(GraphicsHolder graphicsHolder, int light) {
			facesByTexture.forEach((texture, faces) -> {
				graphicsHolder.createVertexConsumer(MoreRenderLayers.getExterior(texture));
				for (final float[] f : faces) {
					// The points of a face are in the order top left, top right, bottom right, bottom left. The texture box is taken from the first and the third point
					IDrawing.drawTexture(graphicsHolder, f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[10], f[11], f[12], f[13], f[16], f[17], Direction.UP, -1, light);
				}
			});
		}
	}
}
