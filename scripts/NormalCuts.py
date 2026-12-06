"""Prints the SAX breakpoints of NormalAlphabet.java as Java source.

The breakpoints for alphabet size a are the normal quantiles norm.ppf(k / a) for k = 1 .. a - 1,
the doubles that saxpy's cuts_for_asize returns, written with 17 significant digits so that Java
parses back to the same bits. Run with scipy installed:

    python3 -I scripts/NormalCuts.py > cuts.txt

and paste the lines over the caseN arrays in NormalAlphabet.java. With --bits it prints the IEEE
754 bit patterns instead, as Java long literals, for the table in TestNormalAlphabetCuts.
Generated with scipy 1.18.0 and numpy 2.5.0.

With --distances it prints the MINDIST tables that NormalAlphabet computes from these cuts, one
entry per line as "a i j value" (letters i and j counted from 0): 0 for equal or adjacent letters,
otherwise cuts[max(i, j) - 1] - cuts[min(i, j)]. TestNormalAlphabetDistances pins some of them,
and the output compares directly with other libraries' tables.
"""
import struct
import sys
import textwrap

import numpy as np
from scipy.stats import norm


def cuts(a_size):
    return norm.ppf(np.arange(1, a_size) / a_size)


def literal(x):
    return "0" if x == 0 else "%.17g" % x


def bits(x):
    return "0x%016xL" % struct.unpack(">Q", struct.pack(">d", x))[0]


def distance(c, i, j):
    lo, hi = min(i, j), max(i, j)
    return 0.0 if hi - lo <= 1 else float(c[hi - 1] - c[lo])


for a in range(2, 21):
    if "--distances" in sys.argv:
        c = cuts(a)
        for i in range(a):
            for j in range(a):
                print("%d %d %d %s" % (a, i, j, literal(distance(c, i, j))))
        continue
    if "--bits" in sys.argv:
        body = ", ".join(bits(float(x)) for x in cuts(a))
        head = "      /* %d */ { " % a
        print("\n".join(textwrap.wrap(body + " },", width=100, initial_indent=head,
                                       subsequent_indent="          ")))
        continue
    body = ", ".join(literal(float(x)) for x in cuts(a))
    head = "  private static final double[] case%d = { " % a
    lines = textwrap.wrap(body + " };", width=100, initial_indent=head,
                          subsequent_indent="      ", break_long_words=False)
    print("\n".join(lines))
