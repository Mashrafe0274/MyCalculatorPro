package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
        // Bangladesh lifeline rule: the 4.63 rate applies ONLY when
        // total use is 50 units or less. Above 50, billing starts
        // at the first step (0-75 @ 5.26) — the first 50 units are
        // NOT billed at the lifeline rate.
        if(units<=50)return BigDecimal.valueOf(units)
            .multiply(BigDecimal.valueOf(4.63)).doubleValue();
        BigDecimal bill=BigDecimal.ZERO;double prev=0;
        for(int i=1;i<ELEC_SLABS.length;i++){double[] s=ELEC_SLABS[i];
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
        nonNeg(monthly,"Monthly salary");
        // Part-time friendly: fractional working days (12.5) and
        // fractional hours per day (4.5) are real, never rejected
        // or truncated to whole numbers.
        if(!(workingDays>0)||workingDays>31)
            throw err("Working days must be greater than 0 and 31 or less");
        if(!(hoursPerDay>0)||hoursPerDay>24)
            throw err("Hours per day must be greater than 0 and 24 or less");
        nonNeg(overtimeHours,"Overtime hours");
        if(overtimeHours>744)throw err("Overtime hours must be 0-744");
        nonNeg(overtimeRate,"Overtime rate");
        BigDecimal daily=BigDecimal.valueOf(monthly)
                .divide(BigDecimal.valueOf(workingDays),CalcEngine.MC);
        BigDecimal hourly=daily.divide(BigDecimal.valueOf(hoursPerDay),CalcEngine.MC);
        // Blank/0 overtime rate means "use hourly rate" — but with a
        // 0 salary that hourly rate is 0, which would silently pay
        // 0 overtime. Ask for the rate instead.
        if(overtimeHours>0&&overtimeRate==0&&hourly.signum()==0)
            throw err("Monthly salary is 0 — give the overtime rate per hour");
        BigDecimal rate=overtimeRate>0?BigDecimal.valueOf(overtimeRate):hourly;
        BigDecimal ot=rate.multiply(BigDecimal.valueOf(overtimeHours));
        return new double[]{daily.doubleValue(),hourly.doubleValue(),
                ot.doubleValue(),BigDecimal.valueOf(monthly).add(ot).doubleValue()};
    }

    // ---------- 6. GPA / CGPA ----------
    /** 4.00 scale (university). For the Bangladesh 5.00 school
     *  scale use cgpa(points,credits,5.0) — the two scales must
     *  never be mixed: a 4.50 point is impossible on a 4.00 scale. */
    public static double cgpa(double[] points,double[] credits){
        return cgpa(points,credits,4.0);
    }
    public static double cgpa(double[] points,double[] credits,double scaleMax){
        if(scaleMax!=4.0&&scaleMax!=5.0)
            throw err("GPA scale must be 4.00 or 5.00");
        if(points==null||credits==null||points.length==0||points.length!=credits.length)
            throw err("Add at least one subject");
        double sum=0,cr=0;
        for(int i=0;i<points.length;i++){
            if(Double.isNaN(points[i])||points[i]<0||points[i]>scaleMax)
                throw err("Grade point must be 0-"+(scaleMax==5.0?"5.00":"4.00")
                    +" on this scale");
            pos(credits[i],"Credit");
            if(credits[i]>100)throw err("Credit must be 100 or less");
            sum+=points[i]*credits[i];cr+=credits[i];
        }
        return sum/cr;
    }
    static double round2d(double v){
        return BigDecimal.valueOf(v).setScale(2,RoundingMode.HALF_UP).doubleValue();
    }
    /** Grade of the DISPLAYED (2-decimal) value, so 3.995 showing
     *  "4.00" is A+, never "4.00 (A)". scaleMax 4.0 or 5.0. */
    public static String gpaGrade(double g,double scaleMax){
        if(scaleMax!=4.0&&scaleMax!=5.0)
            throw err("GPA scale must be 4.00 or 5.00");
        if(Double.isNaN(g)||g<0||g>scaleMax)
            throw err("GPA must be 0-"+(scaleMax==5.0?"5.00":"4.00"));
        double r=round2d(g);
        if(scaleMax==5.0){ // Bangladesh SSC/HSC scale
            if(r>=5.0)return "A+"; if(r>=4.0)return "A";
            if(r>=3.5)return "A-"; if(r>=3.0)return "B";
            if(r>=2.0)return "C"; if(r>=1.0)return "D";
            return "F";
        }
        if(r>=4.0)return "A+"; if(r>=3.75)return "A"; if(r>=3.5)return "A-";
        if(r>=3.25)return "B+"; if(r>=3.0)return "B"; if(r>=2.75)return "B-";
        if(r>=2.5)return "C+"; if(r>=2.25)return "C"; if(r>=2.0)return "D";
        return "F";
    }
    public static String gpaGrade(double g){return gpaGrade(g,4.0);}

    // ---------- 7. Marks percentage + Bangladesh grade ----------
    // Bangladesh board scale: 80+ A+, 70+ A, 60+ A-, 50+ B, 40+ C, 33+ D, below F.
    /** Grade of the DISPLAYED percentage: 79.995% shows 80.00%
     *  and grades A+, consistent with what the user sees. */
    public static String marksGrade(double pct){
        if(Double.isNaN(pct)||pct<0||pct>100)
            throw err("Percentage must be 0-100");
        double r=round2d(pct);
        if(r>=80)return "A+"; if(r>=70)return "A"; if(r>=60)return "A-";
        if(r>=50)return "B"; if(r>=40)return "C"; if(r>=33)return "D";
        return "F";
    }
    public static double marksPercent(double obtained,double total){
        nonNeg(obtained,"Obtained marks");pos(total,"Total marks");
        if(obtained>total)throw err("Obtained marks cannot be more than total marks");
        return obtained/total*100;
    }

    // ---------- 8. Date difference ----------
    public static boolean isLeapYear(int year){
        return (year%4==0&&year%100!=0)||year%400==0;
    }
    /** Accepts YYYY-MM-DD or DD-MM-YYYY (also /), Bangla digits too.
     *  Impossible dates (31 Feb, 29 Feb in a non-leap year) and
     *  ambiguous/malformed orders are rejected, never guessed. */
    public static LocalDate parseDate(String s){
        if(s==null)throw err("Write date like 2026-12-31");
        String t=CalcEngine.normalizeDigits(s.trim()).replace('/','-');
        String[] p=t.split("-",-1);
        if(p.length!=3)throw err("Write date like 2026-12-31");
        for(String part:p)
            if(!part.matches("\\d+"))throw err("Write date like 2026-12-31");
        try{
            int a=Integer.parseInt(p[0]),b=Integer.parseInt(p[1]),c=Integer.parseInt(p[2]);
            LocalDate d;
            if(p[0].length()==4){
                if(p[1].length()>2||p[2].length()>2)
                    throw err("Write date like 2026-12-31");
                d=LocalDate.of(a,b,c);
            }else if(p[2].length()==4){
                if(p[0].length()>2||p[1].length()>2)
                    throw err("Write date like 2026-12-31");
                d=LocalDate.of(c,b,a); // DD-MM-YYYY
            }else throw err("Write the full year, like 2026-12-31");
            if(d.getYear()<1||d.getYear()>9999)
                throw err("That date does not exist");
            return d;
        }catch(CalcEngine.CalcException e){throw e;}
        catch(Exception e){throw err("That date does not exist");}
    }
    /** {years, months, days, totalDays} absolute difference. */
    public static long[] dateDiff(LocalDate start,LocalDate end){
        if(start==null||end==null)throw err("Write both dates");
        LocalDate a=start.isAfter(end)?end:start, b=start.isAfter(end)?start:end;
        Period p=Period.between(a,b);
        return new long[]{p.getYears(),p.getMonths(),p.getDays(),
                ChronoUnit.DAYS.between(a,b)};
    }
    /** Signed difference start->end: negative when end is BEFORE
     *  start, so reversed dates are visible instead of silently
     *  swapped. {years, months, days, totalDays} all signed. */
    public static long[] dateDiffSigned(LocalDate start,LocalDate end){
        if(start==null||end==null)throw err("Write both dates");
        Period p=Period.between(start,end);
        return new long[]{p.getYears(),p.getMonths(),p.getDays(),
                ChronoUnit.DAYS.between(start,end)};
    }
    /** Like dateDiff but refuses end-before-start with a clear
     *  message (for tools where order matters). */
    public static long[] dateDiffOrdered(LocalDate start,LocalDate end){
        if(start==null||end==null)throw err("Write both dates");
        if(end.isBefore(start))
            throw err("End date is before start date — check the order");
        return dateDiff(start,end);
    }
    /** Age {years, months, days, totalDays} — the ONE age method
     *  for Age + Birthday tools (Period-based, same as dateDiff,
     *  so month-end/leap ages agree everywhere). */
    public static long[] ageYmd(LocalDate birth,LocalDate today){
        if(birth==null||today==null)throw err("Write birth date");
        if(birth.isAfter(today))throw err("Birth date is in the future");
        return dateDiff(birth,today);
    }
    /** Observed birthday date in a year: a 29 Feb birthday is
     *  observed on 28 Feb in non-leap years (same convention as
     *  daysToBirthday), and on 29 Feb again in leap years. */
    public static LocalDate birthdayInYear(LocalDate birth,int year){
        if(birth==null)throw err("Write birth date");
        if(birth.getMonthValue()==2&&birth.getDayOfMonth()==29
                &&!java.time.Year.isLeap(year))
            return LocalDate.of(year,2,28);
        return LocalDate.of(year,birth.getMonthValue(),birth.getDayOfMonth());
    }
    /** Next birthday moment at the birth time. At the exact
     *  birthday second this is "now" (countdown 0); one second
     *  later it rolls to next year's birthday. */
    public static LocalDateTime nextBirthdayDateTime(LocalDateTime birth,
            LocalDateTime now){
        if(birth==null||now==null)throw err("Write birth date");
        LocalDateTime next=LocalDateTime.of(
                birthdayInYear(birth.toLocalDate(),now.getYear()),
                birth.toLocalTime());
        if(next.isBefore(now))
            next=LocalDateTime.of(
                    birthdayInYear(birth.toLocalDate(),now.getYear()+1),
                    birth.toLocalTime());
        return next;
    }
    /** Exact live age to the second, fixed-clock testable.
     *  Calendar part uses anniversary arithmetic: whole years,
     *  then whole months (month-end clamps, so 31 Jan -> 28 Feb
     *  is 1 month and 29 Feb -> 28 Feb next year is 1 year),
     *  then the remaining days/hours/minutes/seconds. Leap
     *  years are therefore exact, never 365-day approximations.
     *  Returns {years, months, days, hours, minutes, seconds,
     *  totalDays, totalHours, totalMinutes, totalSeconds,
     *  secondsToNextBirthday, turningAgeAtNextBirthday}.
     *  Totals are whole elapsed units (floor). */
    public static long[] ageExact(LocalDateTime birth,LocalDateTime now){
        if(birth==null||now==null)throw err("Write birth date");
        LocalDateTime b=birth.withNano(0), n=now.withNano(0);
        if(b.isAfter(n))throw err("Birth date/time is in the future");
        // Estimate then adjust by at most one — this runs every
        // second on the Age page, never a thousand-year loop.
        long years=Math.max(0,(long)n.getYear()-b.getYear());
        if(b.plusYears(years).isAfter(n))years--;
        LocalDateTime cursor=b.plusYears(years);
        long months=0;
        while(months<11&&!cursor.plusMonths(months+1).isAfter(n))months++;
        cursor=cursor.plusMonths(months);
        Duration rem=Duration.between(cursor,n);
        long days=rem.toDays();
        long hours=rem.minusDays(days).toHours();
        long minutes=rem.minusDays(days).minusHours(hours).toMinutes();
        long seconds=rem.minusDays(days).minusHours(hours)
                .minusMinutes(minutes).getSeconds();
        long totalSeconds=Duration.between(b,n).getSeconds();
        LocalDateTime next=nextBirthdayDateTime(b,n);
        long toNext=Duration.between(n,next).getSeconds();
        return new long[]{years,months,days,hours,minutes,seconds,
                totalSeconds/86400L,totalSeconds/3600L,
                totalSeconds/60L,totalSeconds,toNext,
                (long)next.getYear()-b.getYear()};
    }

    // ---------- 9. Time add/subtract ----------
    public static long timeToSeconds(long h,long m,long s){
        if(h<0||m<0||s<0)throw err("Time cannot be negative");
        try{
            return Math.addExact(Math.addExact(
                Math.multiplyExact(h,3600L),Math.multiplyExact(m,60L)),s);
        }catch(ArithmeticException e){throw err("Time is too large");}
    }
    /** From typed fields: fractional values (1.5 hours) are an
     *  error, never silently truncated to 1; huge values overflow-
     *  checked instead of wrapping. Minutes/seconds over 59 are
     *  normalised by the total (90 minutes = 1h 30m). */
    public static long timeToSecondsExact(double h,double m,double s){
        long hh=CalcEngine.requireWhole(h,0,1e12,"Hours");
        long mm=CalcEngine.requireWhole(m,0,1e12,"Minutes");
        long ss=CalcEngine.requireWhole(s,0,1e12,"Seconds");
        return timeToSeconds(hh,mm,ss);
    }
    /** Fractional time preserved exactly: 1.5 hours = 5400 s,
     *  0.5 minutes = 30 s, 1.25 seconds stays 1.25 — never
     *  truncated to whole hours/minutes/seconds. */
    public static BigDecimal timeToSecondsDecimal(double h,double m,double s){
        if(!(h>=0)||!(m>=0)||!(s>=0)
                ||Double.isInfinite(h)||Double.isInfinite(m)||Double.isInfinite(s))
            throw err("Time cannot be negative");
        return BigDecimal.valueOf(h).multiply(BigDecimal.valueOf(3600))
            .add(BigDecimal.valueOf(m).multiply(BigDecimal.valueOf(60)))
            .add(BigDecimal.valueOf(s));
    }
    /** "1h 30m 0s" / "0h 0m 1.25s" — fractional seconds kept. */
    public static String formatDuration(BigDecimal seconds){
        if(seconds==null)throw err("Invalid time");
        String sign=seconds.signum()<0?"-":"";
        BigDecimal t=seconds.abs();
        java.math.BigInteger whole=t.toBigInteger();
        BigDecimal frac=t.subtract(new BigDecimal(whole));
        long total=whole.longValue();
        String sec=String.valueOf(total%60);
        if(frac.signum()>0)sec+=frac.stripTrailingZeros().toPlainString().substring(1);
        return sign+(total/3600)+"h "+((total%3600)/60)+"m "+sec+"s";
    }
    public static String secondsToHms(long total){
        String sign=total<0?"-":"";
        // Math.abs(Long.MIN_VALUE) stays negative — divide first.
        long t=total<0?-(total/2)*2-(total%2==0?0:1):total;
        if(total==Long.MIN_VALUE)t=Long.MAX_VALUE; // display cap, no wrap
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
    // BigInteger core: Long.MIN_VALUE must not crash (-n overflows
    // back to itself and recursed forever), and typed numbers
    // bigger than long still read out correctly.
    static String bnWords(java.math.BigInteger n){
        if(n.signum()==0)return BN_ONES[0];
        if(n.signum()<0)return "ঋণাত্মক "+bnWords(n.negate());
        StringBuilder sb=new StringBuilder();
        java.math.BigInteger[] qr=n.divideAndRemainder(java.math.BigInteger.valueOf(10000000));
        java.math.BigInteger crore=qr[0]; long rem=qr[1].longValue();
        if(crore.signum()>0)sb.append(bnWords(crore)).append(" কোটি");
        long lakh=rem/100000; rem%=100000;
        if(lakh>0){if(sb.length()>0)sb.append(' ');sb.append(BN_ONES[(int)lakh]).append(" লক্ষ");}
        long thousand=rem/1000; rem%=1000;
        if(thousand>0){if(sb.length()>0)sb.append(' ');sb.append(BN_ONES[(int)thousand]).append(" হাজার");}
        if(rem>0){if(sb.length()>0)sb.append(' ');sb.append(bnBelow1000(rem));}
        return sb.toString();
    }
    public static String numberToBangla(long n){
        return bnWords(java.math.BigInteger.valueOf(n));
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
    static String enWords(java.math.BigInteger n){
        if(n.signum()==0)return "zero";
        if(n.signum()<0)return "minus "+enWords(n.negate());
        StringBuilder sb=new StringBuilder();
        java.math.BigInteger[] qr=n.divideAndRemainder(java.math.BigInteger.valueOf(10000000));
        java.math.BigInteger crore=qr[0]; long rem=qr[1].longValue();
        if(crore.signum()>0)sb.append(enWords(crore)).append(" crore");
        long lakh=rem/100000; rem%=100000;
        if(lakh>0){if(sb.length()>0)sb.append(' ');sb.append(enBelow1000(lakh)).append(" lakh");}
        long thousand=rem/1000; rem%=1000;
        if(thousand>0){if(sb.length()>0)sb.append(' ');sb.append(enBelow1000(thousand)).append(" thousand");}
        if(rem>0){if(sb.length()>0)sb.append(' ');sb.append(enBelow1000(rem));}
        return sb.toString();
    }
    public static String numberToEnglish(long n){
        return enWords(java.math.BigInteger.valueOf(n));
    }
    /** Typed number -> words, cheque-style: grouped commas
     *  ("1,00,000" / "100,000"), Bangla digits and a decimal part
     *  ("1250.50" -> "এক হাজার দুই শত পঞ্চাশ দশমিক পাঁচ শূন্য") are
     *  accepted; a misplaced comma ("1,2") is an error, never a
     *  silent misread or a crash. Decimal digits are read one by
     *  one so trailing zeros survive. */
    public static String numberToWords(String raw,boolean bangla){
        if(raw==null||raw.trim().isEmpty())
            throw err("Write a number");
        String t=CalcEngine.normalizeDigits(raw.trim());
        boolean neg=false;
        if(t.startsWith("-")||t.startsWith("+")){neg=t.charAt(0)=='-';t=t.substring(1);}
        String[] parts=t.split("\\.",-1);
        if(parts.length>2)throw err("Invalid number: "+raw.trim());
        String intPart=parts[0];
        if(intPart.contains(",")){
            if(!CalcEngine.validGrouping(intPart))
                throw err("Invalid number: "+raw.trim()
                    +" (comma শুধু হাজারের ঘরে, যেমন 1,00,000)");
            intPart=intPart.replace(",","");
        }
        if(!intPart.matches("\\d+"))
            throw err("Invalid number: "+raw.trim());
        if(intPart.length()>66)throw err("Number is too large");
        String frac=parts.length>1?parts[1]:"";
        if(parts.length>1&&!frac.matches("\\d+"))
            throw err("Invalid number: "+raw.trim());
        java.math.BigInteger whole=new java.math.BigInteger(intPart);
        if(neg)whole=whole.negate();
        String out=bangla?bnWords(whole):enWords(whole);
        if(!frac.isEmpty()){
            StringBuilder sb=new StringBuilder(out)
                .append(bangla?" দশমিক":" point");
            for(char c:frac.toCharArray())
                sb.append(' ').append(bangla?BN_ONES[c-'0']:EN_ONES[c-'0']);
            out=sb.toString();
        }
        return out;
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
        if(t.length()>15)throw err("Roman numbers work for 1-3999 — that is too large");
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
        if(total>3999)
            throw err("Roman numbers work for 1-3999 — that is too large");
        if(total<1||!toRoman(total).equals(t))
            throw err("Invalid Roman numeral");
        return total;
    }
    /** Whole Roman tool in one call: digits (Bangla too) -> Roman,
     *  Roman -> number. Huge typed numbers get a clear range
     *  error, never a raw NumberFormatException message. */
    public static String romanConvert(String raw){
        if(raw==null||raw.trim().isEmpty())
            throw err("Write a number or Roman numeral");
        String t=CalcEngine.normalizeDigits(raw.trim());
        if(t.matches("-[0-9]+(\\.[0-9]+)?"))
            throw err("Roman numbers work for 1-3999 — negative numbers have no Roman form");
        if(t.matches("[0-9]+\\.[0-9]+"))
            throw err("Roman numbers work for whole numbers 1-3999 — no decimal part");
        if(t.matches("[0-9]+")){
            java.math.BigInteger n=new java.math.BigInteger(t);
            if(n.signum()<1||n.compareTo(java.math.BigInteger.valueOf(3999))>0)
                throw err("Roman numbers work for 1-3999 — "+t+" is outside that");
            return n+" = "+toRoman(n.longValue());
        }
        return t.toUpperCase(Locale.US)+" = "+fromRoman(t);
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
    // ---------- bazar (market list) validation ----------
    /** One bazar line must be complete and sane before it is
     *  added: a name, a quantity above 0 (fractional kg is fine)
     *  and a unit price that is not negative. */
    public static void validateBazarItem(String name,double qty,double unitPrice){
        if(name==null||name.trim().isEmpty())
            throw err("পণ্যের নাম লিখুন (write the item name)");
        if(!(qty>0)||Double.isInfinite(qty))
            throw err("পরিমাণ 0-এর বেশি হতে হবে (quantity must be greater than 0)");
        if(!(unitPrice>=0)||Double.isInfinite(unitPrice))
            throw err("দাম ঋণাত্মক হতে পারবে না (price cannot be negative)");
    }
    /** Line total rounded to paisa, so the printed lines always
     *  add up to the printed grand total exactly. */
    public static BigDecimal bazarLineTotal(double qty,double unitPrice){
        validateBazarItem("item",qty,unitPrice);
        return BigDecimal.valueOf(qty).multiply(BigDecimal.valueOf(unitPrice))
            .setScale(2,RoundingMode.HALF_UP);
    }
    public static BigDecimal bazarTotal(double[] qtys,double[] unitPrices){
        if(qtys==null||unitPrices==null||qtys.length!=unitPrices.length)
            throw err("বাজারের তালিকা মিলছে না (bazar list mismatch)");
        BigDecimal total=BigDecimal.ZERO;
        for(int i=0;i<qtys.length;i++)total=total.add(bazarLineTotal(qtys[i],unitPrices[i]));
        return total;
    }
    /** Budget minus bazar total; negative means over budget. */
    public static BigDecimal bazarRemaining(double budget,BigDecimal total){
        nonNeg(budget,"Budget");
        if(total==null)throw err("Invalid amount");
        return BigDecimal.valueOf(budget).setScale(2,RoundingMode.HALF_UP).subtract(total);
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
        if(!(weightKg>0)||weightKg>500)throw err("Weight (kg) must be 1-500");
        if(!(exerciseMinutes>=0)||exerciseMinutes>1440)
            throw err("Exercise minutes must be 0-1440");
        return (weightKg*35+exerciseMinutes/60.0*500)/1000.0;
    }
    /** 250 ml glasses, rounded UP so the stated glasses actually
     *  reach the litre target (2.1 L = 8.4 -> 9 glass, not 8).
     *  An exact multiple stays exact (2.0 L = 8). */
    public static long waterGlasses(double litres){
        nonNeg(litres,"Water");
        return (long)Math.ceil(litres*1000.0/250.0-1e-9);
    }
    /** Days until next birthday (0 = today). */
    public static long daysToBirthday(LocalDate birth,LocalDate today){
        if(birth==null||today==null)throw err("Write birth date");
        if(birth.isAfter(today))throw err("Birth date is in the future");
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
        if(sleepStartMin<0||sleepStartMin>1439)throw err("Invalid time");
        if(cycles<1||cycles>8)throw err("Cycles must be 1-8");
        int[] o=new int[cycles];
        for(int i=0;i<cycles;i++)o[i]=(sleepStartMin+15+(i+1)*90)%1440;
        return o;
    }
    /** Sleep: bedtimes to wake at wakeMin after n cycles. */
    public static int[] sleepBedTimes(int wakeMin,int cycles){
        if(wakeMin<0||wakeMin>1439)throw err("Invalid time");
        if(cycles<1||cycles>8)throw err("Cycles must be 1-8");
        int[] o=new int[cycles];
        for(int i=0;i<cycles;i++)o[i]=((wakeMin-15-(i+1)*90)%1440+1440)%1440;
        return o;
    }
    /** "10:30 pm" / "22:30" / "6 am" -> minutes since midnight.
     *  Strict: with am/pm the hour must be 1-12 ("13 pm" and
     *  "0 pm" are errors, never silently read as 1 pm / 12 pm);
     *  without, 0-23. Bangla digits accepted. */
    public static int parseClockMinutes(String raw){
        if(raw==null)throw err("সময় লিখুন যেমন 10:30 pm");
        String t=CalcEngine.normalizeDigits(raw.trim().toLowerCase(Locale.US));
        boolean pm=t.endsWith("pm"),am=t.endsWith("am");
        if(pm||am)t=t.substring(0,t.length()-2).trim();
        String[] parts=t.split(":",-1);
        if(parts.length>2)throw err("সময় লিখুন যেমন 10:30 pm");
        try{
            if(!parts[0].trim().matches("\\d{1,2}"))throw new Exception();
            int h=Integer.parseInt(parts[0].trim());
            int m=0;
            if(parts.length>1){
                if(!parts[1].trim().matches("\\d{1,2}"))throw new Exception();
                m=Integer.parseInt(parts[1].trim());
            }
            if(m<0||m>59)throw new Exception();
            if(pm||am){
                if(h<1||h>12)throw new Exception();
                if(pm&&h<12)h+=12;
                if(am&&h==12)h=0;
            }else if(h<0||h>23)throw new Exception();
            return h*60+m;
        }catch(Exception e){
            throw err("সময় লিখুন যেমন 10:30 pm");
        }
    }
    /** "10:30:45 am" / "22:30:45" / "10:30 pm" / "6 am" ->
     *  seconds since midnight. Same strict am/pm rules as
     *  parseClockMinutes; seconds are optional. Bangla digits
     *  accepted. */
    public static int parseClockSeconds(String raw){
        if(raw==null)throw err("সময় লিখুন যেমন 10:30:45 am");
        String t=CalcEngine.normalizeDigits(raw.trim().toLowerCase(Locale.US));
        boolean pm=t.endsWith("pm"),am=t.endsWith("am");
        if(pm||am)t=t.substring(0,t.length()-2).trim();
        String[] parts=t.split(":",-1);
        if(parts.length>3)throw err("সময় লিখুন যেমন 10:30:45 am");
        try{
            if(!parts[0].trim().matches("\\d{1,2}"))throw new Exception();
            int h=Integer.parseInt(parts[0].trim());
            int m=0,s=0;
            if(parts.length>1){
                if(!parts[1].trim().matches("\\d{1,2}"))throw new Exception();
                m=Integer.parseInt(parts[1].trim());
            }
            if(parts.length>2){
                if(!parts[2].trim().matches("\\d{1,2}"))throw new Exception();
                s=Integer.parseInt(parts[2].trim());
            }
            if(m<0||m>59||s<0||s>59)throw new Exception();
            if(pm||am){
                if(h<1||h>12)throw new Exception();
                if(pm&&h<12)h+=12;
                if(am&&h==12)h=0;
            }else if(h<0||h>23)throw new Exception();
            return h*3600+m*60+s;
        }catch(Exception e){
            throw err("সময় লিখুন যেমন 10:30:45 am");
        }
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
        // Metal owned but price blank/0 must not silently value it
        // at 0 taka — that understates both wealth and zakat.
        if(goldGrams>0&&goldPricePerGram<=0)
            throw err("সোনা আছে — gold price per gram দিন");
        if(silverGrams>0&&silverPricePerGram<=0)
            throw err("রুপা আছে — silver price per gram দিন");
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
    /** Same, with the nisab given directly in taka — cash-only
     *  users need no gold/silver price at all. A nisabAmount of
     *  0 falls back to deriving nisab from metal prices. */
    public static double[] zakatDetailedWithNisab(double cash,double goldGrams,
            double goldPricePerGram,double silverGrams,double silverPricePerGram,
            double businessGoods,double debts,double nisabAmount){
        if(!(nisabAmount>=0)||Double.isInfinite(nisabAmount))
            throw err("Nisab cannot be negative");
        if(nisabAmount==0)return zakatDetailed(cash,goldGrams,goldPricePerGram,
            silverGrams,silverPricePerGram,businessGoods,debts);
        nonNeg(cash,"Cash");nonNeg(goldGrams,"Gold");nonNeg(goldPricePerGram,"Gold price");
        nonNeg(silverGrams,"Silver");nonNeg(silverPricePerGram,"Silver price");
        nonNeg(businessGoods,"Business goods");nonNeg(debts,"Debts");
        if(goldGrams>0&&goldPricePerGram<=0)
            throw err("সোনা আছে — gold price per gram দিন");
        if(silverGrams>0&&silverPricePerGram<=0)
            throw err("রুপা আছে — silver price per gram দিন");
        double total=cash+goldGrams*goldPricePerGram+silverGrams*silverPricePerGram
                +businessGoods-debts;
        if(total<0)total=0;
        return new double[]{total,nisabAmount,total>=nisabAmount?total*0.025:0};
    }
    /** Original price before discount, from final price + discount %. */
    public static double discountOriginal(double finalPrice,double pct){
        nonNeg(finalPrice,"Final price");
        if(pct<0||pct>=100)
            throw err("Discount % must be 0 to less than 100 (100% ছাড়ে আসল দাম বের করা যায় না)");
        return BigDecimal.valueOf(finalPrice).divide(
                BigDecimal.ONE.subtract(BigDecimal.valueOf(pct)
                        .movePointLeft(2)),CalcEngine.MC).doubleValue();
    }
    /** Original price to paisa, consistent with
     *  CalcEngine.discountFinalPaisa: discounting this original
     *  again lands back on the same final paisa. */
    public static BigDecimal discountOriginalPaisa(double finalPrice,double pct){
        return BigDecimal.valueOf(discountOriginal(finalPrice,pct))
            .setScale(2,RoundingMode.HALF_UP);
    }
    /** EMI schedule rows {month, payment, interest, principal,
     *  balance} — every amount paisa-exact (2 decimals): regular
     *  payment is the rounded EMI, the final payment settles the
     *  exact remaining balance, principal sums to the loan and
     *  the balance ends at exactly 0.00. */
    public static java.util.List<double[]> emiSchedule(double principal,
            double annualRatePct,int months){
        BigDecimal emi=CalcEngine.emiPaisa(principal,annualRatePct,months);
        BigDecimal r=BigDecimal.valueOf(annualRatePct)
            .divide(BigDecimal.valueOf(1200),CalcEngine.MC);
        BigDecimal balance=BigDecimal.valueOf(principal)
            .setScale(2,RoundingMode.HALF_UP);
        java.util.List<double[]> rows=new ArrayList<>();
        for(int m=1;m<=months;m++){
            BigDecimal interest=balance.multiply(r)
                .setScale(2,RoundingMode.HALF_UP);
            BigDecimal princ,payment;
            if(m==months||emi.subtract(interest).compareTo(balance)>=0){
                princ=balance;payment=princ.add(interest);
            }else{
                payment=emi;princ=payment.subtract(interest);
            }
            balance=balance.subtract(princ);
            rows.add(new double[]{m,payment.doubleValue(),
                interest.doubleValue(),princ.doubleValue(),
                balance.doubleValue()});
            if(balance.signum()==0&&m<months){
                // Loan settled early by rounding: remaining rows 0.
                for(int k=m+1;k<=months;k++)
                    rows.add(new double[]{k,0,0,0,0});
                break;
            }
        }
        return rows;
    }
    /** {totalPayment, totalInterest, totalPrincipal} summed from
     *  the paisa-exact schedule rows themselves, so the totals
     *  always match the printed rows to the paisa. */
    public static BigDecimal[] emiScheduleTotals(java.util.List<double[]> rows){
        if(rows==null)throw err("Invalid schedule");
        BigDecimal pay=BigDecimal.ZERO,interest=BigDecimal.ZERO,princ=BigDecimal.ZERO;
        for(double[] r:rows){
            pay=pay.add(BigDecimal.valueOf(r[1]));
            interest=interest.add(BigDecimal.valueOf(r[2]));
            princ=princ.add(BigDecimal.valueOf(r[3]));
        }
        return new BigDecimal[]{pay.setScale(2,RoundingMode.HALF_UP),
            interest.setScale(2,RoundingMode.HALF_UP),
            princ.setScale(2,RoundingMode.HALF_UP)};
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
        // Spoken hundreds as one word: একশো/দুইশো/.../পাঁচশো
        // ("পাঁচশো পঞ্চাশ" = 550, never just 50).
        String[] sho={"এক","দুই","তিন","চার","পাঁচ","ছয়","সাত","আট","নয়"};
        for(int i=0;i<sho.length;i++){
            BN_WORDS.put(sho[i]+"শো",(long)(i+1)*100);
            BN_WORDS.put(sho[i]+"শ",(long)(i+1)*100);
        }
        BN_WORDS.put("দেড়শো",150L);BN_WORDS.put("আড়াইশো",250L);
        BN_WORDS.put("লক্ষ",100000L);BN_WORDS.put("লাখ",100000L);
        BN_WORDS.put("কোটি",10000000L);
        for(int i=0;i<EN_ONES.length;i++)EN_WORDS.put(EN_ONES[i],(long)i);
        for(int i=2;i<EN_TENS.length;i++)EN_WORDS.put(EN_TENS[i],(long)i*10);
        EN_WORDS.put("hundred",100L);EN_WORDS.put("thousand",1000L);
        EN_WORDS.put("lakh",100000L);EN_WORDS.put("crore",10000000L);
        EN_WORDS.put("million",1000000L);
    }
    public static String banglaDigitsToAscii(String s){
        return CalcEngine.normalizeDigits(s);
    }
    /** Turns spoken Bangla/English ("পাঁচ যোগ তিন", "five times six",
     *  "১২ ভাগ ৩") into a calculator expression ("5+3"). */
    public static String parseVoice(String spoken){
        if(spoken==null||spoken.trim().isEmpty())throw err("Nothing heard");
        String s=banglaDigitsToAscii(spoken.trim().toLowerCase(Locale.US));
        s=s.replace("যোগ"," + ").replace("প্লাস"," + ").replace("plus"," + ")
           .replace("বিয়োগ"," - ").replace("মাইনাস"," - ").replace("minus"," - ")
           .replace("ঋণাত্মক"," - ").replace("negative"," - ")
           .replace("গুণ"," × ").replace("times"," × ").replace("multiplied by"," × ")
           .replace("ভাগ"," ÷ ").replace("divided by"," ÷ ").replace("divide"," ÷ ")
           .replace("শতাংশ"," % ").replace("percent"," % ")
           .replace("দশমিক"," . ").replace("point"," . ")
           .replace("সমান","").replace("equals","").replace("=","");
        String[] tokens=s.split("\\s+");
        StringBuilder out=new StringBuilder();
        long current=0,total=0;boolean inNumber=false;
        // After "point/দশমিক", spoken digits are decimal DIGITS one
        // by one: "five point zero five" = 5.05 (not 5.5), and
        // "পাঁচ দশমিক শূন্য পাঁচ" = 5.05.
        boolean inDecimal=false;StringBuilder decimal=new StringBuilder();long decPending=-1;
        List<String> parts=new ArrayList<>();
        for(String tok:tokens){
            if(tok.isEmpty())continue;
            if(tok.equals(".")){
                if(inNumber){parts.add(String.valueOf(total+current));total=0;current=0;inNumber=false;}
                else if(parts.isEmpty()||"+-×÷%.".contains(parts.get(parts.size()-1)))
                    parts.add("0");
                inDecimal=true;decimal.setLength(0);
                parts.add(".");continue;
            }
            if("+-×÷%".contains(tok)){
                if(inDecimal){
                    if(decPending>=0){decimal.append(decPending);decPending=-1;}
                    parts.add(decimal.length()==0?"0":decimal.toString());
                    inDecimal=false;decimal.setLength(0);
                }else if(inNumber){parts.add(String.valueOf(total+current));total=0;current=0;inNumber=false;}
                parts.add(tok);continue;
            }
            if(tok.matches("\\d+(\\.\\d+)?")){
                if(inDecimal){decimal.append(tok.replace(".",""));continue;}
                if(inNumber){parts.add(String.valueOf(total+current));total=0;current=0;}
                parts.add(tok);inNumber=false;continue;
            }
            // hyphenated English: twenty-five
            if(tok.contains("-")){
                String[] hp=tok.split("-");
                Long hv=EN_WORDS.get(hp[0]);
                Long lv=hp.length>1?EN_WORDS.get(hp[1]):null;
                if(hv!=null&&lv!=null&&hv>=20&&lv<10){
                    if(inDecimal){decimal.append(hv+lv);continue;}
                    inNumber=true;current+=hv+lv;continue;
                }
            }
            Long v=BN_WORDS.get(tok);
            if(v==null)v=EN_WORDS.get(tok);
            if(v==null)continue; // ignore filler words
            if(inDecimal){
                // "point twenty five" = .25: a tens word waits for
                // its units digit instead of appending "20"+"5".
                if(decPending>=0&&v<10){decimal.append(decPending+v);decPending=-1;}
                else if(v>=20&&v<100&&v%10==0){
                    if(decPending>=0)decimal.append(decPending);
                    decPending=v;
                }else{
                    if(decPending>=0){decimal.append(decPending);decPending=-1;}
                    decimal.append(v);
                }
                continue;
            }
            inNumber=true;
            if(v>=100){
                if(current==0)current=1;
                if(v==100)current*=100;
                else{total+=current*v;current=0;}
            }else current+=v;
        }
        if(inDecimal){
            if(decPending>=0)decimal.append(decPending);
            parts.add(decimal.length()==0?"0":decimal.toString());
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
        if(kg==null||kg.signum()<0)throw err("Weight cannot be negative");
        if(from<0||to<0||from>=PLANET_G.length||to>=PLANET_G.length)
            throw err("Invalid planet");
        return kg.multiply(BigDecimal.valueOf(PLANET_G[to]),CalcEngine.MC)
            .divide(BigDecimal.valueOf(PLANET_G[from]),CalcEngine.MC);
    }
    public static double planetAge(double earthAge,int planet){
        if(!(earthAge>=0)||earthAge>150)throw err("Age must be 0-150");
        if(planet<0||planet>=PLANET_YEAR.length)throw err("Invalid planet");
        // The Sun has no orbital year of its own — "age on the
        // Sun" is meaningless, never silently the Earth age.
        if(planet==PLANET_YEAR.length-1)
            throw err("সূর্যের নিজের কোনো বছর নেই — Sun-এ বয়স হিসাব হয় না, একটি গ্রহ বেছে নিন");
        return earthAge/PLANET_YEAR[planet];
    }
    // ---------- shoe size (standard table, foot length cm) ----------
    // men: UK 6=24.5cm ... each UK size +0.8467cm (1/3 inch); US men=UK+0.5; EU approx
    public static double[] shoeFromCm(double cm,boolean women){
        if(!(cm>=10)||cm>40)throw err("Foot length (cm) must be 10-40");
        double uk=(cm-24.5)/0.8467+6.0-(women?2.0:0.0);
        double us=uk+(women?2.5:0.5);
        double eu=cm*1.5+2.0; // Paris point approx, stated in UI
        return new double[]{uk,us,eu,cm};
    }
    public static double shoeCmFromUk(double uk,boolean women){
        if(!(uk>=1)||uk>20)throw err("UK shoe size must be 1-20");
        return 24.5+((uk+(women?2.0:0.0))-6.0)*0.8467;
    }
    // ---------- clothing size by chest inch (standard) ----------
    public static String clothingSize(double chestInch){
        if(!(chestInch>=20)||chestInch>80)throw err("Chest (inch) must be 20-80");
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
        // Below 36.54mm the US size would go NEGATIVE (US 0 =
        // 36.54mm) — refuse with a clear range instead of
        // showing a negative ring size.
        if(!(circumferenceMm>=36.54)||circumferenceMm>90)
            throw err("Finger circumference (mm) must be 36.54-90");
        return ringSizesChecked(circumferenceMm);
    }
    /** Same from inner diameter mm. */
    public static double[] ringSizesFromDiameter(double diameterMm){
        if(!(diameterMm>0)||Double.isInfinite(diameterMm))
            throw err("Ring diameter (mm) must be greater than 0");
        return ringSizes(diameterMm*Math.PI);
    }
    static double[] ringSizesChecked(double circumferenceMm){
        double diameter=circumferenceMm/Math.PI;
        // US 0 = 36.54mm circumference (11.63mm diameter), each
        // size +2.55mm: 52mm -> US ~6.1 (US 6 = 51.9mm), not 9.1.
        double us=(circumferenceMm-36.54)/2.55;
        double eu=circumferenceMm; // EU size = circumference mm
        return new double[]{diameter,us,eu};
    }
    // ---------- screen width/height from diagonal inch + aspect ----------
    public static double[] screenSize(double diagonalInch,double aw,double ah){
        if(!(diagonalInch>0)||diagonalInch>500)
            throw err("Diagonal (inch) must be 1-500");
        pos(aw,"Aspect width");pos(ah,"Aspect height");
        double diagCm=diagonalInch*2.54;
        double k=diagCm/Math.sqrt(aw*aw+ah*ah);
        return new double[]{aw*k,ah*k,diagCm};
    }
    // ---------- energy/power ----------
    // Watt is POWER, Joule is ENERGY — different dimensions, they
    // cannot convert into each other without a time. The two
    // groups are separate lists; energyConvert (legacy combined
    // indices) now REFUSES a power<->energy conversion instead of
    // silently treating 1 Watt = 1 Joule.
    public static final String[] POWER_UNITS={"Watt","Kilowatt","Horsepower (hp)"};
    public static final double[] POWER_TO_WATT={1,1000,745.699872};
    public static final String[] ENERGY_ONLY_UNITS={"Joule","Kilojoule","kWh","Calorie","BTU"};
    public static final double[] ENERGY_ONLY_TO_JOULE={1,1000,3600000,4.184,1055.05585};
    public static double powerConvert(double v,int from,int to){
        nonNeg(v,"Value");
        if(from<0||to<0||from>=POWER_UNITS.length||to>=POWER_UNITS.length)
            throw err("Invalid power unit");
        return v*POWER_TO_WATT[from]/POWER_TO_WATT[to];
    }
    public static double energyOnlyConvert(double v,int from,int to){
        nonNeg(v,"Value");
        if(from<0||to<0||from>=ENERGY_ONLY_UNITS.length||to>=ENERGY_ONLY_UNITS.length)
            throw err("Invalid energy unit");
        return v*ENERGY_ONLY_TO_JOULE[from]/ENERGY_ONLY_TO_JOULE[to];
    }
    /** Legacy combined list kept for compatibility; indices
     *  0-2 power, 3-7 energy. Prefer POWER_UNITS/ENERGY_ONLY_UNITS
     *  with separate selectors in the UI. */
    public static final String[] ENERGY_UNITS={"Watt","Kilowatt","Horsepower (hp)",
        "Joule","Kilojoule","kWh","Calorie","BTU"};
    public static final double[] ENERGY_TO_JOULE={1,1000,745.699872,1,1000,
        3600000,4.184,1055.05585};
    public static double energyConvert(double v,int from,int to){
        nonNeg(v,"Value");
        if(from<0||to<0||from>=ENERGY_UNITS.length||to>=ENERGY_UNITS.length)
            throw err("Invalid unit");
        boolean fromPower=from<3,toPower=to<3;
        if(fromPower!=toPower)
            throw err(ENERGY_UNITS[from]+" is "+(fromPower?"power":"energy")
                +", "+ENERGY_UNITS[to]+" is "+(toPower?"power":"energy")
                +" — Watt (power) আর Joule (energy) সরাসরি বদলানো যায় না, সময় লাগে");
        return v*ENERGY_TO_JOULE[from]/ENERGY_TO_JOULE[to];
    }
    // ---------- pressure ----------
    public static final String[] PRESSURE_UNITS={"Pascal (Pa)","Kilopascal",
        "Bar","PSI","Atmosphere (atm)","mmHg"};
    public static final double[] PRESSURE_TO_PA={1,1000,100000,6894.757293168,
        101325,133.322387415};
    public static double pressureConvert(double v,int from,int to){
        if(Double.isNaN(v)||Double.isInfinite(v))throw err("Invalid number");
        if(v<0)throw err("Pressure cannot be negative");
        if(from<0||to<0||from>=PRESSURE_UNITS.length||to>=PRESSURE_UNITS.length)
            throw err("Invalid unit");
        return v*PRESSURE_TO_PA[from]/PRESSURE_TO_PA[to];
    }
    // ---------- thunder distance: sound 343 m/s ----------
    public static double thunderKm(double seconds){
        if(!(seconds>=0)||seconds>3600)throw err("Seconds must be 0-3600");
        return seconds*343.0/1000.0;
    }
    // ---------- earthquake energy ratio ----------
    public static double quakeEnergyRatio(double m1,double m2){
        if(Double.isNaN(m1)||Double.isNaN(m2)||m1<-2||m1>10||m2<-2||m2>10)
            throw err("Magnitude must be -2 to 10");
        return Math.pow(10,1.5*(m2-m1));
    }
    /** Correct wording both ways: when m2 is SMALLER it releases
     *  LESS energy ("31.62 গুণ কম"), never "0.03 গুণ বেশি". */
    public static String quakeComparison(double m1,double m2){
        double ratio=quakeEnergyRatio(m1,m2);
        String a=CalcEngine.formatDisplay(m1).replace(".00","")
            .replaceAll("(\\.\\d)0$","$1");
        String b=CalcEngine.formatDisplay(m2).replace(".00","")
            .replaceAll("(\\.\\d)0$","$1");
        if(m1==m2)return "Magnitude "+a+" আর Magnitude "+b
            +" — দুটোই সমান শক্তি ছাড়ে।";
        if(ratio>1)return "Magnitude "+b+" ভূমিকম্প Magnitude "+a
            +"-এর চেয়ে প্রায় "+CalcEngine.formatDisplay(ratio)
            +" গুণ বেশি শক্তি ছাড়ে।";
        return "Magnitude "+b+" ভূমিকম্প Magnitude "+a
            +"-এর চেয়ে প্রায় "+CalcEngine.formatDisplay(1.0/ratio)
            +" গুণ কম শক্তি ছাড়ে।";
    }
    // ---------- pet age to human years (standard approx) ----------
    public static double dogHumanAge(double years){
        if(!(years>=0)||years>40)throw err("Pet age (years) must be 0-40");
        if(years==0)return 0;
        if(years<=1)return years*15;
        if(years<=2)return 15+(years-1)*9;
        return 24+(years-2)*5;
    }
    public static double catHumanAge(double years){
        if(!(years>=0)||years>40)throw err("Pet age (years) must be 0-40");
        if(years==0)return 0;
        if(years<=1)return years*15;
        if(years<=2)return 15+(years-1)*9;
        return 24+(years-2)*4;
    }
    // ---------- steps to km + calories (approx) ----------
    public static double[] stepsCalc(double steps,double strideCm,double weightKg){
        if(!(steps>=0)||steps>1000000)throw err("Steps must be 0-1000000");
        if(!(strideCm>0)||strideCm>300)throw err("Stride (cm) must be 1-300");
        if(!(weightKg>0)||weightKg>500)throw err("Weight (kg) must be 1-500");
        double km=steps*strideCm/100000.0;
        double kcal=weightKg*km*1.036; // approx walking, stated in UI
        return new double[]{km,kcal};
    }
    // ---------- speed + travel time ----------
    public static double kmhToMph(double kmh){
        nonNeg(kmh,"Speed");return kmh/1.609344;
    }
    public static double travelHours(double distanceKm,double speedKmh){
        nonNeg(distanceKm,"Distance");pos(speedKmh,"Speed");
        return distanceKm/speedKmh;
    }
    // ---------- gold karat purity ----------
    public static final String[] KARAT={"24K (খাঁটি)","22K","21K","18K"};
    public static final double[] KARAT_PURITY={1.0,22.0/24.0,21.0/24.0,18.0/24.0};
    public static double karatPureGrams(double grams,int karat){
        nonNeg(grams,"Weight");
        if(karat<0||karat>=KARAT_PURITY.length)throw err("Invalid karat");
        return grams*KARAT_PURITY[karat];
    }
    /** Live-spot gold value in BDT for an entered amount.
     *  Spot is USD per troy ounce (31.1034768 g) for pure 24K;
     *  the karat price is purity-scaled, so total also equals
     *  pure grams x 24K price per gram.
     *  Returns {pricePerGramKarat, pricePerVoriKarat, totalBdt}. */
    public static double[] goldPriceBdt(double grams,int karat,
            double spotUsdPerOz,double usdBdt){
        nonNeg(grams,"Weight");
        if(karat<0||karat>=KARAT_PURITY.length)throw err("Invalid karat");
        pos(spotUsdPerOz,"Gold spot price");pos(usdBdt,"USD rate");
        double perGram24=spotUsdPerOz/31.1034768*usdBdt;
        double perGram=perGram24*KARAT_PURITY[karat];
        return new double[]{perGram,perGram*11.664,perGram*grams};
    }
    /** All karats {perGram, perVori, total} for entered grams. */
    public static double[][] goldPriceAllKarats(double grams,
            double spotUsdPerOz,double usdBdt){
        double[][] out=new double[KARAT.length][];
        for(int k=0;k<KARAT.length;k++)
            out[k]=goldPriceBdt(grams,k,spotUsdPerOz,usdBdt);
        return out;
    }
    /** Manual selected-karat price scaled proportionally to all karats. */
    public static double[][] goldManualAllKarats(double grams,int selected,
            double pricePerVoriSelected){
        nonNeg(grams,"Weight");pos(pricePerVoriSelected,"Gold price");
        if(selected<0||selected>=KARAT_PURITY.length)throw err("Invalid karat");
        double perGram24=pricePerVoriSelected/11.664/KARAT_PURITY[selected];
        double[][] out=new double[KARAT.length][3];
        for(int k=0;k<KARAT.length;k++){
            double perGram=perGram24*KARAT_PURITY[k];
            out[k]=new double[]{perGram,perGram*11.664,perGram*grams};
        }
        return out;
    }
    /** Manual override: price per vori FOR THE SELECTED KARAT
     *  (as jewellers quote it), so 2 vori at 150000/vori is
     *  exactly 300000 taka. Returns {pricePerGram,totalBdt}. */
    public static double[] goldManualPrice(double grams,
            double pricePerVoriKarat){
        nonNeg(grams,"Weight");pos(pricePerVoriKarat,"Gold price");
        return new double[]{pricePerVoriKarat/11.664,
                grams/11.664*pricePerVoriKarat};
    }

    // ---------- 26. tool search synonyms (data for the UI) ----------
    /** Extra Bangla/transliteration/English search words per tool
     *  id. Parent: toolKeywords(id) = name+category+searchKeywords(id),
     *  or use searchMatches(id,name,query) directly. */
    public static final java.util.Map<String,String> SEARCH_SYNONYMS=
        new java.util.HashMap<>();
    static{
        String[][] syn={
        {"emi","loan কিস্তি kisti ঋণ rin লোন ধার"},
        {"sinterest","সুদ sud interest সরল"},
        {"cinterest","সুদ sud compound চক্রবৃদ্ধি"},
        {"discount","ছাড় chhar discount অফার offer"},
        {"profit","লাভ lav ক্ষতি khoti profit loss"},
        {"zakat","যাকাত জাকাত zakat nisab নিসাব"},
        {"tax","কর kor vat tax ভ্যাট"},
        {"currency","টাকা taka ডলার dollar মুদ্রা mudra rate live bitcoin বিটকয়েন crypto usdt btc eth bnb coin কয়েন exchange"},
        {"split","বিল bill ভাগ vag tip টিপ per person"},
        {"bmi","ওজন ojon উচ্চতা uchchota bmi body"},
        {"bmr","ক্যালরি calorie bmr metabolism"},
        {"age","বয়স boyos জন্ম jonmo age birthday"},
        {"percent","শতকরা shotkora পারসেন্ট percent percentage"},
        {"average","গড় gor average mean"},
        {"ratio","অনুপাত onupat ratio"},
        {"gcdlcm","গসাগু gosagu লসাগু losagu gcd lcm hcf"},
        {"prime","মৌলিক moulik prime"},
        {"fraction","ভগ্নাংশ vognangsho fraction"},
        {"power","ঘাত ghat বর্গমূল borgomul root square power"},
        {"factorial","ফ্যাক্টরিয়াল factorial"},
        {"land","জমি jomi কাঠা katha বিঘা bigha শতাংশ shotangsho একর acre ছটাক chhatak গণ্ডা gonda land"},
        {"gold","সোনা sona ভরি vori আনা ana রতি roti gold karat ক্যারেট"},
        {"electricity","বিদ্যুৎ bidyut বিল bill unit electricity ডেসকো desco"},
        {"fuel","তেল tel পেট্রোল petrol ডিজেল diesel mileage fuel অকটেন"},
        {"salary","বেতন beton salary overtime ওভারটাইম"},
        {"gpa","জিপিএ gpa সিজিপিএ cgpa result রেজাল্ট grade point"},
        {"marks","নম্বর nombor grade marks percentage পরীক্ষা"},
        {"datecalc","তারিখ tarikh দিন din date days"},
        {"timecalc","সময় somoy ঘণ্টা ghonta মিনিট minute time hours"},
        {"words","কথায় kothay সংখ্যা songkha cheque চেক words"},
        {"roman","রোমান roman"},
        {"construction","ইট it সিমেন্ট cement বালি bali দেয়াল deyal নির্মাণ brick"},
        {"tape","tape টেপ হিসাবের কাগজ"},
        {"voice","ভয়েস voice মুখে বলা speak mic মাইক"},
        {"stopwatch","stopwatch timer ঘড়ি ghori সময় alarm অ্যালার্ম"},
        {"unitprice","সস্তা sosta দাম dam তুলনা unit price compare"},
        {"data","data mb gb storage মেগাবাইট download ডাউনলোড internet"},
        {"cooking","রান্না ranna কাপ cup চামচ chamoch cooking spoon"},
        {"water","পানি pani water drink গ্লাস glass"},
        {"sleep","ঘুম ghum sleep wake cycle"},
        {"bazar","বাজার bazar market list কেনাকাটা kenakata"},
        {"birthday","জন্মদিন jonmodin birthday"},
        {"planet","গ্রহ groho planet ওজন mars মঙ্গল moon চাঁদ"},
        {"shoe","জুতা juta shoe size পা"},
        {"clothing","জামা jama পোশাক poshak clothing size chest বুক"},
        {"ring","আংটি angti ring finger আঙুল"},
        {"screen","স্ক্রিন screen inch display টিভি tv"},
        {"energy","শক্তি shokti watt horsepower joule kwh power ওয়াট"},
        {"pressure","চাপ chap pressure pascal bar psi"},
        {"thunder","বজ্র bojro thunder বাজ দূরত্ব lightning"},
        {"quake","ভূমিকম্প vumikompo earthquake magnitude শক্তি"},
        {"petage","কুকুর kukur বিড়াল biral dog cat বয়স pet"},
        {"planetage","গ্রহ groho বয়স boyos planet age মঙ্গল"},
        {"steps","হাঁটা hata steps calorie দূরত্ব walk"},
        {"speedtime","গতি goti speed সময় travel যাত্রা"},
        };
        for(String[] e:syn)SEARCH_SYNONYMS.put(e[0],e[1]);
    }
    public static String searchKeywords(String toolId){
        String s=toolId==null?null:SEARCH_SYNONYMS.get(toolId);
        return s==null?"":s;
    }
    /** Query match against name + synonyms; Bangla digits and case
     *  normalised, every query word must appear somewhere. */
    public static boolean searchMatches(String toolId,String toolName,String query){
        if(query==null||query.trim().isEmpty())return true;
        String hay=((toolName==null?"":toolName)+" "+searchKeywords(toolId))
            .toLowerCase(Locale.US);
        hay=CalcEngine.normalizeDigits(hay);
        String q=CalcEngine.normalizeDigits(query.trim().toLowerCase(Locale.US));
        for(String word:q.split("\\s+"))
            if(!hay.contains(word))return false;
        return true;
    }
}
