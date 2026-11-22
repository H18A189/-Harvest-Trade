package harvesttrade.client;

public final class ProfessionLabelRulesTest {
    public static void main(String[] args){int checks=0;
        for(String id:new String[]{"harvesttrade:crop_buyer","harvesttrade:chef_mentor"}){
            for(int d=0;d<=24;d++){if(!ProfessionLabelRules.visible(true,id,false,d*d))throw new AssertionError("label range");checks++;}
            for(double d:new double[]{576.01,625,Double.NaN,Double.POSITIVE_INFINITY,-1}){if(ProfessionLabelRules.visible(true,id,false,d))throw new AssertionError("out of range");checks++;}
            if(ProfessionLabelRules.visible(false,id,false,1) || ProfessionLabelRules.visible(true,id,true,1))throw new AssertionError("config/invisibility");checks+=2;
        }
        for(String id:new String[]{"minecraft:farmer","minecraft:librarian","minecraft:none","harvesttrade:innkeeper"}){if(ProfessionLabelRules.visible(true,id,false,1))throw new AssertionError("ordinary/unimplemented profession");checks++;}
        System.out.println("LABELS29 PASS checks="+checks);
    }
}
