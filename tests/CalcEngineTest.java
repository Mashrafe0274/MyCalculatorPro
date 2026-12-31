package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;

/** JVM self-tests: javac CalcEngine.java CalcEngineTest.java && java ...CalcEngineTest */
public class CalcEngineTest {
    static int passed=0, failed=0;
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
        approxD("elec 100",ExtraTools.electricitySlabBill(100),
            50*4.63+25*5.26+25*7.20,1e-9);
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
        approxD("elec 75",ExtraTools.electricitySlabBill(75),50*4.63+25*5.26,1e-9);
        approxD("elec 200",ExtraTools.electricitySlabBill(200),
            50*4.63+25*5.26+125*7.20,1e-9);
        approxD("elec 601",ExtraTools.electricitySlabBill(601),
            50*4.63+25*5.26+125*7.20+100*7.59+100*8.02+200*12.67+14.61,1e-9);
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
        System.out.println("TESTS: "+passed+" passed, "+failed+" failed");
        if(failed>0)System.exit(1);
    }
}
