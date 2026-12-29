package dev.veilreach;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.slf4j.LoggerFactory;

/** One overlay per vanilla render frame. No level or block entity is retained by the render thread. */
public final class ModelLayer implements VeilReach.TextureSink {
    public interface Carrier { ModelLayer veilreach$models(); }
    public static ModelLayer of(LevelRenderState state) { return ((Carrier)state).veilreach$models(); }
    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final BlockDisplayContext DISPLAY = BlockDisplayContext.create();
    private static final Direction[] FACES = Direction.values();
    private static final Set<Object> warned = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final int LIGHT = LightCoordsUtil.FULL_BRIGHT;

    record Entry(BlockPos pos, Block block, Vec3 offset, BlockModelRenderState terrain, BlockEntityRenderState detail, int alpha) {}
    record Actor(EntityRenderState state, int alpha) {}
    private final List<Entry> entries = new ArrayList<>();
    private final List<Actor> actors = new ArrayList<>();

    public boolean hasModels() { return !entries.isEmpty() || !actors.isEmpty(); }
    public void clear() { entries.clear(); actors.clear(); }

    private static boolean hasFaces(List<BlockStateModelPart> parts) {
        for (var part : parts) {
            if (!part.getQuads(null).isEmpty()) return true;
            for (Direction face : FACES) if (!part.getQuads(face).isEmpty()) return true;
        }
        return false;
    }

    private static boolean hasLocalDetail(Block b) {
        // Only geometry belonging to this block. Exclude things like whole beacon
        // beams and structure bounding boxes which can extend outside its outline.
        return b instanceof AbstractChestBlock<?> || b instanceof ShulkerBoxBlock || b instanceof BellBlock
            || b instanceof DecoratedPotBlock || b instanceof CopperGolemStatueBlock || b instanceof EnchantingTableBlock
            || b instanceof SignBlock || b instanceof LecternBlock || b instanceof ShelfBlock || b instanceof CampfireBlock;
    }

    public void extract(Minecraft mc, BlockPos pos, BlockState state, float partialTick, int alpha) {
        Block block = state.getBlock();
        try {
            var manager = mc.getModelManager();
            var terrain = new BlockModelRenderState();
            BlockStateModel model = manager.getBlockStateModelSet().get(state);
            long seed = state.getSeed(pos);
            var parts = terrain.setupModel(IDENTITY, model.hasMaterialFlag(1));
            model.collectParts(terrain.scratchRandomSource(seed), parts);
            boolean mesh = hasFaces(parts);
            if (mesh) {
                for (var tint : mc.getBlockColors().getTintSources(state))
                    terrain.tintLayers().add(tint.colorInWorld(state, mc.level, pos));
            }

            BlockEntityRenderState detail = null;
            // Fast Chest can supply a complete static chest model instead of a lid renderer.
            if (hasLocalDetail(block) && state.hasBlockEntity() && !(mesh && block instanceof AbstractChestBlock<?>)) {
                var entity = mc.level.getBlockEntity(pos);
                if (entity != null && !entity.isRemoved() && entity.getBlockState().getBlock() == block) {
                    detail = mc.getBlockEntityRenderDispatcher().tryExtractRenderState(entity, partialTick, null, false);
                    if (detail != null) detail.lightCoords = LIGHT;
                }
            }
            if (!mesh && detail == null) {
                // The display form includes special models even if a culling mod
                // omitted the live block entity behind a solid wall.
                terrain.clear();
                manager.getBlockModelSet().get(state).update(terrain, state, DISPLAY, seed);
                mesh = !terrain.isEmpty();
            }
            if (mesh || detail != null)
                entries.add(new Entry(pos.immutable(), block, state.getOffset(pos), mesh ? terrain : null, detail, alpha));
        } catch (RuntimeException problem) {
            warn(block, problem);
        }
    }

