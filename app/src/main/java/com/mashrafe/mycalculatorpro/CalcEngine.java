package com.mashrafe.mycalculatorpro;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Pure-Java calculation engine (no Android dependencies) so it can be
 * unit-tested on the JVM. Basic arithmetic (+ - × ÷, brackets,
 * percent, ANS) is exact BigDecimal.
 *
 * Grammar / precedence (highest first):
 *   postfix %  >  ^ (right-associative)  >  unary minus
 *   >  × ÷ and implied multiplication (left-associative)  >  + −
 * So -2^2 = -4, 2^3^2 = 512, 2(3+4) = 14.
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
        final String s; int i; final BigDecimal ans;
        P(String s,BigDecimal ans){this.s=s;this.ans=ans;}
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
                else if(c=='('||Character.isDigit(c)||c=='.'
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
                if(eat('%')){V n=new V(v.v.divide(BigDecimal.valueOf(100),MC));n.pct=true;v=n;}
                else return v;
            }
        }
        V primary(){
            ws();
            if(i>=s.length())throw new CalcException("Incomplete expression");
            char c=s.charAt(i);
            if(c=='('){i++;V v=expr();if(!eat(')'))throw new CalcException("Missing )");return v;}
            if(Character.isDigit(c)||c=='.'){
                int st=i;boolean dot=false;
                while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.')){
                    if(s.charAt(i)=='.'){if(dot)throw new CalcException("Invalid number");dot=true;}
                    i++;
                }
                // exponent notation 1.5e3 / 1.5E-3 (only if digits follow)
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
                while(i<s.length()&&Character.isLetter(s.charAt(i)))i++;
                String name=s.substring(st,i).toLowerCase(Locale.US);
                if(name.equals("ans"))return new V(ans);
                throw new CalcException("Unknown: "+name);
            }
            throw new CalcException("Unexpected: "+c);
        }
    }

    public static BigDecimal eval(String expr,BigDecimal ans){
        if(expr==null||expr.trim().isEmpty())throw new CalcException("Empty");
        if(expr.length()>200)throw new CalcException("Expression too long");
        P p=new P(expr.trim(),ans==null?BigDecimal.ZERO:ans);
        P.V v=p.expr();
        p.ws();
        if(p.i<p.s.length())throw new CalcException("Invalid expression");
        return v.v;
    }
    public static BigDecimal eval(String expr){return eval(expr,BigDecimal.ZERO);}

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
            if(Math.abs(n)<=10000){ // digit guard above bounds the work; 2^1024 is exact, not an error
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
    public static BigDecimal factorial(BigDecimal v){
        if(v==null)throw new CalcException("Invalid number");
        // Whole-number check on the BigDecimal itself: 1E20 is a
        // whole number (too large), not a "decimal factorial".
        if(v.stripTrailingZeros().scale()<=0){
            if(v.signum()<0)throw new CalcException("Factorial of a negative whole number is undefined");
            if(v.compareTo(BigDecimal.valueOf(1000))>0)
                throw new CalcException("Whole-number factorial works up to 1000");
            long n=v.longValueExact();
            BigDecimal r=BigDecimal.ONE;
            for(long k=2;k<=n;k++)r=r.multiply(BigDecimal.valueOf(k));
            return r;
        }
        double x=v.doubleValue();
        if(x>170)throw new CalcException("Decimal factorial works up to 170");
        if(x<-170)throw new CalcException("Math error");
        double r=gamma(x+1);
        if(Double.isNaN(r)||Double.isInfinite(r))throw new CalcException("Math error");
        return BigDecimal.valueOf(r);
    }
    /** Display form: whole-number factorials are shown EXACTLY in
     *  full (22! and 100! too, never rounded scientific), decimal
     *  factorials use the normal 12-significant display. */
    public static String factorialDisplay(BigDecimal v){
        BigDecimal r=factorial(v);
        if(v.stripTrailingZeros().scale()<=0)return r.toPlainString();
        return format(r);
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
            // Build exponent notation from the BigDecimal itself:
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

    /** Small-but-nonzero amounts must never display as 0.00:
     *  0.00123 -> "0.00123", 1234.5 -> "1,234.50", 0 -> "0.00".
     *  Use for currency results and any money-like result. */
    /** Money display straight from BigDecimal — no doubleValue()
     *  overflow for huge values (1E400 stays exact, grouped). */
    public static String money(BigDecimal v){
        if(v==null)throw new CalcException("Invalid number");
        BigDecimal bd=v.setScale(2,RoundingMode.HALF_UP);
        if(bd.signum()==0)bd=BigDecimal.ZERO.setScale(2);
        java.text.DecimalFormat df=new java.text.DecimalFormat("#,##0.00");
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(bd);
    }
    public static String moneySmart(BigDecimal v){
        if(v==null)throw new CalcException("Invalid number");
        if(v.signum()!=0&&v.abs().compareTo(new BigDecimal("0.01"))<0)
            return format(v);
        return money(v);
    }
    public static String moneySmart(double v){
        finite(v);return moneySmart(BigDecimal.valueOf(v));
    }
    /** Percentage/average style display: 2 decimals normally, but a
     *  tiny nonzero value keeps significant digits instead of
     *  collapsing to 0.00 (0.0004 -> "0.0004", 25 -> "25.00"). */
    public static String formatDisplay(double v){
        finite(v);
        if(v!=0&&Math.abs(v)<0.01)return format(BigDecimal.valueOf(v));
        return money(v);
    }
    public static String formatPercent(double pct){
        return formatDisplay(pct)+"%";
    }

    // ---------------- editing helpers (pure, unit-tested) ----------------
    /** Backspace deletes a whole token: ANS. */
    public static String backspaceToken(String expr){
        if(expr==null||expr.isEmpty())return "";
        String[] tokens={"ANS"};
        for(String t:tokens)if(expr.endsWith(t))
            return expr.substring(0,expr.length()-t.length());
        return expr.substring(0,expr.length()-1);
    }
    /** Snap a cursor out of the middle of an ANS token. */
    public static int snapCursor(String expr,int pos){
        String e=expr==null?"":expr;
        int p=Math.max(0,Math.min(pos,e.length()));
        for(int i=e.indexOf("ANS");i>=0;i=e.indexOf("ANS",i+1))
            if(p>i&&p<i+3)return p-i<=1?i:i+3;
        return p;
    }
    /**
     * Insert a key at the cursor (tap-to-edit). Returns
     * {newExpr, newCursorPos}. Guards mirror appendToken: no second
     * decimal point in one number, an operator replaces the operator
     * before the cursor (except unary minus), a value after ")" or
     * ANS gets an explicit ×.
     */
    public static String[] insertAt(String expr,int pos,String k){
        String e=expr==null?"":expr;
        int p=snapCursor(e,pos);
        if(k==null||k.isEmpty())return new String[]{e,""+p};
        char prev=p>0?e.charAt(p-1):0;
        boolean prevValue=prev==')'||prev=='%'||(p>=3&&e.substring(p-3,p).equals("ANS"));
        boolean digitLike=k.length()==1&&(Character.isDigit(k.charAt(0))||k.equals("."));
        if(k.equals(".")){
            int a=p;while(a>0&&(Character.isDigit(e.charAt(a-1))||e.charAt(a-1)=='.'))a--;
            int b=p;while(b<e.length()&&(Character.isDigit(e.charAt(b))||e.charAt(b)=='.'))b++;
            if(e.substring(a,b).contains("."))return new String[]{e,""+p};
            if(!(prev!=0&&Character.isDigit(prev)))k="0.";
        }
        if(prev=='%'&&k.equals("%"))return new String[]{e,""+p};
        boolean op="×÷+−".contains(k);
        if(op){
            if(p==0&&!k.equals("−"))return new String[]{e,""+p};
            if(prev=='('&&!k.equals("−"))return new String[]{e,""+p};
            if(prev!=0&&"×÷+−".indexOf(prev)>=0){
                if(k.equals("−")&&(prev=='×'||prev=='÷'))
                    return new String[]{e.substring(0,p)+"-"+e.substring(p),""+(p+1)};
                if(prev=='-'&&k.equals("−"))return new String[]{e,""+p};
                return new String[]{e.substring(0,p-1)+k+e.substring(p),""+p};
            }
        }
        if(k.equals("^")&&(p==0||"(×÷+−-^".indexOf(prev)>=0))return new String[]{e,""+p};
        if(k.equals(")")){
            int depth=0;for(int i=0;i<p;i++){char c=e.charAt(i);
                if(c=='(')depth++;else if(c==')')depth--;}
            if(depth<=0||prev=='('||(prev!=0&&"×÷+−-^".indexOf(prev)>=0))
                return new String[]{e,""+p};
        }
        String ins=k;
        if(prevValue&&(digitLike||k.equals("(")||k.equals("ANS")||k.startsWith("(")))ins="×"+k;
        if(prev=='%'&&digitLike)ins="×"+k;
        return new String[]{e.substring(0,p)+ins+e.substring(p),""+(p+ins.length())};
    }
    /** Backspace at the cursor: deletes the token before it. */
    public static String[] backspaceAt(String expr,int pos){
        String e=expr==null?"":expr;
        int p=snapCursor(e,pos);
        if(p==0)return new String[]{e,"0"};
        int del=(p>=3&&e.substring(p-3,p).equals("ANS"))?3:1;
        return new String[]{e.substring(0,p-del)+e.substring(p),""+(p-del)};
    }
    /**
     * ± toggles the sign of the CURRENT number/operand only, never the
     * whole expression: 5+3 -> 5−3, 5×3 -> 5×-3, (3+4) -> -(3+4).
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
        // Find start of the last operand (number, ANS, (group),
        // function call), skipping trailing % / ! postfixes.
        int end=e.length();
        while(end>0&&e.charAt(end-1)=='%')end--;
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
            // include ANS before the bracket if present
            if(start>=3&&e.substring(start-3,start).equals("ANS"))start-=3;
        }else if(e.substring(0,end).endsWith("ANS")){
            start=end-3;
        }else if(Character.isDigit(last)||last=='.'){
            start=end;
            while(start>0&&(Character.isDigit(e.charAt(start-1))||e.charAt(start-1)=='.'))start--;
            // exponent belongs to the number, INCLUDING its sign:
            // ± on 1E-3 gives -1E-3, never 1E+3.
            int expStart=start;
            if(expStart>=2&&(e.charAt(expStart-1)=='-'||e.charAt(expStart-1)=='+')
                    &&(e.charAt(expStart-2)=='E'||e.charAt(expStart-2)=='e'))expStart--;
            if(expStart>=1&&(e.charAt(expStart-1)=='E'||e.charAt(expStart-1)=='e')
                    &&expStart>=2&&(Character.isDigit(e.charAt(expStart-2))||e.charAt(expStart-2)=='.')){
                start=expStart-1; // at E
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
        if(Character.isDigit(before)||before=='.'||before==')'||before=='%')
            // implied multiplication: 2(3+4) -> 2×-(3+4)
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


    /** Exact, re-parseable literal for a result — unlike format()
     *  (12 significant digits, display only) this round-trips:
     *  eval(exactLiteral(v)) == v, even for 1E400 or 1/3 at full
     *  34-digit precision. Use for MR / memory insertion. */
    public static String exactLiteral(BigDecimal v){
        if(v==null)throw new CalcException("Invalid number");
        if(v.signum()==0)return "0";
        BigDecimal st=v.stripTrailingZeros();
        int adj=st.precision()-st.scale()-1;
        String body;
        if(adj>21||adj<-7){
            body=st.movePointLeft(adj).toPlainString()+"E"+adj;
        }else body=st.toPlainString();
        return v.signum()<0?"(-"+body.substring(1)+")":body;
    }
    /** Clipboard copy text at FULL precision (never the rounded
     *  12-digit display, never parenthesised): eval(copyExact(v))
     *  == v, including negatives and 1/3 at 34 digits. */
    public static String copyExact(BigDecimal v){
        if(v==null)throw new CalcException("Invalid number");
        if(v.signum()==0)return "0";
        BigDecimal st=v.stripTrailingZeros();
        int adj=st.precision()-st.scale()-1;
        if(adj>21||adj<-7)return st.movePointLeft(adj).toPlainString()+"E"+adj;
        return st.toPlainString();
    }
    /** Tape/paper-tape total: exact BigDecimal sum of the stored
     *  values (never a sum of rounded display texts). */
    public static BigDecimal tapeTotal(BigDecimal[] values){
        BigDecimal sum=BigDecimal.ZERO;
        if(values!=null)for(BigDecimal v:values){
            if(v==null)throw new CalcException("Invalid number");
            sum=sum.add(v);
        }
        return sum;
    }
    /** Tape total from the exact expressions, each evaluated at
     *  full precision: {"1÷3","1÷3","1÷3"} totals exactly the
     *  34-digit value, displaying 1 — not 0.999999999999. */
    public static BigDecimal tapeTotalExpressions(String[] exprs,BigDecimal ans){
        BigDecimal sum=BigDecimal.ZERO;
        if(exprs!=null)for(String e:exprs)sum=sum.add(eval(e,ans));
        return sum;
    }
    /** Chaining after "=": continue from the EXACT stored result
     *  via ANS instead of re-typing the rounded display text
     *  (1÷3 = then ×3 displays 1, not 0.999999999999 from re-typing the rounded display).
     *  Parent: on operator press after "=", expr=chainExpression(op)
     *  with ans already holding the exact result. */
    public static String chainExpression(String operator){
        if(operator==null)throw new CalcException("Invalid operator");
        String op=operator.trim();
        if(op.equals("*"))op="×"; if(op.equals("/"))op="÷";
        if(op.equals("-"))op="−";
        if(!"+−×÷^%".contains(op)||op.length()!=1)
            throw new CalcException("Invalid operator: "+operator);
        return "ANS"+op;
    }

    /**
     * Guarded key append: prevents 5××3, 5+×3 (operator replaces the
     * previous operator), 1.2.3 (second dot in one number) and stray
     * closing brackets, while still allowing unary minus (5×-3).
     */
    public static String appendToken(String expr,String k){
        String e=expr==null?"":expr;
        // 5×- then − again must stay 5×- (never 5×--3); % twice on
        // one operand is ignored (never 50%%); digit right after %
        // is an explicit × (50%2 -> 50%×2, not a silent implied ×).
        if(!e.isEmpty()){
            char lastCh=e.charAt(e.length()-1);
            if(lastCh=='-'&&(k.equals("−")||k.equals("-")))return e;
            if(lastCh=='%'&&k.equals("%"))return e;
            if(lastCh=='%'&&k.length()==1
                    &&(Character.isDigit(k.charAt(0))||k.equals(".")))return e+"×"+k;
            // Digit / dot / ANS / '(' right after ANS or ')' is an
            // explicit ×, never a silent implied multiply
            // (ANS2 must not quietly mean ANS×2 in the display).
            boolean afterValue=lastCh==')'||e.endsWith("ANS");
            if(afterValue&&k.length()==1
                    &&(Character.isDigit(k.charAt(0))||k.equals(".")||k.equals("(")))
                return e+"×"+k;
            if(k.equals("ANS")&&(Character.isDigit(lastCh)||lastCh=='.'
                    ||lastCh==')'||lastCh=='%'||e.endsWith("ANS")))
                return e+"×ANS";
            if(k.equals("^")&&"(×÷+−-^".indexOf(lastCh)>=0)return e;
        }else if(k.equals("^"))return e;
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
        if(k.equals("%")&&
                (e.isEmpty()||"(×÷+−-".indexOf(e.charAt(e.length()-1))>=0))return e;
        return e+k;
    }
    /** Bangla (০-৯) and Arabic-Indic digits -> ASCII, − -> -.
     *  Every user-number entry point runs this first, so ১২.৫ works
     *  in every tool field exactly like 12.5. */
    public static String normalizeDigits(String s){
        if(s==null)return null;
        StringBuilder sb=new StringBuilder(s.length());
        for(char c:s.toCharArray()){
            if(c>='০'&&c<='৯')sb.append((char)('0'+c-'০'));
            else if(c>='٠'&&c<='٩')sb.append((char)('0'+c-'٠'));
            else if(c=='−')sb.append('-');
            else sb.append(c);
        }
        return sb.toString();
    }
    static boolean validGrouping(String intPart){
        // Western 1,234,567 or lakh 12,34,567 — but "1,2" is NOT a
        // grouped number (it is a list); never silently read it as 12.
        return intPart.matches("\\d{1,3}(,\\d{3})+")
            ||intPart.matches("\\d{1,2}(,\\d{2})*,\\d{3}");
    }
    /** Strict user-number parse: rejects 1d, 1f, 0x10, NaN, Infinity.
     *  Accepts Bangla digits (১২.৫) and properly grouped commas
     *  (1,234.5 / ১,০০,০০০); rejects "1,2" instead of reading 12. */
    public static double parseStrict(String s){
        if(s==null)throw new CalcException("Please fill every box");
        String t=normalizeDigits(s.trim());
        if(t.isEmpty())throw new CalcException("Please fill every box");
        if(t.contains(",")){
            String intPart=t.replaceFirst("^[+-]","").split("[.eE]")[0];
            if(!validGrouping(intPart))
                throw new CalcException("Invalid number: "+s.trim()
                    +" (comma শুধু হাজারের ঘরে, যেমন 1,234)");
            t=t.replace(",","");
        }
        if(!t.matches("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?"))
            throw new CalcException("Invalid number: "+s.trim());
        double v=Double.parseDouble(t);
        if(Double.isNaN(v)||Double.isInfinite(v))
            throw new CalcException("Invalid number: "+s.trim());
        return v;
    }
    /** Optional field: blank -> fallback, but a value the user DID
     *  type is validated — a negative optional price/rate is an
     *  error naming the field, never silently treated as blank/0. */
    public static double parseOptional(String s,double fallback,String name){
        if(s==null||s.trim().isEmpty())return fallback;
        return parseStrict(s);
    }
    public static double parseOptionalNonNegative(String s,double fallback,String name){
        double v=parseOptional(s,fallback,name);
        if(v<0)throw new CalcException(name+" cannot be negative");
        return v;
    }
    public static double parseOptionalPositive(String s,double fallback,String name){
        if(s==null||s.trim().isEmpty())return fallback;
        double v=parseStrict(s);
        if(!(v>0))throw new CalcException(name+" must be greater than 0");
        return v;
    }
    // ---- range-check helpers (42): one wording everywhere ----
    public static double requireRange(double v,double lo,double hi,String name){
        finite(v);
        if(v<lo||v>hi)throw new CalcException(name+" must be "
            +formatDisplay(lo).replace(".00","")+"-"
            +formatDisplay(hi).replace(".00",""));
        return v;
    }
    public static double requirePositive(double v,String name){
        finite(v);
        if(!(v>0))throw new CalcException(name+" must be greater than 0");
        return v;
    }
    public static double requireNonNegative(double v,String name){
        finite(v);
        if(v<0)throw new CalcException(name+" cannot be negative");
        return v;
    }
    public static long requireWhole(double v,double lo,double hi,String name){
        finite(v);
        if(v!=Math.rint(v)||v<lo||v>hi)throw new CalcException(name
            +" must be a whole number "+(long)lo+"-"+(long)hi);
        return (long)v;
    }
    /** Average-tool list: "1,2" is TWO numbers (1 and 2), never 12.
     *  Commas/spaces/semicolons separate; Bangla digits accepted;
     *  empty slots ("1,,2", trailing comma) are an error. */
    public static java.util.List<BigDecimal> parseNumberList(String s){
        if(s==null||normalizeDigits(s).trim().isEmpty())
            throw new CalcException("Please write numbers");
        String t=normalizeDigits(s.trim());
        if(t.startsWith(",")||t.endsWith(",")||t.contains(",,")
                ||t.startsWith(";")||t.endsWith(";")||t.contains(";;"))
            throw new CalcException("Remove the extra comma");
        String[] parts=t.split("[,;\\s]+");
        if(parts.length>1000)throw new CalcException("Too many numbers (max 1000)");
        java.util.List<BigDecimal> out=new java.util.ArrayList<>();
        for(String part:parts)out.add(BigDecimal.valueOf(parseStrict(part)));
        return out;
    }
    /** {count, sum, average, smallest, largest} exact BigDecimal. */
    public static BigDecimal[] averageStats(String s){
        java.util.List<BigDecimal> vals=parseNumberList(s);
        BigDecimal sum=BigDecimal.ZERO,mn=null,mx=null;
        for(BigDecimal v:vals){sum=sum.add(v);
            if(mn==null||v.compareTo(mn)<0)mn=v;
            if(mx==null||v.compareTo(mx)>0)mx=v;}
        BigDecimal avg=sum.divide(BigDecimal.valueOf(vals.size()),MC);
        return new BigDecimal[]{BigDecimal.valueOf(vals.size()),sum,avg,mn,mx};
    }
    /** Decimal ratio/fraction: 1.5 : 2.5 -> 3 : 5 (exact scaling). */
    public static long[] simplifyDecimalRatio(String a,String b){
        BigDecimal x,y;
        try{x=new BigDecimal(normalizeDigits(a.trim()).replace(",",""));
            y=new BigDecimal(normalizeDigits(b.trim()).replace(",",""));}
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
    /** EMI rounded to paisa — the amount actually paid monthly. */
    public static BigDecimal emiPaisa(double principal,double annualRatePct,double months){
        return BigDecimal.valueOf(emi(principal,annualRatePct,months))
            .setScale(2,RoundingMode.HALF_UP);
    }
    /** Split a total into per-person paisa-exact shares: shares sum
     *  EXACTLY to the total (100.00/3 = 33.34+33.33+33.33), the
     *  remainder paisa go one each to the first shares. */
    public static BigDecimal[] splitShares(BigDecimal total,int people){
        if(total==null)throw new CalcException("Invalid amount");
        if(people<1||people>10000)
            throw new CalcException("People must be a whole number 1-10000");
        if(total.signum()<0)throw new CalcException("Amount cannot be negative");
        long paisa=total.setScale(2,RoundingMode.HALF_UP)
            .movePointRight(2).longValueExact();
        long base=paisa/people;int rem=(int)(paisa%people);
        BigDecimal[] out=new BigDecimal[people];
        for(int i=0;i<people;i++)
            out[i]=BigDecimal.valueOf(base+(i<rem?1:0)).movePointLeft(2);
        return out;
    }
    /** Tip & split: {totalWithTip, share...} all paisa-exact. */
    public static BigDecimal[] splitBill(double bill,double tipPct,int people){
        finite(bill,tipPct);
        if(bill<0)throw new CalcException("Bill amount cannot be negative");
        if(tipPct<0||tipPct>1000)throw new CalcException("Tip % must be 0-1000");
        BigDecimal total=BigDecimal.valueOf(bill)
            .multiply(BigDecimal.ONE.add(BigDecimal.valueOf(tipPct).movePointLeft(2)))
            .setScale(2,RoundingMode.HALF_UP);
        BigDecimal[] shares=splitShares(total,people);
        BigDecimal[] out=new BigDecimal[shares.length+1];
        out[0]=total;System.arraycopy(shares,0,out,1,shares.length);
        return out;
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
    /** Paisa-exact discount: final price rounded HALF_UP to paisa,
     *  and saved = price − final, so final + saved == price
     *  exactly on the receipt (no 0.01 drift between the lines). */
    public static BigDecimal discountFinalPaisa(double price,double pct){
        finite(price,pct);
        if(price<0)throw new CalcException("Price cannot be negative");
        if(pct<0||pct>100)throw new CalcException("Discount % must be 0-100");
        return BigDecimal.valueOf(price)
            .multiply(BigDecimal.ONE.subtract(BigDecimal.valueOf(pct).movePointLeft(2)))
            .setScale(2,RoundingMode.HALF_UP);
    }
    public static BigDecimal discountSavedPaisa(double price,double pct){
        return BigDecimal.valueOf(price).setScale(2,RoundingMode.HALF_UP)
            .subtract(discountFinalPaisa(price,pct));
    }
    public static double profitPct(double cost,double sell){
        finite(cost,sell);
        if(cost<=0)throw new CalcException("Cost price must be greater than 0");
        if(sell<0)throw new CalcException("Selling price cannot be negative");
        return (sell-cost)/cost*100.0;
    }
    /** "Profit" / "Loss" / break-even — sell == cost is neither. */
    public static String profitLabel(double cost,double sell){
        finite(cost,sell);
        if(cost<0)throw new CalcException("Cost price cannot be negative");
        if(sell<0)throw new CalcException("Selling price cannot be negative");
        if(sell>cost)return "Profit";
        if(sell<cost)return "Loss";
        return "No profit, no loss";
    }
    public static double zakat(double wealth,double nisab){
        finite(wealth,nisab);
        if(wealth<0)throw new CalcException("Wealth cannot be negative");
        if(nisab<=0)throw new CalcException("Nisab must be greater than 0");
        return wealth>=nisab?wealth*0.025:0;
    }
    /** Cash-only zakat: no gold/silver price needed, just the
     *  cash (minus debts) and the nisab amount in taka. */
    public static double zakatCashOnly(double cash,double debts,double nisabAmount){
        finite(cash,debts,nisabAmount);
        if(cash<0)throw new CalcException("Cash cannot be negative");
        if(debts<0)throw new CalcException("Debts cannot be negative");
        if(nisabAmount<=0)throw new CalcException("Nisab must be greater than 0");
        double net=Math.max(0,cash-debts);
        return net>=nisabAmount?net*0.025:0;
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
    /** Category of the DISPLAYED (2-decimal) BMI, like marks/GPA
     *  grades: 24.996 shows 25.00 and is Overweight, never
     *  "25.00 (Normal)"; 18.496 shows 18.50 and is Normal. */
    public static String bmiCategory(double bmi){
        finite(bmi);
        if(bmi<=0||bmi>200)throw new CalcException("BMI is out of range");
        double r=BigDecimal.valueOf(bmi).setScale(2,RoundingMode.HALF_UP).doubleValue();
        if(r<18.5)return "Underweight";
        if(r<25)return "Normal";
        if(r<30)return "Overweight";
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
        if(a==Long.MIN_VALUE||b==Long.MIN_VALUE)
            throw new CalcException("Number too large");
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
