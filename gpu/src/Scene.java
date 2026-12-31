package check;
import java.util.*;
import dev.veilreach.SignTests;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.client.player.RemotePlayer;
public class Scene {
    static int cartId;
    static SignTests signTest;
    public static int cursorX=-1,cursorY=-1;
    public static boolean testingMining;
    static final BlockPos WALL=new BlockPos(0,101,2), TABLE=WALL.south(), REAR=TABLE.south();
    static void pressMine(Minecraft mc) {
        mc.options.keyAttack.setDown(true);
        KeyMapping.click(mc.options.keyAttack.getDefaultKey());
    }
    static void verifyBreak(net.minecraft.world.level.Level level) {
        if (!level.getBlockState(TABLE).isAir() || !level.getBlockState(WALL).is(Blocks.STONE_BRICKS)
                || !level.getBlockState(REAR).is(Blocks.BARREL))
            throw new AssertionError("Only the locked table may break: "+level.getBlockState(TABLE)
                    +" / "+level.getBlockState(WALL)+" / "+level.getBlockState(REAR));
    }
    static java.util.concurrent.CompletableFuture<Void> reload;
    static Runnable restoreAimDwell;
    static Runnable restoreBackgroundOverlay;
    private record ContainerCheck(String name, Class<? extends Screen> screen, MenuConstructor menu) {}
    private static final List<ContainerCheck> extraContainers = List.of(
        new ContainerCheck("hopper", HopperScreen.class, (id, inventory, player) -> new HopperMenu(id, inventory)),
        new ContainerCheck("furnace", FurnaceScreen.class, (id, inventory, player) -> new FurnaceMenu(id, inventory)),
        new ContainerCheck("shulker", ShulkerBoxScreen.class, (id, inventory, player) -> new ShulkerBoxMenu(id, inventory))
    );
    private static int nextContainer;
    private static String backgroundName = "container";
    static int state=0, calls=0;
    static long start=System.nanoTime(), next=0;
    static volatile int pics;
    static int row=0;
    static void snap(Minecraft mc,String file) {
        Screenshot.grab(mc.gameDirectory,file+".png",mc.gameRenderer.mainRenderTarget(),1,
           c->{System.out.println("SAVED "+file+" "+c.getString());pics++;});
    }
    private static void assertContainer(Minecraft mc) {
        if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen))
            throw new AssertionError("Failed to open container: "+mc.gui.screen());
    }
    public static void step(Minecraft mc) {
        long ms=(System.nanoTime()-start)/1000000;
        if(ms>120000) throw new AssertionError("Timed out at stage "+state);
        if (ms<next) return;
        if (++calls%80==0) System.out.println("CHECK stage "+state+" screen "+mc.gui.screen()+" player "+(mc.player!=null));
        if(state==0 && mc.isGameLoadFinished() && mc.gui.overlay()==null) {
            if (new java.io.File(mc.gameDirectory,"check-restart").exists()) {
                dev.veilreach.KeyTests.restart(mc);
                state=501;next=ms+780;return;
            }
            dev.veilreach.GuiTests.samples(mc);
            state=100;next=ms+710;return;
        }
        if(state==501) {
            dev.veilreach.KeyTests.checkScreen(mc);
            state=503;next=ms+420;return;
        }
        if (state==503) {
            snap(mc,"bindings");
            state=502;next=ms+500;return;
        }
        if(state==502 && pics>0) {
            mc.stop();state=500;return;
        }
        if(state==100) {
            snap(mc,"menu-types");
            state=101;next=ms+550;return;
        }
        if(state==101 && pics>0){
            if (!dev.veilreach.GuiTests.scroll(row++)) {next=ms+75;return;}
            state=311;next=ms+400;return;
        }
        if(state==311) {
            snap(mc,"menu-painting");
            state=102;next=ms+250;return;
        }
        if(state==102 && pics>=2) {
            dev.veilreach.GuiTests.endScroll(mc);
            pics=1;
            row=0;
            dev.veilreach.GuiTests.blocks(mc);
            state=103;next=ms+500;return;
        }
        if(state==103) {
            snap(mc,"menu-blocks");
            state=104;next=ms+400;return;
        }
        if(state==104 && pics>=2) {
            dev.veilreach.GuiTests.closeSamples(mc);
            dev.veilreach.GuiTests.switcher(mc);
            state=105;next=ms+500;return;
        }
        if (state==105) {
            snap(mc,"switcher");
            state=106;next=ms+330;return;
        }
        if (state==106 && pics>=3) {
            dev.veilreach.GuiTests.enterMod(mc);
            state=107;next=ms+500;return;
        }
        if (state==107) {
            snap(mc,"menu-settings");
            state=108;next=ms+330;return;
        }
        if (state==108 && pics>=4) {
            dev.veilreach.GuiTests.compactSwitcher(mc);
            state=109;next=ms+500;return;
        }
        if (state==109) {
            snap(mc,"compact-switcher");
            state=310;next=ms+330;return;
        }
        if (state==310 && pics>=5) {
            dev.veilreach.GuiTests.leaveMod(mc);
            pics=0;
            state=1;
            System.out.println("CHECK create");
            var settings=new LevelSettings("Overlay QA",GameType.CREATIVE,new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("scene-"+System.currentTimeMillis(),settings,new WorldOptions(101L,false,false), WorldPresets::createTestWorldDimensions,mc.gui.screen());
            return;
        }
        var server=mc.getSingleplayerServer();
        if (state==1 && server!=null && mc.player!=null && mc.gui.screen()==null && mc.player.tickCount>6) {
            state=2;
            if (!new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SPEAR)
                    .has(net.minecraft.core.component.DataComponents.PIERCING_WEAPON))
                throw new AssertionError("Unexpected native spear behavior");
            System.out.println("CHECK building");
            next=ms+5350;
            server.execute(()->{
                var p=server.getPlayerList().getPlayers().getFirst();
                var level=p.level();
                for(int x=-5;x<=5;x++)for(int z=-2;z<6;z++)level.setBlockAndUpdate(new BlockPos(x,99,z),Blocks.SMOOTH_STONE.defaultBlockState());
                for(int x=-4;x<=4;x++)for(int y=100;y<=104;y++)level.setBlockAndUpdate(new BlockPos(x,y,2),Blocks.STONE_BRICKS.defaultBlockState());
                Block[] gallery={Blocks.CRAFTING_TABLE,Blocks.FURNACE,Blocks.CHEST,Blocks.DYED_SHULKER_BOX.red(),Blocks.BARREL,Blocks.ANVIL,Blocks.ENDER_CHEST,Blocks.ENCHANTING_TABLE,Blocks.SMOKER,Blocks.BLAST_FURNACE};
                for(int i=0;i<gallery.length;i++)level.setBlockAndUpdate(new BlockPos(i%5-2,101-i/5,3),gallery[i].defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(0,102,3),Blocks.LEVER.defaultBlockState());
                p.teleportTo(level,0.5,100,0.5,Set.of(),0f,0f,false);
                System.out.println("CHECK positioned");
            });
            return;
        }
        if(state>=2 && state<5 && (mc.player==null || mc.gui.screen()!=null))return;
        if(state==2){
            System.out.println("CHECK pixel view "+mc.player.getEyePosition()+" "+mc.hitResult);
            dev.veilreach.KeyTests.run();
            restoreAimDwell=dev.veilreach.GuiTests.extendAimDwell();
            state=24;next=ms+1100;return;
        }
        if(state==24) {
            snap(mc,"aim-progress");
            state=25;return;
        }
        if(state==25 && pics>=1) {
            restoreAimDwell.run();
            pics=0;
            state=26;next=ms+850;return;
        }
        if(state==26) {
            snap(mc,"gallery");
            state=20;
            next=ms+450;
            return;
        }
        if(state==20 && pics>=1 && mc.getResourcePackRepository().getAvailableIds().contains("file/reload.zip")) {
            dev.veilreach.GuiTests.pack(mc);
            state=201;next=ms+650;return;
        }
        if(state==201 || state==204 || state==207) {
            snap(mc,state==201?"preview-default":state==204?"preview-pack":"preview-restored");
            dev.veilreach.GuiTests.checkPack(mc);
            mc.gui.setScreen(null);
            if (state==207) {
                state=210;next=ms+800;return;
            }
            if (state==201) mc.getResourcePackRepository().addPack("file/reload.zip");
            else mc.getResourcePackRepository().removePack("file/reload.zip");
            reload=mc.reloadResourcePacks();
            state++;next=ms+550;return;
        }
        if(state==202 || state==205) {
            if (!reload.isDone() || mc.gui.overlay()!=null) return;
            reload.join();
            if (mc.getResourcePackRepository().getSelectedIds().contains("file/reload.zip")!=(state==202))
                throw new AssertionError("unexpected active resource pack");
            state++;next=ms+1400;return;
        }
        if(state==203 || state==206) {
            snap(mc,state==203?"world-pack":"world-restored");
            dev.veilreach.GuiTests.showPack(mc);
            state++;next=ms+650;return;
        }
        if(state==210 && pics>=6) {
            pics=1;
            System.out.println("RELOAD PASS");
        }
        if((state==20 || state==210) && pics==1) {
            server.execute(()-> {var p=server.getPlayerList().getPlayers().getFirst();p.teleportTo(p.level(),0.5,100,-1.35,Set.of(),0f,0f,false);});
            state=21;next=ms+1200;return;
        }
        if(state==21) {snap(mc,"far"); state=22;next=ms+450;return;}
        if(state==22 && pics>=2) {
            server.execute(()-> {var p=server.getPlayerList().getPlayers().getFirst();p.teleportTo(p.level(),0.5,100,1.55,Set.of(),0f,0f,false);});
            state=23;next=ms+1250;return;
        }
        if(state==23) {snap(mc,"near");state=3;next=ms+450;return;}
        if(state==3 && pics>=3){
            dev.veilreach.KeyTests.tap();
            state=4;next=ms+500;
            return;
        }
        if(state==4) {
            snap(mc,"wall");
            state=5;next=ms+450;
            return;
        }
        if(state==5 && pics>=4) {
            dev.veilreach.KeyTests.tap();
            state=6; next=ms+1080;
            return;
        }
        if(state==6) {
            KeyMapping.click(mc.options.keyUse.getDefaultKey());
            state=7; next=ms+750;
            return;
        }
        if(state==7){
            System.out.println("CHECK result screen "+mc.gui.screen());
            assertContainer(mc);
            snap(mc,backgroundName+"-background");
            state=71;return;
        }
        if(state==71 && pics>=5) {
            restoreBackgroundOverlay=dev.veilreach.GuiTests.suppressOverlay();
            state=72;next=ms+350;return;
        }
        if(state==72) {
            if (backgroundName.equals("pause") && (!(mc.gui.screen() instanceof PauseScreen) || !mc.isPaused()))
                throw new AssertionError("The game must still be paused for the comparison");
            snap(mc,backgroundName+"-background-disabled");
            state=73;return;
        }
        if(state==73 && pics>=6) {
            restoreBackgroundOverlay.run();
            pics-=2; // Preserve the count expected by the subsequent screenshots.
            if (backgroundName.equals("pause")) {
                mc.gui.screen().onClose();
            } else {
                mc.player.closeContainer();
                state=nextContainer < extraContainers.size() ? 74 : 76;
                next=ms+350;return;
            }
            server.execute(()->{
                var p=server.getPlayerList().getPlayers().getFirst();
                var level=p.level();
                for(int x=-2;x<=2;x++)for(int y=100;y<=102;y++)level.setBlockAndUpdate(new BlockPos(x,y,3),Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(0,100,3),Blocks.STONE.defaultBlockState());
                var cart=EntityTypes.CHEST_MINECART.create(level,EntitySpawnReason.COMMAND);
                cart.snapTo(0.5,101.0,3.52,90,0);
                level.addFreshEntity(cart);
                var cow=EntityTypes.COW.create(level,EntitySpawnReason.COMMAND);
                cow.setNoAi(true); cow.snapTo(2.0,100,3.6,165f,0f); level.addFreshEntity(cow);
                var item=new ItemEntity(level,1.36,101.92,3.42,new ItemStack(Items.DIAMOND),0,0,0);
                item.setNoGravity(true);level.addFreshEntity(item);
                var sand=net.minecraft.world.entity.item.FallingBlockEntity.fall(level,new BlockPos(-2,102,3),Blocks.RED_SAND.defaultBlockState());
                sand.setNoGravity(true);
                p.teleportTo(level,0.5,100,0.25,Set.of(),0f,0f,false);
            });
            state=8;next=ms+1550;return;
        }
        if(state==74) {
            var check = extraContainers.get(nextContainer);
            server.execute(()->server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider(check.menu(), Component.literal(check.name()))));
            state=75;next=ms+500;return;
        }
        if(state==75) {
            var check = extraContainers.get(nextContainer);
            if (!check.screen().isInstance(mc.gui.screen())) return;
            backgroundName=check.name();
            nextContainer++;
            snap(mc,backgroundName+"-background");
            state=71;return;
        }
        if(state==76) {
            mc.pauseGame(false);
            state=77;next=ms+350;return;
        }
        if(state==77 && mc.gui.screen() instanceof PauseScreen && mc.isPaused()) {
            state=78;next=ms+350;return;
        }
        if(state==78) {
            if (!(mc.gui.screen() instanceof PauseScreen) || !mc.isPaused())
                throw new AssertionError("Expected a rendered frame in the single-player pause menu");
            backgroundName="pause";
            snap(mc,backgroundName+"-background");
            state=71;return;
        }
        if(state==8) {
            var proxy=new RemotePlayer(mc.level,new com.mojang.authlib.GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000123"),"Preview"));
            proxy.setId(2147483001);proxy.snapTo(-0.92,100,3.5,180f,0f);
            mc.level.addEntity(proxy);
            state=9;next=ms+1550;return;
        }
        if(state==9) {
            System.out.println("CHECK actor view "+mc.player.getEyePosition()+" "+mc.hitResult+" entities "+mc.level.getEntityCount());
            snap(mc,"entities");state=10;next=ms+650;return;
        }
        if(state==10 && pics>=5) {
            KeyMapping.click(mc.options.keyUse.getDefaultKey());
            state=11;next=ms+1050;return;
        }
        if(state==11) {
            System.out.println("CHECK entity screen "+mc.gui.screen());
            assertContainer(mc);
            mc.player.closeContainer();
            state=110;next=ms+1200;return;
        }
        if(state==110) {
            var box=mc.player.getBoundingBox().inflate(6);
            var carts=mc.level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.minecart.MinecartChest.class,box);
            if (carts.size()!=1) throw new AssertionError("Missing attack sample");
            cartId=carts.getFirst().getId();
            KeyMapping.click(mc.options.keyAttack.getDefaultKey());
            state=111;next=ms+900;return;
        }
        if(state==111) {
            if (mc.level.getEntity(cartId)!=null) throw new AssertionError("Chest minecart not hit");
            if (mc.level.getBlockState(new BlockPos(0,101,2)).isAir()) throw new AssertionError("Wall damaged");
            System.out.println("NATIVE ATTACK PASS");
            testingMining=true;
            server.execute(()->{
                var level=server.getPlayerList().getPlayers().getFirst().level();
                level.setBlockAndUpdate(TABLE,Blocks.CRAFTING_TABLE.defaultBlockState());
                level.setBlockAndUpdate(REAR,Blocks.BARREL.defaultBlockState());
            });
            state=400;next=ms+1300;return;
        }
        if(state==400) {
            pressMine(mc);
            state=401;next=ms+950;return;
        }
        if(state==401) {
            mc.options.keyAttack.setDown(false);
            verifyBreak(mc.level);
            server.submit(()->{
                var p=server.getPlayerList().getPlayers().getFirst();
                verifyBreak(p.level());
                p.setGameMode(GameType.SURVIVAL);
                p.level().setBlockAndUpdate(TABLE,Blocks.CRAFTING_TABLE.defaultBlockState());
            }).join();
            System.out.println("CREATIVE BREAK PASS");
            state=402;next=ms+1400;return;
        }
        if(state==402) {
            pressMine(mc);
            state=403;next=ms+600;return;
        }
        if(state==403) {
            if(!mc.gameMode.isDestroying() || !mc.level.getBlockState(TABLE).is(Blocks.CRAFTING_TABLE))
                throw new AssertionError("Expected gradual mining");
            snap(mc,"mining");
            mc.options.keyAttack.setDown(false);
            state=404;next=ms+1100;return;
        }
        if(state==404) {
            if(mc.gameMode.isDestroying() || !mc.level.getBlockState(TABLE).is(Blocks.CRAFTING_TABLE))
                throw new AssertionError("Release did not stop mining");
            pressMine(mc);
            state=406;next=ms+600;return;
        }
        if(state==406) {
            if(!mc.gameMode.isDestroying()) throw new AssertionError("Expected an active break before tool change");
            server.execute(()->server.getPlayerList().getPlayers().getFirst().setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SPEAR)));
            state=407;next=ms+950;return;
        }
        if(state==407) {
            if(!mc.player.getMainHandItem().is(Items.IRON_SPEAR) || mc.gameMode.isDestroying()
                    || !mc.level.getBlockState(TABLE).is(Blocks.CRAFTING_TABLE))
                throw new AssertionError("Changing tools must stop mining");
            mc.options.keyAttack.setDown(false);
            state=408;next=ms+950;return;
        }
        if(state==408) {
            dev.veilreach.KeyTests.onlyUse();
            server.execute(()->server.getPlayerList().getPlayers().getFirst().setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY));
            System.out.println("TOOL CHANGE PASS");
            state=409;next=ms+950;return;
        }
        if(state==409) {
            pressMine(mc);
            state=405;next=ms+5600;return;
        }
        if(state==405) {
            mc.options.keyAttack.setDown(false);
            testingMining=false;
            verifyBreak(mc.level);
            server.submit(()->{
                var p=server.getPlayerList().getPlayers().getFirst();
                verifyBreak(p.level());
                p.setGameMode(GameType.CREATIVE);
            }).join();
            System.out.println("SURVIVAL BREAK PASS");
            signTest = new SignTests();
            state = 410;
            return;
        }
        if (state == 410) {
            if (!signTest.step(mc)) return;
            dev.veilreach.KeyTests.entry(mc);
            dev.veilreach.GuiTests.open(mc);
            state=12;next=ms+730;return;
        }
        if(state==12){
            snap(mc,"settings");
            dev.veilreach.GuiTests.hover(402,161,5000);
            state=121;next=ms+450;return;
        }
        if(state==121) {
            snap(mc,"hover-wait");
            dev.veilreach.GuiTests.hover(402,161,350);
            state=122;next=ms+950;return;
        }
        if(state==122) {
            snap(mc,"hover-table");
            dev.veilreach.GuiTests.hover(416,165,350);
            state=123;next=ms+180;return;
        }
        if(state==123) {
            snap(mc,"hover-moved");
            dev.veilreach.GuiTests.hover(487,155,0);
            state=124;next=ms+220;return;
        }
        if(state==124) {
            snap(mc,"hover-player");
            dev.veilreach.GuiTests.hover(451,156,0);
            state=127;next=ms+250;return;
        }
        if(state==127) {
            snap(mc,"hover-outside");
            dev.veilreach.GuiTests.narrow(mc,true);
            dev.veilreach.GuiTests.hover(52,53,350);
            state=125;next=ms+850;return;
        }
        if(state==125) {
            snap(mc,"compact");
            dev.veilreach.GuiTests.hover(-1,-1,350);
            dev.veilreach.GuiTests.narrow(mc,false);
            state=126;next=ms+550;return;
        }
        if(state==126) {
            dev.veilreach.GuiTests.blocks(mc);
            state=13;next=ms+630;return;
        }
        if(state==13){
            snap(mc,"blocks");
            dev.veilreach.GuiTests.entities(mc);
            dev.veilreach.GuiTests.samples(mc);
            state=14;next=ms+630;return;
        }
        if(state==14){
            snap(mc,"types");
            dev.veilreach.GuiTests.maskedNames();
            state=141;next=ms+510;return;
        }
        if (state==141) {
            snap(mc,"localized");
            state=15;next=ms+670;return;
        }
        if(state==15 && pics>=14){
            if (!dev.veilreach.GuiTests.scroll(row++)) {next=ms+75;return;}
            state=116;next=ms+400;return;
        }
        if(state==116) {
            snap(mc,"world-painting");
            state=115;next=ms+250;return;
        }
        if(state==115 && pics>=15) {
            dev.veilreach.GuiTests.endScroll(mc);
            dev.veilreach.GuiTests.finish(mc);
            System.out.println("VEILREACH GRAPHICS PASS");
            state=16;mc.stop();
        }
    }
}
