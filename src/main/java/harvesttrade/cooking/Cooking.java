package harvesttrade.cooking;

import com.google.gson.*;
import harvesttrade.mentor.MentorRules;
import harvesttrade.economy.food.FoodMarket;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid="harvesttrade")
public final class Cooking {
    private static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,"harvesttrade");
    public static final RegistryObject<MenuType<Menu>> MENU=MENUS.register("manual_cooking",()->IForgeMenuType.create(Menu::new));
    public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(ResourceLocation.tryParse("harvesttrade:cooking"),()->"5","5"::equals,"5"::equals);
    public record Settings(int hits,int cycleTicks,int greenWidth,int yellowWidth,int maxPortions,int lagAllowanceTicks,int timeoutTicks) {
        public Settings {
            if(hits<1 || hits>16 || cycleTicks<20 || cycleTicks>400 || greenWidth<1 || greenWidth>yellowWidth || yellowWidth>1000 || maxPortions<1 || maxPortions>64 || lagAllowanceTicks<0 || lagAllowanceTicks>2 || timeoutTicks<cycleTicks || timeoutTicks>2400)throw new IllegalArgumentException("Invalid cooking settings");
        }
    }
    public static Settings settings=new Settings(4,40,160,500,64,1,200);
    public record Choice(String id,ItemStack result,List<Ingredient> inputs,boolean pot,List<String> equipment,Recipe<?> source) {
        public void write(FriendlyByteBuf buf){buf.writeUtf(id);buf.writeItem(result);buf.writeBoolean(pot);buf.writeCollection(equipment,FriendlyByteBuf::writeUtf);inputs.forEach(i->i.toNetwork(buf));}
        public static Choice read(FriendlyByteBuf buf){String id=buf.readUtf();ItemStack result=buf.readItem();boolean pot=buf.readBoolean();var equipment=buf.readList(FriendlyByteBuf::readUtf);List<Ingredient> grid=new ArrayList<>();for(int i=0;i<9;i++)grid.add(Ingredient.fromNetwork(buf));return new Choice(id,result,List.copyOf(grid),pot,equipment,null);}
    }
    private static final String[] IDS={"farmersdelight:egg_sandwich","farmersdelight:mixed_salad","farmersdelight:chicken_sandwich","farmersdelight:cooking/beef_stew"};
    public static void register(net.minecraftforge.eventbus.api.IEventBus bus){
        MENUS.register(bus);
        FoodVerification.register(CHANNEL);RecipeBooks.register();
        CHANNEL.registerMessage(0,Action.class,Action::write,Action::read,(packet,context)->{
            var ctx=context.get();
            if(ctx.getDirection()!=NetworkDirection.PLAY_TO_SERVER){ctx.setPacketHandled(true);return;}
            ctx.enqueueWork(()->{var player=ctx.getSender();if(player!=null && player.containerMenu instanceof Menu menu && packet.container()==menu.containerId)menu.act(player,packet);});ctx.setPacketHandled(true);
        });
    }
    @SubscribeEvent public static void start(ServerAboutToStartEvent event){
        try {
            Path file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-cooking.json");var gson=new GsonBuilder().setPrettyPrinting().create();
            if(!Files.exists(file))Files.writeString(file,gson.toJson(settings));
            var document=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if(!document.has("schema")){
                Path old=file.resolveSibling("harvesttrade-cooking.pre-P5.json");
                if(!Files.exists(old))Files.copy(file,old);
                if(document.get("maxPortions").getAsInt()==4)document.addProperty("maxPortions",64);
                document.addProperty("schema",2);Files.writeString(file,gson.toJson(document));
                com.mojang.logging.LogUtils.getLogger().info("Migrated cooking limits to P5; previous configuration retained in {}",old);
            }
            settings=gson.fromJson(document,Settings.class);
            Objects.requireNonNull(settings);settings=new Settings(4,settings.cycleTicks(),settings.greenWidth(),settings.yellowWidth(),settings.maxPortions(),settings.lagAllowanceTicks(),settings.timeoutTicks());
        }catch(Exception failure){throw new IllegalStateException("Invalid cooking configuration",failure);}
    }
    static String blockId(Level level,BlockPos pos){return String.valueOf(ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock()));}
    static boolean station(Level level,BlockPos pos){return Set.of("minecraft:crafting_table","farmersdelight:cutting_board","farmersdelight:cooking_pot").contains(blockId(level,pos));}
    static boolean heated(Level level,BlockPos pos){
        var heat=level.getBlockState(pos.below());
        boolean source=heat.is(net.minecraft.tags.BlockTags.create(ResourceLocation.tryParse("farmersdelight:heat_sources"))) || heat.is(Blocks.CAMPFIRE) || heat.is(Blocks.SOUL_CAMPFIRE);
        return source && (!heat.hasProperty(BlockStateProperties.LIT) || heat.getValue(BlockStateProperties.LIT));
    }
    public static List<Choice> choices(ServerPlayer player){
        try{return CulinaryLayouts.compile(player);}catch(RuntimeException invalid){com.mojang.logging.LogUtils.getLogger().error("Cooking layouts disabled: invalid active recipe or configuration",invalid);return List.of();}
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(event.getHand()!=InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown() || !event.getItemStack().isEmpty() || !station(event.getLevel(),event.getPos()))return;
        if(event.getEntity() instanceof ServerPlayer player){
            var choices=choices(player);if(choices.isEmpty())return;
            long token=player.getRandom().nextLong();BlockPos pos=event.getPos();
            NetworkHooks.openScreen(player,new SimpleMenuProvider((id,inv,p)->new Menu(id,inv,pos,token,choices,settings),Component.translatable("cooking.harvesttrade.title")),buf->{
                buf.writeBlockPos(pos);buf.writeLong(token);buf.writeUtf(new Gson().toJson(settings));buf.writeInt(choices.size());
                choices.forEach(choice->choice.write(buf));
            });
        }
        event.setCanceled(true);event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }
    public record Action(int container,long token,int sequence,int kind){
        void write(FriendlyByteBuf buf){buf.writeInt(container);buf.writeLong(token);buf.writeInt(sequence);buf.writeInt(kind);}
        static Action read(FriendlyByteBuf buf){return new Action(buf.readInt(),buf.readLong(),buf.readInt(),buf.readInt());}
    }
    public static final class Menu extends AbstractContainerMenu {
        public final List<Choice> choices;
        public final Settings config;
        public final long token;
        public int nextSequence;
        private final Player owner;
        private final BlockPos pos;
        private final Level level;
        private final Object equipment;
        private final String stationId;
        final SimpleContainer inputs=new SimpleContainer(9),output=new SimpleContainer(4);
        private final Deque<ItemStack> pending=new ArrayDeque<>();
        private boolean released;
        private final ContainerData data=new SimpleContainerData(31);
        private int expected;
        private long roundStart;
        private Recipe<?> activeRecipe;
        public Menu(int id,Inventory inventory,FriendlyByteBuf buf){this(id,inventory,buf.readBlockPos(),buf.readLong(),buf);}
        private Menu(int id,Inventory inventory,BlockPos pos,long token,FriendlyByteBuf buf){this(id,inventory,pos,token,readSettings(buf),buf);}
        private Menu(int id,Inventory inventory,BlockPos pos,long token,Settings settings,FriendlyByteBuf buf){this(id,inventory,pos,token,readChoices(buf),settings);}
        private static Settings readSettings(FriendlyByteBuf buf){return new Gson().fromJson(buf.readUtf(),Settings.class);}
        private static List<Choice> readChoices(FriendlyByteBuf buf){
            int size=buf.readInt();if(size<0 || size>4)throw new IllegalArgumentException("Invalid choices");List<Choice> rows=new ArrayList<>();for(int i=0;i<size;i++)rows.add(Choice.read(buf));return List.copyOf(rows);
        }

        public Menu(int id,Inventory inventory,BlockPos pos,long token,List<Choice> choices,Settings config){
            super(MENU.get(),id);this.owner=inventory.player;this.level=owner.level();this.pos=pos.immutable();this.token=token;this.choices=choices;this.config=config;equipment=level.getBlockEntity(pos);stationId=blockId(level,pos);
            data.set(0,-1);data.set(1,1);
            for(int index=0;index<9;index++){final int slot=index;addSlot(new Slot(inputs,index,35+index%3*20,43+index/3*20){
                @Override public boolean mayPlace(ItemStack stack){return state()!=1;}
                @Override public boolean mayPickup(Player player){return state()!=1;}
            });}
            for(int index=0;index<4;index++)addSlot(new Slot(output,index,222+index*20,62){@Override public boolean mayPlace(ItemStack stack){return false;}});
            for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inventory,col+row*9+9,79+col*18,147+row*18));
            for(int col=0;col<9;col++)addSlot(new Slot(inventory,col,79+col*18,203));
            addDataSlots(data);
        }
        public Choice choice(){return data.get(0)<0 || data.get(0)>=choices.size()?null:choices.get(data.get(0));}
        public int available(){return data.get(28);}
        public int mode(){return data.get(29);}
        public int chefLevel(){return data.get(11);}
        public int maxPortions(){return data.get(12);}
        public long chefXp(){return readLong(13);}
        public long earnedXp(){return readLong(17);}
        public int qualityIndex(){return data.get(21)-1;}
        public int chefProgress(){return data.get(22);}
        public long nextThreshold(){return readLong(23);}
        private long readLong(int offset){long value=0;for(int part=0;part<4;part++)value|=(data.get(offset+part)&65535L)<<(part*16);return value;}
        private void writeLong(int offset,long value){for(int part=0;part<4;part++)data.set(offset+part,(short)(value>>>(part*16)));}
        private int serverLimit(ServerPlayer player){return Math.min(config.maxPortions(),ChefProgress.limit(player));}
        private void refillOutput(){for(int slot=0;slot<4 && !pending.isEmpty();slot++)if(output.getItem(slot).isEmpty())output.setItem(slot,pending.removeFirst());}

        public int portions(){return data.get(1);}
        public int state(){return data.get(2);}
        public int hits(){return data.get(3);}
        public int accuracy(){return data.get(4);}
        public int message(){return data.get(5);}
        public long startTick(){long value=0;for(int part=0;part<4;part++)value|=(data.get(6+part)&65535L)<<(part*16);return value;}
        public int target(){return data.get(30);}
        private void newRound(){
            roundStart=level.getGameTime();for(int part=0;part<4;part++)data.set(6+part,(short)(roundStart>>>(part*16)));
            var persisted=owner.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            if(!persisted.contains("harvesttrade_target_seed"))persisted.putLong("harvesttrade_target_seed",new java.security.SecureRandom().nextLong());
            data.set(30,RoundTargets.center(persisted.getLong("harvesttrade_target_seed"),Math.addExact(persisted.getLong("harvesttrade_target_index"),hits()),config.yellowWidth()));
            owner.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
        }
        @Override public boolean stillValid(Player player){return !released && player==owner && player.isAlive() && !player.isSpectator() && player.level()==level && level.hasChunkAt(pos) && player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<=64 && stationId.equals(blockId(level,pos)) && equipment==level.getBlockEntity(pos);}
        @Override public ItemStack quickMoveStack(Player player,int slot){return ItemStack.EMPTY;}
        @Override public void removed(Player player){
            if(released)return;released=true;super.removed(player);
            if(!level.isClientSide){
                clearContainer(player,inputs);clearContainer(player,output);
                var queued=new SimpleContainer(pending.toArray(ItemStack[]::new));pending.clear();clearContainer(player,queued);data.set(2,0);
            }
        }
        private boolean known(ServerPlayer player,Choice choice){return MentorRules.knows(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG),String.valueOf(ForgeRegistries.ITEMS.getKey(choice.result().getItem())));}
        private int capacity(ServerPlayer player,Choice candidate){
            if(candidate==null || !candidate.equipment().contains(stationId) || candidate.pot() && !heated(level,pos) || !harvesttrade.production.ProductionControl.current(player.server.getRecipeManager(),candidate.source()))return 0;
            int[] counts=new int[9];boolean[] occupied=new boolean[9];
            for(int slot=0;slot<9;slot++){var ingredient=candidate.inputs().get(slot);var stack=inputs.getItem(slot);occupied[slot]=!ingredient.isEmpty();if(occupied[slot] && !ingredient.test(stack))return 0;counts[slot]=stack.getCount();}
            return LayoutRules.available(counts,occupied,candidate.result().getCount(),serverLimit(player));
        }
        private void detect(ServerPlayer player){
            if(state()==1 || state()==2 && (!output.isEmpty() || !pending.isEmpty()))return;
            if(state()==2)data.set(2,0);
            int found=-1,maximum=0;
            for(int i=0;i<choices.size();i++){int available=capacity(player,choices.get(i));if(available>0){if(found>=0){data.set(0,-1);data.set(28,0);data.set(5,4);return;}found=i;maximum=available;}}
            if(found!=data.get(0)){data.set(0,found);data.set(1,found<0?1:choices.get(found).result().getCount());}
            data.set(28,maximum);
            if(found>=0){int yield=choice().result().getCount();data.set(1,Math.max(yield,Math.min(portions(),maximum)/yield*yield));}
        }
        private boolean ready(ServerPlayer player){return choice()!=null && output.isEmpty() && pending.isEmpty() && capacity(player,choice())>=portions() && CookingMath.crafts(portions(),choice().result().getCount(),serverLimit(player))>0 && choice().source()==activeRecipe;}
        public void act(ServerPlayer player,Action packet){
            if(!player.server.isSameThread())throw new IllegalStateException("Cooking requires server thread");
            if(player.containerMenu!=this || packet.container()!=containerId || packet.kind()<0 || packet.kind()>6 || !CookingMath.request(token,expected,packet.token(),packet.sequence(),stillValid(player)))return;expected++;
            int kind=packet.kind();
            if(state()!=1)detect(player);
            if((kind==1 || kind==4 || kind==5) && state()!=1 && choice()!=null){
                int yield=choice().result().getCount(),limit=available();if(limit<yield)return;
                int next=kind==5?limit:portions()+(kind==4?-yield:yield);data.set(1,next>limit?yield:next<yield?limit:next);
            }
            if((kind==2 || kind==6) && state()!=1){
                activeRecipe=choice()==null?null:choice().source();if(!ready(player)){data.set(5,1);return;}
                data.set(2,1);data.set(3,0);data.set(4,0);data.set(10,0);data.set(21,0);writeLong(17,0);data.set(29,kind==6?0:1);data.set(5,0);newRound();if(kind==6){data.set(4,-1);finish(player);}
            }
            if(kind==3 && state()==1){
                long elapsed=level.getGameTime()-roundStart;if(elapsed<4 || elapsed>config.timeoutTicks())return;
                int score=CookingMath.score(Math.max(0,elapsed-config.lagAllowanceTicks()),config.cycleTicks(),target());
                data.set(10,data.get(10)+score);data.set(3,hits()+1);data.set(4,data.get(10)/hits());
                if(hits()>=4)finish(player);else newRound();
            }
            broadcastChanges();
        }
        private void finish(ServerPlayer player){
            if(!ready(player)){data.set(2,0);data.set(5,1);return;}
            int crafts=portions()/choice().result().getCount();
            List<ItemStack> remains=new ArrayList<>();
            for(int slot=0;slot<9;slot++){
                if(choice().inputs().get(slot).isEmpty())continue;
                var remainder=inputs.getItem(slot).getCraftingRemainingItem();
                if(!remainder.isEmpty())for(int unit=0;unit<crafts;unit++)remains.add(remainder.copy());
            }
            // Prepare every potentially failing calculation before changing any inventory or XP.
            var quality=mode()==0?CulinaryLayouts.normal(CookingRules.rank(ChefProgress.config,ChefProgress.xp(player))):CulinaryLayouts.careful(accuracy());
            var sealed=FoodProvenance.get(player.serverLevel()).seal(choice().result(),quality);
            var results=new ArrayList<ItemStack>();
            for(int count:CookingRules.stacks(portions(),sealed.getMaxStackSize()))results.add(sealed.copyWithCount(count));
            String product=String.valueOf(ForgeRegistries.ITEMS.getKey(sealed.getItem()));
            long awarded=ChefProgress.prepareAward(player,product,quality,portions(),mode()==0?CulinaryLayouts.config.normalXp():CulinaryLayouts.config.carefulXp());
            long newXp=CookingRules.add(ChefProgress.xp(player),awarded);
            long nextTargets=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong("harvesttrade_target_index");
            if(mode()!=0)nextTargets=RoundTargets.nextBatch(nextTargets);
            for(int slot=0;slot<9;slot++)if(!choice().inputs().get(slot).isEmpty())inputs.removeItem(slot,crafts);
            pending.addAll(results);refillOutput();
            ChefProgress.commit(player,newXp);writeLong(17,awarded);data.set(21,quality.ordinal()+1);
            data.set(2,2);data.set(5,2);
            for(var remainder:remains)player.getInventory().placeItemBackInInventory(remainder);
            var last=new net.minecraft.nbt.CompoundTag();last.putString("Recipe",choice().id());last.putInt("Accuracy",accuracy());last.putInt("Portions",portions());last.putLong("Tick",level.getGameTime());last.putString("Quality",quality.name());last.putString("Mode",mode()==0?"normal":"careful");last.putLong("AwardedMicroXp",awarded);
            var persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);persisted.put("harvesttrade_last_cooking",last);persisted.putLong("harvesttrade_target_index",nextTargets);player.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
            CulinaryKnowledge.discover(player,product);
        }
        @Override public void broadcastChanges(){
            if(!level.isClientSide && owner instanceof ServerPlayer player && !released){
                long xp=ChefProgress.xp(player);int rank=CookingRules.rank(ChefProgress.config,xp);
                data.set(11,rank);data.set(12,serverLimit(player));writeLong(13,xp);data.set(22,CookingRules.progress(ChefProgress.config,xp));
                writeLong(23,rank+1<ChefProgress.config.ranks().size()?ChefProgress.config.ranks().get(rank+1).xp()*CookingRules.XP_SCALE:0);
                refillOutput();detect(player);
            }
            if(!level.isClientSide && state()==1){
                if(!stillValid(owner) || level.getGameTime()-roundStart>config.timeoutTicks() || choice().pot() && !heated(level,pos)){data.set(2,0);data.set(5,3);}
            }
            super.broadcastChanges();
        }
    }
}
