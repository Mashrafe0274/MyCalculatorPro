package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Pure-Java logic for the v2.1 everyday tools (JVM-testable). */
public final class ExtraTools {
    private ExtraTools(){}
    static CalcEngine.CalcException err(String m){return new CalcEngine.CalcException(m);}
    static void nonNeg(double v,String n){if(!(v>=0)||Double.isInfinite(v))throw err(n+" cannot be negative");}
    static void pos(double v,String n){if(!(v>0)||Double.isInfinite(v))throw err(n+" must be greater than 0");}

    // ---------- 1. Bangladesh land ----------
    // Bangladesh standard: 1 শতাংশ (decimal) = 435.6 sq ft,
    // 1 কাঠা = 720 sq ft, 1 বিঘা = 20 কাঠা = 14,400 sq ft,
    // 1 একর = 100 শতাংশ = 43,560 sq ft, 1 ছটাক = 45 sq ft
    // (16 ছটাক = 1 কাঠা), 1 গণ্ডা = 2 ছটাক = 90 sq ft.
    public static final String[] LAND_UNITS={"শতাংশ","কাঠা","বিঘা","একর","ছটাক","গণ্ডা","sq ft"};
    public static final double[] LAND_SQFT={435.6,720,14400,43560,45,90,1};
    public static double[] landConvert(double value,int from){
        nonNeg(value,"Value");
        if(from<0||from>=LAND_UNITS.length)throw err("Invalid unit");
        BigDecimal sq=BigDecimal.valueOf(value)
                .multiply(BigDecimal.valueOf(LAND_SQFT[from]));
        double[] o=new double[LAND_UNITS.length];
        for(int i=0;i<o.length;i++)o[i]=sq.divide(
                BigDecimal.valueOf(LAND_SQFT[i]),CalcEngine.MC).doubleValue();
        return o;
    }

