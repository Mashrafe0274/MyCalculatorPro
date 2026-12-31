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
        if(expr.length()>200)throw new CalcException("Expression too long");
        P p=new P(expr.trim(),deg,ans==null?BigDecimal.ZERO:ans);
        P.V v=p.expr();
        p.ws();
        if(p.i<p.s.length())throw new CalcException("Invalid expression");
        return v.v;
    }
    public static BigDecimal eval(String expr,boolean deg){return eval(expr,deg,BigDecimal.ZERO);}

    static double approxLog10Abs(BigDecimal v){
        BigDecimal st=v.abs().stripTrailingZeros();
        if(st.signum()==0)return Double.NEGATIVE_INFINITY;
        int adj=st.precision()-st.scale()-1; // floor(log10(|v|))
        double mant=st.movePointLeft(adj).doubleValue(); // in [1,10)
        return adj+Math.log10(Math.max(1.0,mant));
    }
    static BigDecimal pow(BigDecimal base,BigDecimal ex){
        // Lag guard: refuse results with an astronomical number of
        // digits instead of hanging the UI thread computing them
        // (e.g. (9^999)^999). 10000 digits is far beyond display.
        if(base.signum()!=0&&ex.signum()!=0){
            double est=Math.abs(ex.doubleValue()*approxLog10Abs(base));
            if(!(est<=10000))throw new CalcException("Result too large");
        }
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
        if(x>170)throw new CalcException("Too large");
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
                if(!deg&&Math.abs(Math.cos(ang))<1e-15)throw new CalcException("tan undefined");
                r=Math.tan(ang);
                if(Math.abs(r)>1e15)throw new CalcException("tan undefined");break;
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
            case "log2":
                if(x<=0)throw new CalcException("log of non-positive");
                r=Math.log(x)/Math.log(2);break;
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
        // Exact integers up to 21 digits display in full (20! etc.);
        // only fractions / huge values use 12-significant rounding.
        BigDecimal stripped=v.stripTrailingZeros();
        if(stripped.scale()<=0&&stripped.precision()-stripped.scale()<=21)
            return stripped.toPlainString();
        BigDecimal s=v.round(new MathContext(12,RoundingMode.HALF_UP)).stripTrailingZeros();
        int scale=s.scale();
        int intDigits=s.precision()-scale;
        if(intDigits>21||intDigits<=-7){
            // Build scientific notation from the BigDecimal itself:
            // doubleValue() would give Infinity for 10^400 and 0 for
            // 10^-400. Mantissa/exponent here are always exact.
            int exp=intDigits-1;
            BigDecimal mant=s.movePointLeft(exp).stripTrailingZeros();
            return mant.toPlainString()+"E"+exp;
        }
        return s.toPlainString();
    }

    /** Money/2-decimal display, HALF_UP (2.675 -> 2.68), grouped. */
    public static String money(double v){
        if(Double.isNaN(v)||Double.isInfinite(v))throw new CalcException("Result too large");
        BigDecimal bd=BigDecimal.valueOf(v).setScale(2,RoundingMode.HALF_UP);
        if(bd.signum()==0)bd=BigDecimal.ZERO.setScale(2); // never -0.00
        java.text.DecimalFormat df=new java.text.DecimalFormat("#,##0.00");
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(bd);
    }

    // ---------------- editing helpers (pure, unit-tested) ----------------
    /** Backspace deletes a whole token: sin(, sin⁻¹(, √(, ANS, ^2. */
    public static String backspaceToken(String expr){
        if(expr==null||expr.isEmpty())return "";
        String[] tokens={"sin⁻¹(","cos⁻¹(","tan⁻¹(","sin(","cos(","tan(",
            "log(","ln(","√(","ANS","^2"};
        for(String t:tokens)if(expr.endsWith(t))
            return expr.substring(0,expr.length()-t.length());
        return expr.substring(0,expr.length()-1);
    }
    /**
     * ± toggles the sign of the CURRENT number/operand only, never the
     * whole expression: 5+3 -> 5−3, 5×3 -> 5×-3, sin(30) -> -sin(30).
     * Pressing it again restores the original.
     */
    public static String toggleSign(String expr){
        if(expr==null||expr.isEmpty())return "-";
        String e=expr;
        // Trailing unary minus waiting for a number: 5+- -> 5+
        if(e.endsWith("-")||e.endsWith("−")){
            if(e.length()==1)return "";
            char before=e.charAt(e.length()-2);
            if("(+−×÷^".indexOf(before)>=0)return e.substring(0,e.length()-1);
        }
        // Find start of the last operand (number, ANS, π, e, (group),
        // function call), skipping trailing % / ! postfixes.
        int end=e.length();
        while(end>0&&(e.charAt(end-1)=='%'||e.charAt(end-1)=='!'))end--;
        if(end==0)return "-"+e;
        int start;
        char last=e.charAt(end-1);
        if(last==')'){
            int depth=0,start0=-1;
            for(int i=end-1;i>=0;i--){
                char c=e.charAt(i);
                if(c==')')depth++;
                else if(c=='('){depth--;if(depth==0){start0=i;break;}}
            }
            if(start0<0)return "-"+e;
            start=start0;
            // include function name / √ before the bracket
            while(start>0&&(Character.isLetter(e.charAt(start-1))
                    ||e.charAt(start-1)=='⁻'||e.charAt(start-1)=='¹'
                    ||e.charAt(start-1)=='√'))start--;
        }else if(e.substring(0,end).endsWith("ANS")){
            start=end-3;
        }else if(last=='π'||last=='e'){
            start=end-1;
        }else if(Character.isDigit(last)||last=='.'){
            start=end;
            while(start>0&&(Character.isDigit(e.charAt(start-1))||e.charAt(start-1)=='.'))start--;
            // scientific notation exponent belongs to the number
            if(start>=2&&(e.charAt(start-1)=='E'||e.charAt(start-1)=='e')
                    &&Character.isDigit(e.charAt(start-2))){
                int j=start-1; // at E
                // only if digits before E form a number (not constant e)
                start=j;
                while(start>0&&(Character.isDigit(e.charAt(start-1))||e.charAt(start-1)=='.'))start--;
            }
        }else{
            // ends with an operator / '(' : start a negative number
            return e+"-";
        }
        if(start==0)return "-"+e;
        char before=e.charAt(start-1);
        if(before=='+')return e.substring(0,start-1)+"−"+e.substring(start);
        if(before=='−')return e.substring(0,start-1)+"+"+e.substring(start);
        if(before=='-'){
            // unary minus? (preceded by operator/'('/start) -> remove it
            if(start-1==0)return e.substring(start);
            char bb=e.charAt(start-2);
            if("(+−×÷^".indexOf(bb)>=0)
                return e.substring(0,start-1)+e.substring(start);
            return e.substring(0,start-1)+"+"+e.substring(start); // binary -
        }
        if(Character.isDigit(before)||before=='.'||before==')'
                ||before=='π'||before=='%'||before=='!')
            // implied multiplication: 3π -> 3×-π, 2(3+4) -> 2×-(3+4)
            return e.substring(0,start)+"×-"+e.substring(start);
        // after × ÷ ^ ( : insert unary minus
        return e.substring(0,start)+"-"+e.substring(start);
    }
    /**
     * History reuse is safe only when the saved result is a plain
     * number. Tool entries ("100 USD = 11,950.00 BDT", "3/4 = 3/4 | …")
     * return null so the UI copies instead of loading invalid text
     * into the calculator.
     */
    public static String reusableResult(String entry){
        if(entry==null)return null;
        int eq=entry.lastIndexOf(" = ");
        if(eq<0)return null;
        // Tool entries are "Tool Name: ..." — never reuse those, even
        // when a later segment happens to end in a plain number.
        if(entry.substring(0,eq).contains(": "))return null;
        String r=entry.substring(eq+3).trim().replace(",","");
        if(r.matches("-?\\d+(\\.\\d+)?([Ee][+-]?\\d+)?"))return r;
        return null;
    }


    /**
     * Guarded key append: prevents 5××3, 5+×3 (operator replaces the
     * previous operator), 1.2.3 (second dot in one number) and stray
     * closing brackets, while still allowing unary minus (5×-3).
     */
    public static String appendToken(String expr,String k){
        String e=expr==null?"":expr;
        if(k.equals(".")){
            int i=e.length();
            while(i>0&&(Character.isDigit(e.charAt(i-1))||e.charAt(i-1)=='.'))i--;
            String cur=e.substring(i);
            if(cur.contains("."))return e; // already a decimal point
            if(cur.isEmpty())return e+"0.";
            return e+".";
        }
        boolean op="×÷+−".contains(k);
        if(op&&!e.isEmpty()){
            char last=e.charAt(e.length()-1);
            if("×÷+−".indexOf(last)>=0){
                // 5× then − means unary minus, keep both; any other
                // operator replaces the previous one (5+× -> 5×).
                if(k.equals("−")&&(last=='×'||last=='÷'))return e+"-";
                return e.substring(0,e.length()-1)+k;
            }
            if(last=='('&&!k.equals("−"))return e;
            if(last=='-'&&!k.equals("−"))return e; // 5×- then × : ignore
        }
        if(k.equals(")")){
            int open=0;for(char c:e.toCharArray()){if(c=='(')open++;else if(c==')')open--;}
            if(open<=0)return e;
            if(!e.isEmpty()&&"(×÷+−-".indexOf(e.charAt(e.length()-1))>=0)return e;
        }
        if((k.equals("%")||k.equals("!"))&&
                (e.isEmpty()||"(×÷+−-".indexOf(e.charAt(e.length()-1))>=0))return e;
        return e+k;
    }
    /** Strict user-number parse: rejects 1d, 1f, 0x10, NaN, Infinity. */
    public static double parseStrict(String s){
        if(s==null)throw new CalcException("Please fill every box");
        String t=s.trim().replace(",","");
        if(t.isEmpty())throw new CalcException("Please fill every box");
        if(!t.matches("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?"))
            throw new CalcException("Invalid number: "+s.trim());
        double v=Double.parseDouble(t);
        if(Double.isNaN(v)||Double.isInfinite(v))
            throw new CalcException("Invalid number: "+s.trim());
        return v;
    }
    /** Decimal ratio/fraction: 1.5 : 2.5 -> 3 : 5 (exact scaling). */
    public static long[] simplifyDecimalRatio(String a,String b){
        BigDecimal x,y;
        try{x=new BigDecimal(a.trim());y=new BigDecimal(b.trim());}
        catch(Exception ex){throw new CalcException("Invalid number");}
        if(y.signum()==0)throw new CalcException("Second number cannot be zero");
        int scale=Math.max(Math.max(0,x.scale()),Math.max(0,y.scale()));
        if(scale>9)throw new CalcException("Too many decimal places");
        try{
            long xi=x.movePointRight(scale).longValueExact();
            long yi=y.movePointRight(scale).longValueExact();
            return simplifyFraction(xi,yi);
        }catch(ArithmeticException ex){throw new CalcException("Number too large");}
    }
    /** Exact power/root helpers for the Power & Root tool. */
    public static BigDecimal powerExact(double base,double pw){
        return pow(BigDecimal.valueOf(base),BigDecimal.valueOf(pw));
    }
    // ---------------- finance ----------------
    static void finite(double... vs){for(double v:vs)
        if(Double.isNaN(v)||Double.isInfinite(v))throw new CalcException("Invalid number");}
    public static double emi(double principal,double annualRatePct,double months){
        finite(principal,annualRatePct,months);
        if(principal<=0)throw new CalcException("Loan amount must be greater than 0");
        if(annualRatePct<0||annualRatePct>100)throw new CalcException("Interest % must be 0-100");
        if(months<=0||months!=Math.rint(months)||months>600)
            throw new CalcException("Months must be a whole number 1-600");
        double r=annualRatePct/1200.0;
        if(r==0)return principal/months;
        double f=Math.pow(1+r,months);
        return principal*r*f/(f-1);
    }
    public static double simpleInterest(double p,double ratePct,double years){
        finite(p,ratePct,years);
        if(p<0)throw new CalcException("Principal cannot be negative");
        if(ratePct<0||ratePct>100)throw new CalcException("Rate % must be 0-100");
        if(years<0||years>100)throw new CalcException("Years must be 0-100");
        return p*ratePct*years/100.0;
    }
    public static double compoundAmount(double p,double ratePct,double years,double perYear){
        finite(p,ratePct,years,perYear);
        if(p<0)throw new CalcException("Principal cannot be negative");
        if(ratePct<0||ratePct>100)throw new CalcException("Rate % must be 0-100");
        if(years<0||years>100)throw new CalcException("Years must be 0-100");
        if(perYear<=0||perYear!=Math.rint(perYear)||perYear>365)
            throw new CalcException("Times per year must be a whole number 1-365");
        return p*Math.pow(1+ratePct/(100*perYear),perYear*years);
    }
    public static double discountPrice(double price,double pct){
        finite(price,pct);
        if(price<0)throw new CalcException("Price cannot be negative");
        if(pct<0||pct>100)throw new CalcException("Discount % must be 0-100");
        return price*(1-pct/100.0);}
    public static double profitPct(double cost,double sell){
        finite(cost,sell);
        if(cost<=0)throw new CalcException("Cost price must be greater than 0");
        if(sell<0)throw new CalcException("Selling price cannot be negative");
        return (sell-cost)/cost*100.0;
    }
    public static double zakat(double wealth,double nisab){
        finite(wealth,nisab);
        if(wealth<0)throw new CalcException("Wealth cannot be negative");
        if(nisab<=0)throw new CalcException("Nisab must be greater than 0");
        return wealth>=nisab?wealth*0.025:0;
    }
    public static double vatAdd(double amount,double pct){
        finite(amount,pct);
        if(amount<0)throw new CalcException("Amount cannot be negative");
        if(pct<0||pct>100)throw new CalcException("Tax % must be 0-100");
        return amount*(1+pct/100.0);}
    public static double vatRemove(double amount,double pct){
        finite(amount,pct);
        if(amount<0)throw new CalcException("Amount cannot be negative");
        if(pct<0||pct>100)throw new CalcException("Tax % must be 0-100");
        return amount/(1+pct/100.0);}
    /** Offline approximate rates: units per 1 USD. Editable in the app. */
    public static final String[] CURRENCIES={"USD","BDT","EUR","GBP","INR","PKR","SAR","AED","JPY","CNY","USDT"};
    public static final double[] RATES_PER_USD={1,119.5,0.92,0.79,83.5,278,3.75,3.67,155,7.25,1};
    public static double convertCurrency(double amount,int from,int to,double[] rates){
        finite(amount);
        if(rates==null||from<0||to<0||from>=rates.length||to>=rates.length)
            throw new CalcException("Invalid currency");
        // BOTH rates are validated, not just the From rate.
        if(!(rates[from]>0)||Double.isInfinite(rates[from]))
            throw new CalcException("From rate must be greater than 0");
        if(!(rates[to]>0)||Double.isInfinite(rates[to]))
            throw new CalcException("To rate must be greater than 0");
        return amount/rates[from]*rates[to];
    }

    // ---------------- health ----------------
    public static double bmi(double weightKg,double heightCm){
        finite(weightKg,heightCm);
        if(weightKg<=0||weightKg>1000)throw new CalcException("Weight must be greater than 0");
        if(heightCm<30||heightCm>300)throw new CalcException("Height (cm) must be 30-300");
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
        finite(weightKg,heightCm,age);
        if(weightKg<=0||weightKg>1000)throw new CalcException("Weight must be greater than 0");
        if(heightCm<30||heightCm>300)throw new CalcException("Height (cm) must be 30-300");
        if(age<18||age>120||age!=Math.rint(age))
            throw new CalcException("Age must be a whole number 18-120 (adult formula)");
        double r=10*weightKg+6.25*heightCm-5*age+(male?5:-161);
        if(r<=0)throw new CalcException("Please check weight, height and age");
        return r;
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
        {"second","minute","hour","day","week","month (avg)","year (avg)"},
    };
    public static final double[][] FACTORS={
        {0.001,0.01,1,1000,0.0254,0.3048,0.9144,1609.344},
        {0.000001,0.001,1,1000,0.028349523125,0.45359237},
        {1,1,1}, // temperature handled separately
        {0.0001,1,1e6,4046.8564224,10000,0.09290304},
        {0.001,1,1000,3.785411784},
        {1,1/3.6,0.44704,0.5144444444444445},
        {1,60,3600,86400,604800,2629800,31557600},
    };
    public static double convertUnit(int cat,double value,int from,int to){
        finite(value);
        if(cat<0||cat>=UNITS.length||from<0||to<0
                ||from>=UNITS[cat].length||to>=UNITS[cat].length)
            throw new CalcException("Invalid unit");
        if(cat==2){ // temperature via Celsius
            double c=from==0?value:from==1?(value-32)*5/9:value-273.15;
            if(c<-273.15-1e-9)throw new CalcException("Below absolute zero (-273.15 °C)");
            return to==0?c:to==1?c*9/5+32:c+273.15;
        }
        if(value<0)throw new CalcException("Value cannot be negative");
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
        java.math.BigInteger r=java.math.BigInteger.valueOf(a)
            .divide(java.math.BigInteger.valueOf(gcd(a,b)))
            .multiply(java.math.BigInteger.valueOf(b)).abs();
        if(r.compareTo(java.math.BigInteger.valueOf(Long.MAX_VALUE))>0)
            throw new CalcException("LCM is too large");
        return r.longValue();
    }
    /** Deterministic Miller-Rabin for 64-bit: instant even for huge n,
     *  where trial division would hang the UI. */
    public static boolean isPrime(long n){
        if(n<2)return false;
        long[] small={2,3,5,7,11,13,17,19,23,29,31,37};
        for(long p:small){if(n==p)return true;if(n%p==0)return false;}
        java.math.BigInteger N=java.math.BigInteger.valueOf(n);
        java.math.BigInteger d=N.subtract(java.math.BigInteger.ONE);
        int s=d.getLowestSetBit(); d=d.shiftRight(s);
        // bases deterministic for n < 3.3e24 (covers all long)
        long[] bases={2,3,5,7,11,13,17,19,23,29,31,37};
        for(long a:bases){
            java.math.BigInteger x=java.math.BigInteger.valueOf(a).modPow(d,N);
            if(x.equals(java.math.BigInteger.ONE)
                    ||x.equals(N.subtract(java.math.BigInteger.ONE)))continue;
            boolean comp=true;
            for(int r=1;r<s;r++){
                x=x.multiply(x).mod(N);
                if(x.equals(N.subtract(java.math.BigInteger.ONE))){comp=false;break;}
            }
            if(comp)return false;
        }
        return true;
    }
    public static long[] simplifyFraction(long num,long den){
        if(den==0)throw new CalcException("Denominator cannot be zero");
        long g=gcd(num,den);if(g==0)g=1;
        num/=g;den/=g;
        if(den<0){num=-num;den=-den;}
        return new long[]{num,den};
    }
    public static double percentageOf(double pct,double of){
        finite(pct,of);return pct/100.0*of;}
    public static double percentChange(double from,double to){
        finite(from,to);
        if(from==0)throw new CalcException("Start cannot be zero");
        return (to-from)/Math.abs(from)*100.0;
    }
}
