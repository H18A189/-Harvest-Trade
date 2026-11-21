package harvesttrade.cooking;
public final class CookingMathTest {
    public static void main(String[] args){
        check(CookingMath.crafts(4,2,4)==2);check(CookingMath.crafts(3,2,4)==0);check(CookingMath.crafts(5,1,4)==0);
        check(CookingMath.score(10,40)==100);check(CookingMath.score(0,40)==0);check(CookingMath.score(5,40)==50);
        check(CookingMath.pointer(20,40)==1000);check(CookingMath.pointer(40,40)==0);
        check(CookingMath.request(10,0,10,0,true));check(!CookingMath.request(10,1,10,0,true));check(!CookingMath.request(10,0,11,0,true));check(!CookingMath.request(10,0,10,0,false));
        System.out.println("P4_MATH PASS checks=12");
    }
    static void check(boolean result){if(!result)throw new AssertionError("P4 math");}
}