    // ---------- 2. Gold ----------
    // 1 ভরি = 11.664 g, 1 আনা = 0.729 g (16 আনা = 1 ভরি),
    // 1 রতি = 0.1215 g (6 রতি = 1 আনা, 96 রতি = 1 ভরি).
    public static final String[] GOLD_UNITS={"ভরি","আনা","রতি","গ্রাম"};
    public static final double[] GOLD_GRAMS={11.664,0.729,0.1215,1};
    public static double goldGrams(double value,int from){
        nonNeg(value,"Value");
        if(from<0||from>=GOLD_UNITS.length)throw err("Invalid unit");
        return BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(GOLD_GRAMS[from])).doubleValue();
    }
    /** Breakdown of grams into ভরি/আনা/রতি remainder parts. */
    public static double[] goldBreakdown(double grams){
        nonNeg(grams,"Weight");
        double vori=Math.floor(grams/11.664);
        double rem=grams-vori*11.664;
        double ana=Math.floor(rem/0.729+1e-9);
        rem-=ana*0.729;
        double roti=rem/0.1215;
        if(roti>5.9995){roti=0;ana++;}
        if(ana>=16){ana-=16;vori++;}
        return new double[]{vori,ana,roti};
    }

    // ---------- 3. Electricity estimate ----------
    // Illustrative residential slabs (taka/unit), clearly an estimate;
    // the user can override with their own average rate.
    public static final double[][] ELEC_SLABS={
        {50,4.63},{75,5.26},{200,7.20},{300,7.59},{400,8.02},{600,12.67},{Double.MAX_VALUE,14.61}};
    public static double electricitySlabBill(double units){
        nonNeg(units,"Units");
        BigDecimal bill=BigDecimal.ZERO;double prev=0;
        for(double[] s:ELEC_SLABS){
            if(units<=prev)break;
            double inSlab=Math.min(units,s[0])-prev;
            if(inSlab>0)bill=bill.add(BigDecimal.valueOf(inSlab)
                    .multiply(BigDecimal.valueOf(s[1])));
            prev=s[0];
        }
        return bill.doubleValue();
    }

    // ---------- 4. Fuel ----------
    public static double[] fuelCost(double km,double kmPerLitre,double pricePerLitre){
        nonNeg(km,"Distance");pos(kmPerLitre,"Mileage");nonNeg(pricePerLitre,"Fuel price");
        BigDecimal litres=BigDecimal.valueOf(km)
                .divide(BigDecimal.valueOf(kmPerLitre),CalcEngine.MC);
        return new double[]{litres.doubleValue(),
                litres.multiply(BigDecimal.valueOf(pricePerLitre)).doubleValue()};
    }

    // ---------- 5. Salary ----------
    /** returns {daily, hourly, overtimePay, totalWithOvertime} */
    public static double[] salary(double monthly,double workingDays,double hoursPerDay,
                                  double overtimeHours,double overtimeRate){
        nonNeg(monthly,"Monthly salary");pos(workingDays,"Working days");
        pos(hoursPerDay,"Hours per day");nonNeg(overtimeHours,"Overtime hours");
        nonNeg(overtimeRate,"Overtime rate");
        BigDecimal daily=BigDecimal.valueOf(monthly)
                .divide(BigDecimal.valueOf(workingDays),CalcEngine.MC);
        BigDecimal hourly=daily.divide(BigDecimal.valueOf(hoursPerDay),CalcEngine.MC);
        BigDecimal rate=overtimeRate>0?BigDecimal.valueOf(overtimeRate):hourly;
        BigDecimal ot=rate.multiply(BigDecimal.valueOf(overtimeHours));
        return new double[]{daily.doubleValue(),hourly.doubleValue(),
                ot.doubleValue(),BigDecimal.valueOf(monthly).add(ot).doubleValue()};
    }

    // ---------- 6. GPA / CGPA ----------
    public static double cgpa(double[] points,double[] credits){
        if(points==null||credits==null||points.length==0||points.length!=credits.length)
            throw err("Add at least one subject");
        double sum=0,cr=0;
        for(int i=0;i<points.length;i++){
            if(points[i]<0||points[i]>5)throw err("Grade point must be 0-5");
            pos(credits[i],"Credit");
            sum+=points[i]*credits[i];cr+=credits[i];
        }
        return sum/cr;
    }
    public static String gpaGrade(double g){
        if(g>=4.0)return "A+"; if(g>=3.75)return "A"; if(g>=3.5)return "A-";
        if(g>=3.25)return "B+"; if(g>=3.0)return "B"; if(g>=2.75)return "B-";
        if(g>=2.5)return "C+"; if(g>=2.25)return "C"; if(g>=2.0)return "D";
        return "F";
    }

    // ---------- 7. Marks percentage + Bangladesh grade ----------
    // Bangladesh board scale: 80+ A+, 70+ A, 60+ A-, 50+ B, 40+ C, 33+ D, below F.
    public static String marksGrade(double pct){
        if(pct>=80)return "A+"; if(pct>=70)return "A"; if(pct>=60)return "A-";
        if(pct>=50)return "B"; if(pct>=40)return "C"; if(pct>=33)return "D";
        return "F";
    }
    public static double marksPercent(double obtained,double total){
        nonNeg(obtained,"Obtained marks");pos(total,"Total marks");
        if(obtained>total)throw err("Obtained marks cannot be more than total marks");
        return obtained/total*100;
    }

    // ---------- 8. Date difference ----------
    public static LocalDate parseDate(String s){
        if(s==null)throw err("Write date like 2026-12-31");
        String t=s.trim().replace('/','-');
        String[] p=t.split("-");
        if(p.length!=3)throw err("Write date like 2026-12-31");
        try{
            int a=Integer.parseInt(p[0]),b=Integer.parseInt(p[1]),c=Integer.parseInt(p[2]);
            if(p[0].length()==4)return LocalDate.of(a,b,c);
            return LocalDate.of(c,b,a); // DD-MM-YYYY also accepted
        }catch(Exception e){throw err("That date does not exist");}
    }
    /** {years, months, days, totalDays} from start to end (absolute). */
    public static long[] dateDiff(LocalDate start,LocalDate end){
        LocalDate a=start.isAfter(end)?end:start, b=start.isAfter(end)?start:end;
        Period p=Period.between(a,b);
        return new long[]{p.getYears(),p.getMonths(),p.getDays(),
                ChronoUnit.DAYS.between(a,b)};
    }

    // ---------- 9. Time add/subtract ----------
    public static long timeToSeconds(long h,long m,long s){
        if(h<0||m<0||s<0)throw err("Time cannot be negative");
        return h*3600+m*60+s;
    }
    public static String secondsToHms(long total){
        String sign=total<0?"-":""; long t=Math.abs(total);
        return sign+(t/3600)+"h "+((t%3600)/60)+"m "+(t%60)+"s";
    }

    // ---------- 10. Number to words (lakh/crore) ----------
    static final String[] BN_ONES={"শূন্য","এক","দুই","তিন","চার","পাঁচ","ছয়","সাত","আট","নয়","দশ",
        "এগারো","বারো","তেরো","চৌদ্দ","পনেরো","ষোলো","সতেরো","আঠারো","ঊনিশ","বিশ",
        "একুশ","বাইশ","তেইশ","চব্বিশ","পঁচিশ","ছাব্বিশ","সাতাশ","আটাশ","ঊনত্রিশ","ত্রিশ",
        "একত্রিশ","বত্রিশ","তেত্রিশ","চৌত্রিশ","পঁয়ত্রিশ","ছত্রিশ","সাঁইত্রিশ","আটত্রিশ","ঊনচল্লিশ","চল্লিশ",
        "একচল্লিশ","বিয়াল্লিশ","তেতাল্লিশ","চুয়াল্লিশ","পঁয়তাল্লিশ","ছেচল্লিশ","সাতচল্লিশ","আটচল্লিশ","ঊনপঞ্চাশ","পঞ্চাশ",
        "একান্ন","বাহান্ন","তিপ্পান্ন","চুয়ান্ন","পঞ্চান্ন","ছাপ্পান্ন","সাতান্ন","আটান্ন","ঊনষাট","ষাট",
        "একষট্টি","বাষট্টি","তেষট্টি","চৌষট্টি","পঁয়ষট্টি","ছেষট্টি","সাতষট্টি","আটষট্টি","ঊনসত্তর","সত্তর",
        "একাত্তর","বাহাত্তর","তিয়াত্তর","চুয়াত্তর","পঁচাত্তর","ছিয়াত্তর","সাতাত্তর","আটাত্তর","ঊনআশি","আশি",
        "একাশি","বিরাশি","তিরাশি","চুরাশি","পঁচাশি","ছিয়াশি","সাতাশি","আটাশি","ঊননব্বই","নব্বই",
        "একানব্বই","বিরানব্বই","তিরানব্বই","চুরানব্বই","পঁচানব্বই","ছিয়ানব্বই","সাতানব্বই","আটানব্বই","নিরানব্বই"};
    static String bnBelow1000(long n){
        StringBuilder sb=new StringBuilder();
        if(n>=100){sb.append(BN_ONES[(int)(n/100)]).append(" শত");n%=100;if(n>0)sb.append(' ');}
        if(n>0)sb.append(BN_ONES[(int)n]);
        return sb.toString();
    }
    public static String numberToBangla(long n){
        if(n==0)return BN_ONES[0];
        if(n<0)return "ঋণাত্মক "+numberToBangla(-n);
        StringBuilder sb=new StringBuilder();
        long crore=n/10000000; n%=10000000;
        if(crore>0)sb.append(numberToBangla(crore)).append(" কোটি");
        long lakh=n/100000; n%=100000;
        if(lakh>0){if(sb.length()>0)sb.append(' ');sb.append(BN_ONES[(int)lakh]).append(" লক্ষ");}
        long thousand=n/1000; n%=1000;
        if(thousand>0){if(sb.length()>0)sb.append(' ');sb.append(BN_ONES[(int)thousand]).append(" হাজার");}
        if(n>0){if(sb.length()>0)sb.append(' ');sb.append(bnBelow1000(n));}
        return sb.toString();
    }
    static final String[] EN_ONES={"zero","one","two","three","four","five","six","seven","eight","nine",
        "ten","eleven","twelve","thirteen","fourteen","fifteen","sixteen","seventeen","eighteen","nineteen"};
    static final String[] EN_TENS={"","","twenty","thirty","forty","fifty","sixty","seventy","eighty","ninety"};
    static String enBelow1000(long n){
        StringBuilder sb=new StringBuilder();
        if(n>=100){sb.append(EN_ONES[(int)(n/100)]).append(" hundred");n%=100;if(n>0)sb.append(' ');}
        if(n>=20){sb.append(EN_TENS[(int)(n/10)]);if(n%10>0)sb.append('-').append(EN_ONES[(int)(n%10)]);}
        else if(n>0)sb.append(EN_ONES[(int)n]);
        return sb.toString();
    }
    public static String numberToEnglish(long n){
        if(n==0)return "zero";
        if(n<0)return "minus "+numberToEnglish(-n);
        StringBuilder sb=new StringBuilder();
        long crore=n/10000000; n%=10000000;
        if(crore>0)sb.append(numberToEnglish(crore)).append(" crore");
        long lakh=n/100000; n%=100000;
        if(lakh>0){if(sb.length()>0)sb.append(' ');sb.append(enBelow1000(lakh)).append(" lakh");}
        long thousand=n/1000; n%=1000;
        if(thousand>0){if(sb.length()>0)sb.append(' ');sb.append(enBelow1000(thousand)).append(" thousand");}
        if(n>0){if(sb.length()>0)sb.append(' ');sb.append(enBelow1000(n));}
        return sb.toString();
    }

    // ---------- 11. Roman numerals ----------
    public static String toRoman(long n){
        if(n<1||n>3999)throw err("Roman numbers work for 1-3999");
        int[] vals={1000,900,500,400,100,90,50,40,10,9,5,4,1};
        String[] syms={"M","CM","D","CD","C","XC","L","XL","X","IX","V","IV","I"};
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<vals.length;i++)while(n>=vals[i]){sb.append(syms[i]);n-=vals[i];}
        return sb.toString();
    }
    public static long fromRoman(String s){
        if(s==null)throw err("Write a number or Roman numeral");
        String t=s.trim().toUpperCase(Locale.US);
        if(!t.matches("[IVXLCDM]+"))throw err("Invalid Roman numeral");
        Map<Character,Integer> m=new HashMap<>();
        m.put('I',1);m.put('V',5);m.put('X',10);m.put('L',50);
        m.put('C',100);m.put('D',500);m.put('M',1000);
        long total=0;
        for(int i=0;i<t.length();i++){
            int cur=m.get(t.charAt(i));
            int next=i+1<t.length()?m.get(t.charAt(i+1)):0;
            total+=cur<next?-cur:cur;
        }
        // Reject non-standard forms like IIII, VX, IC.
        if(total<1||total>3999||!toRoman(total).equals(t))
            throw err("Invalid Roman numeral");
        return total;
    }

    // ---------- 12. Construction (wall) estimate ----------
    /** {bricks(with 5% wastage), cementBags, sandCuFt, wallSqFt}
     *  Brick 9.5×4.5×2.75 inch, mortar 1:6, dry-volume factor 1.33,
     *  1 bag cement = 1.25 cu ft. Approximate only. */
    public static double[] wallEstimate(double lengthFt,double heightFt,double thicknessInch){
        pos(lengthFt,"Wall length");pos(heightFt,"Wall height");pos(thicknessInch,"Wall thickness");
        double area=lengthFt*heightFt;
        double wallVol=area*thicknessInch/12.0;
        double brickWithMortar=10*5*3/1728.0;      // cu ft per brick laid
        double bricks=wallVol/brickWithMortar;
        double brickSolid=9.5*4.5*2.75/1728.0;
        double mortarWet=Math.max(0,wallVol-bricks*brickSolid);
        double mortarDry=mortarWet*1.33;
        double cementCuFt=mortarDry/7.0;           // 1:6 mix
        double sandCuFt=mortarDry*6.0/7.0;
        return new double[]{Math.ceil(bricks*1.05),cementCuFt/1.25,sandCuFt,area};
    }

    // ---------- extras ----------
    /** Unit price compare: {perUnitA, perUnitB, cheaper(0=A,1=B,-1=same), savingPct} */
    public static double[] unitPrice(double priceA,double qtyA,double priceB,double qtyB){
        nonNeg(priceA,"Price A");pos(qtyA,"Quantity A");
        nonNeg(priceB,"Price B");pos(qtyB,"Quantity B");
        double a=priceA/qtyA,b=priceB/qtyB;
        int cheaper=Math.abs(a-b)<1e-12?-1:(a<b?0:1);
        double saving=cheaper<0?0:Math.abs(a-b)/Math.max(a,b)*100;
        return new double[]{a,b,cheaper,saving};
    }
    public static final String[] DATA_UNITS={"bit","byte","KB","MB","GB","TB","KiB","MiB","GiB"};
    public static final double[] DATA_BYTES={0.125,1,1e3,1e6,1e9,1e12,1024,1048576,1073741824};
    public static double dataConvert(double v,int from,int to){
        nonNeg(v,"Value");
        if(from<0||to<0||from>=DATA_UNITS.length||to>=DATA_UNITS.length)throw err("Invalid unit");
        return v*DATA_BYTES[from]/DATA_BYTES[to];
    }
    public static final String[] COOK_UNITS={"teaspoon","tablespoon","cup","ml","litre","fl oz (US)","gram (পানি)"};
    public static final double[] COOK_ML={4.92892159375,14.78676478125,236.5882365,1,1000,29.5735295625,1};
    public static double cookConvert(double v,int from,int to){
        nonNeg(v,"Amount");
        if(from<0||to<0||from>=COOK_UNITS.length||to>=COOK_UNITS.length)throw err("Invalid unit");
        return v*COOK_ML[from]/COOK_ML[to];
    }
    /** Daily water: 35 ml/kg + 500 ml per exercise hour. Litres. */
    public static double waterLitres(double weightKg,double exerciseMinutes){
        pos(weightKg,"Weight");nonNeg(exerciseMinutes,"Exercise minutes");
        return (weightKg*35+exerciseMinutes/60.0*500)/1000.0;
    }
    /** Days until next birthday (0 = today). */
    public static long daysToBirthday(LocalDate birth,LocalDate today){
        LocalDate next=birth.withYear(today.getYear());
        if(next.isBefore(today))next=next.plusYears(1);
        return ChronoUnit.DAYS.between(today,next);
    }

    /** Download time seconds for size MB at speed Mbps. */
    public static double downloadSeconds(double sizeMB,double speedMbps){
        nonNeg(sizeMB,"File size");pos(speedMbps,"Speed");
        return sizeMB*8.0/speedMbps;
    }
    /** Sleep: wake times after 90-minute cycles from sleep start
     *  (minutes since midnight), plus 15 min to fall asleep. */
    public static int[] sleepWakeTimes(int sleepStartMin,int cycles){
        if(cycles<1||cycles>8)throw err("Cycles must be 1-8");
        int[] o=new int[cycles];
        for(int i=0;i<cycles;i++)o[i]=(sleepStartMin+15+(i+1)*90)%1440;
        return o;
    }
    /** Sleep: bedtimes to wake at wakeMin after n cycles. */
    public static int[] sleepBedTimes(int wakeMin,int cycles){
        if(cycles<1||cycles>8)throw err("Cycles must be 1-8");
        int[] o=new int[cycles];
        for(int i=0;i<cycles;i++)o[i]=((wakeMin-15-(i+1)*90)%1440+1440)%1440;
        return o;
    }
    public static String clock12(int minutesSinceMidnight){
        int m=((minutesSinceMidnight%1440)+1440)%1440;
        int h=m/60,mm=m%60;
        String ap=h<12?"am":"pm";int h12=h%12;if(h12==0)h12=12;
        return h12+":"+String.format(Locale.US,"%02d",mm)+" "+ap;
    }
    /** Detailed zakat: {totalZakatable, nisab, zakatDue}.
     *  Nisab from gold price (87.48g) and/or silver price (612.36g);
     *  when both given the lower nisab is used (more cautious). */
    public static double[] zakatDetailed(double cash,double goldGrams,double goldPricePerGram,
            double silverGrams,double silverPricePerGram,double businessGoods,double debts){
        nonNeg(cash,"Cash");nonNeg(goldGrams,"Gold");nonNeg(goldPricePerGram,"Gold price");
        nonNeg(silverGrams,"Silver");nonNeg(silverPricePerGram,"Silver price");
        nonNeg(businessGoods,"Business goods");nonNeg(debts,"Debts");
        double total=cash+goldGrams*goldPricePerGram+silverGrams*silverPricePerGram
                +businessGoods-debts;
        if(total<0)total=0;
        double nisab=Double.MAX_VALUE;
        if(goldPricePerGram>0)nisab=Math.min(nisab,87.48*goldPricePerGram);
        if(silverPricePerGram>0)nisab=Math.min(nisab,612.36*silverPricePerGram);
        if(nisab==Double.MAX_VALUE)
            throw err("Give gold or silver price per gram for nisab");
        return new double[]{total,nisab,total>=nisab?total*0.025:0};
    }
    /** Original price before discount, from final price + discount %. */
    public static double discountOriginal(double finalPrice,double pct){
        nonNeg(finalPrice,"Final price");
        if(pct<0||pct>=100)throw err("Discount % must be 0-99");
        return BigDecimal.valueOf(finalPrice).divide(
                BigDecimal.ONE.subtract(BigDecimal.valueOf(pct)
                        .movePointLeft(2)),CalcEngine.MC).doubleValue();
    }
    /** EMI schedule rows {month, payment, interest, principal, balance}. */
    public static java.util.List<double[]> emiSchedule(double principal,
            double annualRatePct,int months){
        double emi=CalcEngine.emi(principal,annualRatePct,months);
        double r=annualRatePct/1200.0,balance=principal;
        java.util.List<double[]> rows=new ArrayList<>();
        for(int m=1;m<=months;m++){
            double interest=balance*r;
            double princ=Math.min(balance,emi-interest);
            if(m==months)princ=balance;
            double payment=princ+interest;
            balance-=princ;
            rows.add(new double[]{m,payment,interest,princ,Math.max(0,balance)});
        }
        return rows;
    }

    // ---------- live currency / crypto conversion (exact) ----------
    /** amount in From -> To, rates are units per 1 USD. BigDecimal. */
    public static BigDecimal convertRate(BigDecimal amount,BigDecimal rateFrom,BigDecimal rateTo){
        if(amount==null||rateFrom==null||rateTo==null
                ||rateFrom.signum()<=0||rateTo.signum()<=0)
            throw err("Rate must be greater than 0");
        return amount.divide(rateFrom,CalcEngine.MC).multiply(rateTo,CalcEngine.MC);
    }
    /** Coin amount -> fiat value at price per coin. */
    public static BigDecimal coinToFiat(BigDecimal coinAmount,BigDecimal pricePerCoin){
        if(coinAmount==null||pricePerCoin==null||pricePerCoin.signum()<=0)
            throw err("Price must be greater than 0");
        return coinAmount.multiply(pricePerCoin,CalcEngine.MC);
    }
    /** Fiat value -> coin amount at price per coin. */
    public static BigDecimal fiatToCoin(BigDecimal fiat,BigDecimal pricePerCoin){
        if(fiat==null||pricePerCoin==null||pricePerCoin.signum()<=0)
            throw err("Price must be greater than 0");
        return fiat.divide(pricePerCoin,CalcEngine.MC);
    }

    /** Any-to-any conversion via USD bridge: fromUsdValue/toUsdValue
     *  are the USD value of 1 unit (fiat: 1/ratePerUsd, crypto: price).
     *  e.g. BDT->ETH, BDT->INR, USD->BTC all use this one formula. */
    public static BigDecimal convertAny(BigDecimal amount,
            BigDecimal fromUsdValue,BigDecimal toUsdValue){
        if(amount==null||fromUsdValue==null||toUsdValue==null
                ||fromUsdValue.signum()<=0||toUsdValue.signum()<=0)
            throw err("Rate must be greater than 0");
        return amount.multiply(fromUsdValue,CalcEngine.MC)
                .divide(toUsdValue,CalcEngine.MC);
    }

    // ---------- 14. Voice expression parsing ----------
    static final Map<String,Long> BN_WORDS=new HashMap<>();
    static final Map<String,Long> EN_WORDS=new HashMap<>();
    static{
        for(int i=0;i<BN_ONES.length;i++)BN_WORDS.put(BN_ONES[i],(long)i);
        BN_WORDS.put("শত",100L);BN_WORDS.put("হাজার",1000L);
        BN_WORDS.put("লক্ষ",100000L);BN_WORDS.put("লাখ",100000L);
        BN_WORDS.put("কোটি",10000000L);
        for(int i=0;i<EN_ONES.length;i++)EN_WORDS.put(EN_ONES[i],(long)i);
        for(int i=2;i<EN_TENS.length;i++)EN_WORDS.put(EN_TENS[i],(long)i*10);
        EN_WORDS.put("hundred",100L);EN_WORDS.put("thousand",1000L);
        EN_WORDS.put("lakh",100000L);EN_WORDS.put("crore",10000000L);
        EN_WORDS.put("million",1000000L);
    }
    static String banglaDigitsToAscii(String s){
        StringBuilder sb=new StringBuilder();
        for(char c:s.toCharArray())
            sb.append(c>='০'&&c<='৯'?(char)('0'+c-'০'):c);
        return sb.toString();
    }
    /** Turns spoken Bangla/English ("পাঁচ যোগ তিন", "five times six",
     *  "১২ ভাগ ৩") into a calculator expression ("5+3"). */
    public static String parseVoice(String spoken){
        if(spoken==null||spoken.trim().isEmpty())throw err("Nothing heard");
        String s=banglaDigitsToAscii(spoken.trim().toLowerCase(Locale.US));
        s=s.replace("যোগ"," + ").replace("প্লাস"," + ").replace("plus"," + ")
           .replace("বিয়োগ"," - ").replace("মাইনাস"," - ").replace("minus"," - ")
           .replace("গুণ"," × ").replace("times"," × ").replace("multiplied by"," × ")
           .replace("ভাগ"," ÷ ").replace("divided by"," ÷ ").replace("divide"," ÷ ")
           .replace("শতাংশ"," % ").replace("percent"," % ")
           .replace("দশমিক"," . ").replace("point"," . ")
           .replace("সমান","").replace("equals","").replace("=","");
        String[] tokens=s.split("\\s+");
        StringBuilder out=new StringBuilder();
        long current=0,total=0;boolean inNumber=false;
        List<String> parts=new ArrayList<>();
        for(String tok:tokens){
            if(tok.isEmpty())continue;
            if("+-×÷%.".contains(tok)){
                if(inNumber){parts.add(String.valueOf(total+current));total=0;current=0;inNumber=false;}
                parts.add(tok);continue;
            }
            if(tok.matches("\\d+(\\.\\d+)?")){
                if(inNumber){parts.add(String.valueOf(total+current));total=0;current=0;}
                parts.add(tok);inNumber=false;continue;
            }
            Long v=BN_WORDS.get(tok);
            if(v==null)v=EN_WORDS.get(tok);
            if(v==null)continue; // ignore filler words
            inNumber=true;
            if(v>=100){
                if(current==0)current=1;
                if(v==100)current*=100;
                else{total+=current*v;current=0;}
            }else current+=v;
        }
        if(inNumber)parts.add(String.valueOf(total+current));
        for(String p:parts)out.append(p);
        String expr=out.toString()
            .replace("×","×").replace("÷","÷");
        if(expr.isEmpty()||!expr.matches(".*\\d.*"))
            throw err("Could not understand — please say it again");
        // tidy: leading/trailing operators dropped
        expr=expr.replaceAll("^[+×÷%]+","").replaceAll("[+×÷%\\-.]+$","");
        if(expr.isEmpty())throw err("Could not understand — please say it again");
        return expr;
    }

    // ---------- 15. Stopwatch / timer math ----------
    /** mm:ss.cs, or h:mm:ss.cs past an hour. Exact from milliseconds. */
    public static String formatElapsed(long ms){
        if(ms<0)ms=0;
        long cs=(ms%1000)/10, sec=(ms/1000)%60, min=(ms/60000)%60, hr=ms/3600000;
        if(hr>0)return String.format(Locale.US,"%d:%02d:%02d.%02d",hr,min,sec,cs);
        return String.format(Locale.US,"%02d:%02d.%02d",min,sec,cs);
    }
    /** Lap durations from cumulative lap timestamps (ms). */
    public static long[] lapDurations(long[] cumulative){
        long[] o=new long[cumulative.length];long prev=0;
        for(int i=0;i<cumulative.length;i++){o[i]=cumulative[i]-prev;prev=cumulative[i];}
        return o;
    }
    /** Index of fastest / slowest lap, -1 when fewer than 2 laps. */
    public static int fastestLap(long[] durations){
        if(durations.length<2)return -1;int best=0;
        for(int i=1;i<durations.length;i++)if(durations[i]<durations[best])best=i;
        return best;
    }
    public static int slowestLap(long[] durations){
        if(durations.length<2)return -1;int worst=0;
        for(int i=1;i<durations.length;i++)if(durations[i]>durations[worst])worst=i;
        return worst;
    }
    /** Remaining ms for a timer ending at endAtMs (never negative). */
    public static long timerRemaining(long endAtMs,long nowMs){
        return Math.max(0,endAtMs-nowMs);
    }
    public static BigDecimal round2(double v){
        return BigDecimal.valueOf(v).setScale(2,RoundingMode.HALF_UP);
    }
    // ---------- planet weight (NASA surface gravity m/s^2) ----------
    public static final String[] PLANET_NAMES={"পৃথিবী Earth","মঙ্গল Mars","চাঁদ Moon",
        "বুধ Mercury","শুক্র Venus","বৃহস্পতি Jupiter","শনি Saturn",
        "ইউরেনাস Uranus","নেপচুন Neptune","Pluto (বামন গ্রহ)","সূর্য Sun"};
    public static final double[] PLANET_G={9.807,3.71,1.62,3.7,8.87,24.79,10.44,
        8.87,11.15,0.62,274.0};
    /** Orbital period in Earth years (NASA). */
    public static final double[] PLANET_YEAR={1.0,1.881,0.0748,0.241,0.615,
        11.86,29.45,84.02,164.8,248.0,1.0};
    public static BigDecimal planetWeight(BigDecimal kg,int from,int to){
        return kg.multiply(BigDecimal.valueOf(PLANET_G[to]),CalcEngine.MC)
            .divide(BigDecimal.valueOf(PLANET_G[from]),CalcEngine.MC);
    }
    public static double planetAge(double earthAge,int planet){
        return earthAge/PLANET_YEAR[planet];
    }
    // ---------- shoe size (standard table, foot length cm) ----------
    // men: UK 6=24.5cm ... each UK size +0.8467cm (1/3 inch); US men=UK+0.5; EU approx
    public static double[] shoeFromCm(double cm,boolean women){
        double uk=(cm-24.5)/0.8467+6.0-(women?2.0:0.0);
        double us=uk+(women?2.5:0.5);
        double eu=cm*1.5+2.0; // Paris point approx, stated in UI
        return new double[]{uk,us,eu,cm};
    }
    public static double shoeCmFromUk(double uk,boolean women){
        return 24.5+((uk+(women?2.0:0.0))-6.0)*0.8467;
    }
    // ---------- clothing size by chest inch (standard) ----------
    public static String clothingSize(double chestInch){
        if(chestInch<34)return "XS";
        if(chestInch<36)return "S";
        if(chestInch<38)return "M";
        if(chestInch<40)return "L";
        if(chestInch<42)return "XL";
        if(chestInch<44)return "XXL";
        return "3XL";
    }
    // ---------- ring size from inner circumference mm ----------
    public static double[] ringSizes(double circumferenceMm){
        double diameter=circumferenceMm/Math.PI;
        double us=(circumferenceMm-36.5)/2.55+3.0; // US 3 = 36.5mm, +2.55mm/size
        double eu=circumferenceMm; // EU size = circumference mm
        return new double[]{diameter,us,eu};
    }
    // ---------- screen width/height from diagonal inch + aspect ----------
    public static double[] screenSize(double diagonalInch,double aw,double ah){
        double diagCm=diagonalInch*2.54;
        double k=diagCm/Math.sqrt(aw*aw+ah*ah);
        return new double[]{aw*k,ah*k,diagCm};
    }
    // ---------- energy/power ----------
    public static final String[] ENERGY_UNITS={"Watt","Kilowatt","Horsepower (hp)",
        "Joule","Kilojoule","kWh","Calorie","BTU"};
    // to Watt for power units / Joule for energy: handled by factor to Joule-per-second
    // base: 1 unit = X joules (for kWh) ; power units treated as per second
    public static final double[] ENERGY_TO_JOULE={1,1000,745.699872,1,1000,
        3600000,4.184,1055.05585};
    public static double energyConvert(double v,int from,int to){
        return v*ENERGY_TO_JOULE[from]/ENERGY_TO_JOULE[to];
    }
    // ---------- pressure ----------
    public static final String[] PRESSURE_UNITS={"Pascal (Pa)","Kilopascal",
        "Bar","PSI","Atmosphere (atm)","mmHg"};
    public static final double[] PRESSURE_TO_PA={1,1000,100000,6894.757293168,
        101325,133.322387415};
    public static double pressureConvert(double v,int from,int to){
        return v*PRESSURE_TO_PA[from]/PRESSURE_TO_PA[to];
    }
    // ---------- thunder distance: sound 343 m/s ----------
    public static double thunderKm(double seconds){return seconds*343.0/1000.0;}
    // ---------- earthquake energy ratio ----------
    public static double quakeEnergyRatio(double m1,double m2){
        return Math.pow(10,1.5*(m2-m1));
    }
    // ---------- pet age to human years (standard approx) ----------
    public static double dogHumanAge(double years){
        if(years<=0)return 0;
        if(years<=1)return years*15;
        if(years<=2)return 15+(years-1)*9;
        return 24+(years-2)*5;
    }
    public static double catHumanAge(double years){
        if(years<=0)return 0;
        if(years<=1)return years*15;
        if(years<=2)return 15+(years-1)*9;
        return 24+(years-2)*4;
    }
    // ---------- steps to km + calories (approx) ----------
    public static double[] stepsCalc(double steps,double strideCm,double weightKg){
        double km=steps*strideCm/100000.0;
        double kcal=weightKg*km*1.036; // approx walking, stated in UI
        return new double[]{km,kcal};
    }
    // ---------- speed + travel time ----------
    public static double kmhToMph(double kmh){return kmh/1.609344;}
    public static double travelHours(double distanceKm,double speedKmh){
        return distanceKm/speedKmh;
    }
    // ---------- gold karat purity ----------
    public static final String[] KARAT={"24K (খাঁটি)","22K","21K","18K"};
    public static final double[] KARAT_PURITY={1.0,22.0/24.0,21.0/24.0,18.0/24.0};
    public static double karatPureGrams(double grams,int karat){
        return grams*KARAT_PURITY[karat];
    }
}
