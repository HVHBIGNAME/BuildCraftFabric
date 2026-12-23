package org.oldmods.buildcraft.client;

import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.oldmods.buildcraft.core.BuildCraft;
import org.oldmods.buildcraft.fluid.FluidBlockEntity;
import org.oldmods.buildcraft.fluid.FluidPipeBlockEntity;
import org.oldmods.buildcraft.fluid.PumpBlockEntity;
import org.oldmods.buildcraft.transport.PipeBlock;

public final class FluidContentsRenderer<T extends FluidBlockEntity> implements BlockEntityRenderer<T, FluidContentsRenderer.State> {
    private static final SpriteId TUBE = new SpriteId(Identifier.withDefaultNamespace("textures/atlas/blocks.png"), BuildCraft.id("block/pump_tube"));
    public FluidContentsRenderer(BlockEntityRendererProvider.Context context) { }

    private record Box(float x0, float y0, float z0, float x1, float y1, float z1) { }
    public static final class State extends BlockEntityRenderState {
        private final List<Box> boxes = new ArrayList<>();
        private TextureAtlasSprite sprite;
        private int color;
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }

    @Override
    public void extractRenderState(T entity, State state, float delta, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, delta, camera, overlay);
        state.boxes.clear();
        state.sprite = null;
        var client = Minecraft.getInstance();
        state.lightCoords = LightCoordsUtil.getLightCoords(entity.getLevel(), entity.getBlockPos().above());
        if (entity instanceof PumpBlockEntity pump) {
            state.sprite = client.getAtlasManager().get(TUBE);
            state.color = 0xFFFFFFFF;
            for (int y = 0; y < pump.tubeLength(); y++) state.boxes.add(new Box(.375F, -y - 1, .375F, .625F, -y, .625F));
            return;
        }
        if (entity.amount() == 0 || entity.fluid().isBlank()) return;
        var fluidState = entity.fluid().getFluid().defaultFluidState();
        var model = client.getModelManager().getFluidStateModelSet().get(fluidState);
        state.sprite = model.stillMaterial().sprite();
        state.color = FluidVariantRendering.getColor(entity.fluid(), client.level, entity.getBlockPos());
        state.lightCoords = LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, fluidState.createLegacyBlock().getLightEmission());
        float fraction = (float) entity.amount() / entity.capacity();
        if (entity instanceof FluidPipeBlockEntity) {
            float bottom = .28125F;
            float top = bottom + Math.max(.02F, .4375F * fraction);
            state.boxes.add(new Box(.28125F, bottom, .28125F, .71875F, top, .71875F));
            for (Direction side : Direction.values()) {
                if (!entity.getBlockState().getValue(PipeBlock.CONNECTIONS.get(side))) continue;
                state.boxes.add(switch (side) {
                    case DOWN -> new Box(.3125F, 0, .3125F, .6875F, bottom, .6875F);
                    case UP -> new Box(.3125F, top, .3125F, .6875F, 1, .6875F);
                    case NORTH -> new Box(.28125F, bottom, 0, .71875F, top, .28125F);
                    case SOUTH -> new Box(.28125F, bottom, .71875F, .71875F, top, 1);
                    case WEST -> new Box(0, bottom, .28125F, .28125F, top, .71875F);
                    case EAST -> new Box(.71875F, bottom, .28125F, 1, top, .71875F);
                });
            }
        } else {
            float height = .98F * fraction;
            float bottom = FluidVariantAttributes.isLighterThanAir(entity.fluid()) ? .99F - height : .01F;
            state.boxes.add(new Box(.135F, bottom, .135F, .865F, bottom + height, .865F));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector queue, CameraRenderState camera) {
        if (state.sprite == null || state.boxes.isEmpty()) return;
        queue.submitCustomGeometry(pose, RenderTypes.entityTranslucent(state.sprite.atlasLocation()), (matrix, vertices) -> {
            for (Box box : state.boxes) drawBox(matrix, vertices, state, box);
        });
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer out, State state, Box b) {
        face(pose, out, state, Direction.DOWN, b.x0, b.y0, b.z1, b.x0, b.y0, b.z0, b.x1, b.y0, b.z0, b.x1, b.y0, b.z1);
        face(pose, out, state, Direction.UP, b.x0, b.y1, b.z0, b.x0, b.y1, b.z1, b.x1, b.y1, b.z1, b.x1, b.y1, b.z0);
        face(pose, out, state, Direction.NORTH, b.x1, b.y1, b.z0, b.x1, b.y0, b.z0, b.x0, b.y0, b.z0, b.x0, b.y1, b.z0);
        face(pose, out, state, Direction.SOUTH, b.x0, b.y1, b.z1, b.x0, b.y0, b.z1, b.x1, b.y0, b.z1, b.x1, b.y1, b.z1);
        face(pose, out, state, Direction.WEST, b.x0, b.y1, b.z0, b.x0, b.y0, b.z0, b.x0, b.y0, b.z1, b.x0, b.y1, b.z1);
        face(pose, out, state, Direction.EAST, b.x1, b.y1, b.z1, b.x1, b.y0, b.z1, b.x1, b.y0, b.z0, b.x1, b.y1, b.z0);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer out, State state, Direction normal, float... xyz) {
        for (int vertex = 0; vertex < 4; vertex++) {
            float u = vertex < 2 ? state.sprite.getU0() : state.sprite.getU1();
            float v = vertex == 0 || vertex == 3 ? state.sprite.getV0() : state.sprite.getV1();
            out.addVertex(pose, xyz[vertex * 3], xyz[vertex * 3 + 1], xyz[vertex * 3 + 2]).setColor(state.color)
                    .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}
