package dev.veilreach;

import static dev.veilreach.Checks.check;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.objenesis.ObjenesisStd;

// Fixtures only: exercise Minecraft.handleKeybinds, its transformed startUseItem,
// and our real render path without a GPU, a private game account or a server.
final class ClientChecks {
    static final ObjenesisStd factory = new ObjenesisStd();
    static class Client extends Minecraft {
        Client() { super(null); }
        boolean inactive, paused;
        @Override public boolean isWindowActive() { return !inactive; }
        @Override public boolean isPaused() { return paused; }
        @Override public Entity getCameraEntity() { return player; }
        @Override public DeltaTracker getDeltaTracker() { return DeltaTracker.ONE; }
    }
    static class Mouse extends MouseHandler {
        Mouse() { super(null); }
        @Override public boolean isMouseGrabbed() { return true; }
    }
    static class Interface extends Gui {
        Interface() { super(null,null,null); }
        @Override public void handleKeybinds() {}
    }
    static class User extends LocalPlayer {
        User() { super(null,null,null,null,null,null,false,null,null); }
        float pitch;
        @Override public float getViewXRot(float t) { return pitch; }
        boolean offAxis;
        @Override public float getViewYRot(float t) { return offAxis ? -110 : -90; }
        @Override public boolean isAlive() { return true; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isUsingItem() { return false; }
        @Override public boolean isHandsBusy() { return false; }
        @Override public boolean isDescending() { return false; }
        boolean restricted;
        @Override public ItemStack getMainHandItem() { return ItemStack.EMPTY; }
        @Override public boolean blockActionRestricted(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.level.GameType type) {return restricted;}
        @Override public ItemStack getItemInHand(InteractionHand h) { return ItemStack.EMPTY; }
        Component lastNotice;
        int notices;
        @Override public void sendOverlayMessage(Component c) { lastNotice = c; notices++; }
        @Override public double blockInteractionRange() { return range; }
        @Override public double entityInteractionRange() { return er; }
        @Override public boolean isWithinEntityInteractionRange(Entity e, double extra) {
            return e.getInterpolatedBoundingBox(1).distanceToSqr(getEyePosition()) < (er+extra)*(er+extra);
        }
        @Override public boolean isCreative() {return false;}
        @Override public net.minecraft.world.item.component.AttackRange getAttackRangeWith(ItemStack item) {
            return new net.minecraft.world.item.component.AttackRange(min, max, min, max, 0,1);
        }
        @Override public boolean cannotAttackWithItem(ItemStack held, int value) { return false; }
        @Override public boolean swing(InteractionHand h, net.minecraft.world.item.component.SwingAnimation a, boolean b) { return true; }
        float min, max;
        double er;
        double range;
    }
    static class Actor extends net.minecraft.world.entity.vehicle.minecart.Minecart {
        Actor() { super(null,null); }
        AABB box;
        UUID uid;
        @Override public boolean isAlive() { return true; }
        @Override public boolean isAttackable() { return true; }
        boolean pickable;
        net.minecraft.world.entity.EntityType<?> type = net.minecraft.world.entity.EntityTypes.MINECART;
        @Override public net.minecraft.world.entity.EntityType<?> getType() { return type; }
        @Override public boolean isPickable() {return pickable;}
        @Override public float getPickRadius() {return 0;}
        @Override public BlockPos blockPosition() {return BlockPos.containing(box.getCenter());}
        @Override public UUID getUUID() {return uid;}
        @Override public AABB getInterpolatedBoundingBox(float part) {return box;}
        @Override public boolean isPassengerOfSameVehicle(Entity other) {return false;}
    }
    static Actor actor(double x) {
        Actor a=factory.newInstance(Actor.class);
        a.type=net.minecraft.world.entity.EntityTypes.MINECART;
        a.setId(2000+actors.size());
        a.uid=UUID.randomUUID();
        a.pickable=true;
        a.box=new AABB(x,0,0,x+0.5,1,1);
        actors.add(a);
        return a;
    }
    static class Wire extends ClientPacketListener {
        Wire() { super(null,null,null); }
        int punches;
        @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { punches++; }
    }
    static class Mode extends MultiPlayerGameMode {
        Mode() { super(null,null); }
        @Override public boolean isSpectator() {return false;}
        @Override public void attack(net.minecraft.world.entity.player.Player p, Entity e) { attacks.add(e); }
        boolean destroying, instant, reject;
        int stops;
        List<BlockPos> breaks;
        @Override public boolean startDestroyBlock(BlockPos pos, net.minecraft.core.Direction face) {
            breaks.add(pos);
            if (reject) return false;
            if (instant) { blocks.put(pos,Blocks.WATER.defaultBlockState()); return true; }
            try { set(this, MultiPlayerGameMode.class, "destroyBlockPos", pos); }
            catch (Exception ex) { throw new AssertionError(ex); }
            destroying=true;
            return true;
        }
        @Override public boolean continueDestroyBlock(BlockPos pos, net.minecraft.core.Direction face) {
            breaks.add(pos);
            return true;
        }
        @Override public void stopDestroyBlock() { if (destroying) stops++; destroying=false; }
        @Override public boolean isDestroying() { return destroying; }
        @Override public InteractionResult interact(net.minecraft.world.entity.player.Player p, Entity e, EntityHitResult hit, InteractionHand h) {
            entityClicks.add(e);
            return InteractionResult.CONSUME;
        }
        @Override public InteractionResult useItemOn(LocalPlayer p, InteractionHand h, BlockHitResult hit) {
            clicks.add(hit.getBlockPos());
            return InteractionResult.CONSUME;
        }
    }
    static class World extends ClientLevel {
        World() { super(null,null,null,null,0,0,null,false,0,0); }
        @Override public BlockState getBlockState(BlockPos p) { return blocks.getOrDefault(p,Blocks.AIR.defaultBlockState()); }
        @Override public net.minecraft.world.level.material.FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        @Override public int getMinY() { return -64; }
        @Override public int getHeight() { return 384; }
        @Override public FeatureFlagSet enabledFeatures() { return FeatureFlags.VANILLA_SET; }
        @Override public WorldBorder getWorldBorder() { return border; }
        @Override public List<Entity> getEntities(Entity e, AABB bb, java.util.function.Predicate<? super Entity> filter) {
            return actors.stream().filter(filter).toList();
        }
    }
    static final Map<BlockPos,BlockState> blocks = new HashMap<>();
    static final List<BlockPos> clicks = new ArrayList<>();
    static final List<Entity> attacks = new ArrayList<>();
    static final List<Entity> actors = new ArrayList<>(), entityClicks = new ArrayList<>();
    static final WorldBorder border = new WorldBorder();
    static final BlockPos wall = new BlockPos(1,0,0);
    static final BlockPos front = new BlockPos(2,0,0);
    static final BlockPos back = new BlockPos(3,0,0);
    final Client mc = factory.newInstance(Client.class);
    final User user = factory.newInstance(User.class);
    final Options options = factory.newInstance(Options.class);
    final Method keys;
    final Vec3 eye = new Vec3(0.5,0.5,0.5);

