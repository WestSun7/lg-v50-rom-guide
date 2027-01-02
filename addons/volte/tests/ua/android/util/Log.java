package android.util;

/** Host double: android.jar's Log throws. -Dv=true prints what is logged. */
public class Log {
    private static int put(String m) {
        if (Boolean.getBoolean("v")) System.out.println("   | " + m);
        return 0;
    }
    public static int d(String t, String m) { return put(m); }
    public static int i(String t, String m) { return put(m); }
    public static int w(String t, String m) { return put(m); }
    public static int e(String t, String m) { return put(m); }
    public static int w(String t, String m, Throwable x) { return put(m + " " + x); }
    public static int e(String t, String m, Throwable x) { return put(m + " " + x); }
}
