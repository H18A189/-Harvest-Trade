package harvesttrade.cooking;

import harvesttrade.economy.food.FoodMarket;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

/** Stable world-bound attestation: no player, count, timestamp or batch id in the item tag. */
public final class FoodProvenance extends SavedData {
    public static final String TAG="harvesttrade_food";
    private byte[] key;
    public FoodProvenance(){key=new byte[32];new SecureRandom().nextBytes(key);setDirty();}
    private static FoodProvenance load(CompoundTag tag){
        var data=new FoodProvenance();data.key=tag.getByteArray("Key");
        if(tag.getInt("Schema")!=1 || data.key.length!=32)throw new IllegalStateException("Invalid food provenance key; restore world backup");return data;
    }
    public static FoodProvenance get(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Food proof requires the server thread");
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FoodProvenance::load,FoodProvenance::new,"harvesttrade_food_provenance");
    }
    @Override public CompoundTag save(CompoundTag tag){tag.putInt("Schema",1);tag.putByteArray("Key",key);return tag;}
    public static Optional<FoodMarket.Product> product(ItemStack stack){return Arrays.stream(FoodMarket.Product.values()).filter(p->p.id.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())))).findFirst();}
    private static CompoundTag unsigned(ItemStack stack){
        var tag=stack.getTag()==null?new CompoundTag():stack.getTag().copy();
        if(tag.contains(TAG,Tag.TAG_COMPOUND)){var proof=tag.getCompound(TAG);proof.remove("Signature");tag.put(TAG,proof);}return tag;
    }
    // Canonical recursive representation, independent of CompoundTag insertion order.
    private static String canonical(Tag tag){
        if(tag instanceof CompoundTag compound){var keys=new TreeSet<>(compound.getAllKeys());var text=new StringBuilder("{");for(String name:keys)text.append(StringTag.quoteAndEscape(name)).append(':').append(canonical(compound.get(name))).append(';');return text.append('}').toString();}
        if(tag instanceof ListTag list){var text=new StringBuilder("[");for(var entry:list)text.append(canonical(entry)).append(';');return text.append(']').toString();}
        return tag.getId()+":"+tag.toString();
    }
    public ItemStack seal(ItemStack prototype,FoodMarket.Quality quality){
        if(prototype.isEmpty() || product(prototype).isEmpty())throw new IllegalArgumentException("Only pilot food can receive manual provenance");
        var stack=prototype.copy();var proof=new CompoundTag();proof.putInt("Schema",1);proof.putString("Source","manual");proof.putString("Quality",quality.name());stack.getOrCreateTag().put(TAG,proof);
        proof.putByteArray("Signature",CookingRules.signature(key,String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())),canonical(unsigned(stack))));return stack;
    }
    /** Found food is edible but never tradeable. Works for non-pilot food too. */
    public ItemStack sealWorldLoot(ItemStack prototype){
        if(prototype.isEmpty() || !prototype.isEdible())throw new IllegalArgumentException("Only actual food can receive world-loot provenance");
        var stack=prototype.copy();var proof=new CompoundTag();proof.putInt("Schema",1);proof.putString("Source","world_loot");stack.getOrCreateTag().put(TAG,proof);
        proof.putByteArray("Signature",CookingRules.signature(key,String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())),canonical(unsigned(stack))));return stack;
    }
    public boolean isVerifiedWorldLoot(ItemStack stack){
        if(stack.isEmpty() || stack.getTag()==null || !stack.getTag().contains(TAG,Tag.TAG_COMPOUND))return false;
        var proof=stack.getTag().getCompound(TAG);
        return proof.getInt("Schema")==1 && proof.getString("Source").equals("world_loot") && !proof.contains("Quality") && proof.getByteArray("Signature").length==32
            && CookingRules.signatureMatches(key,String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())),canonical(unsigned(stack)),proof.getByteArray("Signature"));
    }
    public Optional<FoodMarket.Quality> verify(ItemStack stack){
        if(stack.isEmpty() || product(stack).isEmpty() || stack.getTag()==null || !stack.getTag().contains(TAG,Tag.TAG_COMPOUND))return Optional.empty();
        var proof=stack.getTag().getCompound(TAG);
        if(proof.getInt("Schema")!=1 || !proof.getString("Source").equals("manual") || proof.getByteArray("Signature").length!=32)return Optional.empty();
        try{
            var quality=FoodMarket.Quality.valueOf(proof.getString("Quality"));
            return CookingRules.signatureMatches(key,String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())),canonical(unsigned(stack)),proof.getByteArray("Signature"))?Optional.of(quality):Optional.empty();
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
    public enum Origin { MANUAL, ALLOWED_AUTOMATIC, UNCONFIRMED, INVALID, WORLD_LOOT }
    public record Assessment(Origin origin,Optional<FoodMarket.Quality> quality) {
        public boolean eligibleForFutureTrade(){return origin==Origin.MANUAL && quality.isPresent();}
    }
    /** External C is a server policy for this item ID, not a claim about a particular machine. */
    public Assessment assess(ItemStack stack){
        if(stack.isEmpty())return new Assessment(Origin.UNCONFIRMED,Optional.empty());
        if(stack.getTag()!=null && stack.getTag().contains(TAG)){
            if(isVerifiedWorldLoot(stack))return new Assessment(Origin.WORLD_LOOT,Optional.empty());
            var manual=verify(stack);
            return manual.isPresent()?new Assessment(Origin.MANUAL,manual):new Assessment(Origin.INVALID,Optional.empty());
        }
        if(product(stack).isEmpty())return new Assessment(Origin.UNCONFIRMED,Optional.empty());
        if(harvesttrade.production.ProductionControl.config.externalAllowed(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()))))return new Assessment(Origin.ALLOWED_AUTOMATIC,Optional.of(FoodMarket.Quality.C));
        return new Assessment(Origin.UNCONFIRMED,Optional.empty());
    }
    public Optional<FoodMarket.Quality> tradeQuality(ItemStack stack){var assessment=assess(stack);return assessment.eligibleForFutureTrade()?assessment.quality():Optional.empty();}
    public static String fingerprint(ItemStack stack){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()))+"\n"+canonical(stack.getTag()==null?new CompoundTag():stack.getTag())).getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException failure){throw new IllegalStateException(failure);}
    }
}
