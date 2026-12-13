package io.newmanventures.forma.prototype;
public final class SearchTest {
    private static void test(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] ignored) {
        test(SearchOrder.normalize("  CAFE\u0301  ").equals("cafe"));
        test(SearchOrder.rank("", "calendar", "com.calendar") == 0);
        test(SearchOrder.rank("calendar", "calendar", "com.calendar") == 0);
        test(SearchOrder.rank("cal", "calendar", "com.calendar") == 1);
        test(SearchOrder.rank("lend", "calendar", "com.calendar") == 2);
        test(SearchOrder.rank("vendor", "notes", "com.vendor.notes") == 3);
        test(SearchOrder.rank("unknown", "calendar", "com.calendar") < 0);
        System.out.println("7 search assertions passed");
    }
}