    static void set(Object obj, Class<?> owner, String field, Object value) throws Exception {
        var f = owner.getDeclaredField(field);
        f.setAccessible(true);
        f.set(obj,value);
    }
    ClientChecks() throws Exception {
        mc.level = factory.newInstance(World.class);
        mc.gameMode = factory.newInstance(Mode.class);
        ((Mode)mc.gameMode).breaks=new ArrayList<>();
        mc.player = user;
        set(mc,Minecraft.class,"mouseHandler",factory.newInstance(Mouse.class));
        user.range = 4.5;
        user.er = 3;
        user.max = 3;
        user.xo = user.yo = user.zo = 0.5;
        set(user,Entity.class,"position",eye);
        set(user,Entity.class,"level",mc.level);
        set(mc,Minecraft.class,"gui",factory.newInstance(Interface.class));
        set(mc,Minecraft.class,"options",options);
        for (Field f: Options.class.getFields()) {
            if (f.getType()==KeyMapping.class && !Modifier.isStatic(f.getModifiers()))
                set(options,Options.class,f.getName(),new KeyMapping("test."+f.getName(),-1,KeyMapping.Category.MISC));
        }
        set(options, Options.class, "keyUse", new KeyMapping("test.press",42,KeyMapping.Category.MISC));
        set(options, Options.class, "keyAttack", new KeyMapping("test.attack",43,KeyMapping.Category.MISC));
        set(options, Options.class, "keyHotbarSlots", Collections.nCopies(9,new KeyMapping("test.slot",44,KeyMapping.Category.MISC)).toArray(KeyMapping[]::new));
        set(options, Options.class, "debugKeys", new KeyMapping[0]);
        set(options, Options.class, "keyMappings", new KeyMapping[]{options.keyUse});
        set(options, Options.class, "optionsFile", new java.io.File("blank-options.txt"));
        options.resourcePacks = new ArrayList<>(); options.incompatibleResourcePacks = new ArrayList<>();
        options.load();
        options.resourcePacks = new ArrayList<>(); options.incompatibleResourcePacks = new ArrayList<>();
        options.load();
        check(Arrays.stream(options.keyMappings).filter(k->k==VeilReach.TOGGLE).count()==1,"register exactly once");
        keys = Minecraft.class.getDeclaredMethod("handleKeybinds");
        keys.setAccessible(true);
    }

