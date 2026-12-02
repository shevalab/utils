# TextNumberComparator Improvements Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make `TextNumberComparator` behavior explicit, correct for edge cases, and efficient, while preserving its natural numeric-comparison concept.

**Architecture:** Keep `TextNumberComparator` as the public `Comparator<String>` entry point, but replace token-object comparison with a deterministic slice-based scanner that compares text runs with `String` semantics and numeric runs by canonical numeric value plus a leading-zero tiebreaker. Treat `Token`, `TokenType`, and `TextNumberTokenizer` as internal implementation details unless external API compatibility requires them.

**Tech Stack:** Java 21, Maven, JUnit 4.

**Spec:** User request in session: “Check the concept of string comparison where numbers treated as numbers and compared accordingly. Tell if there is a better concept or any other improvements that can be done. All with regards the com.shevalab.utils.string package [TextNumberComparator.java]”; follow-up: “create an improvement plan with your recommendations with this concept for further implementation”, “save the plan and adjust for java 21 if needed”.

## Global Constraints

- **Java 21 baseline:** Set Maven compilation to Java 21 using `<maven.compiler.release>21</maven.compiler.release>` in `pom.xml`; do not keep Java 8 source/target.
- **Existing test framework:** Keep JUnit 4 unless a separate, explicit migration to JUnit Jupiter is planned; Java 21 compatibility is required.
- **Behavioral compatibility:** Preserve existing passing cases, including RPM-like version strings and very large numeric runs.
- **No new dependencies:** Implement numeric comparison without ICU/external natural-sort libraries.
- **Determinism:** Comparator must define a total order and be consistent with documented equals behavior.
- **API caution:** Deleting or reducing visibility of `Token`, `TokenType`, or `TextNumberTokenizer` may be source/binary breaking; verify external usage before release.

## Review Focus

- **Leading-zero-only differences** (`"01"` vs `"1"`, `"file001"` vs `"file01"`): numerically equal runs must not collapse distinct strings unless explicitly specified; pin the chosen leading-zero tiebreaker.
- **Prefix/suffix boundaries** (`"1.2"` vs `"1.2.1"`, `"a"` vs `"a1"`): exhaustion after equal tokens must sort the shorter remaining string first.
- **Long numeric runs**: very large digit sequences must compare correctly without `BigInteger` allocation or `String` concatenation on the hot path.
- **Invalid/public internal state**: current `Token` is public/mutable and `getNumber()` parses raw text; avoid exposing invalid internal state in the final design.
- **Null/non-digit edge cases**: define null policy; confirm `-`, `.`, spaces, and non-ASCII characters are handled intentionally as text/digit boundaries.

---

## Current Baseline

- `src/main/java/com/shevalab/utils/string/TextNumberComparator.java`: public comparator; tokenizes both strings and compares tokens in lockstep.
- `src/main/java/com/shevalab/utils/string/TextNumberTokenizer.java`: package-private scanner; emits mutable `Token` objects and uses `String` concatenation in token accumulation.
- `src/main/java/com/shevalab/utils/string/Token.java`: public mutable token; compares text with `String.compareTo`, numeric with `BigInteger`.
- `src/main/java/com/shevalab/utils/string/TokenType.java`: package-private enum `UNDEFINED`, `TEXT`, `NUMBER`.
- `src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java`: two RPM-like tests, including a very large integer case.
- `pom.xml`: Java 8 compiler source/target, JUnit 4.12.

## Recommended Semantic Decisions

Confirm these defaults before implementation; they are the plan’s assumed behavior:

| Decision | Recommended default | Rationale |
|---|---|---|
| Null inputs | Reject with `NullPointerException` via `Objects.requireNonNull` | Silent null coercion hides bugs. |
| Numeric equality | Primary: numeric value. Secondary: fewer leading zeros first (`"1" < "01" < "001"`). | Deterministic total order; avoids `TreeSet`/`TreeMap` collapsing distinct strings. |
| Number vs text token | Keep `NUMBER < TEXT` when token kinds differ at same position | Preserves current behavior; document it. |
| Text comparison | Case-sensitive, locale-insensitive `String` comparison by default | Preserves current behavior; locale-aware variant is YAGNI. |
| Digit definition | ASCII digits `'0'..'9'` only | Avoids surprising Unicode-digit behavior changes; document it. |
| Signs/decimals | Treat `-`, `+`, `.` as text unless product explicitly wants signed/decimal parsing | Avoids semantic change for version strings like `1.2-3`. |
| Public API | Keep `TextNumberComparator` public; internalize token classes if unused externally | Reduces fragile public mutable surface. |

## File Structure

- Modify: `pom.xml` — Java 21 compiler release.
- Modify: `src/main/java/com/shevalab/utils/string/TextNumberComparator.java` — public API, comparison contract, slice-based implementation.
- Modify/Delete/Internalize: `src/main/java/com/shevalab/utils/string/TextNumberTokenizer.java` — remove or make truly internal if no external use.
- Modify/Delete/Internalize: `src/main/java/com/shevalab/utils/string/Token.java` — remove or harden/internalize; no public mutable fragile state.
- Modify/Delete/Internalize: `src/main/java/com/shevalab/utils/string/TokenType.java` — remove or keep package-private only if needed.
- Modify: `src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java` — executable semantic contract and regressions.
- Modify: `README.md` — document actual comparator semantics.

### Task 1: Update Baseline and Lock Down Behavior with Tests

**Files:**
- Modify: `pom.xml`
- Modify: `src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java`
- Test: `src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java`

**Interfaces:**
- Consumes: existing `TextNumberComparator#compare(String, String)`.
- Produces: Java 21 build baseline and executable tests defining expected comparator semantics.

- [ ] **Step 1: Update Maven compiler baseline to Java 21**

```xml
<properties>
    <maven.compiler.release>21</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
</properties>
```

- [ ] **Step 2: Write failing/characterization tests for core natural ordering**

```java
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
```

- [ ] **Step 3: Write tests for leading zeros, nulls, and token boundaries**

```java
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
```

- [ ] **Step 4: Run tests to observe baseline/failures**

Run: `mvn -Dtest=TextNumberComparatorTest test`  
Expected: Existing RPM/BigInteger regression tests pass on Java 21; new semantic tests expose missing contract decisions (at minimum null handling and leading-zero tiebreaker, depending on chosen semantics).

- [ ] **Step 5: Commit**

```bash
git add pom.xml src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java
git commit -m "test: define TextNumberComparator semantics on Java 21"
```

### Task 2: Refactor Comparator to Slice-Based Comparison

**Files:**
- Modify: `src/main/java/com/shevalab/utils/string/TextNumberComparator.java`
- Modify/Delete: `src/main/java/com/shevalab/utils/string/TextNumberTokenizer.java`
- Modify/Delete: `src/main/java/com/shevalab/utils/string/Token.java`
- Modify/Delete: `src/main/java/com/shevalab/utils/string/TokenType.java`
- Test: `src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java`

**Interfaces:**
- Consumes: two non-null `String` inputs.
- Produces: deterministic `int` comparison result; no `BigInteger` on the comparison path; no per-char `String` concatenation.

- [ ] **Step 1: Implement explicit null checks and slice scanning in `TextNumberComparator`**

```java
package com.shevalab.utils.string;

import java.util.Comparator;
import java.util.Objects;

public class TextNumberComparator implements Comparator<String> {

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
}
```

- [ ] **Step 2: Implement numeric comparison without `BigInteger`**

```java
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
            return Character.compare(ca, cb);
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
```

- [ ] **Step 3: Remove or internalize obsolete token classes**

```java
// Preferred if no external usage:
// delete Token.java, TokenType.java, TextNumberTokenizer.java

// If compatibility is required, reduce surface area:
// - make Token package-private or remove public setters
// - make TokenType package-private (already)
// - make TextNumberTokenizer package-private (already)
// - document as internal/non-API
```

