package com.instinct.masareef;

/** Small arithmetic evaluator for the in-app calculator: + - * / % ( ) and decimals. */
public final class Calc {

    private final String s;
    private int i;

    private Calc(String s) {
        this.s = s;
        this.i = 0;
    }

    /** Returns the value, or NaN when the expression is not valid. */
    public static double eval(String expr) {
        if (expr == null) return Double.NaN;
        String clean = Maths.normalizeDigits(expr)
                .replace('×', '*').replace('÷', '/')
                .replace('٫', '.').replace('،', ',').replace(",", "")
                .replace(" ", "");
        if (clean.length() == 0) return Double.NaN;
        try {
            Calc c = new Calc(clean);
            double v = c.expr();
            if (c.i != clean.length()) return Double.NaN;
            if (Double.isInfinite(v) || Double.isNaN(v)) return Double.NaN;
            return v;
        } catch (RuntimeException e) {
            return Double.NaN;
        }
    }

    private double expr() {
        double v = term();
        while (i < s.length()) {
            char ch = s.charAt(i);
            if (ch == '+') { i++; v += term(); }
            else if (ch == '-') { i++; v -= term(); }
            else break;
        }
        return v;
    }

    private double term() {
        double v = unary();
        while (i < s.length()) {
            char ch = s.charAt(i);
            if (ch == '*' || ch == '×') { i++; v *= unary(); }
            else if (ch == '/') { i++; v /= unary(); }
            else if (ch == '%') { i++; v %= unary(); }
            else break;
        }
        return v;
    }

    private double unary() {
        if (i < s.length() && s.charAt(i) == '-') { i++; return -unary(); }
        if (i < s.length() && s.charAt(i) == '+') { i++; return unary(); }
        return atom();
    }

    private double atom() {
        if (i < s.length() && s.charAt(i) == '(') {
            i++;
            double v = expr();
            if (i < s.length() && s.charAt(i) == ')') i++;
            return v;
        }
        int start = i;
        while (i < s.length()) {
            char ch = s.charAt(i);
            if ((ch >= '0' && ch <= '9') || ch == '.') i++;
            else break;
        }
        if (start == i) throw new IllegalArgumentException("digit expected");
        return Double.parseDouble(s.substring(start, i));
    }
}