    public void extractEntity(Minecraft mc, Entity entity, float partialTick, int alpha) {
        try {
            EntityRenderState state = mc.getEntityRenderDispatcher().extractEntity(entity, partialTick);
            if (state == null) return;
            // Falling blocks normally bypass both regular block and entity tint paths.
            if (state instanceof FallingBlockRenderState falling) {
                var moving = falling.movingBlockRenderState;
                BlockState block = moving.blockState;
                var terrain = new BlockModelRenderState();
                var model = mc.getModelManager().getBlockStateModelSet().get(block);
                var parts = terrain.setupModel(IDENTITY, model.hasMaterialFlag(1));
                model.collectParts(terrain.scratchRandomSource(block.getSeed(moving.randomSeedPos)), parts);
                for (var tint : mc.getBlockColors().getTintSources(block))
                    terrain.tintLayers().add(tint.colorInWorld(block, mc.level, moving.blockPos));
                Vec3 origin = new Vec3(state.x - 0.5, state.y, state.z - 0.5);
                BlockPos cell = BlockPos.containing(origin);
                entries.add(new Entry(cell, block.getBlock(), origin.subtract(Vec3.atLowerCornerOf(cell)), terrain, null, alpha));
                return;
            }
            state.lightCoords = LIGHT;
            state.nameTag = null;
            state.scoreText = null;
            state.outlineColor = EntityRenderState.NO_OUTLINE;
            state.displayFireAnimation = false;
            state.shadowRadius = 0;
            state.shadowPieces.clear();
            actors.add(new Actor(state, alpha));
        } catch (RuntimeException problem) {
            warn(entity.getType(), problem);
        }
    }

    private static void warn(Object block, RuntimeException problem) {
        if (block != null && warned.add(block))
            LoggerFactory.getLogger("VeilReach").warn("Model unavailable for {}. Keeping the outline.", block, problem);
    }

    // Keep the ordinary world and its depth buffer untouched. Order -1 draws the
    // previews before the existing order-0 outlines within the on-top pass.
    static void route(SubmitNodeStorage isolated, SubmitNodeStorage target, int alpha) {
        SimpleFeatureRenderPhase layer = target.order(-1).alwaysOnTopGizmos;
        isolated.drainPhases(phase -> phase.sortInto((node, ordered) -> Fade.submit(layer, node, alpha)));
    }

    public void submit(SubmitNodeStorage target, CameraRenderState camera, BlockEntityRenderDispatcher renderer,
                       EntityRenderDispatcher entities) {
        if (entries.isEmpty() && actors.isEmpty()) return;
        try {
            if (!camera.initialized) return;
            var isolated = new SubmitNodeStorage();
            Vec3 view = camera.pos;
            PoseStack poses = new PoseStack();
            for (Entry entry : entries) {
                try {
                    BlockPos pos = entry.pos();
                    poses.pushPose();
                    poses.translate(pos.getX() - view.x, pos.getY() - view.y, pos.getZ() - view.z);
                    if (entry.terrain() != null) {
                        poses.pushPose();
                        poses.translate(entry.offset().x, entry.offset().y, entry.offset().z);
                        entry.terrain().submit(poses, isolated, LIGHT, OverlayTexture.NO_OVERLAY, 0);
                        poses.popPose();
                    }
                    if (entry.detail() != null) renderer.submit(entry.detail(), poses, isolated, camera);
                    poses.popPose();
                    route(isolated, target, entry.alpha());
                } catch (RuntimeException problem) {
                    warn(entry.block(), problem);
                    poses = new PoseStack();
                    isolated = new SubmitNodeStorage();
                }
            }
            for (Actor actor : actors) {
                EntityRenderState state = actor.state();
                try {
                    entities.submit(state, camera, state.x - view.x, state.y - view.y, state.z - view.z, poses, isolated);
                    route(isolated, target, actor.alpha());
                } catch (RuntimeException problem) {
                    warn(state.entityType, problem);
                    poses = new PoseStack();
                    isolated = new SubmitNodeStorage();
                }
            }
        } finally {
            clear();
        }
    }
}
