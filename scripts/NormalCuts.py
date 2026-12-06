"""Prints the SAX breakpoints of NormalAlphabet.java as Java source.

The breakpoints for alphabet size a are the normal quantiles norm.ppf(k / a) for k = 1 .. a - 1,
the doubles that saxpy's cuts_for_asize returns, written with 17 significant digits so that Java
parses back to the same bits. Run with scipy installed:

    python3 -I scripts/NormalCuts.py > cuts.txt

and paste the lines over the caseN arrays in NormalAlphabet.java. With --bits it prints the IEEE
754 bit patterns instead, as Java long literals, for the table in TestNormalAlphabetCuts.
Generated with scipy 1.18.0 and numpy 2.5.0.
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


for a in range(2, 21):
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
