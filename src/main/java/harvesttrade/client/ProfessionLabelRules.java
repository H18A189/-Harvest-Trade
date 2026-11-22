package harvesttrade.client;

/** Pure presentation rules; never writes entity names or persistent data. */
public final class ProfessionLabelRules {
    public static String key(String id){return switch(id){case "harvesttrade:crop_buyer"->"label.harvesttrade.crop_buyer";case "harvesttrade:chef_mentor"->"label.harvesttrade.chef_mentor";default->"";};}
    public static int color(String id){return id.equals("harvesttrade:crop_buyer")?0xc6ad66:0xb8d894;}
    public static boolean visible(boolean enabled,String id,boolean invisible,double squaredDistance){return enabled && !key(id).isEmpty() && !invisible && squaredDistance>=0 && squaredDistance<=24*24;}
    private ProfessionLabelRules() { }
}
