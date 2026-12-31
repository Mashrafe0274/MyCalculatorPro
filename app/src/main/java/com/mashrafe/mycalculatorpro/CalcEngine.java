package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Pure-Java calculation engine (no Android dependencies) so it can be
 * unit-tested on the JVM. Basic arithmetic (+ - × ÷, integer powers,
 * percent, factorial) is exact BigDecimal; transcendental functions
 * convert to double and back.
 *
 * Grammar / precedence (highest first):
 *   postfix ! %  >  ^ (right-associative)  >  unary minus
 *   >  × ÷ and implied multiplication (left-associative)  >  + −
 * So -2^2 = -4, 2^3^2 = 512, 2(3+4) = 14, 1/2π = (1/2)×π.
 * Percent: postfix ÷100; in A+B% / A−B% it means A ± A×B/100
 * (the common calculator behaviour, e.g. 200+10% = 220).
 */
public final class CalcEngine {
    private CalcEngine(){}
    public static final MathContext MC=new MathContext(34,RoundingMode.HALF_UP);

    public static class CalcException extends RuntimeException{
        public CalcException(String m){super(m);}
    }

    // ---------------- expression parser ----------------
    private static class P{
        final String s; int i; final boolean deg; final BigDecimal ans;
        P(String s,boolean deg,BigDecimal ans){this.s=s;this.deg=deg;this.ans=ans;}
        void ws(){while(i<s.length()&&s.charAt(i)==' ')i++;}
        boolean eat(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        char peek(){ws();return i<s.length()?s.charAt(i):0;}

        static class V{BigDecimal v;boolean pct;V(BigDecimal v){this.v=v;}}

        V expr(){
            V left=term();
            while(true){
                if(eat('+')){V r=term();left=new V(left.v.add(r.pct?left.v.multiply(r.v,MC):r.v,MC));}
                else if(eat('-')||eat('−')){V r=term();left=new V(left.v.subtract(r.pct?left.v.multiply(r.v,MC):r.v,MC));}
                else return left;
            }
        }
        V term(){
            V left=unary();
            while(true){
                char c=peek();
                if(eat('*')||eat('×')){left=new V(left.v.multiply(unary().v,MC));}
                else if(eat('/')||eat('÷')){
                    BigDecimal d=unary().v;
                    if(d.signum()==0)throw new CalcException("Cannot divide by zero");
                    left=new V(left.v.divide(d,MC));
                }
                else if(c=='('||c=='π'||c=='√'||Character.isDigit(c)||c=='.'
                        ||Character.isLetter(c)){
                    left=new V(left.v.multiply(unary().v,MC)); // implied ×
                }
                else return left;
            }
        }
        V unary(){
            if(eat('-')||eat('−'))return new V(unary().v.negate());
            if(eat('+'))return unary();
            return power();
        }
        V power(){
            V base=postfix();
            if(eat('^')){
                BigDecimal ex=unary().v; // right-associative
                return new V(pow(base.v,ex));
            }
            return base;
        }
        V postfix(){
            V v=primary();
            while(true){
                if(eat('!'))v=new V(factorial(v.v));
                else if(eat('%')){V n=new V(v.v.divide(BigDecimal.valueOf(100),MC));n.pct=true;v=n;}
                else return v;
            }
        }
        V primary(){
            ws();
            if(i>=s.length())throw new CalcException("Incomplete expression");
            char c=s.charAt(i);
            if(c=='('){i++;V v=expr();if(!eat(')'))throw new CalcException("Missing )");return v;}
            if(c=='π'){i++;return new V(BigDecimal.valueOf(Math.PI));}
            if(c=='√'){i++;return new V(sqrt(unary().v));}
            if(Character.isDigit(c)||c=='.'){
                int st=i;boolean dot=false;
                while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.')){
                    if(s.charAt(i)=='.'){if(dot)throw new CalcException("Invalid number");dot=true;}
                    i++;
                }
                // scientific notation 1.5e3 / 1.5E-3 (only if digits follow)
                if(i<s.length()&&(s.charAt(i)=='e'||s.charAt(i)=='E')){
                    int j=i+1;if(j<s.length()&&(s.charAt(j)=='+'||s.charAt(j)=='-'))j++;
                    if(j<s.length()&&Character.isDigit(s.charAt(j))){
                        while(j<s.length()&&Character.isDigit(s.charAt(j)))j++;
                        i=j;
                    }
                }
                try{return new V(new BigDecimal(s.substring(st,i)));}
                catch(Exception e){throw new CalcException("Invalid number");}
            }
            if(Character.isLetter(c)){
                int st=i;
                while(i<s.length()&&(Character.isLetter(s.charAt(i))||s.charAt(i)=='⁻'||s.charAt(i)=='¹'))
                    i++;
                String name=s.substring(st,i).toLowerCase(Locale.US);
                if(name.equals("ans"))return new V(ans);
                if(name.equals("e"))return new V(BigDecimal.valueOf(Math.E));
                if(name.equals("pi"))return new V(BigDecimal.valueOf(Math.PI));
                if(!eat('('))throw new CalcException("Unknown: "+name);
                V arg=expr();
                if(!eat(')'))throw new CalcException("Missing )");
                return new V(applyFunc(name,arg.v,deg));
            }
            throw new CalcException("Unexpected: "+c);
        }
    }