    Actor vanillaEntity;
    void pick() {
        if (vanillaEntity != null) {
            mc.hitResult = new EntityHitResult(vanillaEntity, vanillaEntity.box.getCenter());
            mc.crosshairPickEntity = vanillaEntity;
            return;
        }
        mc.crosshairPickEntity = null;
        mc.hitResult = mc.level.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(user.getViewVector(1).scale(user.range)),
            net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, CollisionContext.empty()));
    }
    final Map<BlockPos,BlockState> preview = new HashMap<>();
    List<LineGizmo> frame() {
        user.tickCount++;
        pick();
        var collector = new SimpleGizmoCollector();
        preview.clear();
        try (var ignored = Gizmos.withCollector(collector)) { VeilReach.render(mc, (client,pos,state,partial,alpha) -> {
            check(alpha>=40 && alpha<=245,"bounded texture alpha");
            preview.put(pos,state);
        }); }
        return collector.drainGizmos().stream().map(i->(LineGizmo)i.gizmo()).toList();
    }
    void click(boolean held) throws Exception {
        pick();
        KeyMapping.click(options.keyUse.getDefaultKey());
        options.keyUse.setDown(held);
        keys.invoke(mc);
    }
    void arm() throws Exception {
        var initial = frame();
        check(!initial.isEmpty() && initial.stream().noneMatch(l->l.color()==0xffffbc18),"outline before gold");
        Thread.sleep(365);
        var after = frame();
        check(after.size()==12 && after.stream().allMatch(l->l.color()==0xffffbc18),"gold on only the nearest cube");
    }
    void toggle() throws Exception {
        KeyMapping.click(VeilReach.TOGGLE.getDefaultKey());
        keys.invoke(mc);
    }
    void pressAttack() throws Exception {
        options.keyAttack.setDown(true);
        KeyMapping.click(options.keyAttack.getDefaultKey());
        keys.invoke(mc);
    }
    void releaseAttack() throws Exception {
        options.keyAttack.setDown(false);
        keys.invoke(mc);
    }
    void entityOcclusionChecks() throws Exception {
        actors.clear();
        blocks.clear();
        clicks.clear();
        entityClicks.clear();

        Actor player = actor(1.2);
        player.type = net.minecraft.world.entity.EntityTypes.PLAYER;
        vanillaEntity = player;
        blocks.put(back, Blocks.OAK_SIGN.defaultBlockState());
        var filtered = Settings.DEFAULT.edit();
        filtered.entities = Set.of("minecraft:minecart");
        VeilReach.apply(new Settings(filtered));

        var early = frame();
        check(early.size() == 12 && preview.containsKey(back) && VeilReach.readyButtons() == 0,
            "unchecked player exposes sign before it locks");
        click(false);
        check(entityClicks.equals(List.of(player)) && clicks.isEmpty(), "early use still goes to the player");
        entityClicks.clear();
        arm();
        user.offAxis = true;
        var offAxis = frame();
        check(offAxis.size() == 12 && preview.containsKey(back) && VeilReach.readyButtons() == 0
            && offAxis.stream().noneMatch(line -> line.color() == 0xffffbc18),
            "unchecked player still shows an off-axis sign without readiness");
        user.offAxis = false;
        arm();
        click(false);
        check(clicks.equals(List.of(back)) && entityClicks.isEmpty(), "locked use reaches the sign");

        // Vanilla's entity ray can start past the foreground player with a minimum-range item.
        vanillaEntity = null;
        filtered.dwellMs = 0;
        VeilReach.apply(new Settings(filtered));
        check(frame().size() == 12 && preview.containsKey(back) && VeilReach.readyButtons() != 0,
            "vanilla hitting the sign still allows a lock behind the unchecked player");
        actors.remove(player);
        check(frame().isEmpty() && VeilReach.readyButtons() == 0,
            "clear line to the sign stays vanilla even if it was previously occluded");
        actors.add(player);
        vanillaEntity = player;
        filtered.dwellMs = Settings.DEFAULT.dwellMs();

        filtered.entities = Set.of("minecraft:player", "minecraft:minecart");
        VeilReach.apply(new Settings(filtered));
        check(frame().isEmpty() && !preview.containsKey(back), "checked player hides the rear sign");
        filtered.entities = Set.of("minecraft:minecart");
        VeilReach.apply(new Settings(filtered));
        blocks.clear();
        Actor cart = actor(2.6);
        user.offAxis = true;
        check(frame().size() == 12 && VeilReach.readyButtons() == 0,
            "unchecked player exposes an off-axis entity");
        user.offAxis = false;
        arm();
        click(false);
        check(entityClicks.equals(List.of(cart)), "locked use reaches checked entity behind unchecked player");

        vanillaEntity = cart;
        filtered.dwellMs = 0;
        VeilReach.apply(new Settings(filtered));
        check(frame().size() == 12 && (VeilReach.readyButtons() & Cue.USE) != 0,
            "vanilla hitting the rear checked entity still allows a lock");
        actors.remove(player);
        check(frame().isEmpty() && VeilReach.readyButtons() == 0,
            "clear line to the checked entity stays vanilla");

        entityClicks.clear();
        clicks.clear();
        vanillaEntity = null;
        actors.clear();
        blocks.clear();
    }

    void miningChecks() throws Exception {
        var mode=(Mode)mc.gameMode;
        actors.clear();
        blocks.clear();
        blocks.put(wall,Blocks.STONE.defaultBlockState());
        blocks.put(front,Blocks.CRAFTING_TABLE.defaultBlockState());
        blocks.put(back,Blocks.BARREL.defaultBlockState());
        releaseAttack();
        VeilReach.apply(Settings.DEFAULT);
        frame();
        check(VeilReach.readyButtons()==0,"waiting for dwell shows no block cue");
        pressAttack();
        check(mode.breaks.equals(List.of(wall,wall)),"early mining stays vanilla");
        releaseAttack();
        mode.breaks.clear();
        var p=Settings.DEFAULT.edit();
        p.independentLocks=true;
        VeilReach.apply(new Settings(p));
        arm();
        pressAttack();
        for (int n=0;n<3;n++) {
            Thread.sleep(200);
            frame();
            keys.invoke(mc);
        }
        releaseAttack();
        check(VeilReach.readyButtons()==Cue.USE && VeilReach.use(mc,true),"independent use survives a cancelled break on the same block");
        mode.breaks.clear();
        p.independentLocks=false;
        p.dwellMs=0;
        VeilReach.apply(new Settings(p));
        user.restricted=true;
        frame();
        check(VeilReach.readyButtons()==Cue.USE,"restricted blocks only show interaction");
        user.restricted=false;
        frame();
        check(VeilReach.readyButtons()==3,"zero delay block immediately ready");
        var previous=mc.hitResult;
        pressAttack();
        check(mc.hitResult==previous && mode.destroying && mode.breaks.equals(List.of(front,front)),
            "real start and first continuation target the locked block, restore the vanilla hit");
        frame();
        check(VeilReach.readyButtons()==Cue.ATTACK,"in-progress block indicates mining");
        pressAttack();
        keys.invoke(mc);
        check(mode.breaks.equals(List.of(front,front,front,front)),"duplicate presses never restart or hit wall");
        int stopped=mode.stops;
        releaseAttack();
        check(mode.stops==stopped+1 && !mode.destroying && !VeilReach.holdingAttack(),"release aborts once");
        for(String reason:List.of("reach","wall","replacement","entity","window","toggle","finish")) {
            mode.breaks.clear();
            frame();
            pressAttack();
            check(mode.destroying,"mining started before "+reason);
            switch(reason) {
                case "reach" -> user.range=1.05;
                case "wall" -> blocks.remove(wall);
                case "replacement" -> blocks.put(front,Blocks.FURNACE.defaultBlockState());
                case "entity" -> actor(1.8);
                case "window" -> mc.inactive=true;
                case "toggle" -> VeilReach.apply(Settings.DEFAULT.toggle());
                case "finish" -> { blocks.remove(front); mode.destroying=false; }
            }
            pick();
            stopped=mode.stops;
            VeilReach.checkMining(mc);
            keys.invoke(mc);
            keys.invoke(mc);
            check(!mode.destroying && mode.stops==stopped+(reason.equals("finish")?0:1),"correct stop on "+reason);
            check(mode.breaks.equals(List.of(front,front)) && VeilReach.holdingAttack(),"no retarget on "+reason);
            user.range=4.5;
            mc.inactive=false;
            actors.clear();
            blocks.put(wall,Blocks.STONE.defaultBlockState());
            blocks.put(front,Blocks.CRAFTING_TABLE.defaultBlockState());
            VeilReach.apply(new Settings(p));
            frame();
            keys.invoke(mc);
            check(mode.breaks.size()==2,"holding cannot restart after "+reason);
            releaseAttack();
        }
        for(boolean instant:List.of(false,true)) {
            mode.breaks.clear();
            mode.instant=instant;
            mode.reject=!instant;
            frame();
            pressAttack();
            frame();
            keys.invoke(mc);
            check(!mode.destroying && mode.breaks.equals(List.of(front)),"rejected or instant break cannot chain");
            releaseAttack();
        }
        mode.instant=mode.reject=false;
        blocks.put(front,Blocks.CRAFTING_TABLE.defaultBlockState());
        mode.breaks.clear();
        frame();
        KeyMapping.click(options.keyAttack.getDefaultKey());
        keys.invoke(mc);
        check(!mode.destroying && mode.breaks.equals(List.of(front)),"same-tick release cannot keep mining");
        releaseAttack();
        System.out.println("BLOCK MINING PASS");
    }
    void run() throws Exception {
        check(VeilReach.TOGGLE.saveString().equals("key.keyboard.z"),"current key Z");
        check(VeilReach.TOGGLE.isDefault(),"Z is default");
        user.tickCount = 30;
        keys.invoke(mc);
        check(user.notices==1 && user.lastNotice.toString().contains("veilreach.join_on"),"show enabled at startup");
        KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.v"));
        keys.invoke(mc);
        check(user.notices==1 && Settings.load(Path.of("config","veilreach.properties")).enabled(),"V leaves VeilReach unchanged");
        blocks.put(back,Blocks.BARREL.defaultBlockState());
        blocks.put(front,Blocks.CRAFTING_TABLE.defaultBlockState());
        check(frame().isEmpty(),"direct targets not marked");
        check(preview.isEmpty(),"direct targets have no texture overlay");
        check(VeilReach.readyButtons()==0,"direct block has no cue");
        click(false);
        check(clicks.equals(List.of(front)),"direct use unchanged");
        blocks.put(wall,Blocks.STONE.defaultBlockState());
        clicks.clear();
        check(frame().size()==12,"only front gold candidate");
        check(preview.size()==1 && preview.get(front).is(Blocks.CRAFTING_TABLE),"texture matches front block");
        var filtered=VeilReach.settings().edit();
        filtered.blocks=Set.of("minecraft:barrel");
        VeilReach.apply(new Settings(filtered));
        check(frame().size()==12 && preview.containsKey(back),"skip unchecked workstation behind wall");
        blocks.remove(wall);
        check(frame().size()==12 && preview.containsKey(back),"skip even a directly hit unchecked workstation");
        blocks.put(wall,Blocks.STONE.defaultBlockState());
        filtered.blocks=Set.of();
        VeilReach.apply(new Settings(filtered));
        check(frame().isEmpty(),"empty allowlist");
        VeilReach.apply(Settings.DEFAULT);
        frame();
        click(false);
        check(clicks.equals(List.of(wall)),"early use remains vanilla");
        clicks.clear();
        frame();
        KeyMapping.click(options.keyUse.getDefaultKey());
        Thread.sleep(365);
        frame();
        check(VeilReach.readyButtons()==Cue.ATTACK,"queued early use cannot arm its button even if mining is ready");
        keys.invoke(mc);
        check(clicks.equals(List.of(wall)),"quick tap stays vanilla");
        VeilReach.apply(Settings.DEFAULT);
        clicks.clear();
        arm();
        check(VeilReach.readyButtons()==(Cue.ATTACK|Cue.USE),"locked block shows both mouse buttons");
        KeyMapping.click(options.keyUse.getDefaultKey());
        options.keyUse.setDown(true);
        check(frame().stream().anyMatch(l -> l.color()==0xffffbc18),"preserve gold between button-down and client tick");
        keys.invoke(mc);
        check(clicks.equals(List.of(front)),"fresh gold use reaches first target only");
        check(VeilReach.readyButtons()==0,"block use consumes shared mining eligibility");
        for (int i=0; i<6; i++) {
            set(mc,Minecraft.class,"rightClickDelay",0);
            keys.invoke(mc);
            frame();
        }
        check(clicks.size()==1,"held use never retriggers");
        options.keyUse.setDown(false);
        keys.invoke(mc);
        clicks.clear();
        arm();
        blocks.remove(wall);
        click(false);
        check(clicks.equals(List.of(front)) && frame().isEmpty(),"removed wall returns to vanilla");
        check(preview.isEmpty(),"no stale texture after removing wall");
        blocks.put(wall,Blocks.STONE.defaultBlockState());
        clicks.clear();
        arm();
        blocks.remove(front);
        click(false);
        check(clicks.equals(List.of(wall)),"cannot retarget to rear barrel on click");
        clicks.clear();
        arm();
        blocks.put(front,Blocks.CHEST.defaultBlockState());
        click(false);
        check(clicks.equals(List.of(wall)),"new target requires new dwell");
        blocks.remove(front);
        arm();
        user.range=2;
        clicks.clear();
        click(false);
        check(clicks.equals(List.of(wall)) && frame().size()==12,"shortened reach invalidates focus only");
        check(preview.containsKey(back),"out of action range still visible");
        var limits = VeilReach.settings().edit();
        limits.visionDistance=0;
        VeilReach.apply(new Settings(limits));
        check(frame().isEmpty(),"zero vision stops scanning");
        VeilReach.apply(Settings.DEFAULT);
        user.range=4.5;
        arm();
        toggle();
        check(!Settings.load(Path.of("config","veilreach.properties")).enabled() && frame().isEmpty(),"toggle off persists");
        check(preview.isEmpty(),"off removes texture");
        clicks.clear();
        click(false);
        check(clicks.equals(List.of(wall)),"disabled stays vanilla");
        toggle();
        check(Settings.load(Path.of("config","veilreach.properties")).enabled(),"toggle on persists");
        check(frame().stream().noneMatch(l->l.color()==0xffffbc18),"re-enable starts unlocked");
        clicks.clear();
        blocks.clear();
        Actor first = actor(2.1);
        check(frame().isEmpty(),"no entity overlay without wall");
        blocks.put(wall,Blocks.STONE.defaultBlockState());
        blocks.put(back,Blocks.BARREL.defaultBlockState());
        Actor second = actor(2.7);
        check(frame().size()==12 && preview.isEmpty(),"nearer entity hides second entity and barrel");
        click(false);
        check(entityClicks.isEmpty() && clicks.equals(List.of(wall)),"early entity press stays vanilla");
        clicks.clear();
        arm();
        click(false);
        check(entityClicks.size()==1 && entityClicks.getFirst()==first && clicks.isEmpty(),"gold selects nearest entity only");
        entityClicks.clear();
        arm();
        actors.remove(0);
        click(false);
        check(entityClicks.isEmpty() && clicks.equals(List.of(wall)),"cannot redirect an entity click");
        blocks.put(front,Blocks.CRAFTING_TABLE.defaultBlockState());
        second.box=new AABB(3.02,0,0,3.4,1,1);
        check(frame().size()==12 && preview.containsKey(front),"front block wins over entity");
        blocks.remove(front);blocks.remove(back);
        arm();
        user.er=2;
        click(false);
        check(frame().size()==12 && entityClicks.isEmpty(),"entity reach independent of vision");
        user.er=3;
        second.type=net.minecraft.world.entity.EntityTypes.ITEM;
        check(frame().isEmpty(),"ignored item");
        filtered=VeilReach.settings().edit();
        filtered.entities=Set.of("minecraft:item");
        VeilReach.apply(new Settings(filtered));
        second.pickable=false;
        check(frame().size()==12,"unpickable entities still visible");
        Thread.sleep(365);
        check(frame().stream().noneMatch(l->l.color()==0xffffbc18),"no false gold for unpickable entity");
        click(false);
        check(entityClicks.isEmpty(),"no attempt for unpickable entity");
        check(VeilReach.readyButtons()==0,"unarmed entity has no mouse cue");
        second.pickable=true;
        second.type=net.minecraft.world.entity.EntityTypes.MINECART;
        VeilReach.apply(Settings.DEFAULT);
        arm();
        second.box=second.box.move(-0.2,0,0);
        check(frame().stream().allMatch(line -> line.color()==0xffffbc18),"moving entity remains under crosshair");
        second.box=second.box.move(0,0,1.1);
        click(false);
        check(entityClicks.isEmpty(),"entity moved away before click");
        second.box=second.box.move(0,0,-1.1);
        arm();
        second.uid=UUID.randomUUID();
        click(false);
        check(entityClicks.isEmpty(),"new UUID at reused entity ID must not inherit focus");
        arm();
        blocks.remove(wall);
        click(false);
        check(entityClicks.isEmpty() && frame().isEmpty(),"removed wall cancels entity redirection");
        blocks.put(wall,Blocks.STONE.defaultBlockState());
        var instant=Settings.DEFAULT.edit();
        instant.dwellMs=0;
        instant.readyColor="#686868";
        VeilReach.apply(new Settings(instant));
        check(Cue.inactive(0xff686868)!=0xff686868,"grey lock color remains distinct");
        user.min=2.6f;
        check(frame().getFirst().color()==0xff686868 && VeilReach.readyButtons()==2,"under weapon minimum shows use");
        user.min=0; user.max=1;
        check(frame().getFirst().color()==0xff686868 && VeilReach.readyButtons()==2,"over weapon maximum shows use");
        user.er=1; user.max=3;
        check(frame().getFirst().color()==0xff686868 && VeilReach.readyButtons()==1,"attack only");
        user.er=3;
        check(frame().getFirst().color()==0xff686868 && VeilReach.readyButtons()==3,"both actions");
        user.max=1;
        check(VeilReach.attack(mc)==null,"weapon range rechecked at click");
        user.max=3;
        frame();
        Wire wire=factory.newInstance(Wire.class);
        set(user,LocalPlayer.class,"connection",wire);
        var previous=mc.hitResult;
        KeyMapping.click(options.keyAttack.getDefaultKey());
        options.keyAttack.setDown(true);
        keys.invoke(mc);
        check(wire.punches==1 && attacks.equals(List.of(second)) && mc.hitResult==previous && VeilReach.holdingAttack(),"real attack path, restore vanilla");
        check(VeilReach.readyButtons()==0,"shared attack clears both mouse halves");
        check(VeilReach.attack(mc)==null && !VeilReach.use(mc,true),"held and shared lock consumed");
        options.keyAttack.setDown(false);
        VeilReach.input(mc);
        instant.independentLocks=true;
        VeilReach.apply(new Settings(instant));
        frame();
        check(VeilReach.readyButtons()==3 && VeilReach.use(mc,true) && VeilReach.readyButtons()==1,"independent use leaves attack");
        check(VeilReach.attack(mc)!=null && VeilReach.readyButtons()==0 && !VeilReach.use(mc,true),"independent attack clears last half");
        miningChecks();
        entityOcclusionChecks();
        copperChestOutlineChecks();
        screenOverlayChecks();
        denseSceneChecks();
        System.out.println("CLIENT CHECKS PASS");
    }

    private void copperChestOutlineChecks() {
        var settings = Settings.DEFAULT.edit();
        settings.dwellMs = 0;
        settings.blocks = Set.of("minecraft:copper_chest");
        VeilReach.apply(new Settings(settings));
        blocks.put(wall, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        blocks.put(back, Blocks.COPPER_CHEST.weathering().unaffected().defaultBlockState());

        user.pitch = -6;
        check(frame().size() == 12 && preview.containsKey(back) && (VeilReach.readyButtons() & Cue.USE) != 0,
            "copper chest upper edge locks through the slab");
        user.offAxis = true;
        var passive = frame();
        check(passive.size() == 12 && preview.containsKey(back) && VeilReach.readyButtons() == 0
            && passive.stream().noneMatch(line -> line.color() == 0xffffbc18),
            "off-axis copper chest keeps its normal outline without a click lock");
        blocks.remove(wall);
        check(frame().isEmpty() && VeilReach.readyButtons() == 0, "unobstructed off-axis chest needs no outline");
        user.pitch = 0;
        user.offAxis = false;
        blocks.clear();
        System.out.println("OFF-AXIS COPPER CHEST PASS");
    }

    private void screenOverlayChecks() throws Exception {
        VeilReach.apply(Settings.DEFAULT);
        blocks.put(wall, Blocks.STONE.defaultBlockState());
        blocks.put(front, Blocks.CHEST.defaultBlockState());
        for (var type : List.of(InventoryScreen.class, CreativeModeInventoryScreen.class, ContainerScreen.class,
                HopperScreen.class, ShulkerBoxScreen.class, LecternScreen.class, ChatScreen.class, PauseScreen.class)) {
            arm();
            var screen = factory.newInstance(type);
            set(mc.gui, Gui.class, "screen", screen);
            mc.paused = screen instanceof PauseScreen;
            var lines = frame();
            check(lines.size() == 12 && preview.containsKey(front) && VeilReach.readyButtons() == 0
                && lines.stream().noneMatch(line -> line.color() == 0xffffbc18),
                type.getSimpleName() + " keeps the normal overlay without a mouse lock");
            set(mc.gui, Gui.class, "screen", null);
            if (mc.paused) {
                check(frame().size() == 12 && VeilReach.readyButtons() == 0, "pause can outlast the screen");
                Thread.sleep(Settings.DEFAULT.dwellMs() + 15);
                check(frame().size() == 12 && VeilReach.readyButtons() == 0, "a paused frame cannot arm after dwell");
                mc.paused = false;
            }
            check(frame().size() == 12 && VeilReach.readyButtons() == 0,
                "closing " + type.getSimpleName() + " starts a fresh dwell");
            set(mc.gui, Gui.class, "screen", screen);
            check(!VeilReach.use(mc,true) && VeilReach.attack(mc) == null,
                type.getSimpleName() + " leaves screen input alone");
            set(mc.gui, Gui.class, "screen", null);
        }

        blocks.clear();
        System.out.println("WORLD SCREEN BACKGROUND PASS");
    }

    private void denseSceneChecks() {
        var crowded=Settings.DEFAULT.edit();
        crowded.visionDistance=16;
        crowded.entities=Set.of();
        crowded.blocks=Set.of("minecraft:stone");
        VeilReach.apply(new Settings(crowded));
        actors.clear();
        blocks.clear();
        for(int x=-16;x<=16;x++) for(int y=-16;y<=16;y++) for(int z=-16;z<=16;z++)
            blocks.put(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState());
        long began=System.nanoTime();
        for(int i=0;i<4;i++) check(frame().isEmpty(),"dense visible solids cannot arm behind each other");
        System.out.println("DENSE SCAN 4 frames ms="+(System.nanoTime()-began)/1000000);
        for (int i = 0; i < 64; i++) {
            Actor discarded = actor(i % 8 + 1);
            discarded.box = discarded.box.move(0, 0, i / 8 - 4);
        }
        began = System.nanoTime();
        for (int i = 0; i < 4; i++) check(frame().isEmpty(), "unchecked entities inside dense solids leave no stale outline");
        System.out.println("DENSE SCAN with 64 unchecked entities 4 frames ms=" + (System.nanoTime()-began)/1000000);
        actors.clear();
    }
}
