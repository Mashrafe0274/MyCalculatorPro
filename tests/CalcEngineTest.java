package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;

/** JVM self-tests: javac CalcEngine.java CalcEngineTest.java && java ...CalcEngineTest */
public class CalcEngineTest {
    static int passed=0, failed=0;
    static void ok(boolean c,String n){ if(c)passed++; else {failed++; System.out.println("FAIL "+n);} }
    static void eq(String expr, String expected){
        try{
            String got=CalcEngine.format(CalcEngine.eval(expr));
            // compare numerically for decimal expectations
            boolean ok;
            try{ok=new BigDecimal(got).compareTo(new BigDecimal(expected))==0;}
            catch(Exception e){ok=got.equals(expected);}
            if(ok)passed++;else{failed++;System.out.println("FAIL "+expr+" = "+got+" expected "+expected);}
        }catch(Exception e){failed++;System.out.println("FAIL "+expr+" threw "+e.getMessage()+" expected "+expected);}
    }
    static void approx(String expr, double expected, double tol){
        try{
            double got=CalcEngine.eval(expr).doubleValue();
            if(Math.abs(got-expected)<=tol)passed++;
            else{failed++;System.out.println("FAIL "+expr+" = "+got+" expected ~"+expected);}
        }catch(Exception e){failed++;System.out.println("FAIL "+expr+" threw "+e.getMessage());}
    }
    static void err(String expr){
        try{CalcEngine.eval(expr);failed++;System.out.println("FAIL "+expr+" should error");}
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
        eq("2+3","5"); eq("2+3×4","14"); eq("(2+3)×4","20");
        eq("10÷4","2.5"); eq("10-2-3","5"); eq("100÷10÷2","5");
        eq("0.1+0.2","0.3"); // BigDecimal exact, not 0.30000000000000004
        eq("1÷3×3","1"); eq("-5+3","-2"); eq("5×-3","-15");
        eq("--5","5"); eq("2(3+4)","14"); eq("(1+1)(2+2)","8");
        // power
        eq("2^10","1024"); eq("2^3^2","512"); eq("-2^2","-4");
        eq("(-2)^2","4"); eq("2^-2","0.25"); eq("5^0","1");
        approx("9^0.5",3,1e-12); eq("10^20","1E20");
        // percent
        eq("50%","0.5"); eq("200+10%","220"); eq("200-10%","180");
        eq("200×10%","20"); eq("80+25%+10%","110");
        // ANS
        isTrue("ANS",CalcEngine.eval("ANS×2",new BigDecimal("21")).compareTo(new BigDecimal("42"))==0);
        // factorial tool engine
        isTrue("fact 5",CalcEngine.factorial(new BigDecimal("5")).compareTo(new BigDecimal("120"))==0);
        isTrue("fact 20",CalcEngine.format(CalcEngine.factorial(new BigDecimal("20"))).equals("2432902008176640000"));
        approxD("fact 0.5",CalcEngine.factorial(new BigDecimal("0.5")).doubleValue(),Math.sqrt(Math.PI)/2,1e-9);
        // errors must error, never fake a result
        err("1÷0"); err("foo(1)"); err("(2+3"); err("2+"); err(""); err("2..3");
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
                isTrue("pm group",CalcEngine.toggleSign("(2+3)").equals("-(2+3)"));
        isTrue("pm pct",CalcEngine.toggleSign("200+10%").equals("200−10%"));
        isTrue("pm empty",CalcEngine.toggleSign("").equals("-"));
        isTrue("pm after op",CalcEngine.toggleSign("5+").equals("5+-"));
        isTrue("pm after op back",CalcEngine.toggleSign("5+-").equals("5+"));
        eq(CalcEngine.toggleSign("5+3"),"2");
        // backspace deletes whole tokens
        isTrue("bs ans",CalcEngine.backspaceToken("5×ANS").equals("5×"));
        isTrue("bs digit",CalcEngine.backspaceToken("123").equals("12"));
        isTrue("bs empty",CalcEngine.backspaceToken("").equals(""));
        // cursor edit: tap in the middle, insert / backspace there
        isTrue("cur ins digit",CalcEngine.insertAt("13",1,"2")[0].equals("123")
                &&CalcEngine.insertAt("13",1,"2")[1].equals("2"));
        isTrue("cur ins op",CalcEngine.insertAt("53",1,"+")[0].equals("5+3"));
        isTrue("cur ins start",CalcEngine.insertAt("5",0,"−")[0].equals("−5"));
        isTrue("cur op replace",CalcEngine.insertAt("5+3",2,"×")[0].equals("5×3"));
        isTrue("cur unary",CalcEngine.insertAt("5×3",2,"−")[0].equals("5×-3"));
        isTrue("cur dot guard",CalcEngine.insertAt("1.23",2,".")[0].equals("1.23"));
        isTrue("cur dot lead",CalcEngine.insertAt("+5",1,".")[0].equals("+0.5"));
        isTrue("cur after bracket",CalcEngine.insertAt("(2)3",3,"4")[0].equals("(2)×43"));
        isTrue("cur ans snap",CalcEngine.snapCursor("5+ANS",3)==2
                &&CalcEngine.snapCursor("5+ANS",4)==5);
        isTrue("cur bs mid",CalcEngine.backspaceAt("123",2)[0].equals("13")
                &&CalcEngine.backspaceAt("123",2)[1].equals("1"));
        isTrue("cur bs ans",CalcEngine.backspaceAt("5+ANS+3",5)[0].equals("5++3")
                &&CalcEngine.backspaceAt("5+ANS+3",5)[1].equals("2"));
        isTrue("cur bs start",CalcEngine.backspaceAt("123",0)[0].equals("123"));
        eq(CalcEngine.insertAt("1+34",1,"0")[0],"44");
        eq(CalcEngine.backspaceAt("12+34",2)[0],"35");
        // history reuse safety
        isTrue("hist calc","14".equals(CalcEngine.reusableResult("2+3×4 = 14")));
        isTrue("hist neg","-2.5".equals(CalcEngine.reusableResult("5÷-2 = -2.5")));
        isTrue("hist sci","1E20".equals(CalcEngine.reusableResult("10^20 = 1E20")));
        isTrue("hist currency unsafe",CalcEngine.reusableResult("Currency Converter: 100.00 USD = 11,950.00 BDT")==null);
        isTrue("hist fraction unsafe",CalcEngine.reusableResult("Fraction Simplify: 3/4 = 3/4 | Decimal: 0.75")==null);
        isTrue("hist percent unsafe",CalcEngine.reusableResult("Percentage: 15.00% of 200.00 = 30.00 | 200.00 + 15.00% = 230.00")==null);
        isTrue("hist none",CalcEngine.reusableResult("BMI: 22.86")==null);
        // big-calc lag guard: must error fast, never hang
        err("(9^999)^999"); err("9^9^9");
        eq("2^10","1024");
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
        isTrue("fmt 10^400",CalcEngine.format(CalcEngine.eval("10^400")).equals("1E400"));
        isTrue("fmt 10^-400",CalcEngine.format(CalcEngine.eval("10^-400")).equals("1E-400"));
        isTrue("fmt 2^100",CalcEngine.format(CalcEngine.eval("2^100")).startsWith("1.26765060023E30"));
        eq("10^400÷10^400","1");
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
        eq(CalcEngine.appendToken(CalcEngine.appendToken("5+","×"),"3"),"15");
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
        // percent change, prime negative handled by engine isPrime
        approxD("pct change down",CalcEngine.percentChange(100,80),-20,1e-9);
        isTrue("prime neg",!CalcEngine.isPrime(-7));
        // BMR adult only
        try{CalcEngine.bmr(true,70,175,10);isTrue("bmr child",false);}catch(Exception e){isTrue("bmr child",true);}


        // ---- v2.1 everyday tools ----
        // land: 1 bigha = 20 katha = 33.0578... shotangsho, 1 acre = 100 shotangsho
        approxD("land bigha->katha",ExtraTools.landConvert(1,2)[1],20,1e-9);
        approxD("land acre->shotangsho",ExtraTools.landConvert(1,3)[0],100,1e-9);
        approxD("land katha->sqft",ExtraTools.landConvert(1,1)[6],720,1e-9);
        approxD("land shotangsho->sqft",ExtraTools.landConvert(1,0)[6],435.6,1e-9);
        approxD("land chhatak->katha",ExtraTools.landConvert(16,4)[1],1,1e-9);
        approxD("land gonda->chhatak",ExtraTools.landConvert(1,5)[4],2,1e-9);
        // gold
        approxD("gold vori grams",ExtraTools.goldGrams(1,0),11.664,1e-9);
        approxD("gold ana grams",ExtraTools.goldGrams(16,1),11.664,1e-9);
        approxD("gold roti grams",ExtraTools.goldGrams(96,2),11.664,1e-9);
        double[] bd=ExtraTools.goldBreakdown(11.664+0.729*2+0.1215*3);
        isTrue("gold breakdown",bd[0]==1&&bd[1]==2&&Math.abs(bd[2]-3)<1e-6);
        // electricity slabs
        approxD("elec 50",ExtraTools.electricitySlabBill(50),50*4.63,1e-9);
        // >50 units: lifeline rate does NOT apply to first 50
        approxD("elec 100",ExtraTools.electricitySlabBill(100),
            75*5.26+25*7.20,1e-9);
        approxD("elec 0",ExtraTools.electricitySlabBill(0),0,1e-9);
        // fuel / salary
        double[] fc=ExtraTools.fuelCost(100,20,120);
        approxD("fuel litres",fc[0],5,1e-9); approxD("fuel cost",fc[1],600,1e-9);
        double[] sal=ExtraTools.salary(30000,25,8,10,0);
        approxD("salary daily",sal[0],1200,1e-9);
        approxD("salary hourly",sal[1],150,1e-9);
        approxD("salary overtime",sal[2],1500,1e-9);
        approxD("salary total",sal[3],31500,1e-9);
        // gpa / marks
        approxD("cgpa",ExtraTools.cgpa(new double[]{4.0,3.5},new double[]{3,2}),
            (12+7)/5.0,1e-9);
        isTrue("gpa grade",ExtraTools.gpaGrade(3.8).equals("A"));
        approxD("marks pct",ExtraTools.marksPercent(450,500),90,1e-9);
        isTrue("marks A+",ExtraTools.marksGrade(80).equals("A+"));
        isTrue("marks D",ExtraTools.marksGrade(33).equals("D"));
        isTrue("marks F",ExtraTools.marksGrade(32.9).equals("F"));
        // date / time
        long[] dd=ExtraTools.dateDiff(ExtraTools.parseDate("2026-12-31"),
            ExtraTools.parseDate("2027-01-31"));
        isTrue("date diff",dd[0]==0&&dd[1]==1&&dd[2]==0&&dd[3]==31);
        long[] dd2=ExtraTools.dateDiff(ExtraTools.parseDate("2024-02-28"),
            ExtraTools.parseDate("2024-03-01"));
        isTrue("date leap",dd2[3]==2);
        isTrue("time hms",ExtraTools.secondsToHms(3661).equals("1h 1m 1s"));
        isTrue("time neg",ExtraTools.secondsToHms(-90).equals("-0h 1m 30s"));
        // words
        isTrue("bn words 12500",ExtraTools.numberToBangla(12500)
            .equals("বারো হাজার পাঁচ শত"));
        isTrue("bn words lakh",ExtraTools.numberToBangla(100000).equals("এক লক্ষ"));
        isTrue("bn words 0",ExtraTools.numberToBangla(0).equals("শূন্য"));
        isTrue("bn words 99",ExtraTools.numberToBangla(99).equals("নিরানব্বই"));
        isTrue("en words",ExtraTools.numberToEnglish(12500)
            .equals("twelve thousand five hundred"));
        isTrue("en words crore",ExtraTools.numberToEnglish(10000000).equals("one crore"));
        // roman
        isTrue("roman 2026",ExtraTools.toRoman(2026).equals("MMXXVI"));
        isTrue("roman back",ExtraTools.fromRoman("MMXXVI")==2026);
        isTrue("roman 4",ExtraTools.toRoman(4).equals("IV"));
        try{ExtraTools.fromRoman("IIII");isTrue("roman invalid",false);}
        catch(Exception e){isTrue("roman invalid",true);}
        try{ExtraTools.fromRoman("IC");isTrue("roman IC invalid",false);}
        catch(Exception e){isTrue("roman IC invalid",true);}
        // construction: 10x10 ft, 5 inch wall
        double[] wall=ExtraTools.wallEstimate(10,10,5);
        isTrue("wall bricks",wall[0]>400&&wall[0]<600);
        isTrue("wall cement",wall[1]>0.5&&wall[1]<3);
        approxD("wall area",wall[3],100,1e-9);
        // extras 16-23,29,30 logic
        double[] up=ExtraTools.unitPrice(100,2,90,1);
        isTrue("unit price A cheaper",up[2]==0);
        approxD("data GB->MB",ExtraTools.dataConvert(1,4,3),1000,1e-9);
        approxD("data GiB->MiB",ExtraTools.dataConvert(1,8,7),1024,1e-9);
        approxD("download time",ExtraTools.downloadSeconds(100,10),80,1e-9);
        approxD("cooking cup->ml",ExtraTools.cookConvert(1,2,3),236.5882365,1e-6);
        approxD("cooking tbsp->tsp",ExtraTools.cookConvert(1,1,0),3,1e-9);
        approxD("discount reverse",ExtraTools.discountOriginal(750,25),1000,1e-9);
        java.util.List<double[]> sched=ExtraTools.emiSchedule(12000,0,12);
        isTrue("emi schedule rows",sched.size()==12);
        approxD("emi schedule end balance",sched.get(11)[4],0,1e-9);
        approxD("emi schedule pay",sched.get(0)[1],1000,1e-9);
        approxD("water",ExtraTools.waterLitres(70,60),2.95,1e-9);
        int[] wakes=ExtraTools.sleepWakeTimes(22*60+30,6);
        isTrue("sleep wake 1 cycle",ExtraTools.clock12(wakes[0]).equals("12:15 am"));
        int[] beds=ExtraTools.sleepBedTimes(6*60,1);
        isTrue("sleep bed 1 cycle",ExtraTools.clock12(beds[0]).equals("4:15 am"));
        isTrue("birthday today",ExtraTools.daysToBirthday(
            java.time.LocalDate.of(2000,12,31),java.time.LocalDate.of(2026,12,31))==0);
        double[] zak=ExtraTools.zakatDetailed(100000,0,8000,0,0,0,0);
        approxD("zakat detailed nisab",zak[1],87.48*8000,1e-9);
        isTrue("zakat detailed below",zak[2]==0);
        double[] zak2=ExtraTools.zakatDetailed(1000000,0,8000,0,0,0,0);
        approxD("zakat detailed due",zak2[2],25000,1e-9);
        // voice parsing
        isTrue("voice bn",ExtraTools.parseVoice("পাঁচ যোগ তিন").equals("5+3"));
        isTrue("voice en",ExtraTools.parseVoice("five times six").equals("5×6"));
        isTrue("voice bn digits",ExtraTools.parseVoice("১২ ভাগ ৩").equals("12÷3"));
        isTrue("voice hundred",ExtraTools.parseVoice("এক শত যোগ পঞ্চাশ").equals("100+50"));
        eq(ExtraTools.parseVoice("পাঁচ যোগ তিন"),"8");
        // stopwatch / timer math
        isTrue("elapsed fmt",ExtraTools.formatElapsed(61234).equals("01:01.23"));
        isTrue("elapsed hour",ExtraTools.formatElapsed(3661234).equals("1:01:01.23"));
        long[] durs=ExtraTools.lapDurations(new long[]{10000,25000,33000});
        isTrue("lap durations",durs[0]==10000&&durs[1]==15000&&durs[2]==8000);
        isTrue("fastest lap",ExtraTools.fastestLap(durs)==2);
        isTrue("slowest lap",ExtraTools.slowestLap(durs)==1);
        isTrue("timer remaining",ExtraTools.timerRemaining(100000,40000)==60000);
        isTrue("timer remaining floor",ExtraTools.timerRemaining(1000,5000)==0);


        // ---- v2.1 accuracy / edge cases ----
        // land roundtrips + invalid
        approxD("land roundtrip",ExtraTools.landConvert(
            ExtraTools.landConvert(7.5,1)[0],0)[1],7.5,1e-9);
        approxD("land bigha sqft",ExtraTools.landConvert(1,2)[6],14400,1e-9);
        approxD("land decimal",ExtraTools.landConvert(2.5,0)[6],1089,1e-9);
        try{ExtraTools.landConvert(-1,0);isTrue("land neg",false);}catch(Exception e){isTrue("land neg",true);}
        approxD("land zero",ExtraTools.landConvert(0,2)[1],0,1e-12);
        // gold edges
        double[] bd0=ExtraTools.goldBreakdown(11.664);
        isTrue("gold exact vori",bd0[0]==1&&bd0[1]==0&&Math.abs(bd0[2])<1e-9);
        double[] bd1=ExtraTools.goldBreakdown(0);
        isTrue("gold zero",bd1[0]==0&&bd1[1]==0&&bd1[2]==0);
        try{ExtraTools.goldGrams(-1,0);isTrue("gold neg",false);}catch(Exception e){isTrue("gold neg",true);}
        // electricity boundaries
        approxD("elec 75",ExtraTools.electricitySlabBill(75),75*5.26,1e-9);
        approxD("elec 200",ExtraTools.electricitySlabBill(200),
            75*5.26+125*7.20,1e-9);
        approxD("elec 601",ExtraTools.electricitySlabBill(601),
            75*5.26+125*7.20+100*7.59+100*8.02+200*12.67+14.61,1e-9);
        try{ExtraTools.electricitySlabBill(-5);isTrue("elec neg",false);}catch(Exception e){isTrue("elec neg",true);}
        // fuel/salary invalid + decimal money exactness
        try{ExtraTools.fuelCost(100,0,120);isTrue("fuel mileage 0",false);}catch(Exception e){isTrue("fuel mileage 0",true);}
        double[] sal2=ExtraTools.salary(10000,3,8,0,0);
        approxD("salary third",sal2[0],3333.3333333,1e-6);
        isTrue("salary money round",CalcEngine.money(sal2[0]).equals("3,333.33"));
        // gpa edges
        try{ExtraTools.cgpa(new double[]{4.0},new double[]{0});isTrue("gpa credit 0",false);}catch(Exception e){isTrue("gpa credit 0",true);}
        try{ExtraTools.cgpa(new double[]{5.5},new double[]{3});isTrue("gpa point >5",false);}catch(Exception e){isTrue("gpa point >5",true);}
        approxD("gpa zero",ExtraTools.cgpa(new double[]{0,0},new double[]{3,2}),0,1e-12);
        isTrue("gpa A+ boundary",ExtraTools.gpaGrade(4.0).equals("A+"));
        isTrue("gpa F",ExtraTools.gpaGrade(1.99).equals("F"));
        // marks edges
        approxD("marks full",ExtraTools.marksPercent(100,100),100,1e-12);
        try{ExtraTools.marksPercent(101,100);isTrue("marks over",false);}catch(Exception e){isTrue("marks over",true);}
        try{ExtraTools.marksPercent(10,0);isTrue("marks total 0",false);}catch(Exception e){isTrue("marks total 0",true);}
        // date edges: month-end, leap, invalid, reversed
        long[] dme=ExtraTools.dateDiff(ExtraTools.parseDate("2026-01-31"),
            ExtraTools.parseDate("2026-02-28"));
        isTrue("date month-end total",dme[3]==28);
        long[] drev=ExtraTools.dateDiff(ExtraTools.parseDate("2027-01-31"),
            ExtraTools.parseDate("2026-12-31"));
        isTrue("date reversed",drev[3]==31);
        try{ExtraTools.parseDate("2026-02-31");isTrue("date invalid",false);}catch(Exception e){isTrue("date invalid",true);}
        isTrue("birthday leap",ExtraTools.daysToBirthday(
            java.time.LocalDate.of(2000,2,29),java.time.LocalDate.of(2026,2,28))==0);
        // time edges
        isTrue("time zero",ExtraTools.secondsToHms(0).equals("0h 0m 0s"));
        try{ExtraTools.timeToSeconds(-1,0,0);isTrue("time neg",false);}catch(Exception e){isTrue("time neg",true);}
        // words large/combo
        isTrue("bn words combo",ExtraTools.numberToBangla(12345678)
            .equals("এক কোটি তেইশ লক্ষ পঁয়তাল্লিশ হাজার ছয় শত আটাত্তর"));
        isTrue("en words combo",ExtraTools.numberToEnglish(12345678)
            .equals("one crore twenty-three lakh forty-five thousand six hundred seventy-eight"));
        isTrue("bn words neg",ExtraTools.numberToBangla(-5).equals("ঋণাত্মক পাঁচ"));
        // roman edges
        isTrue("roman 3999",ExtraTools.toRoman(3999).equals("MMMCMXCIX"));
        try{ExtraTools.toRoman(0);isTrue("roman 0",false);}catch(Exception e){isTrue("roman 0",true);}
        try{ExtraTools.toRoman(4000);isTrue("roman 4000",false);}catch(Exception e){isTrue("roman 4000",true);}
        // construction invalid
        try{ExtraTools.wallEstimate(0,10,5);isTrue("wall zero",false);}catch(Exception e){isTrue("wall zero",true);}
        double[] wall2=ExtraTools.wallEstimate(20,10,10);
        isTrue("wall thick more bricks",wall2[0]>wall[0]*2);
        // unit price / data / cooking exact constants
        double[] up2=ExtraTools.unitPrice(50,1,100,2);
        isTrue("unit price equal",up2[2]==-1);
        approxD("data TB->GB",ExtraTools.dataConvert(1,5,4),1000,1e-9);
        approxD("data byte->bit",ExtraTools.dataConvert(1,1,0),8,1e-12);
        approxD("cooking cup->tbsp",ExtraTools.cookConvert(1,2,1),16,1e-9);
        approxD("cooking litre->ml",ExtraTools.cookConvert(1,4,3),1000,1e-12);
        try{ExtraTools.dataConvert(-1,3,4);isTrue("data neg",false);}catch(Exception e){isTrue("data neg",true);}
        // discount 100% / reverse invalid
        approxD("discount 100",CalcEngine.discountPrice(500,100),0,1e-12);
        try{ExtraTools.discountOriginal(0,100);isTrue("discount reverse 100",false);}catch(Exception e){isTrue("discount reverse 100",true);}
        approxD("discount reverse 0",ExtraTools.discountOriginal(500,0),500,1e-12);
        // EMI schedule with interest: principal sums to loan, balance 0
        java.util.List<double[]> sched2=ExtraTools.emiSchedule(100000,12,12);
        double princSum=0,intSum=0;
        for(double[] row:sched2){princSum+=row[3];intSum+=row[2];}
        approxD("emi schedule principal sum",princSum,100000,0.01);
        approxD("emi schedule balance",sched2.get(11)[4],0,1e-9);
        approxD("emi schedule interest",intSum,CalcEngine.emi(100000,12,12)*12-100000,1.0);
        // water/sleep
        approxD("water no exercise",ExtraTools.waterLitres(60,0),2.1,1e-12);
        try{ExtraTools.waterLitres(0,0);isTrue("water weight 0",false);}catch(Exception e){isTrue("water weight 0",true);}
        isTrue("clock midnight",ExtraTools.clock12(0).equals("12:00 am"));
        isTrue("clock noon",ExtraTools.clock12(720).equals("12:00 pm"));
        int[] wakes2=ExtraTools.sleepWakeTimes(23*60,2);
        isTrue("sleep wrap",ExtraTools.clock12(wakes2[1]).equals("2:15 am"));
        // zakat detailed edges: debts exceed, silver nisab lower
        double[] zak3=ExtraTools.zakatDetailed(1000,0,8000,0,0,0,5000);
        approxD("zakat debts exceed",zak3[0],0,1e-12);
        double[] zak4=ExtraTools.zakatDetailed(0,10,8000,100,100,0,0);
        approxD("zakat gold+silver total",zak4[0],90000,1e-9);
        approxD("zakat lower nisab",zak4[1],612.36*100,1e-9);
        approxD("zakat due exact",zak4[2],2250,1e-9);
        try{ExtraTools.zakatDetailed(1000,0,0,0,0,0,0);isTrue("zakat no price",false);}catch(Exception e){isTrue("zakat no price",true);}
        // voice decimal + garbage
        isTrue("voice decimal",ExtraTools.parseVoice("পাঁচ দশমিক পাঁচ যোগ এক").equals("5.5+1"));
        try{ExtraTools.parseVoice("hello world");isTrue("voice garbage",false);}catch(Exception e){isTrue("voice garbage",true);}
        // basic calculator exactness re-check
        eq("0.1+0.2+0.3","0.6");
        eq("(1+2)×(3+4)÷7","3");
        eq("1000000×1000000","1000000000000");
        eq("1÷7×7","1");
        err("5÷(3-3)");


        // live currency / crypto conversion math (exact BigDecimal)
        isTrue("curr usd->bdt",ExtraTools.convertRate(new BigDecimal("100"),
            BigDecimal.ONE,new BigDecimal("125.294792"))
            .compareTo(new BigDecimal("12529.4792"))==0);
        isTrue("curr bdt->usd roundtrip",ExtraTools.convertRate(
            ExtraTools.convertRate(new BigDecimal("100"),BigDecimal.ONE,
                new BigDecimal("125.294792")),
            new BigDecimal("125.294792"),BigDecimal.ONE)
            .compareTo(new BigDecimal("100"))==0);
        approxD("curr eur->bdt",ExtraTools.convertRate(new BigDecimal("50"),
            new BigDecimal("0.943107"),new BigDecimal("125.294792")).doubleValue(),
            50/0.943107*125.294792,1e-6);
        try{ExtraTools.convertRate(BigDecimal.ONE,BigDecimal.ZERO,BigDecimal.ONE);
            isTrue("curr rate 0",false);}catch(Exception e){isTrue("curr rate 0",true);}
        isTrue("coin to fiat",ExtraTools.coinToFiat(new BigDecimal("0.5"),
            new BigDecimal("50799.95")).compareTo(new BigDecimal("25399.975"))==0);
        approxD("fiat to coin",ExtraTools.fiatToCoin(new BigDecimal("50799.95"),
            new BigDecimal("50799.95")).doubleValue(),1,1e-12);
        try{ExtraTools.fiatToCoin(BigDecimal.ONE,BigDecimal.ZERO);
            isTrue("coin price 0",false);}catch(Exception e){isTrue("coin price 0",true);}


        // any-to-any via USD bridge (sample live rates 2026-12-31)
        // BDT->INR: 12529.4792 BDT = 100 USD = 9376.6649 INR
        approxD("BDT->INR",ExtraTools.convertAny(new BigDecimal("12529.4792"),
            BigDecimal.ONE.divide(new BigDecimal("125.294792"),CalcEngine.MC),
            BigDecimal.ONE.divide(new BigDecimal("93.766649"),CalcEngine.MC))
            .doubleValue(),9376.6649,1e-6);
        // BDT->ETH: 125294.792 BDT = 1000 USD, ETH $3000 -> 0.3333 ETH
        approxD("BDT->ETH",ExtraTools.convertAny(new BigDecimal("125294.792"),
            BigDecimal.ONE.divide(new BigDecimal("125.294792"),CalcEngine.MC),
            new BigDecimal("3000")).doubleValue(),1.0/3.0,1e-9);
        // ETH->BDT reverse
        approxD("ETH->BDT",ExtraTools.convertAny(new BigDecimal("0.333333333333"),
            new BigDecimal("3000"),
            BigDecimal.ONE.divide(new BigDecimal("125.294792"),CalcEngine.MC))
            .doubleValue(),125294.792,0.01);
        // USD->BTC at sample BTC 50799.95
        approxD("USD->BTC",ExtraTools.convertAny(new BigDecimal("50799.95"),
            BigDecimal.ONE,new BigDecimal("50799.95")).doubleValue(),1,1e-12);
        // INR->USDT
        approxD("INR->USDT",ExtraTools.convertAny(new BigDecimal("93.766649"),
            BigDecimal.ONE.divide(new BigDecimal("93.766649"),CalcEngine.MC),
            BigDecimal.ONE).doubleValue(),1,1e-12);

        // planet weight: 50kg Earth->Mars = 50*3.71/9.807 = 18.915...
        approxD("planet Earth->Mars 50kg",
            ExtraTools.planetWeight(new BigDecimal("50"),0,1).doubleValue(),
            50*3.71/9.807,1e-9);
        approxD("planet Earth->Earth",
            ExtraTools.planetWeight(new BigDecimal("50"),0,0).doubleValue(),50,1e-12);
        approxD("planet Mars->Earth reverse",
            ExtraTools.planetWeight(ExtraTools.planetWeight(new BigDecimal("50"),0,1),1,0)
                .doubleValue(),50,1e-9);
        approxD("planet age Mars 18.81y",ExtraTools.planetAge(18.81,1),10,1e-9);
        approxD("shoe men UK6 cm",ExtraTools.shoeCmFromUk(6,false),24.5,1e-9);
        approxD("shoe cm24.5 UK",ExtraTools.shoeFromCm(24.5,false)[0],6,1e-9);
        approxD("shoe cm24.5 US men",ExtraTools.shoeFromCm(24.5,false)[1],6.5,1e-9);
        isTrue("clothing M","M".equals(ExtraTools.clothingSize(37)));
        isTrue("clothing XL","XL".equals(ExtraTools.clothingSize(41)));
        approxD("ring EU=circ",ExtraTools.ringSizes(52)[2],52,1e-12);
        approxD("ring diameter",ExtraTools.ringSizes(52)[0],52/Math.PI,1e-9);
        approxD("screen 55in diag cm",ExtraTools.screenSize(55,16,9)[2],139.7,1e-9);
        approxD("screen width>height",ExtraTools.screenSize(55,16,9)[0]
            -ExtraTools.screenSize(55,16,9)[1],139.7*(16-9)/Math.sqrt(337),1e-9);
        approxD("energy 1hp W",ExtraTools.energyConvert(1,2,0),745.699872,1e-9);
        approxD("energy 1kWh J",ExtraTools.energyConvert(1,5,3),3600000,1e-6);
        approxD("pressure 1bar Pa",ExtraTools.pressureConvert(1,2,0),100000,1e-9);
        approxD("pressure 1atm psi",ExtraTools.pressureConvert(1,4,3),14.6959,1e-3);
        approxD("thunder 3s km",ExtraTools.thunderKm(3),1.029,1e-12);
        approxD("quake M6 vs M5",ExtraTools.quakeEnergyRatio(5,6),31.6227766,1e-6);
        approxD("dog 3y",ExtraTools.dogHumanAge(3),29,1e-12);
        approxD("cat 3y",ExtraTools.catHumanAge(3),28,1e-12);
        approxD("steps km",ExtraTools.stepsCalc(10000,75,70)[0],7.5,1e-12);
        approxD("steps kcal",ExtraTools.stepsCalc(10000,75,70)[1],70*7.5*1.036,1e-9);
        approxD("kmh->mph",ExtraTools.kmhToMph(100),62.1371,1e-3);
        approxD("travel hours",ExtraTools.travelHours(120,60),2,1e-12);
        approxD("karat 22K pure",ExtraTools.karatPureGrams(24,1),22,1e-12);
        approxD("karat 18K pure",ExtraTools.karatPureGrams(24,3),18,1e-12);

        // ---- v2.3 math/logic audit fixes ----
        // 1 ring: 52mm circumference is about US 6, not US 9
        approxD("ring 52mm US~6",ExtraTools.ringSizes(52)[1],6.06,0.05);
        approxD("ring US6 circ",ExtraTools.ringSizes(51.87)[1],6.0,0.05);
        try{ExtraTools.ringSizes(10);isTrue("ring range",false);}catch(Exception e){isTrue("ring range",true);}
        // 3 electricity lifeline boundary
        approxD("elec 50 lifeline",ExtraTools.electricitySlabBill(50),50*4.63,1e-9);
        approxD("elec 51 no lifeline",ExtraTools.electricitySlabBill(51),51*5.26,1e-9);
        // 4 power vs energy dimensions
        approxD("power hp->W",ExtraTools.powerConvert(1,2,0),745.699872,1e-9);
        approxD("energy kWh->J",ExtraTools.energyOnlyConvert(1,2,0),3600000,1e-6);
        try{ExtraTools.energyConvert(1,0,3);isTrue("Watt->Joule refused",false);}catch(Exception e){isTrue("Watt->Joule refused",true);}
        try{ExtraTools.energyConvert(1,3,0);isTrue("Joule->Watt refused",false);}catch(Exception e){isTrue("Joule->Watt refused",true);}
        approxD("legacy kW->W",ExtraTools.energyConvert(1,1,0),1000,1e-9);
        // 7 exact chaining: 1/3 then x3 via ANS is exactly 1
        java.math.BigDecimal third=CalcEngine.eval("1÷3");
        // full-precision ANS chain displays exactly 1 (re-typing the
        // 12-digit display 0.333333333333 x3 would show 0.999999999999)
        isTrue("chain exact",CalcEngine.format(CalcEngine.eval(
            CalcEngine.chainExpression("×")+"3",third)).equals("1"));
        isTrue("chain op",CalcEngine.chainExpression("+").equals("ANS+"));
        isTrue("exactLiteral roundtrip",CalcEngine.eval(
            CalcEngine.exactLiteral(third)).compareTo(third)==0);
        isTrue("exactLiteral 1E400",CalcEngine.eval(
            CalcEngine.exactLiteral(new BigDecimal("1E400")))
            .compareTo(new BigDecimal("1E400"))==0);
        isTrue("exactLiteral neg",CalcEngine.eval(
            CalcEngine.exactLiteral(new BigDecimal("-2.5")))
            .compareTo(new BigDecimal("-2.5"))==0);
        // 8 +/- on negative exponent negates the number, not exponent
        isTrue("pm 1E-3",CalcEngine.toggleSign("1E-3").equals("-1E-3"));
        isTrue("pm -1E-3 back",CalcEngine.toggleSign("-1E-3").equals("1E-3"));
        isTrue("pm 5+1E-3",CalcEngine.toggleSign("5+1E-3").equals("5−1E-3"));
        isTrue("pm 5x1E-3",CalcEngine.toggleSign("5×1E-3").equals("5×-1E-3"));
        eq(CalcEngine.toggleSign("1E-3"),"-0.001");
        // 13 voice decimal digits
        isTrue("voice 5.05 en",ExtraTools.parseVoice("five point zero five").equals("5.05"));
        isTrue("voice 5.05 bn",ExtraTools.parseVoice("পাঁচ দশমিক শূন্য পাঁচ").equals("5.05"));
        isTrue("voice 5.5 en",ExtraTools.parseVoice("five point five").equals("5.5"));
        isTrue("voice decimal expr",ExtraTools.parseVoice(
            "five point zero five plus one").equals("5.05+1"));
        eq(ExtraTools.parseVoice("five point zero five"),"5.05");
        isTrue("voice point twenty five",ExtraTools.parseVoice(
            "five point twenty five").equals("5.25"));
        isTrue("voice point five lead",ExtraTools.parseVoice(
            "point five plus one").equals("0.5+1"));
        // 25 Bangla digits everywhere in parseStrict
        approxD("parseStrict bn",CalcEngine.parseStrict("১২.৫"),12.5,1e-12);
        approxD("parseStrict bn grouped",CalcEngine.parseStrict("১,০০,০০০"),100000,1e-9);
        approxD("parseStrict grouped",CalcEngine.parseStrict("1,234.5"),1234.5,1e-12);
        approxD("parseStrict lakh",CalcEngine.parseStrict("12,34,567"),1234567,1e-9);
        // 68 "1,2" is a list, never 12
        try{CalcEngine.parseStrict("1,2");isTrue("parseStrict 1,2 refused",false);}catch(Exception e){isTrue("parseStrict 1,2 refused",true);}
        isTrue("number list 1,2",CalcEngine.parseNumberList("1,2").size()==2);
        approxD("average 1,2",CalcEngine.averageStats("1,2")[2].doubleValue(),1.5,1e-12);
        approxD("average bn list",CalcEngine.averageStats("১০, ২০, ৩০")[2].doubleValue(),20,1e-12);
        try{CalcEngine.parseNumberList("1,,2");isTrue("list extra comma",false);}catch(Exception e){isTrue("list extra comma",true);}
        // 26 search synonyms
        isTrue("search kisti",ExtraTools.searchMatches("emi","Loan / EMI","kisti"));
        isTrue("search beton",ExtraTools.searchMatches("salary","Salary","বেতন"));
        isTrue("search jomi",ExtraTools.searchMatches("land","Land","jomi"));
        isTrue("search no match",!ExtraTools.searchMatches("emi","Loan / EMI","ghum"));
        // 28 zakat missing metal price is an error, not silent 0
        try{ExtraTools.zakatDetailed(0,10,0,0,100,0,0);isTrue("zakat gold no price",false);}catch(Exception e){isTrue("zakat gold no price",true);}
        try{ExtraTools.zakatDetailed(0,0,8000,100,0,0,0);isTrue("zakat silver no price",false);}catch(Exception e){isTrue("zakat silver no price",true);}
        // 33 2^1024 exact, no spurious error
        isTrue("2^1024",CalcEngine.format(CalcEngine.eval("2^1024"))
            .startsWith("1.79769313486E308"));
        eq("2^1024÷2^1024","1");
        isTrue("2^-1024 tiny",CalcEngine.eval("2^-1024").signum()>0);
        // 34 age/date consistency
        long[] age1=ExtraTools.ageYmd(java.time.LocalDate.of(2000,1,31),
            java.time.LocalDate.of(2026,2,28));
        long[] ddAge=ExtraTools.dateDiff(java.time.LocalDate.of(2000,1,31),
            java.time.LocalDate.of(2026,2,28));
        isTrue("age==dateDiff",age1[0]==ddAge[0]&&age1[1]==ddAge[1]&&age1[2]==ddAge[2]&&age1[3]==ddAge[3]);
        try{ExtraTools.ageYmd(java.time.LocalDate.of(2030,1,1),
            java.time.LocalDate.of(2026,1,1));isTrue("age future",false);}catch(Exception e){isTrue("age future",true);}
        // 72 date order + leap
        isTrue("leap 2024",ExtraTools.isLeapYear(2024)&&!ExtraTools.isLeapYear(2026)
            &&ExtraTools.isLeapYear(2000)&&!ExtraTools.isLeapYear(1900));
        isTrue("parseDate leap ok",ExtraTools.parseDate("2024-02-29")
            .equals(java.time.LocalDate.of(2024,2,29)));
        try{ExtraTools.parseDate("2026-02-29");isTrue("parseDate non-leap Feb29",false);}catch(Exception e){isTrue("parseDate non-leap Feb29",true);}
        try{ExtraTools.parseDate("31-04-2026");isTrue("parseDate Apr31",false);}catch(Exception e){isTrue("parseDate Apr31",true);}
        isTrue("parseDate bn digits",ExtraTools.parseDate("২০২৬-১২-৩১")
            .equals(java.time.LocalDate.of(2026,12,31)));
        long[] signed=ExtraTools.dateDiffSigned(
            java.time.LocalDate.of(2027,1,31),java.time.LocalDate.of(2026,12,31));
        isTrue("date signed negative",signed[3]==-31);
        try{ExtraTools.dateDiffOrdered(java.time.LocalDate.of(2027,1,31),
            java.time.LocalDate.of(2026,12,31));isTrue("date ordered refused",false);}catch(Exception e){isTrue("date ordered refused",true);}
        // 35 time fraction / overflow
        isTrue("time exact",ExtraTools.timeToSecondsExact(1,30,0)==5400);
        try{ExtraTools.timeToSecondsExact(1.5,0,0);isTrue("time fraction refused",false);}catch(Exception e){isTrue("time fraction refused",true);}
        try{ExtraTools.timeToSeconds(Long.MAX_VALUE,0,0);isTrue("time overflow",false);}catch(Exception e){isTrue("time overflow",true);}
        isTrue("time hms min no wrap",ExtraTools.secondsToHms(Long.MIN_VALUE).startsWith("-"));
        // 36 earthquake smaller magnitude wording
        isTrue("quake smaller wording",ExtraTools.quakeComparison(6,5).contains("কম"));
        isTrue("quake bigger wording",ExtraTools.quakeComparison(5,6).contains("বেশি"));
        isTrue("quake equal wording",ExtraTools.quakeComparison(5,5).contains("সমান"));
        try{ExtraTools.quakeEnergyRatio(5,11);isTrue("quake range",false);}catch(Exception e){isTrue("quake range",true);}
        // 38 percentage/average display keeps tiny values
        isTrue("formatDisplay tiny",CalcEngine.formatDisplay(0.0004).equals("0.0004"));
        isTrue("formatPercent tiny",CalcEngine.formatPercent(0.0004).equals("0.0004%"));
        isTrue("formatDisplay normal",CalcEngine.formatDisplay(25).equals("25.00"));
        // 39 EMI/split paisa exact
        java.util.List<double[]> sched3=ExtraTools.emiSchedule(10000,0,3);
        approxD("emi paisa p1",sched3.get(0)[1],3333.33,1e-9);
        approxD("emi paisa p3",sched3.get(2)[1],3333.34,1e-9);
        double paySum=0,princSum3=0;
        for(double[] row:sched3){paySum+=row[1];princSum3+=row[3];}
        approxD("emi paisa total",paySum,10000,1e-9);
        approxD("emi paisa principal",princSum3,10000,1e-9);
        java.util.List<double[]> sched4=ExtraTools.emiSchedule(100000,12,12);
        double princSum4=0;for(double[] row:sched4)princSum4+=row[3];
        approxD("emi interest principal exact",princSum4,100000,0.005);
        approxD("emi final balance 0",sched4.get(11)[4],0,1e-12);
        BigDecimal[] shares=CalcEngine.splitShares(new BigDecimal("100.00"),3);
        isTrue("split shares",shares[0].toPlainString().equals("33.34")
            &&shares[1].toPlainString().equals("33.33")
            &&shares[0].add(shares[1]).add(shares[2])
                .compareTo(new BigDecimal("100.00"))==0);
        BigDecimal[] bill=CalcEngine.splitBill(100,10,3);
        isTrue("split bill total",bill[0].compareTo(new BigDecimal("110.00"))==0
            &&bill[1].add(bill[2]).add(bill[3]).compareTo(bill[0])==0);
        // 40 grade rounding boundary = displayed value
        isTrue("marks 79.995 A+",ExtraTools.marksGrade(79.995).equals("A+"));
        isTrue("marks 79.99 A",ExtraTools.marksGrade(79.99).equals("A"));
        isTrue("gpa 3.995 A+",ExtraTools.gpaGrade(3.995).equals("A+"));
        isTrue("gpa 3.99 A",ExtraTools.gpaGrade(3.99).equals("A"));
        // 42 range helpers + engine ranges
        try{CalcEngine.requireRange(150,0,100,"Discount %");isTrue("requireRange",false);}catch(Exception e){isTrue("requireRange",true);}
        try{CalcEngine.requireWhole(2.5,1,10,"People");isTrue("requireWhole",false);}catch(Exception e){isTrue("requireWhole",true);}
        try{ExtraTools.clothingSize(5);isTrue("clothing range",false);}catch(Exception e){isTrue("clothing range",true);}
        try{ExtraTools.thunderKm(-1);isTrue("thunder range",false);}catch(Exception e){isTrue("thunder range",true);}
        try{ExtraTools.karatPureGrams(10,9);isTrue("karat range",false);}catch(Exception e){isTrue("karat range",true);}
        try{CalcEngine.bmiCategory(Double.NaN);isTrue("bmi cat NaN",false);}catch(Exception e){isTrue("bmi cat NaN",true);}
        // 47 small currency result never 0.00
        isTrue("moneySmart tiny",CalcEngine.moneySmart(new BigDecimal("0.00123")).equals("0.00123"));
        isTrue("moneySmart normal",CalcEngine.moneySmart(new BigDecimal("1234.5")).equals("1,234.50"));
        isTrue("moneySmart zero",CalcEngine.moneySmart(BigDecimal.ZERO).equals("0.00"));
        // 69 percent / 5x--3 guards
        isTrue("guard 5x--",CalcEngine.appendToken("5×-","−").equals("5×-"));
        eq(CalcEngine.appendToken(CalcEngine.appendToken("5×-","−"),"3"),"-15");
        isTrue("guard %%",CalcEngine.appendToken("50%","%").equals("50%"));
        isTrue("guard %digit",CalcEngine.appendToken("50%","2").equals("50%×2"));
        // 70 factorial display exact
        isTrue("fact display 22",CalcEngine.factorialDisplay(new BigDecimal("22"))
            .equals("1124000727777607680000"));
        isTrue("fact 171 exact",CalcEngine.factorial(new BigDecimal("171")).signum()>0);
        try{CalcEngine.factorial(new BigDecimal("1001"));isTrue("fact 1001 refused",false);}catch(Exception e){isTrue("fact 1001 refused",true);}
        // 71 profit zero / break-even
        isTrue("profit break-even",CalcEngine.profitLabel(100,100).equals("No profit, no loss"));
        approxD("profit zero pct",CalcEngine.profitPct(100,100),0,1e-12);
        isTrue("profit label loss",CalcEngine.profitLabel(100,80).equals("Loss"));
        // 73 sleep clock strict
        isTrue("clock 10:30 pm",ExtraTools.parseClockMinutes("10:30 pm")==22*60+30);
        isTrue("clock 12 am",ExtraTools.parseClockMinutes("12:00 am")==0);
        isTrue("clock 22:30",ExtraTools.parseClockMinutes("22:30")==22*60+30);
        try{ExtraTools.parseClockMinutes("13 pm");isTrue("clock 13pm refused",false);}catch(Exception e){isTrue("clock 13pm refused",true);}
        try{ExtraTools.parseClockMinutes("0 pm");isTrue("clock 0pm refused",false);}catch(Exception e){isTrue("clock 0pm refused",true);}
        try{ExtraTools.parseClockMinutes("24:00");isTrue("clock 24 refused",false);}catch(Exception e){isTrue("clock 24 refused",true);}
        try{ExtraTools.parseClockMinutes("10:75 pm");isTrue("clock min refused",false);}catch(Exception e){isTrue("clock min refused",true);}
        // 74 roman large clear error
        try{ExtraTools.romanConvert("4000");isTrue("roman 4000 clear",false);}catch(Exception e){isTrue("roman 4000 clear",e.getMessage().contains("1-3999"));}
        try{ExtraTools.romanConvert("99999999999999999999");isTrue("roman huge clear",false);}catch(Exception e){isTrue("roman huge clear",e.getMessage().contains("1-3999"));}
        isTrue("roman convert bn",ExtraTools.romanConvert("২০২৬").equals("2026 = MMXXVI"));
        isTrue("roman convert back",ExtraTools.romanConvert("MMXXVI").equals("MMXXVI = 2026"));
        // 75 optional negative is an error naming the field
        approxD("optional blank",CalcEngine.parseOptionalNonNegative("",0,"Gold price"),0,1e-12);
        try{CalcEngine.parseOptionalNonNegative("-5",0,"Gold price");isTrue("optional negative",false);}catch(Exception e){isTrue("optional negative",e.getMessage().contains("Gold price"));}
        approxD("optional bn",CalcEngine.parseOptional("৫",0,"X"),5,1e-12);
        // 76 water glasses round up
        isTrue("water glasses 2.1L",ExtraTools.waterGlasses(2.1)==9);
        isTrue("water glasses 2.0L",ExtraTools.waterGlasses(2.0)==8);
        isTrue("water glasses 0",ExtraTools.waterGlasses(0)==0);
        // 78 GPA scales separate
        try{ExtraTools.cgpa(new double[]{4.5},new double[]{3});isTrue("cgpa 4.5 on 4-scale",false);}catch(Exception e){isTrue("cgpa 4.5 on 4-scale",true);}
        approxD("cgpa 5-scale",ExtraTools.cgpa(new double[]{5.0,4.0},
            new double[]{1,1},5.0),4.5,1e-12);
        isTrue("gpa grade 5-scale A",ExtraTools.gpaGrade(4.5,5.0).equals("A"));
        isTrue("gpa grade 5-scale A+",ExtraTools.gpaGrade(5.0,5.0).equals("A+"));
        try{ExtraTools.gpaGrade(4.5);isTrue("gpa grade 4.5 on 4-scale",false);}catch(Exception e){isTrue("gpa grade 4.5 on 4-scale",true);}
        // 81 salary 0 with overtime
        try{ExtraTools.salary(0,25,8,10,0);isTrue("salary 0 overtime no rate",false);}catch(Exception e){isTrue("salary 0 overtime no rate",true);}
        double[] sal0=ExtraTools.salary(0,25,8,10,200);
        approxD("salary 0 overtime with rate",sal0[2],2000,1e-9);
        approxD("salary 0 total",sal0[3],2000,1e-9);
        
        // search: synonym/fuzzy/multiword
        ok(SearchEngine.matches("ওজন","Weight Converter ওজন"),"search bn weight");
        ok(SearchEngine.matches("ওজোন","Weight Converter ওজন"),"search fuzzy bn typo");
        ok(SearchEngine.matches("calculater","calculator হিসাব"),"search fuzzy en typo");
        ok(SearchEngine.matches("সোনা দাম","gold সোনা live দাম"),"search multiword");
        ok(SearchEngine.matches("ডলার","currency ডলার usd"),"search dollar");
        ok(!SearchEngine.matches("xyzqq","gold সোনা"),"search no match");
        ok(SearchEngine.score("gold","gold সোনা")>SearchEngine.score("gold","golden old"),"search ranking");
        // auto-recalculate sequence: same 50kg, selector Earth->Mars then Mars->Moon
        approxD("auto planet Mars 18.92",
            ExtraTools.planetWeight(new BigDecimal("50"),0,1).doubleValue(),
            18.915,0.001);
        approxD("auto planet Moon 8.26",
            ExtraTools.planetWeight(new BigDecimal("50"),0,2).doubleValue(),
            50*1.62/9.807,1e-9);
        isTrue("auto planet Moon rounded 8.26",
            String.format(java.util.Locale.US,"%.2f",
                ExtraTools.planetWeight(new BigDecimal("50"),0,2).doubleValue())
                .equals("8.26"));
        // representative selector changes recompute from same input
        approxD("auto karat 24K pure",ExtraTools.karatPureGrams(11.664,0),11.664,1e-9);
        approxD("auto karat 22K pure",ExtraTools.karatPureGrams(11.664,1),11.664*22.0/24,1e-9);
        approxD("auto cgpa changed rows",ExtraTools.cgpa(
            new double[]{4.0,3.5},new double[]{3,2}),3.8,1e-9);
        approxD("auto convert BDT->INR sample",ExtraTools.convertAny(
            new BigDecimal("1000"),new BigDecimal("0.0085"),
            new BigDecimal("0.012")).doubleValue(),1000*0.0085/0.012,1e-6);
        // ---- math/logic audit round 2 ----
        // EMI totals match the paisa rows exactly
        BigDecimal[] emiTot=ExtraTools.emiScheduleTotals(
            ExtraTools.emiSchedule(100000,12,12));
        isTrue("emi totals principal",emiTot[2].compareTo(new BigDecimal("100000.00"))==0);
        isTrue("emi totals pay=int+princ",
            emiTot[0].compareTo(emiTot[1].add(emiTot[2]))==0);
        BigDecimal[] emiTot0=ExtraTools.emiScheduleTotals(
            ExtraTools.emiSchedule(10000,0,3));
        isTrue("emi totals 0% exact",emiTot0[0].compareTo(new BigDecimal("10000.00"))==0
            &&emiTot0[1].signum()==0);
        // age: never negative days, Feb 29 / month-end sane
        long[] ageLeap=ExtraTools.ageYmd(java.time.LocalDate.of(2024,2,29),
            java.time.LocalDate.of(2025,2,28));
        isTrue("age feb29 no negative days",ageLeap[2]>=0&&ageLeap[3]==365);
        long[] ageMe=ExtraTools.ageYmd(java.time.LocalDate.of(2020,1,31),
            java.time.LocalDate.of(2020,3,30));
        isTrue("age month-end no negative days",ageMe[0]==0&&ageMe[1]==1&&ageMe[2]==30);
        // exact live age to the second (fixed clock)
        long[] ageSec=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2004,4,3,10,30,45),
            java.time.LocalDateTime.of(2026,12,31,17,20,11));
        isTrue("age exact ymd hms",ageSec[0]==22&&ageSec[1]==8&&ageSec[2]==28
            &&ageSec[3]==6&&ageSec[4]==49&&ageSec[5]==26);
        isTrue("age exact totals",ageSec[9]==ageSec[8]*60+26
            &&ageSec[8]==ageSec[7]*60+49&&ageSec[7]==ageSec[6]*24+6);
        long[] ageTick1=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2000,1,1,0,0,0),
            java.time.LocalDateTime.of(2026,1,1,0,0,1));
        long[] ageTick2=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2000,1,1,0,0,0),
            java.time.LocalDateTime.of(2026,1,1,0,0,2));
        isTrue("age ticks each second",ageTick2[5]==ageTick1[5]+1
            &&ageTick2[9]==ageTick1[9]+1&&ageTick2[10]==ageTick1[10]-1);
        long[] ageLeapExact=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2024,2,29,12,0,0),
            java.time.LocalDateTime.of(2025,2,28,12,0,0));
        isTrue("age feb29 turns 1 on feb28",ageLeapExact[0]==1
            &&ageLeapExact[1]==0&&ageLeapExact[2]==0&&ageLeapExact[6]==365);
        isTrue("next birthday feb29 leap again",
            ExtraTools.nextBirthdayDateTime(
                java.time.LocalDateTime.of(2024,2,29,12,0,0),
                java.time.LocalDateTime.of(2027,3,1,0,0,0))
                .equals(java.time.LocalDateTime.of(2028,2,29,12,0,0)));
        long[] ageMonthEnd=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2021,1,31,23,0,0),
            java.time.LocalDateTime.of(2021,2,28,23,0,0));
        isTrue("age jan31 to feb28 one month",ageMonthEnd[0]==0
            &&ageMonthEnd[1]==1&&ageMonthEnd[2]==0&&ageMonthEnd[6]==28);
        long[] ageBeforeTime=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2000,6,15,10,30,45),
            java.time.LocalDateTime.of(2026,6,15,10,30,44));
        isTrue("age one second before birthday",ageBeforeTime[0]==25
            &&ageBeforeTime[1]==11&&ageBeforeTime[10]==1
            &&ageBeforeTime[11]==26);
        long[] ageAtBirthday=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2000,6,15,10,30,45),
            java.time.LocalDateTime.of(2026,6,15,10,30,45));
        isTrue("age at birthday second",ageAtBirthday[0]==26
            &&ageAtBirthday[10]==0&&ageAtBirthday[11]==26);
        long[] ageNewborn=ExtraTools.ageExact(
            java.time.LocalDateTime.of(2026,12,31,17,20,11),
            java.time.LocalDateTime.of(2026,12,31,17,20,11));
        isTrue("age newborn zero",ageNewborn[9]==0&&ageNewborn[0]==0);
        try{ExtraTools.ageExact(
            java.time.LocalDateTime.of(2026,12,31,17,20,12),
            java.time.LocalDateTime.of(2026,12,31,17,20,11));
            isTrue("age future second refused",false);}
        catch(Exception e){isTrue("age future second refused",true);}
        isTrue("clock seconds am",ExtraTools.parseClockSeconds("10:30:45 am")
            ==10*3600+30*60+45);
        isTrue("clock seconds 24h",ExtraTools.parseClockSeconds("22:30:45")
            ==22*3600+30*60+45);
        isTrue("clock seconds bn digits",
            ExtraTools.parseClockSeconds("১০:৩০:৪৫ pm")==22*3600+30*60+45);
        isTrue("clock seconds optional",ExtraTools.parseClockSeconds("6 am")==6*3600);
        try{ExtraTools.parseClockSeconds("10:30:60 am");
            isTrue("clock sec 60 refused",false);}
        catch(Exception e){isTrue("clock sec 60 refused",true);}
        try{ExtraTools.parseClockSeconds("13:00:00 pm");
            isTrue("clock sec 13pm refused",false);}
        catch(Exception e){isTrue("clock sec 13pm refused",true);}
        // gold price: 2 vori 22K = 23.328 g, pure 21.384 g
        double[] gp22=ExtraTools.goldPriceBdt(23.328,1,3551.32,119.5);
        approxD("gold 22k per vori x2 = total",gp22[1]*2,gp22[2],1e-6);
        approxD("gold 22k per gram x grams = total",gp22[0]*23.328,gp22[2],1e-6);
        approxD("gold 22k total = pure x 24k gram",gp22[2],
            21.384*(3551.32/31.1034768*119.5),1e-6);
        double[] gp24=ExtraTools.goldPriceBdt(11.664,0,3551.32,119.5);
        approxD("gold 24k one vori",gp24[2],gp24[1],1e-9);
        isTrue("gold 22k cheaper than 24k",gp22[0]<gp24[0]);
        double[] gm=ExtraTools.goldManualPrice(23.328,150000);
        approxD("gold manual 2 vori total",gm[1],300000,1e-9);
        approxD("gold manual per gram",gm[0],150000/11.664,1e-9);
        double[][] gall=ExtraTools.goldPriceAllKarats(11.664,3551.32,119.5);
        isTrue("gold all karats count",gall.length==4);
        approxD("gold all 22k ratio",gall[1][2]/gall[0][2],22.0/24.0,1e-12);
        approxD("gold all 18k per vori",gall[3][1],gall[3][0]*11.664,1e-9);
        double[][] gmall=ExtraTools.goldManualAllKarats(23.328,1,150000);
        approxD("gold manual all selected exact",gmall[1][2],300000,1e-9);
        approxD("gold manual all 24k proportional",gmall[0][1],150000*24.0/22.0,1e-9);
        approxD("gold manual all 18k proportional",gmall[3][1],150000*18.0/22.0,1e-9);
        try{ExtraTools.goldPriceBdt(10,1,0,119.5);
            isTrue("gold spot zero refused",false);}
        catch(Exception e){isTrue("gold spot zero refused",true);}
        try{ExtraTools.goldManualPrice(10,-5);
            isTrue("gold manual negative refused",false);}
        catch(Exception e){isTrue("gold manual negative refused",true);}
        // time fraction preserved, not truncated/rejected
        isTrue("time 1.5h",ExtraTools.timeToSecondsDecimal(1.5,0,0)
            .compareTo(new BigDecimal("5400"))==0);
        isTrue("time 0.5m",ExtraTools.timeToSecondsDecimal(0,0.5,0)
            .compareTo(new BigDecimal("30"))==0);
        isTrue("duration frac",ExtraTools.formatDuration(new BigDecimal("5401.25"))
            .equals("1h 30m 1.25s"));
        try{ExtraTools.timeToSecondsDecimal(-1,0,0);isTrue("time decimal neg",false);}
        catch(Exception e){isTrue("time decimal neg",true);}
        // number to words: commas, decimal, huge, no crash
        isTrue("words comma lakh",ExtraTools.numberToWords("1,00,000",true)
            .equals("এক লক্ষ"));
        isTrue("words comma western",ExtraTools.numberToWords("100,000",false)
            .equals("one lakh"));
        isTrue("words bn digits",ExtraTools.numberToWords("১২৫০",true)
            .equals("এক হাজার দুই শত পঞ্চাশ"));
        isTrue("words decimal",ExtraTools.numberToWords("1250.50",true)
            .equals("এক হাজার দুই শত পঞ্চাশ দশমিক পাঁচ শূন্য"));
        isTrue("words negative",ExtraTools.numberToWords("-5",false).equals("minus five"));
        try{ExtraTools.numberToWords("1,2",true);isTrue("words bad comma",false);}
        catch(Exception e){isTrue("words bad comma",true);}
        try{ExtraTools.numberToWords("abc",true);isTrue("words garbage",false);}
        catch(Exception e){isTrue("words garbage",true);}
        isTrue("words Long.MIN no crash",
            ExtraTools.numberToBangla(Long.MIN_VALUE).startsWith("ঋণাত্মক")
            &&ExtraTools.numberToEnglish(Long.MIN_VALUE).startsWith("minus"));
        isTrue("words big typed",ExtraTools.numberToWords("99999999999999999999",false)
            .contains("crore"));
        // bazar validation + paisa totals
        isTrue("bazar line",ExtraTools.bazarLineTotal(2.5,60)
            .compareTo(new BigDecimal("150.00"))==0);
        isTrue("bazar total",ExtraTools.bazarTotal(new double[]{2,1.5},
            new double[]{50,33.333}).compareTo(new BigDecimal("150.00"))==0);
        isTrue("bazar remaining",ExtraTools.bazarRemaining(200,
            new BigDecimal("150.00")).compareTo(new BigDecimal("50.00"))==0);
        try{ExtraTools.validateBazarItem("",1,10);isTrue("bazar blank name",false);}
        catch(Exception e){isTrue("bazar blank name",true);}
        try{ExtraTools.validateBazarItem("চাল",0,10);isTrue("bazar qty 0",false);}
        catch(Exception e){isTrue("bazar qty 0",true);}
        try{ExtraTools.validateBazarItem("চাল",1,-10);isTrue("bazar price neg",false);}
        catch(Exception e){isTrue("bazar price neg",true);}
        // factorial large whole message + exact
        try{CalcEngine.factorial(new BigDecimal("1E20"));isTrue("fact huge whole",false);}
        catch(Exception e){isTrue("fact huge whole",e.getMessage().contains("Whole-number"));}
        isTrue("fact 100 exact len",CalcEngine.factorialDisplay(new BigDecimal("100")).length()==158);
        // BMI category = displayed value boundary
        isTrue("bmi 24.996 overweight",CalcEngine.bmiCategory(24.996).equals("Overweight"));
        isTrue("bmi 18.496 normal",CalcEngine.bmiCategory(18.496).equals("Normal"));
        isTrue("bmi 29.996 obese",CalcEngine.bmiCategory(29.996).equals("Obese"));
        isTrue("bmi 24.99 normal",CalcEngine.bmiCategory(24.99).equals("Normal"));
        // ANS / append explicit multiply
        isTrue("append ANS digit",CalcEngine.appendToken("ANS","2").equals("ANS×2"));
        isTrue("append digit ANS",CalcEngine.appendToken("2","ANS").equals("2×ANS"));
        isTrue("append ) digit",CalcEngine.appendToken("(2+3)","4").equals("(2+3)×4"));
        // tape exact total
        isTrue("tape thirds display 1",CalcEngine.format(
            CalcEngine.tapeTotalExpressions(new String[]{"1÷3","1÷3","1÷3"},null)).equals("1"));
        isTrue("tape sum exact",CalcEngine.tapeTotal(
            new BigDecimal[]{new BigDecimal("0.1"),new BigDecimal("0.2")})
            .compareTo(new BigDecimal("0.3"))==0);
        // zakat cash-only, no metal price needed
        approxD("zakat cash only",CalcEngine.zakatCashOnly(1000000,0,700000),25000,1e-9);
        approxD("zakat cash below nisab",CalcEngine.zakatCashOnly(100000,0,700000),0,1e-12);
        double[] zakCash=ExtraTools.zakatDetailedWithNisab(1000000,0,0,0,0,0,0,700000);
        approxD("zakat detailed cash-only nisab",zakCash[2],25000,1e-9);
        // salary part-time fractional days/hours
        double[] salPt=ExtraTools.salary(30000,12.5,4.5,0,0);
        approxD("salary part-time daily",salPt[0],2400,1e-9);
        approxD("salary part-time hourly",salPt[1],2400/4.5,1e-9);
        // discount paisa consistency final+saved=price, reverse roundtrip
        BigDecimal dFin=CalcEngine.discountFinalPaisa(999,33);
        isTrue("discount final paisa",dFin.compareTo(new BigDecimal("669.33"))==0);
        isTrue("discount final+saved",dFin.add(CalcEngine.discountSavedPaisa(999,33))
            .compareTo(new BigDecimal("999.00"))==0);
        isTrue("discount reverse paisa",ExtraTools.discountOriginalPaisa(669.33,33)
            .compareTo(new BigDecimal("999.00"))==0);
        // ring: no negative US size
        try{ExtraTools.ringSizes(30);isTrue("ring negative US refused",false);}
        catch(Exception e){isTrue("ring negative US refused",true);}
        approxD("ring US0 boundary",ExtraTools.ringSizes(36.54)[1],0,1e-9);
        approxD("ring from diameter",ExtraTools.ringSizesFromDiameter(52/Math.PI)[1],
            ExtraTools.ringSizes(52)[1],1e-9);
        try{ExtraTools.ringSizesFromDiameter(-5);isTrue("ring diameter neg",false);}
        catch(Exception e){isTrue("ring diameter neg",true);}
        // planet age: Sun refused, planets fine
        try{ExtraTools.planetAge(30,10);isTrue("planetAge sun refused",false);}
        catch(Exception e){isTrue("planetAge sun refused",true);}
        approxD("planetAge earth",ExtraTools.planetAge(30,0),30,1e-12);
        // small/huge values never 0.00 / overflow
        isTrue("moneySmart huge exact",CalcEngine.moneySmart(new BigDecimal("12345678901234567890.5"))
            .equals("12,345,678,901,234,567,890.50"));
        isTrue("money BigDecimal half up",CalcEngine.money(new BigDecimal("2.675")).equals("2.68"));
        // copy precision: full, no parens, round-trips
        isTrue("copyExact neg",CalcEngine.copyExact(new BigDecimal("-2.5")).equals("-2.5"));
        isTrue("copyExact third roundtrip",CalcEngine.eval(
            CalcEngine.copyExact(CalcEngine.eval("1÷3")))
            .compareTo(CalcEngine.eval("1÷3"))==0);
        isTrue("copyExact not display",CalcEngine.copyExact(CalcEngine.eval("1÷3")).length()>20);
        // Roman friendly for negative/decimal
        try{ExtraTools.romanConvert("-5");isTrue("roman negative friendly",false);}
        catch(Exception e){isTrue("roman negative friendly",e.getMessage().contains("1-3999"));}
        try{ExtraTools.romanConvert("3.5");isTrue("roman decimal friendly",false);}
        catch(Exception e){isTrue("roman decimal friendly",e.getMessage().contains("whole"));}
        // voice Bangla hundreds + negative
        isTrue("voice দুইশো",ExtraTools.parseVoice("দুইশো").equals("200"));
        isTrue("voice পাঁচশো পঞ্চাশ",ExtraTools.parseVoice("পাঁচশো পঞ্চাশ").equals("550"));
        isTrue("voice এক হাজার দুইশো",ExtraTools.parseVoice("এক হাজার দুইশো").equals("1200"));
        isTrue("voice ঋণাত্মক",ExtraTools.parseVoice("ঋণাত্মক পাঁচ").equals("-5"));
        isTrue("voice negative en",ExtraTools.parseVoice("negative five").equals("-5"));
        isTrue("voice ঋণাত্মক expr",ExtraTools.parseVoice("পাঁচ যোগ ঋণাত্মক তিন").equals("5+-3"));
        eq(ExtraTools.parseVoice("পাঁচশো পঞ্চাশ যোগ পঞ্চাশ"),"600");
        // saved-input restore sequence: planet weight Earth 100 -> Mars,
        // serialize inputs+result, "exit", restore, recompute same result
        {
            java.util.Map<String,String[]> savedInputs=new java.util.HashMap<>();
            java.util.Map<String,String> savedResults=new java.util.HashMap<>();
            savedInputs.put("planet",new String[]{"100"});
            java.math.BigDecimal mars=ExtraTools.planetWeight(new java.math.BigDecimal("100"),0,1);
            savedResults.put("planet","Mars: "+CalcEngine.format(mars)+" kg");
            StringBuilder ser=new StringBuilder();
            for(java.util.Map.Entry<String,String[]> e:savedInputs.entrySet())
                ser.append(e.getKey()).append('=').append(String.join(",",e.getValue())).append(';');
            ser.append("result=").append(savedResults.get("planet"));
            String restored=ser.toString();
            isTrue("restore planet input 100",restored.contains("planet=100"));
            isTrue("restore planet result present",restored.contains("result=Mars:"));
            approxD("planet 100 Earth->Mars",mars.doubleValue(),37.83,0.01);
            java.math.BigDecimal again=ExtraTools.planetWeight(
                new java.math.BigDecimal(restored.split("planet=")[1].split(";")[0]),0,1);
            isTrue("restore recompute identical",again.compareTo(mars)==0);
            // clear/reset removes saved input+result, history untouched concept
            savedInputs.remove("planet"); savedResults.remove("planet");
            isTrue("reset clears saved",savedInputs.isEmpty()&&savedResults.isEmpty());
        }
System.out.println("TESTS: "+passed+" passed, "+failed+" failed");
        if(failed>0)System.exit(1);
    }
}