    public static BigDecimal eval(String expr,boolean deg,BigDecimal ans){
        if(expr==null||expr.trim().isEmpty())throw new CalcException("Empty");
        P p=new P(expr.trim(),deg,ans==null?BigDecimal.ZERO:ans);
        P.V v=p.expr();
        p.ws();
        if(p.i<p.s.length())throw new CalcException("Invalid expression");
        return v.v;
    }
    public static BigDecimal eval(String expr,boolean deg){return eval(expr,deg,BigDecimal.ZERO);}

    static BigDecimal pow(BigDecimal base,BigDecimal ex){
        try{
            int n=ex.intValueExact();
            if(Math.abs(n)<=999){
                if(n>=0)return base.pow(n,MC);
                if(base.signum()==0)throw new CalcException("Cannot divide by zero");
                return BigDecimal.ONE.divide(base.pow(-n,MC),MC);
            }
        }catch(ArithmeticException ignored){}
        double r=Math.pow(base.doubleValue(),ex.doubleValue());
        if(Double.isNaN(r)||Double.isInfinite(r))throw new CalcException("Math error");
        return BigDecimal.valueOf(r);
    }
    static BigDecimal sqrt(BigDecimal v){
        if(v.signum()<0)throw new CalcException("√ of negative number");
        return v.sqrt(MC);
    }
    static BigDecimal factorial(BigDecimal v){
        double x=v.doubleValue();
        if(x<-0.5&&x==Math.rint(x))throw new CalcException("Math error");
        if(x==Math.rint(x)){
            if(x<0)throw new CalcException("Math error");
            if(x>170)throw new CalcException("Too large");
            BigDecimal r=BigDecimal.ONE;
            for(long k=2;k<=(long)x;k++)r=r.multiply(BigDecimal.valueOf(k));
            return r;
        }
        double r=gamma(x+1);
        if(Double.isNaN(r)||Double.isInfinite(r))throw new CalcException("Math error");
        return BigDecimal.valueOf(r);
    }
    // Lanczos gamma
    static double gamma(double z){
        double[] c={0.99999999999980993,676.5203681218851,-1259.1392167224028,
            771.32342877765313,-176.61502916214059,12.507343278686905,
            -0.13857109526572012,9.9843695780195716e-6,1.5056327351493116e-7};
        if(z<0.5)return Math.PI/(Math.sin(Math.PI*z)*gamma(1-z));
        z-=1;double x=c[0];
        for(int k=1;k<9;k++)x+=c[k]/(z+k);
        double t=z+7.5;
        return Math.sqrt(2*Math.PI)*Math.pow(t,z+0.5)*Math.exp(-t)*x;
    }
    static BigDecimal applyFunc(String name,BigDecimal a,boolean deg){
        double x=a.doubleValue();double r;
        double ang=deg?Math.toRadians(x):x;
        switch(name){
            case "sin":r=Math.sin(ang);break;
            case "cos":r=Math.cos(ang);break;
            case "tan":
                if(deg&&Math.abs(((x%180)+180)%180-90)<1e-12)throw new CalcException("tan undefined");
                r=Math.tan(ang);break;
            case "asin":case "sin⁻¹":
                if(x<-1||x>1)throw new CalcException("Domain error");
                r=Math.asin(x);if(deg)r=Math.toDegrees(r);break;
            case "acos":case "cos⁻¹":
                if(x<-1||x>1)throw new CalcException("Domain error");
                r=Math.acos(x);if(deg)r=Math.toDegrees(r);break;
            case "atan":case "tan⁻¹":
                r=Math.atan(x);if(deg)r=Math.toDegrees(r);break;
            case "sinh":r=Math.sinh(x);break;
            case "cosh":r=Math.cosh(x);break;
            case "tanh":r=Math.tanh(x);break;
            case "log":
                if(x<=0)throw new CalcException("log of non-positive");
                r=Math.log10(x);break;
            case "ln":
                if(x<=0)throw new CalcException("ln of non-positive");
                r=Math.log(x);break;
            case "sqrt":case "√":return sqrt(a);
            case "abs":return a.abs();
            default:throw new CalcException("Unknown function: "+name);
        }
        if(Double.isNaN(r)||Double.isInfinite(r))throw new CalcException("Math error");
        // snap tiny trig residue (sin(180°) = 0, not 1.2e-16)
        if(Math.abs(r)<1e-14)r=0;
        return BigDecimal.valueOf(r);
    }

    public static String format(BigDecimal v){
        if(v.signum()==0)return "0";
        // display rounding: 12 significant figures (sin30 shows 0.5)
        BigDecimal stripped=v.stripTrailingZeros();
        BigDecimal s=stripped.scale()<=0?stripped
            :v.round(new MathContext(12,RoundingMode.HALF_UP)).stripTrailingZeros();
        int scale=s.scale();
        int intDigits=s.precision()-scale;
        if(intDigits>21||(intDigits<=-7)){
            double d=v.doubleValue();
            String out=String.format(Locale.US,"%.10E",d);
            out=out.replaceAll("0+E","E").replace(".E","E");
            return out;
        }
        return s.toPlainString();
    }

