package dev.veilreach;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.cow.CowVariant;
import net.minecraft.world.entity.animal.pig.PigVariant;
import net.minecraft.world.entity.animal.chicken.ChickenVariant;
import net.minecraft.world.entity.variant.ModelAndTexture;
import net.minecraft.world.entity.variant.SpawnPrioritySelectors;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.LightCoordsUtil;

/** Detached presentation entities only. Never add them to the world or tick their AI. */
final class Samples {
    private final Map<EntityType<?>,Optional<Entity>> cache=new IdentityHashMap<>();
    private Object level,models;
    private final Set<EntityType<?>> failed=new HashSet<>();

    EntityRenderState state(EntityType<?> type) {
        var mc=Minecraft.getInstance();
        var current=mc.getModelManager().getBlockModelSet();
        if (mc.level!=level || models!=current) {
            cache.clear();
            failed.clear();
            level=mc.level;
            models=current;
        }
        if (failed.contains(type)) return null;
        if (type==EntityTypes.LIGHTNING_BOLT || type==EntityTypes.MARKER || type==EntityTypes.INTERACTION || type==EntityTypes.AREA_EFFECT_CLOUD
                || type==EntityTypes.BLOCK_DISPLAY || type==EntityTypes.TEXT_DISPLAY || type==EntityTypes.ITEM_DISPLAY)
            return null;
        try {
            EntityRenderState state;
            if (type==EntityTypes.PLAYER || type==EntityTypes.MANNEQUIN) {
                var avatar=new AvatarRenderState();
                if (type==EntityTypes.PLAYER && mc.player!=null) avatar.skin=mc.player.getSkin();
                state=avatar;
            } else if (mc.level!=null) {
                Entity entity=cache.computeIfAbsent(type,t->{
                    Entity sample=t.create(mc.level,new EntitySpawnRequest(EntitySpawnReason.LOAD,true));
                    // Native equipment and cart rendering read an ID before any world insertion.
                    if (sample!=null) sample.setId(-1000-net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getId(t));
                    return Optional.ofNullable(sample);
                }).orElse(null);
                if (entity==null) return null;
                var renderer=mc.getEntityRenderDispatcher().getRenderer(entity);
                if (renderer==null) return null;
                state=renderer.createRenderState(entity,1.0f);
            } else {
                state=menu(type);
            }
            if (state==null) return null;
            if (state instanceof PaintingRenderState painting && painting.variant==null) {
                painting.variant=new net.minecraft.world.entity.decoration.painting.PaintingVariant(1,1,
                    Identifier.withDefaultNamespace("kebab"),Optional.empty(),Optional.empty());
                painting.direction=net.minecraft.core.Direction.SOUTH;
                painting.lightCoordsPerBlock=new int[]{LightCoordsUtil.FULL_BRIGHT};
            }
            if (state instanceof ItemEntityRenderState item && item.item.isEmpty()) {
                if (mc.level==null) return null; // Item components are bound only after joining.
                mc.getItemModelResolver().updateForTopItem(item.item,net.minecraft.world.item.Items.DIAMOND.getDefaultInstance(),
                    net.minecraft.world.item.ItemDisplayContext.GROUND,mc.level,null,0);
                item.count=1;
            }
            if (state instanceof ThrownItemRenderState item && item.item.isEmpty()) return null;
            state.entityType=type;
            state.boundingBoxHeight=type.getHeight();
            state.boundingBoxWidth=type.getWidth();
            state.nameTag=null;
            state.scoreText=null;
            state.outlineColor=EntityRenderState.NO_OUTLINE;
            state.displayFireAnimation=false;
            state.shadowPieces.clear();
            state.shadowRadius=0;
            state.lightCoords=LightCoordsUtil.FULL_BRIGHT;
            if (state instanceof LivingEntityRenderState living) {
                living.bodyRot=180;
                living.xRot=0;
                living.yRot=0;
            }
            return state;
        } catch (RuntimeException problem) {
            failed.add(type);
            Miniatures.warn(type,problem);
            return null;
        }
    }
    private static Identifier texture(String animal,String suffix) {
        return Identifier.withDefaultNamespace("entity/"+animal+"/"+animal+"_temperate"+suffix);
    }
    private static EntityRenderState menu(EntityType<?> type) {
        var probe=new EntityRenderState();
        probe.entityType=type;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(probe);
        if (renderer==null) return null;
        var s=renderer.createRenderState();
        if (s instanceof CowRenderState cow) cow.variant=new CowVariant(
            new ModelAndTexture<>(CowVariant.ModelType.NORMAL,texture("cow","")),
            new ClientAsset.ResourceTexture(texture("cow","_baby")),SpawnPrioritySelectors.EMPTY);
        if (s instanceof PigRenderState pig) pig.variant=new PigVariant(
            new ModelAndTexture<>(PigVariant.ModelType.NORMAL,texture("pig","")),
            new ClientAsset.ResourceTexture(texture("pig","_baby")),SpawnPrioritySelectors.EMPTY);
        if (s instanceof ChickenRenderState chicken) chicken.variant=new ChickenVariant(
            new ModelAndTexture<>(ChickenVariant.ModelType.NORMAL,texture("chicken","")),
            new ClientAsset.ResourceTexture(texture("chicken","_baby")),SpawnPrioritySelectors.EMPTY);
        if (s instanceof SheepRenderState sheep) sheep.woolColor=DyeColor.WHITE;
        if (s instanceof MinecartRenderState cart && type==EntityTypes.CHEST_MINECART) {
            cart.displayBlockModel=Miniatures.block(Blocks.CHEST);
            cart.displayOffset=8;
        }
        return s;
    }
}
