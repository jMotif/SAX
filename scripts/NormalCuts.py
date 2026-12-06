"""Prints the SAX breakpoints of NormalAlphabet.java as Java source.

The breakpoints for alphabet size a are the normal quantiles Phi^-1(k / a) for k = 1 .. a - 1,
each rounded correctly to the nearest double: mpmath computes them with 60 significant digits as
sqrt(2) * erfinv(2k / a - 1), and float() rounds that to the nearest double. They are written with
17 significant digits so that Java parses back to the same bits. The master branches of jmotif-R
and saxpy as of 2026-12-06 (jmotif-R 7550601, saxpy 5e78de4; not yet released) hard-code the same
doubles. Run with mpmath installed:

    python3 scripts/NormalCuts.py > cuts.txt

and paste the lines over the caseN arrays in NormalAlphabet.java. With --bits it prints the IEEE
754 bit patterns instead, as Java long literals, for the table in TestNormalAlphabetCuts.
Generated with mpmath 1.4.1.

With --centers it prints the central lines instead (the center_caseN arrays; --centers --bits
for their bits, for TestNormalAlphabetCentralCuts): for letter k = 1 .. a the quantile
Phi^-1((2k - 1) / (2a)), the median of the letter's interval, again correctly rounded. For odd a
the middle line is exactly 0.

With --distances it prints the MINDIST tables that NormalAlphabet computes from these cuts, one
entry per line as "a i j value" (letters i and j counted from 0): 0 for equal or adjacent letters,
otherwise cuts[max(i, j) - 1] - cuts[min(i, j)]. TestNormalAlphabetDistances pins some of them,
and the output compares directly with other libraries' tables.
"""
import struct
import sys
import textwrap

import mpmath

mpmath.mp.dps = 60


def cuts(a_size):
    return [float(mpmath.sqrt(2) * mpmath.erfinv(2 * mpmath.mpf(k) / a_size - 1))
            for k in range(1, a_size)]


def centers(a_size):
    # (2k - 1) / (2a) as 2q - 1 = (2k - 1 - a) / a, so the middle of an odd alphabet is erfinv(0)
    return [float(mpmath.sqrt(2) * mpmath.erfinv(mpmath.mpf(2 * k - 1 - a_size) / a_size))
            for k in range(1, a_size + 1)]


def literal(x):
    return "0" if x == 0 else "%.17g" % x


def bits(x):
    return "0x%016xL" % struct.unpack(">Q", struct.pack(">d", x))[0]


def distance(c, i, j):
    lo, hi = min(i, j), max(i, j)
    return 0.0 if hi - lo <= 1 else c[hi - 1] - c[lo]


for a in range(2, 21):
    if "--distances" in sys.argv:
        c = cuts(a)
        for i in range(a):
            for j in range(a):
                print("%d %d %d %s" % (a, i, j, literal(distance(c, i, j))))
        continue
    values = centers(a) if "--centers" in sys.argv else cuts(a)
    if "--bits" in sys.argv:
        body = ", ".join(bits(x) for x in values)
        head = "      /* %d */ { " % a
        print("\n".join(textwrap.wrap(body + " },", width=100, initial_indent=head,
                                       subsequent_indent="          ")))
        continue
    body = ", ".join(literal(x) for x in values)
    head = "  private static final double[] %s%d = { " % (
        "center_case" if "--centers" in sys.argv else "case", a)
    lines = textwrap.wrap(body + " };", width=100, initial_indent=head,
                          subsequent_indent="      ", break_long_words=False)
    print("\n".join(lines))
