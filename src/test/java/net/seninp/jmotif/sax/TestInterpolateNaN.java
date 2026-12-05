package net.seninp.jmotif.sax;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.fail;
import org.junit.Test;

/**
 * TSProcessor.interpolateNaN, the NaN imputation of the maintainer's ruling of 2026-12-05: a NaN
 * run gets a straight line between its neighbours, leading and trailing NaN take the nearest
 * value, and a series of NaN only is an error. jmotif-R and saxpy must give the same bits.
 */
public class TestInterpolateNaN {

  private static final double NAN = Double.NaN;

  private static void assertBits(String what, double[] expected, double[] actual) {
    assertEquals(what + ": length", expected.length, actual.length);
    for (int i = 0; i < expected.length; i++) {
      assertEquals(what + " at " + i, Double.doubleToRawLongBits(expected[i]),
          Double.doubleToRawLongBits(actual[i]));
    }
  }

  @Test
  public void testInteriorRun() {
    assertBits("1 NaN NaN 4", new double[] { 1, 2, 3, 4 },
        TSProcessor.interpolateNaN(new double[] { 1, NAN, NAN, 4 }));
    assertBits("two runs", new double[] { 0, 0.5, 1, 3, 5, 7, 2 },
        TSProcessor.interpolateNaN(new double[] { 0, NAN, 1, NAN, NAN, 7, 2 }));
  }

  /**
   * The values are those of x0 + (x1 - x0) * (k - i0) / (i1 - i0), evaluated in that order. The
   * literals are the same expression evaluated in Python (IEEE double, no contraction).
   */
  @Test
  public void testInteriorRunBits() {
    double[] r = TSProcessor.interpolateNaN(new double[] { 1.36, NAN, NAN, NAN, NAN, -3.7 });
    // (x1 - x0) * (k - i0) first, then / (i1 - i0); (x1 - x0) * ((k - i0) / (i1 - i0)) gives
    // 0.34799999999999986, -0.6640000000000004, -1.676 and -2.6880000000000006 here
    double[] expected = { 1.36, 0.3480000000000001, -0.6639999999999999, -1.6760000000000004,
        -2.6879999999999997, -3.7 };
    assertBits("1.36 .. -3.7", expected, r);
    double[] t = TSProcessor.interpolateNaN(new double[] { 16.64, NAN, NAN, -1.04 });
    assertBits("16.64 .. -1.04", new double[] { 16.64, 10.746666666666666, 4.8533333333333335,
        -1.04 }, t);
  }

  @Test
  public void testLeadingAndTrailing() {
    assertBits("leading", new double[] { 2.5, 2.5, 2.5, 4 },
        TSProcessor.interpolateNaN(new double[] { NAN, NAN, 2.5, 4 }));
    assertBits("trailing", new double[] { 1, -2.5, -2.5, -2.5 },
        TSProcessor.interpolateNaN(new double[] { 1, -2.5, NAN, NAN }));
    assertBits("both and interior", new double[] { 1, 1, 2, 3, 3 },
        TSProcessor.interpolateNaN(new double[] { NAN, 1, NAN, 3, NAN }));
  }

  @Test
  public void testSingleValidValue() {
    assertBits("one valid value", new double[] { 7, 7, 7, 7 },
        TSProcessor.interpolateNaN(new double[] { NAN, NAN, 7, NAN }));
    assertBits("one point", new double[] { 7 }, TSProcessor.interpolateNaN(new double[] { 7 }));
  }

  @Test
  public void testAllNaNIsAnError() {
    for (double[] s : new double[][] { { NAN }, { NAN, NAN, NAN } }) {
      try {
        TSProcessor.interpolateNaN(s);
        fail("accepted " + s.length + " NaN");
      }
      catch (IllegalArgumentException e) {
        assertEquals("unable to impute NaN: all " + s.length + " values of the series are NaN",
            e.getMessage());
      }
    }
  }

  @Test
  public void testEmptyAndNoNaN() {
    assertEquals(0, TSProcessor.interpolateNaN(new double[0]).length);
    double[] s = { 3, -1, 0.25 };
    double[] r = TSProcessor.interpolateNaN(s);
    assertNotSame("returns a copy", s, r);
    assertBits("no NaN", s, r);
  }

  @Test
  public void testInputIsNotModified() {
    double[] s = { NAN, 1, NAN, 3, NAN };
    double[] copy = s.clone();
    TSProcessor.interpolateNaN(s);
    assertBits("input", copy, s);
  }

  /** Infinite values are not NaN: they stay, and serve as neighbours. */
  @Test
  public void testInfinityIsKept() {
    double inf = Double.POSITIVE_INFINITY;
    double[] r = TSProcessor.interpolateNaN(new double[] { 1, inf, NAN, 3, -inf });
    assertArrayEquals(new double[] { 1, inf, NAN, 3, -inf }, r, 0D);
    // the NaN between +Infinity and 3 is inf + (3 - inf) * 1 / 2 = inf + -inf = NaN, by the
    // expression; leading NaN next to -Infinity take it
    assertBits("leading -Infinity", new double[] { -inf, -inf, 0 },
        TSProcessor.interpolateNaN(new double[] { NAN, -inf, 0 }));
  }
}
