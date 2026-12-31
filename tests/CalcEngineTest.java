package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;

/** JVM self-tests: javac CalcEngine.java CalcEngineTest.java && java ...CalcEngineTest */
public class CalcEngineTest {
    static int passed=0, failed=0;
    static void eq(String expr, boolean deg, String expected){
        try{
            String got=CalcEngine.format(CalcEngine.eval(expr,deg));
            // compare numerically for decimal expectations
            boolean ok;
            try{ok=new BigDecimal(got).compareTo(new BigDecimal(expected))==0;}
            catch(Exception e){ok=got.equals(expected);}
            if(ok)passed++;else{failed++;System.out.println("FAIL "+expr+" = "+got+" expected "+expected);}
        }catch(Exception e){failed++;System.out.println("FAIL "+expr+" threw "+e.getMessage()+" expected "+expected);}
    }
    static void approx(String expr, boolean deg, double expected, double tol){
        try{
            double got=CalcEngine.eval(expr,deg).doubleValue();
            if(Math.abs(got-expected)<=tol)passed++;
            else{failed++;System.out.println("FAIL "+expr+" = "+got+" expected ~"+expected);}
        }catch(Exception e){failed++;System.out.println("FAIL "+expr+" threw "+e.getMessage());}
    }
    static void err(String expr){
        try{CalcEngine.eval(expr,true);failed++;System.out.println("FAIL "+expr+" should error");}
        catch(Exception e){passed++;}
    }
    static void approxD(String name,double got,double expected,double tol){
        if(Math.abs(got-expected)<=tol)passed++;
        else{failed++;System.out.println("FAIL "+name+" = "+got+" expected ~"+expected);}
    }
    static void isTrue(String name,boolean cond){
        if(cond)passed++;else{failed++;System.out.println("FAIL "+name);}
    }
    public static void main(String[] args){
        // basic + precedence + parentheses
        eq("2+3",true,"5"); eq("2+3×4",true,"14"); eq("(2+3)×4",true,"20");
        eq("10÷4",true,"2.5"); eq("10-2-3",true,"5"); eq("100÷10÷2",true,"5");
        eq("0.1+0.2",true,"0.3"); // BigDecimal exact, not 0.30000000000000004
        eq("1÷3×3",true,"1"); eq("-5+3",true,"-2"); eq("5×-3",true,"-15");
        eq("--5",true,"5"); eq("2(3+4)",true,"14"); eq("(1+1)(2+2)",true,"8");
        approx("3π",true,3*Math.PI,1e-9);
        approx("1/2π",true,Math.PI/2,1e-12); // left-assoc implied ×
        // power
        eq("2^10",true,"1024"); eq("2^3^2",true,"512"); eq("-2^2",true,"-4");
        eq("(-2)^2",true,"4"); eq("2^-2",true,"0.25"); eq("5^0",true,"1");
        approx("9^0.5",true,3,1e-12); eq("10^20",true,"1E20");
        // percent
        eq("50%",true,"0.5"); eq("200+10%",true,"220"); eq("200-10%",true,"180");
        eq("200×10%",true,"20"); eq("80+25%+10%",true,"110");
        // factorial
        eq("0!",true,"1"); eq("5!",true,"120"); eq("20!",true,"2432902008176640000");
        approx("0.5!",true,Math.sqrt(Math.PI)/2,1e-9);
        // scientific DEG
        eq("sin(30)",true,"0.5"); eq("cos(60)",true,"0.5"); approx("tan(45)",true,1,1e-12);
        eq("sin(180)",true,"0"); eq("cos(0)",true,"1");
        eq("sin⁻¹(1)",true,"90"); approx("cos⁻¹(0.5)",true,60,1e-9);
        approx("tan⁻¹(1)",true,45,1e-9);
        // scientific RAD
        approx("sin(π/2)",false,1,1e-12); approx("cos(π)",false,-1,1e-12);
        approx("sin⁻¹(1)",false,Math.PI/2,1e-12);
        // log/root/abs
        eq("log(1000)",true,"3"); approx("ln(e)",true,1,1e-12);
        eq("√(144)",true,"12"); eq("√9+1",true,"4"); eq("abs(-7)",true,"7");
        approx("log(2)",true,0.3010299956639812,1e-12);
        // ANS + constants
        isTrue("ANS",CalcEngine.eval("ANS×2",true,new BigDecimal("21")).compareTo(new BigDecimal("42"))==0);
        approx("e",true,Math.E,1e-12);
        // errors must error, never fake a result
        err("1÷0"); err("√(-1)"); err("log(0)"); err("log(-5)"); err("sin⁻¹(2)");
        err("tan(90)"); err("(2+3"); err("2+"); err(""); err("2..3"); err("foo(1)");
        err("(-1)!"); err("171!");
        // format
        isTrue("fmt 0",CalcEngine.format(BigDecimal.ZERO).equals("0"));
        isTrue("fmt strip",CalcEngine.format(new BigDecimal("2.500")).equals("2.5"));
        // finance
        approxD("emi 0%",CalcEngine.emi(12000,0,12),1000,1e-9);
        approxD("emi",CalcEngine.emi(100000,12,12),8884.88,0.01);
        approxD("simple",CalcEngine.simpleInterest(10000,10,2),2000,1e-9);
        approxD("compound",CalcEngine.compoundAmount(10000,10,2,1),12100,1e-6);
        approxD("discount",CalcEngine.discountPrice(1000,25),750,1e-9);
        approxD("profit",CalcEngine.profitPct(80,100),25,1e-9);
        approxD("loss",CalcEngine.profitPct(100,80),-20,1e-9);
        approxD("zakat due",CalcEngine.zakat(100000,50000),2500,1e-9);
        approxD("zakat below nisab",CalcEngine.zakat(40000,50000),0,1e-9);
        approxD("vat add",CalcEngine.vatAdd(100,15),115,1e-9);
        approxD("vat remove",CalcEngine.vatRemove(115,15),100,1e-9);
        approxD("currency roundtrip",
            CalcEngine.convertCurrency(CalcEngine.convertCurrency(100,0,1,CalcEngine.RATES_PER_USD),1,0,CalcEngine.RATES_PER_USD),100,1e-9);
        // health
        approxD("bmi",CalcEngine.bmi(70,175),22.857,0.001);
        isTrue("bmi cat",CalcEngine.bmiCategory(22.857).equals("Normal"));
        isTrue("bmi cat under",CalcEngine.bmiCategory(17).equals("Underweight"));
        approxD("bmr male",CalcEngine.bmr(true,70,175,30),1648.75,1e-9);
        approxD("bmr female",CalcEngine.bmr(false,60,160,30),1289,1e-9);
        // converters (exact definitions)
        approxD("mile->km",CalcEngine.convertUnit(0,1,7,3),1.609344,1e-9);
        approxD("inch->cm",CalcEngine.convertUnit(0,1,4,1),2.54,1e-9);
        approxD("lb->kg",CalcEngine.convertUnit(1,1,5,2),0.45359237,1e-9);
        approxD("100C->F",CalcEngine.convertUnit(2,100,0,1),212,1e-9);
        approxD("32F->C",CalcEngine.convertUnit(2,32,1,0),0,1e-9);
        approxD("0C->K",CalcEngine.convertUnit(2,0,0,2),273.15,1e-9);
        approxD("-40C->F",CalcEngine.convertUnit(2,-40,0,1),-40,1e-9);
        approxD("acre->m2",CalcEngine.convertUnit(3,1,3,1),4046.8564224,1e-6);
        approxD("gallon->litre",CalcEngine.convertUnit(4,1,3,1),3.785411784,1e-9);
        approxD("kmh->ms",CalcEngine.convertUnit(5,36,1,0),10,1e-9);
        approxD("day->hour",CalcEngine.convertUnit(6,1,3,2),24,1e-9);
        // math tools
        isTrue("gcd",CalcEngine.gcd(48,36)==12);
        isTrue("lcm",CalcEngine.lcm(4,6)==12);
        isTrue("prime 97",CalcEngine.isPrime(97));
        isTrue("not prime 91",!CalcEngine.isPrime(91));
        isTrue("not prime 1",!CalcEngine.isPrime(1));
        long[] f=CalcEngine.simplifyFraction(6,8);
        isTrue("fraction 6/8",f[0]==3&&f[1]==4);
        long[] f2=CalcEngine.simplifyFraction(3,-9);
        isTrue("fraction sign",f2[0]==-1&&f2[1]==3);
        approxD("pct of",CalcEngine.percentageOf(15,200),30,1e-9);
        approxD("pct change",CalcEngine.percentChange(80,100),25,1e-9);

        System.out.println("TESTS: "+passed+" passed, "+failed+" failed");
        if(failed>0)System.exit(1);
    }
}
