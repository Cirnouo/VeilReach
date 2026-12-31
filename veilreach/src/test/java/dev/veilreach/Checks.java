package dev.veilreach;

import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.client.*;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;

public final class Checks implements BlockGetter {
    private final Map<BlockPos, BlockState> map = new HashMap<>();
    public int getHeight(){ return 384; }
    public int getMinY(){ return -64; }
    public BlockEntity getBlockEntity(BlockPos p) { return null; }
    public BlockState getBlockState(BlockPos p) { return map.getOrDefault(p, Blocks.AIR.defaultBlockState()); }
    public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
    private static int count;

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        count++;
    }

    private static void transformed(Class<?> target, String suffix) {
        check(Arrays.stream(target.getDeclaredMethods()).anyMatch(m -> m.getName().contains("veilreach$"+suffix)),
            "No injected handler on "+target.getName()+" for "+suffix);
    }

    public static void run() throws Exception {

        transformed(Minecraft.class, "press");
        transformed(Minecraft.class, "keys");
        transformed(Minecraft.class, "use");
        transformed(Options.class, "register");
        transformed(LevelExtractor.class, "outlines");
        transformed(net.minecraft.client.renderer.LevelRenderer.class, "submitModels");
        check(ModelLayer.Carrier.class.isAssignableFrom(net.minecraft.client.renderer.state.level.LevelRenderState.class), "per-frame model storage");
        var source = new net.minecraft.client.renderer.SubmitNodeStorage();
        var destination = new net.minecraft.client.renderer.SubmitNodeStorage();
        var piece = new net.minecraft.client.renderer.feature.BlockModelFeatureRenderer.Submit(
            new com.mojang.blaze3d.vertex.PoseStack().last().copy(), null, List.of(), new int[0], 0, 0, -1, null);
        source.order(0).solid.submit(piece);
        source.order(3).translucentModels.submit(piece);
        ModelLayer.route(source,destination,255);
        check(destination.order(-1).solid.isEmpty(),"no submissions to the base world");
        var routed = new ArrayList<>();
        destination.order(-1).alwaysOnTopGizmos.sortInto((node, flag) -> routed.add(node));
        check(routed.size()==2 && routed.getFirst()==piece,"model and translucent parts in overlay");
        check(source.order(0).solid.isEmpty(),"isolated model queue drained");
        check(VeilReach.TOGGLE.getName().equals("key.veilreach.toggle"), "toggle not registered");
        check(KeyMapping.get("key.veilreach.toggle") == VeilReach.TOGGLE, "key lookup");
        var world = new Checks();
        world.blocks();
        world.geometry();
        world.copperChestEdge();
        world.focus();
        world.style();
        world.settings(); ConfigChecks.run(); LegacyChecks.run(); new ClientChecks().run();
        System.out.println("VEILREACH PASS "+count+" checks");
    }

    private void blocks() {
        for (Block block : List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.BARREL,
            Blocks.FURNACE, Blocks.SMOKER, Blocks.BLAST_FURNACE, Blocks.SHULKER_BOX, Blocks.HOPPER, Blocks.CRAFTER,
            Blocks.CRAFTING_TABLE, Blocks.LECTERN, Blocks.ENCHANTING_TABLE, Blocks.ANVIL, Blocks.SMITHING_TABLE,
            Blocks.BREWING_STAND, Blocks.BELL, Blocks.NOTE_BLOCK, Blocks.BED.white(), Blocks.STRAW_BED, Blocks.OAK_DOOR,
            Blocks.OAK_FENCE_GATE, Blocks.OAK_TRAPDOOR, Blocks.LEVER, Blocks.STONE_BUTTON, Blocks.REPEATER,
            Blocks.COMPARATOR, Blocks.OAK_SIGN, Blocks.OAK_SHELF, Blocks.CAULDRON, Blocks.CHISELED_BOOKSHELF,
            Blocks.BEACON, Blocks.CAKE, Blocks.DECORATED_POT, Blocks.JUKEBOX, Blocks.DROPPER, Blocks.DISPENSER)) {
            check(Targets.interactive(block.defaultBlockState()), "missed "+block);
        }
        for (Block block : List.of(Blocks.STONE,Blocks.STONE_BRICKS,Blocks.GLASS,Blocks.AIR,Blocks.WATER,Blocks.IRON_DOOR,
            Blocks.IRON_TRAPDOOR, Blocks.DIRT, Blocks.OAK_PLANKS, Blocks.BRICKS, Blocks.COBBLESTONE, Blocks.STONE_SLAB)) {
            check(!Targets.interactive(block.defaultBlockState()), "unexpected handler "+block);
        }
        long n = BuiltInRegistries.BLOCK.stream().filter(b -> Targets.interactive(b.defaultBlockState())).count();
        System.out.println("Recognized "+n+" of "+BuiltInRegistries.BLOCK.size()+" block IDs.");
    }

    private static final CollisionContext CTX = CollisionContext.empty();
    private static final Vec3 EYE = new Vec3(0.5, 0.5, 0.5);
    private static BlockPos x(int x) { return new BlockPos(x,0,0); }
    private void put(int x, Block b) { map.put(x(x), b.defaultBlockState()); }
    private Targets.Hit ray(double y, double reach) {
        Vec3 eye = new Vec3(0.5,y,0.5);
        return sight(eye).trace(eye.add(reach,0,0), null);
    }
    private Targets.Sight sight(Vec3 eye) {
        return new Targets.Sight(this, CTX, eye, List.of());
    }
    private boolean highlighted(int x) {
        BlockPos p = x(x);
        return sight(EYE).hidden(p, getBlockState(p).getShape(this,p,CTX), 4.5);
    }
    private void geometry() {
        check(ray(0.5,4.5).result()==null, "empty air");
        put(3,Blocks.CHEST);
        check(!highlighted(3) && !ray(0.5,4.5).occluded(), "visible chest");
        put(1,Blocks.STONE);
        check(highlighted(3) && ray(0.5,4.5).hiddenAt(x(3)), "solid wall");
        put(2,Blocks.GLASS);
        check(highlighted(3) && ray(0.5,4.5).hiddenAt(x(3)), "multiple walls");
        put(2,Blocks.BARREL);
        check(highlighted(2) && !highlighted(3) && ray(0.5,4.5).hiddenAt(x(2)), "first container after wall");
        put(1,Blocks.BARREL);
        check(!highlighted(1) && !highlighted(2) && !highlighted(3) && !ray(0.5,4.5).occluded(), "direct priority");
        put(2,Blocks.STONE);
        check(!highlighted(3) && ray(0.5,4.5).result() instanceof BlockHitResult hit && hit.getBlockPos().equals(x(1)), "visible barrel before wall");
        put(1,Blocks.STONE_SLAB);
        put(2,Blocks.AIR);
        check(!ray(0.75,4.5).occluded(), "air above slab");
        check(ray(0.25,4.5).hiddenAt(x(3)), "hit lower slab");
        put(1,Blocks.STONE);
        put(3,Blocks.AIR);
        put(5,Blocks.CHEST);
        check(!highlighted(5) && ray(0.5,4.5).result()==null, "survival distance");
        check(ray(0.5,5).hiddenAt(x(5)), "creative distance");
        put(3,Blocks.CRAFTING_TABLE);
        check(highlighted(3) && ray(0.5,4.5).hiddenAt(x(3)), "non-container workstation");
        put(3,Blocks.LEVER);
        VoxelShape shape = getBlockState(x(3)).getShape(this,x(3),CTX);
        Vec3 center = shape.bounds().getCenter().add(3,0,0);
        check(highlighted(3) && sight(EYE).trace(center, null).hiddenAt(x(3)), "lever model");
        check(ray(0.999,4.5).result()==null, "empty corner of lever shape");
        map.clear();
        map.put(new BlockPos(-1,0,0),Blocks.STONE.defaultBlockState());
        map.put(new BlockPos(-2,0,0),Blocks.FURNACE.defaultBlockState());
        check(sight(EYE).trace(EYE.add(-4.5,0,0), null).hiddenAt(x(-2)), "negative coordinates");
    }

    private void copperChestEdge() {
        map.clear();
        Block copper = Blocks.COPPER_CHEST.weathering().unaffected();
        BlockPos near = x(2), far = x(3);
        BlockPos wallAtEdge = new BlockPos(1,0,-1);
        put(1,Blocks.STONE);
        map.put(wallAtEdge,Blocks.STONE.defaultBlockState());
        put(2,copper);
        put(3,copper);
        var sight = sight(new Vec3(0.5,0.5,-0.10));
        var shape = getBlockState(far).getShape(this,far,CTX);
        var center = shape.bounds().getCenter().add(3,0,0);
        check(sight.trace(center,null).hiddenAt(near), "front chest stops the center probe");
        check(sight.trace(new Vec3(3.075,0.5,0.065),null).hiddenAt(far), "rear copper chest edge remains targetable");
        check(sight.hidden(far,shape,5), "rear copper chest stays visible through the wall off-axis");
        put(2,Blocks.BARREL);
        check(!sight.hidden(far,shape,5), "fully screened rear chest stays hidden");
        put(2,copper);
        map.remove(x(1));
        map.remove(wallAtEdge);
        check(!sight.hidden(far,shape,5), "clear edge with only another allowlisted chest has no overlay");
    }

    private void focus() {
        var timer = new Focus();
        for (int i=0;i<=5000;i+=500) check(timer.frame(1,2,i,5000)==i/5000f,"long dwell "+i);
        check(timer.frame(2,3,5001,0)==1 && timer.consume(2,3,5001),"zero dwell when drawn");
        var f = new Focus();
        BlockPos p = x(2);
        check(f.frame(p,Blocks.CHEST,0,350)==0,"no instant arm");
        check(f.frame(p,Blocks.CHEST,349,350)<1,"before dwell");
        check(!f.consume(p,Blocks.CHEST,351),"input must not arm an unseen color");
        check(f.frame(p,Blocks.CHEST,400,350)==0,"restarted");
        check(f.frame(p,Blocks.CHEST,750,350)==1,"ready color");
        check(f.consume(p,Blocks.CHEST,751),"first click");
        check(!f.consume(p,Blocks.CHEST,752),"repeat must not fire");
        f.frame(p,Blocks.CHEST,800,350);
        f.frame(p,Blocks.CHEST,1200,350);
        check(!f.consume(x(3),Blocks.CHEST,1210),"moved aim");
        f.frame(p,Blocks.CHEST,1300,350);
        check(f.frame(p,Blocks.BARREL,1650,350)==0,"replacement block");
        check(f.frame(x(3),Blocks.BARREL,2000,350)==0,"changed position");
        check(f.frame(x(3),Blocks.BARREL,3000,350)==0,"stalled frames");
        f.clear();
        check(f.frame(x(3),Blocks.BARREL,3400,350)==0,"after clear");
    }

    private void style() {
        var s = Settings.DEFAULT;
        check(Cue.trackColor(0xff282828)==0xffe8e8e8, "custom dark aim color stays visible on the track");
        check(Outline.textureAlpha(s,2,4)==143 && Outline.style(s,2,4,0).color()>>>24==140,"independent midpoints");
        var copy=s.edit();
        copy.nearOutlineTransparency=copy.farOutlineTransparency=100;
        copy.nearModelTransparency=0;
        copy.farModelTransparency=100;
        var custom=new Settings(copy);
        check(Outline.textureAlpha(custom,0,3)==255 && Outline.textureAlpha(custom,3,3)==0,"extremes");
        check(Outline.style(custom,1,3,0.9f).color()>>>24==0 && Outline.style(custom,1,3,1).color()>>>24==255,"lock stays visible");
        var far = Outline.style(s,4.4,4.5,0);
        var near = Outline.style(s,0.8,4.5,0);
        var ready = Outline.style(s,0.8,4.5,1);
        check(Outline.textureAlpha(s,4.5,4.5)==41 && Outline.textureAlpha(s,0,4.5)==245,"texture endpoints");
        check(Outline.textureAlpha(s,1.5,3)==Outline.textureAlpha(s,2.25,4.5),"same relative fade for entity and block");
        for (int i=1;i<=32;i++) {
            check(Outline.textureAlpha(s,i/8.0,4.0)<=Outline.textureAlpha(s,(i-1)/8.0,4.0),"monotonic alpha");
        }
        check(Fade.color(0x80ababab,128)==0x40ababab && Fade.color(-1,40)==0x28ffffff,"preserve RGB and material opacity");
        check(far.width()<near.width() && near.width()<ready.width(), "thicker when close");
        check((far.color()>>>24)<(near.color()>>>24), "darker when close");
        check((ready.color()&0xffffff)==s.ready() && (near.color()&0xffffff)!=s.ready(), "gold only after dwell");
        var collector = new SimpleGizmoCollector();
        try (var ignored = Gizmos.withCollector(collector)) { ready.draw(x(2), Shapes.block()); }
        var drawn = collector.drainGizmos();
        check(drawn.size()==12,"cube edges");
        for (var entry:drawn) {
            check(entry.isAlwaysOnTop() && entry.gizmo() instanceof LineGizmo line
                  && line.color()==ready.color() && line.width()==ready.width(),"through-wall gizmo");
        }
    }

    private void settings() throws Exception {
        Path path = Path.of("config","test.properties");
        check(Settings.DEFAULT.toggle().save(path),"write off");
        check(!Settings.load(path).enabled(),"read off");
        check(Settings.load(path).toggle().save(path) && Settings.load(path).enabled(),"save on");
        Files.writeString(path, "enabled=false\ndwellMs=250\nreadyColor=#67ab12\nnearColor=INVALID\n");
        Settings s = Settings.load(path);
        check(!s.enabled() && s.dwellMs()==250 && s.ready()==0x67ab12 && s.near()==Settings.DEFAULT.near(),"custom values");
        check(s.showTextures(),"old preferences enable models by default");
        Files.writeString(path,"showTextures=false\n");
        check(!Settings.load(path).toggle().showTextures(),"outlines-only choice survives toggle");
    }
}
