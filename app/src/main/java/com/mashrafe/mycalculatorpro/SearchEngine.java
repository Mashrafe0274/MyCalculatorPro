package com.mashrafe.mycalculatorpro;
import java.util.Locale;
/** Fuzzy, synonym-friendly search scoring. Pure Java, unit-tested. */
public final class SearchEngine {
    private SearchEngine(){}
    public static String norm(String s){
        if(s==null) return "";
        s=CalcEngine.normalizeDigits(s).toLowerCase(Locale.US);
        return s.replaceAll("[^\\p{L}\\p{N} ]"," ").replaceAll("\\s+"," ").trim();
    }
    static int lev(String a,String b){
        int n=a.length(),m=b.length(); if(Math.abs(n-m)>2) return 99;
        int[] prev=new int[m+1],cur=new int[m+1];
        for(int j=0;j<=m;j++)prev[j]=j;
        for(int i=1;i<=n;i++){cur[0]=i;
            for(int j=1;j<=m;j++)cur[j]=Math.min(Math.min(prev[j]+1,cur[j-1]+1),
                prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));
            int[] t=prev;prev=cur;cur=t;}
        return prev[m];
    }
    static boolean subseq(String q,String w){
        int i=0; for(int j=0;j<w.length()&&i<q.length();j++) if(q.charAt(i)==w.charAt(j))i++;
        return i==q.length();
    }
    /** 0 = no match. Higher = better. Multi-word: every token must match. */
    public static int score(String query,String haystack){
        String q=norm(query),h=norm(haystack);
        if(q.isEmpty()) return 1;
        String[] words=h.split(" ");
        int total=0;
        for(String tok:q.split(" ")){
            int best=0;
            if(h.contains(tok)) best=100;
            for(String w:words){
                if(w.equals(tok)) best=Math.max(best,120);
                else if(w.startsWith(tok)) best=Math.max(best,90);
                else if(tok.length()>=4 && lev(tok,w)<= (tok.length()>6?2:1)) best=Math.max(best,70);
                else if(tok.length()>=3 && subseq(tok,w)) best=Math.max(best,40);
            }
            if(best==0) return 0;
            total+=best;
        }
        if(h.startsWith(q)) total+=50;
        return total;
    }
    public static boolean matches(String q,String hay){return score(q,hay)>0;}
}
