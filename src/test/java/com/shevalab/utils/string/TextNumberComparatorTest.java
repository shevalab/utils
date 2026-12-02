package com.shevalab.utils.string;

import org.junit.Test;

import static org.junit.Assert.*;

public class TextNumberComparatorTest {

    @Test
    public void textNumberComparatorTest() {
        String version1 = "0:20140213-0.3.git4164c23.el7";
        String version2 = "0:20140804-0.1.git6bce2b0.el7_0";
        int compResult = new TextNumberComparator().compare(version1, version2);
        assertEquals(-1, compResult);
    }
    @Test
    public void textNumberComparatorTestBigInteger() {
        String version1 = "0:2019070529012939802938128430983459082345809823458029.git4164c23.el7";
        String version2 = "0:2019050529012939802938128430983459082345809823458029-0.1.git6bce2b0.el7_0";
        int compResult = new TextNumberComparator().compare(version1, version2);
        assertEquals(1, compResult);
    }

    @Test
    public void comparesPlainNumbersNumerically() {
        TextNumberComparator cmp = new TextNumberComparator();
        assertTrue(cmp.compare("2", "10") < 0);
        assertTrue(cmp.compare("10", "2") > 0);
        assertEquals(0, cmp.compare("42", "42"));
    }

    @Test
    public void comparesEmbeddedNumbersNaturally() {
        TextNumberComparator cmp = new TextNumberComparator();
        assertTrue(cmp.compare("file2.txt", "file10.txt") < 0);
        assertTrue(cmp.compare("v1.2.10", "v1.2.2") > 0);
    }

    @Test
    public void shorterPrefixSortsBeforeLongerWhenEqualSoFar() {
        TextNumberComparator cmp = new TextNumberComparator();
        assertTrue(cmp.compare("1.2", "1.2.1") < 0);
        assertTrue(cmp.compare("a", "a1") < 0);
    }

    @Test
    public void numericEqualityUsesLeadingZeroTiebreaker() {
        TextNumberComparator cmp = new TextNumberComparator();
        assertTrue(cmp.compare("1", "01") < 0);
        assertTrue(cmp.compare("01", "001") < 0);
        assertEquals(0, cmp.compare("01", "01"));
    }

    @Test(expected = NullPointerException.class)
    public void nullLeftIsRejected() {
        new TextNumberComparator().compare(null, "a");
    }

    @Test(expected = NullPointerException.class)
    public void nullRightIsRejected() {
        new TextNumberComparator().compare("a", null);
    }

    @Test
    public void numberVsTextBoundaryIsDefined() {
        TextNumberComparator cmp = new TextNumberComparator();
        assertTrue(cmp.compare("1", "a") < 0);
        assertTrue(cmp.compare("", "a") < 0);
    }

    @Test
    public void nonAsciiDigitsSignsAndSpacesAreComparedAsText() {
        TextNumberComparator cmp = new TextNumberComparator();
        // Non-ASCII digit (Arabic-Indic three, U+0663) is text, not a numeric run.
        assertTrue("ASCII digit run sorts before text", cmp.compare("1", "٣") < 0);
        assertTrue("non-ASCII digit follows String.compareTo as text", cmp.compare("٣", "a") > 0);
        // Signs and spaces are text boundaries, not numeric syntax.
        assertTrue("space splits numeric runs as text", cmp.compare("1 2", "1 10") < 0);
        assertTrue("plus is text, not a sign", cmp.compare("1+2", "1+10") < 0);
        assertTrue("minus remains text boundary", cmp.compare("1-2", "1-10") < 0);
        assertTrue("dot remains text boundary", cmp.compare("1.2", "1.10") < 0);
    }

    @Test
    public void comparatorIsAntisymmetricAndTransitiveForRepresentativeValues() {
        TextNumberComparator cmp = new TextNumberComparator();
        String[] values = {"", "1", "01", "001", "2", "10", "1a", "01a", "a1", "a01", "a2"};
        for (String x : values) {
            for (String y : values) {
                int xy = Integer.signum(cmp.compare(x, y));
                int yx = Integer.signum(cmp.compare(y, x));
                assertEquals("antisymmetry failed for " + x + ", " + y, -xy, yx);
                assertEquals("equals consistency failed for " + x + ", " + y,
                        x.equals(y), cmp.compare(x, y) == 0);
                for (String z : values) {
                    int yz = Integer.signum(cmp.compare(y, z));
                    int xz = Integer.signum(cmp.compare(x, z));
                    if (xy <= 0 && yz <= 0) {
                        assertTrue("transitivity failed for " + x + ", " + y + ", " + z, xz <= 0);
                    }
                }
            }
        }
    }
}
