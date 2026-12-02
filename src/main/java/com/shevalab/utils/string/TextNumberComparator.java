package com.shevalab.utils.string;

import java.util.Comparator;
import java.util.Objects;

/**
 * Compares strings by alternating non-digit and ASCII-digit runs.
 * <p>
 * Digit runs are compared by numeric value. When numeric values are equal,
 * the run with fewer leading zeros is ordered first. Non-digit runs are
 * compared using {@link String#compareTo(String)}. When run types differ at
 * the same position, digit runs are ordered before non-digit runs.
 * When one string is exhausted and the other is not, the exhausted string sorts first.
 * <p>
 * Null inputs are not permitted.
 */
public class TextNumberComparator implements Comparator<String> {

    /**
     * Compares two non-null strings according to this comparator's run-based ordering.
     *
     * @param s1 the first string, must not be null
     * @param s2 the second string, must not be null
     * @return a negative value if {@code s1} sorts before {@code s2}, zero if
     *         they compare equal under this comparator, or a positive value if
     *         {@code s1} sorts after {@code s2}
     * @throws NullPointerException if either argument is null
     */
    @Override
    public int compare(String s1, String s2) {
        Objects.requireNonNull(s1, "s1");
        Objects.requireNonNull(s2, "s2");

        int i = 0;
        int j = 0;
        while (i < s1.length() && j < s2.length()) {
            boolean d1 = isDigit(s1.charAt(i));
            boolean d2 = isDigit(s2.charAt(j));
            int cmp;
            if (d1 && d2) {
                int iStart = i;
                int jStart = j;
                while (i < s1.length() && isDigit(s1.charAt(i))) i++;
                while (j < s2.length() && isDigit(s2.charAt(j))) j++;
                cmp = compareNumeric(s1, iStart, i, s2, jStart, j);
            } else if (!d1 && !d2) {
                int iStart = i;
                int jStart = j;
                while (i < s1.length() && !isDigit(s1.charAt(i))) i++;
                while (j < s2.length() && !isDigit(s2.charAt(j))) j++;
                cmp = compareText(s1, iStart, i, s2, jStart, j);
            } else {
                return d1 ? -1 : 1; // NUMBER < TEXT
            }
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(s1.length() - i, s2.length() - j);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static int compareText(String a, int as, int ae, String b, int bs, int be) {
        return a.substring(as, ae).compareTo(b.substring(bs, be));
    }

    private static int compareNumeric(String a, int as, int ae, String b, int bs, int be) {
        int az = skipLeadingZeros(a, as, ae);
        int bz = skipLeadingZeros(b, bs, be);
        int al = ae - az;
        int bl = be - bz;
        if (al != bl) {
            return Integer.compare(al, bl);
        }
        for (int k = 0; k < al; k++) {
            char ca = a.charAt(az + k);
            char cb = b.charAt(bz + k);
            if (ca != cb) {
                // Normalize to -1/1 to preserve the comparator's historical result values.
                return Integer.signum(Character.compare(ca, cb));
            }
        }
        // Equal numeric value: fewer leading zeros first.
        return Integer.compare(az - as, bz - bs);
    }

    private static int skipLeadingZeros(String s, int start, int end) {
        int i = start;
        while (i < end - 1 && s.charAt(i) == '0') {
            i++;
        }
        return i;
    }
}
