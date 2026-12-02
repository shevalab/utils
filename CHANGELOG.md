# Changelog

## 2.0.0

Breaking changes and intentional behavior changes for `TextNumberComparator`:

- Requires Java 21 (Maven `maven.compiler.release` is `21`).
- `null` arguments are now rejected with `NullPointerException` instead of being
  silently handled.
- Numerically equal digit runs are ordered by fewer leading zeros first
  (`"1" < "01" < "001"`); distinct strings are no longer collapsed by numeric
  value alone.
- Only ASCII digits `0`-`9` are numeric. Other characters, including signs,
  decimal points, spaces, and non-ASCII digits, are compared as text.
- The public `Token` class and the `TokenType` and `TextNumberTokenizer` classes
  were removed. They were replaced by an internal slice-based implementation;
  no compatibility shim is provided.

Downstream consumers should verify usage of the removed classes and of the
changed null, leading-zero, and digit-policy behavior before publishing or
upgrading to this release.