    // ---------------- finance ----------------
    public static double emi(double principal,double annualRatePct,double months){
        if(months<=0)throw new CalcException("Months must be positive");
        double r=annualRatePct/1200.0;
        if(r==0)return principal/months;
        double f=Math.pow(1+r,months);
        return principal*r*f/(f-1);
    }
    public static double simpleInterest(double p,double ratePct,double years){
        return p*ratePct*years/100.0;
    }
    public static double compoundAmount(double p,double ratePct,double years,double perYear){
        if(perYear<=0)throw new CalcException("Invalid compounding");
        return p*Math.pow(1+ratePct/(100*perYear),perYear*years);
    }
    public static double discountPrice(double price,double pct){return price*(1-pct/100.0);}
    public static double profitPct(double cost,double sell){
        if(cost==0)throw new CalcException("Cost cannot be zero");
        return (sell-cost)/cost*100.0;
    }
    public static double zakat(double wealth,double nisab){
        return wealth>=nisab?wealth*0.025:0;
    }
    public static double vatAdd(double amount,double pct){return amount*(1+pct/100.0);}
    public static double vatRemove(double amount,double pct){return amount/(1+pct/100.0);}
    /** Offline approximate rates: units per 1 USD. Editable in the app. */
    public static final String[] CURRENCIES={"USD","BDT","EUR","GBP","INR","PKR","SAR","AED","JPY","CNY","USDT"};
    public static final double[] RATES_PER_USD={1,119.5,0.92,0.79,83.5,278,3.75,3.67,155,7.25,1};
    public static double convertCurrency(double amount,int from,int to,double[] rates){
        if(rates[from]==0)throw new CalcException("Rate cannot be zero");
        return amount/rates[from]*rates[to];
    }

    // ---------------- health ----------------
    public static double bmi(double weightKg,double heightCm){
        if(heightCm<=0)throw new CalcException("Height must be positive");
        double m=heightCm/100.0;return weightKg/(m*m);
    }
    public static String bmiCategory(double bmi){
        if(bmi<18.5)return "Underweight";
        if(bmi<25)return "Normal";
        if(bmi<30)return "Overweight";
        return "Obese";
    }
    /** Mifflin–St Jeor. */
    public static double bmr(boolean male,double weightKg,double heightCm,double age){
        return 10*weightKg+6.25*heightCm-5*age+(male?5:-161);
    }

    // ---------------- converters ----------------
    // factors to base unit
    public static final String[][] UNITS={
        {"mm","cm","m","km","inch","foot","yard","mile"},
        {"mg","g","kg","tonne","ounce","pound"},
        {"°C","°F","K"},
        {"cm²","m²","km²","acre","hectare","ft²"},
        {"ml","litre","m³","gallon (US)"},
        {"m/s","km/h","mph","knot"},
        {"second","minute","hour","day","week"},
    };
    public static final double[][] FACTORS={
        {0.001,0.01,1,1000,0.0254,0.3048,0.9144,1609.344},
        {0.000001,0.001,1,1000,0.028349523125,0.45359237},
        {1,1,1}, // temperature handled separately
        {0.0001,1,1e6,4046.8564224,10000,0.09290304},
        {0.001,1,1000,3.785411784},
        {1,1/3.6,0.44704,0.514444444},
        {1,60,3600,86400,604800},
    };
    public static double convertUnit(int cat,double value,int from,int to){
        if(cat==2){ // temperature via Celsius
            double c=from==0?value:from==1?(value-32)*5/9:value-273.15;
            return to==0?c:to==1?c*9/5+32:c+273.15;
        }
        return value*FACTORS[cat][from]/FACTORS[cat][to];
    }

    // ---------------- math tools ----------------
    public static long gcd(long a,long b){
        a=Math.abs(a);b=Math.abs(b);
        while(b!=0){long t=a%b;a=b;b=t;}
        return a;
    }
    public static long lcm(long a,long b){
        if(a==0||b==0)return 0;
        return Math.abs(a/gcd(a,b)*b);
    }
    public static boolean isPrime(long n){
        if(n<2)return false;
        if(n%2==0)return n==2;
        for(long k=3;k*k<=n;k+=2)if(n%k==0)return false;
        return true;
    }
    public static long[] simplifyFraction(long num,long den){
        if(den==0)throw new CalcException("Denominator cannot be zero");
        long g=gcd(num,den);if(g==0)g=1;
        num/=g;den/=g;
        if(den<0){num=-num;den=-den;}
        return new long[]{num,den};
    }
    public static double percentageOf(double pct,double of){return pct/100.0*of;}
    public static double percentChange(double from,double to){
        if(from==0)throw new CalcException("Start cannot be zero");
        return (to-from)/Math.abs(from)*100.0;
    }
}
