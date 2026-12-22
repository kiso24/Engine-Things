package io.aeroengines.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.aeroengines.EngineBlock;
import io.aeroengines.EngineBlockEntity;
import io.aeroengines.EngineType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the parts that move or depend on cylinder count. Models are authored facing north. */
public class EngineRenderer implements BlockEntityRenderer<EngineBlockEntity> {
    public EngineRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(EngineBlockEntity engine, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = engine.getBlockState().getValue(EngineBlock.FACING);
        EngineType type = engine.type();
        // Positive Create speed is a positive turn about the world axis
        float time = engine.getLevel().getGameTime() % 24000 + partial;
        float spin = (time * engine.getSpeed() * 0.3f) % 360;
        if (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE) spin = -spin;

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        switch (facing) {
            case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
            case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
            case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90));
            case UP -> pose.mulPose(Axis.XP.rotationDegrees(90));
            case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90));
            default -> {}
        }

        int n = engine.cylinders();
        if (type == EngineType.RADIAL) {
            for (int i = 0; i < n; i++)
                draw("radial_cyl", engine, pose, buffers, light, overlay, i * 360f / n, 0);
        } else if (type == EngineType.LARGE_RADIAL) {
            for (int i = 0; i < n; i++) {
                int row = i / 7;
                int inRow = Math.min(7, n - row * 7);
                draw("large_cyl", engine, pose, buffers, light, overlay,
                        (i % 7) * 360f / inRow + row * 360f / 28, (-5.4f + row * 3.6f) / 16);
            }
        } else if (type == EngineType.ROTARY) {
            draw("rotary_core", engine, pose, buffers, light, overlay, spin, 0);
            for (int i = 0; i < n; i++)
                draw("rotary_cyl", engine, pose, buffers, light, overlay, spin + i * 360f / n, 0);
        }
        if (engine.isFront())
            draw(type == EngineType.TURBOPROP ? "spinner" : "flange", engine, pose, buffers, light, overlay, spin, 0);
        pose.popPose();
    }

    private void draw(String part, EngineBlockEntity engine, PoseStack pose, MultiBufferSource buffers,
                      int light, int overlay, float degrees, float z) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(ClientSetup.part(part));
        VertexConsumer out = buffers.getBuffer(RenderType.solid());
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        pose.translate(-0.5, -0.5, z - 0.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), out, engine.getBlockState(), model,
                1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(EngineBlockEntity engine) {
        return new AABB(engine.getBlockPos()).inflate(1);
    }
}
