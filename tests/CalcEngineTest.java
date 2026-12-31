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


        // ---- audit fixes ----
        // ± toggles current number only
        isTrue("pm 5+3",CalcEngine.toggleSign("5+3").equals("5−3"));
        isTrue("pm back",CalcEngine.toggleSign("5−3").equals("5+3"));
        isTrue("pm 5x3",CalcEngine.toggleSign("5×3").equals("5×-3"));
        isTrue("pm 5x-3",CalcEngine.toggleSign("5×-3").equals("5×3"));
        isTrue("pm plain",CalcEngine.toggleSign("42").equals("-42"));
        isTrue("pm plain back",CalcEngine.toggleSign("-42").equals("42"));
        isTrue("pm func",CalcEngine.toggleSign("sin(30)").equals("-sin(30)"));
        isTrue("pm func back",CalcEngine.toggleSign("-sin(30)").equals("sin(30)"));
        isTrue("pm group",CalcEngine.toggleSign("(2+3)").equals("-(2+3)"));
        isTrue("pm pct",CalcEngine.toggleSign("200+10%").equals("200−10%"));
        isTrue("pm empty",CalcEngine.toggleSign("").equals("-"));
        isTrue("pm after op",CalcEngine.toggleSign("5+").equals("5+-"));
        isTrue("pm after op back",CalcEngine.toggleSign("5+-").equals("5+"));
        eq(CalcEngine.toggleSign("5+3"),true,"2");
        // backspace deletes whole tokens
        isTrue("bs sin",CalcEngine.backspaceToken("5+sin(").equals("5+"));
        isTrue("bs inv",CalcEngine.backspaceToken("sin⁻¹(").equals(""));
        isTrue("bs sqrt",CalcEngine.backspaceToken("√(").equals(""));
        isTrue("bs ans",CalcEngine.backspaceToken("5×ANS").equals("5×"));
        isTrue("bs sq",CalcEngine.backspaceToken("9^2").equals("9"));
        isTrue("bs digit",CalcEngine.backspaceToken("123").equals("12"));
        isTrue("bs empty",CalcEngine.backspaceToken("").equals(""));
        // history reuse safety
        isTrue("hist calc","14".equals(CalcEngine.reusableResult("2+3×4 = 14")));
        isTrue("hist neg","-2.5".equals(CalcEngine.reusableResult("5÷-2 = -2.5")));
        isTrue("hist sci","1E20".equals(CalcEngine.reusableResult("10^20 = 1E20")));
        isTrue("hist currency unsafe",CalcEngine.reusableResult("Currency Converter: 100.00 USD = 11,950.00 BDT")==null);
        isTrue("hist fraction unsafe",CalcEngine.reusableResult("Fraction Simplify: 3/4 = 3/4 | Decimal: 0.75")==null);
        isTrue("hist percent unsafe",CalcEngine.reusableResult("Percentage: 15.00% of 200.00 = 30.00 | 200.00 + 15.00% = 230.00")==null);
        isTrue("hist none",CalcEngine.reusableResult("BMI: 22.86")==null);
        // big-calc lag guard: must error fast, never hang
        err("(9^999)^999"); err("9^9^9"); err("171.5!");
        eq("2^10",true,"1024");
        // rounding HALF_UP
        isTrue("money half up",CalcEngine.money(2.675).equals("2.68"));
        isTrue("money half up2",CalcEngine.money(1.005).equals("1.01"));
        isTrue("money group",CalcEngine.money(1234567.891).equals("1,234,567.89"));
        // currency BOTH rates validated
        try{CalcEngine.convertCurrency(100,0,1,new double[]{1,0});isTrue("curr to-rate 0",false);}
        catch(Exception e){isTrue("curr to-rate 0",true);}
        try{CalcEngine.convertCurrency(100,0,1,new double[]{0,119.5});isTrue("curr from-rate 0",false);}
        catch(Exception e){isTrue("curr from-rate 0",true);}
        try{CalcEngine.convertCurrency(100,0,1,new double[]{1,-5});isTrue("curr to-rate neg",false);}
        catch(Exception e){isTrue("curr to-rate neg",true);}
        // tool validation in engine
        try{CalcEngine.emi(-100,10,12);isTrue("emi neg",false);}catch(Exception e){isTrue("emi neg",true);}
        try{CalcEngine.emi(1000,10,12.5);isTrue("emi frac months",false);}catch(Exception e){isTrue("emi frac months",true);}
        try{CalcEngine.discountPrice(100,150);isTrue("discount >100",false);}catch(Exception e){isTrue("discount >100",true);}
        try{CalcEngine.bmi(-70,175);isTrue("bmi neg",false);}catch(Exception e){isTrue("bmi neg",true);}
        try{CalcEngine.convertUnit(2,-300,0,1);isTrue("below abs zero",false);}catch(Exception e){isTrue("below abs zero",true);}
        try{CalcEngine.convertUnit(0,-5,2,3);isTrue("neg length",false);}catch(Exception e){isTrue("neg length",true);}
        try{CalcEngine.vatRemove(100,-100);isTrue("vat -100",false);}catch(Exception e){isTrue("vat -100",true);}
        // prime: large values instant + correct; lcm overflow guarded
        isTrue("prime big",CalcEngine.isPrime(999999999999989L));
        isTrue("not prime big",!CalcEngine.isPrime(999999999999987L));
        try{CalcEngine.lcm(9223372036854775807L,2);isTrue("lcm overflow",false);}
        catch(Exception e){isTrue("lcm overflow",true);}


        // ---- v2.0 major update fixes ----
        // format: huge/tiny powers never Infinity / 0E+00
        isTrue("fmt 10^400",CalcEngine.format(CalcEngine.eval("10^400",true)).equals("1E400"));
        isTrue("fmt 10^-400",CalcEngine.format(CalcEngine.eval("10^-400",true)).equals("1E-400"));
        isTrue("fmt 2^100",CalcEngine.format(CalcEngine.eval("2^100",true)).startsWith("1.26765060023E30"));
        eq("10^400÷10^400",true,"1");
        // operator guard
        isTrue("guard xx",CalcEngine.appendToken("5×","×").equals("5×"));
        isTrue("guard +x",CalcEngine.appendToken("5+","×").equals("5×"));
        isTrue("guard unary",CalcEngine.appendToken("5×","−").equals("5×-"));
        isTrue("guard dot",CalcEngine.appendToken("1.2",".").equals("1.2"));
        isTrue("guard dot2",CalcEngine.appendToken("1+2",".").equals("1+2."));
        isTrue("guard lead dot",CalcEngine.appendToken("",".").equals("0."));
        isTrue("guard bracket",CalcEngine.appendToken("5",")").equals("5"));
        isTrue("guard bracket2",CalcEngine.appendToken("(5",")").equals("(5)"));
        isTrue("guard pct",CalcEngine.appendToken("","%").equals(""));
        eq(CalcEngine.appendToken(CalcEngine.appendToken("5+","×"),"3"),true,"15");
        // strict parse
        try{CalcEngine.parseStrict("1d");isTrue("strict 1d",false);}catch(Exception e){isTrue("strict 1d",true);}
        try{CalcEngine.parseStrict("0x10");isTrue("strict hex",false);}catch(Exception e){isTrue("strict hex",true);}
        try{CalcEngine.parseStrict("NaN");isTrue("strict nan",false);}catch(Exception e){isTrue("strict nan",true);}
        approxD("strict ok",CalcEngine.parseStrict("1,234.5"),1234.5,1e-9);
        // decimal ratio/fraction
        long[] dr=CalcEngine.simplifyDecimalRatio("1.5","2.5");
        isTrue("decimal ratio",dr[0]==3&&dr[1]==5);
        long[] df=CalcEngine.simplifyDecimalRatio("0.75","1");
        isTrue("decimal fraction",df[0]==3&&df[1]==4);
        // money -0.00, knot exact, month/year
        isTrue("money -0",CalcEngine.money(-0.001).equals("0.00"));
        approxD("knot exact",CalcEngine.convertUnit(5,1,3,0),1852.0/3600.0,1e-12);
        approxD("year->day",CalcEngine.convertUnit(6,1,6,3),365.25,1e-9);
        approxD("month->day",CalcEngine.convertUnit(6,1,5,3),30.4375,1e-9);
        // power exact + sqrt digits
        isTrue("power exact",CalcEngine.format(CalcEngine.powerExact(2,64)).equals("18446744073709551616"));
        isTrue("sqrt digits",CalcEngine.format(new BigDecimal("2").sqrt(CalcEngine.MC)).startsWith("1.41421356237"));
        // tan RAD undefined
        try{CalcEngine.eval("tan(π/2)",false);isTrue("tan rad undef",false);}catch(Exception e){isTrue("tan rad undef",true);}
        // percent change, prime negative handled by engine isPrime
        approxD("pct change down",CalcEngine.percentChange(100,80),-20,1e-9);
        isTrue("prime neg",!CalcEngine.isPrime(-7));
        // BMR adult only
        try{CalcEngine.bmr(true,70,175,10);isTrue("bmr child",false);}catch(Exception e){isTrue("bmr child",true);}

        System.out.println("TESTS: "+passed+" passed, "+failed+" failed");
        if(failed>0)System.exit(1);
    }
}
