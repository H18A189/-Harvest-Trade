package harvesttrade.mentor;

import com.google.gson.*;
import harvesttrade.core.HarvestTrade;
import java.nio.file.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid=HarvestTrade.MOD_ID)
public final class Mentor {
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS, "harvesttrade");
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS, "harvesttrade");
    public static final DeferredRegister<PoiType> POIS=DeferredRegister.create(ForgeRegistries.POI_TYPES, "harvesttrade");
    public static final DeferredRegister<VillagerProfession> JOBS=DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, "harvesttrade");
    public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES, "harvesttrade");
    public static final RegistryObject<Block> DESK=BLOCKS.register("mentor_desk", () -> new Block(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));
    public static final RegistryObject<Item> DESK_ITEM=ITEMS.register("mentor_desk", () -> new BlockItem(DESK.get(),new Item.Properties()));
    public static final RegistryObject<Item> BOOK=ITEMS.register("cookbook", Cookbook::new);
    public static final RegistryObject<PoiType> POI=POIS.register("mentor", () -> new PoiType(Set.copyOf(DESK.get().getStateDefinition().getPossibleStates()),1,1));
    public static final RegistryObject<PoiType> STOVE_POI=POIS.register("mentor_stove", () -> new PoiType(stoveStates(),1,1));
    public static final RegistryObject<VillagerProfession> JOB=JOBS.register("chef_mentor", () -> new VillagerProfession("chef_mentor", Mentor::isMentorPoi, Mentor::isMentorPoi, com.google.common.collect.ImmutableSet.of(),com.google.common.collect.ImmutableSet.of(),SoundEvents.VILLAGER_WORK_LIBRARIAN));
    public static final RegistryObject<MenuType<Menu>> MENU=MENUS.register("mentor", () -> IForgeMenuType.create(Menu::new));
    public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation("harvesttrade","mentor"), () -> "2", "2"::equals,"2"::equals);
    public record Offer(String id, String title, String description, List<String> recipes, long microcoins, String icon, String tab, int quantity) {
        public Offer(String id,String title,String description,List<String> recipes,long microcoins,String icon,String tab) {
            this(id,title,description,recipes,microcoins,icon,tab,1);
        }
    }
    public static List<Offer> offers=List.of();
    private static final List<String> STARTERS=List.of("farmersdelight:egg_sandwich","farmersdelight:mixed_salad");

    private static Set<net.minecraft.world.level.block.state.BlockState> stoveStates() {
        var id=ResourceLocation.tryParse("farmersdelight:stove");
        return ForgeRegistries.BLOCKS.containsKey(id)?Set.copyOf(ForgeRegistries.BLOCKS.getValue(id).getStateDefinition().getPossibleStates()):Set.of();
    }
    public static boolean isMentorPoi(net.minecraft.core.Holder<PoiType> poi){return poi.is(POI.getKey()) || poi.is(STOVE_POI.getKey());}
    public static boolean isWorkstation(net.minecraft.world.level.block.state.BlockState state){return state.is(DESK.get()) || stoveStates().contains(state);}

    public static void register(net.minecraftforge.eventbus.api.IEventBus bus) {
        BLOCKS.register(bus);ITEMS.register(bus);POIS.register(bus);JOBS.register(bus);MENUS.register(bus);
        harvesttrade.economy.food.FoodTrading.register();
        CHANNEL.registerMessage(0, Buy.class, Buy::write, Buy::read, (packet, context) -> {
            var ctx=context.get();
            if(ctx.getDirection()!=NetworkDirection.PLAY_TO_SERVER) {ctx.setPacketHandled(true);return;}
            ctx.enqueueWork(() -> {var player=ctx.getSender();if(player!=null && player.containerMenu instanceof Menu menu) menu.buy(player,packet);});
            ctx.setPacketHandled(true);
        });
    }

    @SubscribeEvent public static void start(ServerAboutToStartEvent event) {
        harvesttrade.economy.food.FoodTrading.load();
        Path file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-mentor.json");
        try {
            Gson gson=new GsonBuilder().setPrettyPrinting().create();
            if(!Files.exists(file)) Files.writeString(file,gson.toJson(List.of(
                new Offer("egg","offer.harvesttrade.egg","offer.harvesttrade.starter",List.of("farmersdelight:egg_sandwich"),0,"farmersdelight:egg_sandwich","recipes"),
                new Offer("salad","offer.harvesttrade.salad","offer.harvesttrade.starter",List.of("farmersdelight:mixed_salad"),0,"farmersdelight:mixed_salad","recipes"),
                new Offer("chicken","offer.harvesttrade.chicken","offer.harvesttrade.single",List.of("farmersdelight:chicken_sandwich"),700000,"farmersdelight:chicken_sandwich","recipes"),
                new Offer("beef","offer.harvesttrade.beef","offer.harvesttrade.single",List.of("farmersdelight:beef_stew"),1200000,"farmersdelight:beef_stew","recipes"),
                new Offer("beginner","offer.harvesttrade.beginner","offer.harvesttrade.bundle",List.of("farmersdelight:chicken_sandwich","farmersdelight:beef_stew"),1710000,"minecraft:book","recipes"),
                new Offer("bowls","item.minecraft.bowl","offer.harvesttrade.p3",List.of(),10000,"minecraft:bowl","supplies",16),
                new Offer("board","block.farmersdelight.cutting_board","offer.harvesttrade.p3",List.of(),200000,"farmersdelight:cutting_board","supplies"),
                new Offer("skillet","block.farmersdelight.skillet","offer.harvesttrade.p3",List.of(),350000,"farmersdelight:skillet","supplies"),
                new Offer("pot","block.farmersdelight.cooking_pot","offer.harvesttrade.p3",List.of(),800000,"farmersdelight:cooking_pot","supplies"),
                new Offer("stove","block.farmersdelight.stove","offer.harvesttrade.p3",List.of(),1000000,"farmersdelight:stove","supplies"),
                new Offer("keg","block.brewinandchewin.keg","offer.harvesttrade.p3",List.of(),1500000,"brewinandchewin:keg","supplies"))));
            List<Offer> configured=new ArrayList<>(Arrays.asList(gson.fromJson(Files.readString(file),Offer[].class)));
            Offer bowls=configured.stream().filter(row -> row.id().equals("bowls") && row.icon().equals("minecraft:bowl") && row.quantity()==16).findFirst().orElse(null);
            if(bowls!=null) for(int multiplier:new int[]{2,4}) {
                String id="bowls"+(16*multiplier);
                if(configured.stream().noneMatch(row -> row.id().equals(id))) configured.add(configured.indexOf(bowls)+1,
                    new Offer(id,bowls.title(),bowls.description(),List.of(),Math.multiplyExact(bowls.microcoins(),multiplier),bowls.icon(),"supplies",16*multiplier));
            }
            for(String region:harvesttrade.encyclopedia.Encyclopedias.REGIONS){String id=region+"_encyclopedia";if(configured.size()<64 && configured.stream().noneMatch(row->row.id().equals(id)))configured.add(new Offer(id,"item.harvesttrade."+id,"encyclopedia.harvesttrade.spare",List.of(),50000,"harvesttrade:"+id,"supplies",1));}
            offers=validate(configured);
            Files.writeString(file,gson.toJson(offers));
        } catch(Exception failure) {offers=List.of();com.mojang.logging.LogUtils.getLogger().error("Mentor catalog disabled: invalid configuration",failure);}
    }

    public static List<Offer> validate(List<Offer> source) {
        if(source.size()>64) throw new IllegalArgumentException("Too many offers");
        Set<String> ids=new HashSet<>();
        for(var offer:source) {
            if(offer==null || offer.id()==null || !ids.add(offer.id()) || offer.microcoins()<0 || offer.microcoins()>1000000000L || offer.quantity()<1 || offer.quantity()>64
                    || offer.recipes()==null || offer.recipes().size()>32 || !Set.of("recipes","supplies").contains(offer.tab())
                    || ResourceLocation.tryParse(offer.icon())==null || offer.title()==null || offer.description()==null
                    || (offer.tab().equals("recipes") && offer.recipes().isEmpty())) throw new IllegalArgumentException("Invalid offer");
            if(offer.recipes().stream().anyMatch(id -> ResourceLocation.tryParse(id)==null)) throw new IllegalArgumentException("Invalid recipe family");
            if(offer.microcoins()==0 && !STARTERS.containsAll(offer.recipes()))throw new IllegalArgumentException("Only starters may be free");
        }
        return List.copyOf(source);
    }

    static boolean available(ServerPlayer player, Offer offer) {
        if(offer.tab().equals("supplies"))return ForgeRegistries.ITEMS.containsKey(ResourceLocation.tryParse(offer.icon()));
        return offer.recipes().stream().allMatch(id -> {
            var key=ResourceLocation.tryParse(id);
            if(!ForgeRegistries.ITEMS.containsKey(key)) return false;
            var item=ForgeRegistries.ITEMS.getValue(key);
            return harvesttrade.production.ProductionControl.sourceRecipes(player.server.getRecipeManager()).stream().anyMatch(recipe -> {
                try { return recipe.getResultItem(player.server.registryAccess()).is(item); }
                catch (RuntimeException unsupported) { return false; }
            });
        });
    }

    static boolean access(ServerPlayer player, Villager villager) {
        if(villager.getVillagerData().getProfession()!=JOB.get())return TraderAdapters.access(player,villager);
        if(!villager.isAlive() || villager.isBaby() || villager.isSleeping() || villager.getVillagerData().getProfession()!=JOB.get()
                || !player.isAlive() || player.isSpectator() || player.level()!=villager.level() || player.distanceToSqr(villager)>64) return false;
        return villager.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(pos -> pos.dimension().equals(player.level().dimension())
                && player.serverLevel().hasChunkAt(pos.pos()) && isWorkstation(player.serverLevel().getBlockState(pos.pos()))).isPresent();
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if(!(event.getTarget() instanceof Villager villager) || villager.getVillagerData().getProfession()!=JOB.get() && TraderAdapters.profile(villager)==null) return;
        if(event.getHand()!=InteractionHand.MAIN_HAND){event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);return;}
        if(event.getEntity() instanceof ServerPlayer player && access(player,villager)) {
            var profile=TraderAdapters.profile(villager);
            List<Offer> visible=(profile==null?offers:profile.offers()).stream().filter(row -> row.tab().equals("supplies") && available(player,row)).toList();
            long token=player.getRandom().nextLong();
            NetworkHooks.openScreen(player,new SimpleMenuProvider((id,inv,p) -> new Menu(id,inv,villager,token,visible),profile==null?Component.translatable("menu.harvesttrade.mentor"):villager.getDisplayName()),buf -> {
                buf.writeLong(token); buf.writeUtf(new Gson().toJson(visible),100000);buf.writeBoolean(profile==null);
            });
        } else if(event.getEntity() instanceof ServerPlayer player && TraderAdapters.profile(villager)!=null)player.displayClientMessage(Component.translatable("trader.harvesttrade.no_market"),true);
        event.setCanceled(true);event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    public static boolean knows(CompoundTag persisted,String family) {return MentorRules.knows(persisted,family);}
    public static void learn(CompoundTag persisted,List<String> families) {MentorRules.learn(persisted,families);}
    public static byte[] sign(byte[] secret,String id,List<String> recipes) {return MentorRules.sign(secret,id,recipes);}
    public static final class Secret extends SavedData {
        byte[] key=new byte[32];
        public Secret(){new java.security.SecureRandom().nextBytes(key);setDirty();}
        static Secret load(CompoundTag tag){Secret secret=new Secret();secret.key=tag.getByteArray("Key");if(secret.key.length!=32)throw new IllegalStateException("Invalid cookbook signing key");return secret;}
        @Override public CompoundTag save(CompoundTag tag){tag.putByteArray("Key",key);return tag;}
        static Secret get(ServerPlayer player){return player.server.overworld().getDataStorage().computeIfAbsent(Secret::load,Secret::new,"harvesttrade_cookbook_key");}
    }
    static ItemStack book(ServerPlayer player,Offer offer) {
        ItemStack stack=new ItemStack(BOOK.get());var tag=stack.getOrCreateTag();tag.putString("Offer",offer.id());
        ListTag ids=new ListTag();offer.recipes().forEach(id -> ids.add(StringTag.valueOf(id)));tag.put("Recipes",ids);
        tag.putByteArray("Signature",sign(Secret.get(player).key,offer.id(),offer.recipes()));
        stack.setHoverName(Component.translatable(offer.title()));return stack;
    }
    public static final class Cookbook extends Item {
        Cookbook(){super(new Item.Properties().stacksTo(1));}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player user,InteractionHand hand) {
            ItemStack stack=user.getItemInHand(hand);
            if(user instanceof ServerPlayer player) {
                var tag=stack.getOrCreateTag();List<String> ids=tag.getList("Recipes",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
                var offer=offers.stream().filter(entry -> entry.id().equals(tag.getString("Offer")) && entry.recipes().equals(ids)).findFirst();
                if(offer.isPresent() && !ids.isEmpty() && available(player,offer.get()) && MessageDigest.isEqual(tag.getByteArray("Signature"),sign(Secret.get(player).key,tag.getString("Offer"),ids))) {
                    var persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);var known=ids.stream().filter(id->knows(persisted,id)).toList();
                    if(known.isEmpty())player.displayClientMessage(Component.translatable("knowledge.harvesttrade.legacy_book"),true);
                    else harvesttrade.cooking.RecipeBooks.open(player,known);
                } else player.displayClientMessage(Component.translatable("mentor.harvesttrade.invalid"),true);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
    public record Buy(int container,long token,int sequence,int row) {
        void write(FriendlyByteBuf buf){buf.writeInt(container);buf.writeLong(token);buf.writeInt(sequence);buf.writeInt(row);}
        static Buy read(FriendlyByteBuf buf){return new Buy(buf.readInt(),buf.readLong(),buf.readInt(),buf.readInt());}
    }
    public static final class Menu extends AbstractContainerMenu {
        public final List<Offer> rows;
        public final long token;
        private final Player owner;
        private final Villager villager;
        private final VillagerProfession profession;
        private final TraderAdapters.Binding binding;
        public int nextSequence;
        public final boolean culinarian;
        public final harvesttrade.economy.food.FoodTrading.Session food;
        public harvesttrade.economy.food.FoodTrading.State foodState;
        private int expected;
        private final ContainerData data;
        public Menu(int id,Inventory inventory,FriendlyByteBuf buf){this(id,inventory,null,buf.readLong(),Arrays.asList(new Gson().fromJson(buf.readUtf(100000),Offer[].class)),buf.readBoolean());}
        Menu(int id,Inventory inventory,Villager villager,long token){this(id,inventory,villager,token,offers,true);}
        private Menu(int id,Inventory inventory,Villager villager,long token,List<Offer> rows){this(id,inventory,villager,token,rows,villager.getVillagerData().getProfession()==JOB.get());}
        private Menu(int id,Inventory inventory,Villager villager,long token,List<Offer> rows,boolean culinarian){super(MENU.get(),id);this.rows=List.copyOf(rows);this.token=token;this.owner=inventory.player;this.villager=villager;this.profession=villager==null?null:villager.getVillagerData().getProfession();this.culinarian=culinarian;this.binding=villager!=null?TraderAdapters.binding((net.minecraft.server.level.ServerLevel)inventory.player.level(),villager):null;data=new SimpleContainerData(6+rows.size());addDataSlots(data);this.food=culinarian&&inventory.player instanceof ServerPlayer server?new harvesttrade.economy.food.FoodTrading.Session(this,server):null;}
        @Override public boolean stillValid(Player player){
            if(player!=owner)return false;
            if(player.level().isClientSide)return true;
            return player instanceof ServerPlayer server && villager!=null && villager.getVillagerData().getProfession()==profession && access(server,villager)
                    && (binding==null || binding.equals(TraderAdapters.binding(server.serverLevel(),villager)));
        }
        @Override public ItemStack quickMoveStack(Player player,int slot){return ItemStack.EMPTY;}
        public BlockPos foodDesk(){return binding==null?null:binding.market();}
        public boolean foodAccess(ServerPlayer player,BlockPos desk){return culinarian && desk!=null && binding!=null && desk.equals(binding.market()) && player.containerMenu==this && !player.hasDisconnected() && stillValid(player);}
        public boolean authorize(ServerPlayer player,int container,long requestToken,int sequence){
            if(!player.server.isSameThread())throw new IllegalStateException("Trade requires server thread");
            if(player.containerMenu!=this||player.hasDisconnected()||expected==Integer.MAX_VALUE||!MentorRules.sessionMatches(containerId,token,expected,container,requestToken,sequence,stillValid(player)))return false;expected++;return true;
        }
        @Override public void removed(Player player){if(food!=null)food.close();super.removed(player);}
        public int status(){return data.get(5);}
        public int rowStatus(int index){return data.get(6+index);}
        public String balance(){long coins=0;for(int part=0;part<4;part++) coins|=(data.get(part)&65535L)<<(part*16);return coins+String.format(java.util.Locale.ROOT,".%04d",data.get(4)&65535);}
        @Override public void broadcastChanges(){
            if(owner instanceof ServerPlayer player){var persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);long balance=persisted.getLong("harvesttrade_test_wallet");for(int part=0;part<4;part++)data.set(part,(short)(balance>>>(part*16)));data.set(4,persisted.getInt("harvesttrade_wallet_remainder"));
                for(int index=0;index<rows.size();index++){var row=rows.get(index);data.set(6+index,!available(player,row)?0:row.tab().equals("supplies")?1:row.recipes().stream().allMatch(id -> knows(persisted,id))?2:1);}}
            super.broadcastChanges();if(food!=null)food.refresh(false);
        }
        void buy(ServerPlayer player,Buy packet){
            if(!player.server.isSameThread())throw new IllegalStateException("Purchases require server thread");
            if(!authorize(player,packet.container(),packet.token(),packet.sequence()))return;
            if(packet.row()<0 || packet.row()>=rows.size()){data.set(5,4);broadcastChanges();return;}
            var row=rows.get(packet.row());
            if(!row.tab().equals("supplies") || row.microcoins()==0 || !available(player,row)){data.set(5,4);broadcastChanges();return;}
            ItemStack stack=row.tab().equals("recipes")?book(player,row):new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(row.icon())));
            int quantity=row.tab().equals("recipes")?1:row.quantity();
            var before=harvesttrade.trading.PlayerTradeTransaction.snapshot(player);
            var after=harvesttrade.trading.PlayerTradeTransaction.insert(player,before,stack,quantity);
            if(after==null){data.set(5,3);broadcastChanges();return;}
            harvesttrade.currency.CurrencyAdapter currency = new harvesttrade.currency.TestWalletCurrency();
            boolean bought=harvesttrade.trading.PlayerTradeTransaction.commit(player,before,after,()->currency.tryDebitMicrocoins(player,row.microcoins()));
            data.set(5,bought?1:2);broadcastChanges();
        }
    }
    public static long[] debit(long coins,int fraction,long price){return MentorRules.debit(coins,fraction,price);}
}