- [ ] **Step 4: Run targeted tests**

Run: `mvn -Dtest=TextNumberComparatorTest test`  
Expected: PASS, including existing RPM and large-number regressions and new semantic tests.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/shevalab/utils/string/TextNumberComparator.java src/main/java/com/shevalab/utils/string/TextNumberTokenizer.java src/main/java/com/shevalab/utils/string/Token.java src/main/java/com/shevalab/utils/string/TokenType.java src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java
git commit -m "refactor: implement deterministic slice-based TextNumberComparator"
```

### Task 3: Harden API and Document Semantics

**Files:**
- Modify: `src/main/java/com/shevalab/utils/string/TextNumberComparator.java`
- Modify: `README.md`
- Modify: `src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java`

**Interfaces:**
- Consumes: Task 2 comparator behavior.
- Produces: documented public contract, examples matching behavior, and consistency tests.

- [ ] **Step 1: Add Javadoc contract to `TextNumberComparator`**

```java
/**
 * Compares strings by alternating non-digit and ASCII-digit runs.
 * <p>
 * Digit runs are compared by numeric value. When numeric values are equal,
 * the run with fewer leading zeros is ordered first. Non-digit runs are
 * compared using {@link String#compareTo(String)}. When run types differ at
 * the same position, digit runs are ordered before non-digit runs.
 * <p>
 * Null inputs are not permitted.
 */
public class TextNumberComparator implements Comparator<String> {
```

- [ ] **Step 2: Update README examples to match actual semantics**

```md
`TextNumberComparator` implements `java.util.Comparator<String>` and compares
numeric parts by value instead of character-by-character.

Examples:
- `"file2.txt" < "file10.txt"`
- `"v1.2.10" > "v1.2.2"`
- `"010abc" > "2abc"` because `10 > 2`

When numeric values are equal, fewer leading zeros sort first:
- `"1" < "01" < "001"`

Null inputs are rejected.
```

- [ ] **Step 3: Add antisymmetry/transitivity smoke coverage**

```java
@Test
public void comparatorIsAntisymmetricAndTransitiveForRepresentativeValues() {
    TextNumberComparator cmp = new TextNumberComparator();
    String[] values = {"", "1", "01", "001", "2", "10", "1a", "01a", "a1", "a01", "a2"};
    for (String x : values) {
        for (String y : values) {
            int xy = Integer.signum(cmp.compare(x, y));
            int yx = Integer.signum(cmp.compare(y, x));
            assertEquals("antisymmetry failed for " + x + ", " + y, -xy, yx);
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
```

- [ ] **Step 4: Run full test suite**

Run: `mvn test`  
Expected: PASS for all module tests on Java 21.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/shevalab/utils/string/TextNumberComparator.java README.md src/test/java/com/shevalab/utils/string/TextNumberComparatorTest.java
git commit -m "docs: document TextNumberComparator contract"
```

## Risks / Follow-ups

- **Breaking behavior change:** null rejection and leading-zero tiebreaker change semantics; document in README/changelog and consider version bump appropriate for consumers.
- **API cleanup risk:** removing or restricting `Token`/`Tokenizer`/`TokenType` is source/binary breaking if used outside this module. Check downstream usage before deleting.
- **Locale-aware natural sort:** not included. If needed, add a separate API that accepts a `Collator` or locale-aware text comparator; do not silently change default behavior.
- **Non-ASCII digits:** plan assumes ASCII `'0'..'9'`. If Unicode digits are required, make that an explicit semantic change with tests.
- **Test framework modernization:** JUnit 4 is kept for scope control. Migrating to JUnit Jupiter can be a separate follow-up once Java 21 baseline is in place.

## Verification

After implementation, verify with:

```bash
mvn test
```

If releasing, also confirm version/changelog/README reflect intentional semantic changes and Java 21 baseline.
