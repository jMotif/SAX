package net.seninp.jmotif.sax;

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

  /**
   * Infinite values are rejected before imputing (ruling 24), with the 0-based index of the first
   * one. Before, they stayed and served as neighbours: {Inf, NaN, 3} gave {Inf, NaN, 3}.
   */
  @Test
  public void testInfinityIsRejected() {
    double inf = Double.POSITIVE_INFINITY;
    assertRejected("series must be finite, got Inf at index 0", new double[] { inf, NAN, 3 });
    assertRejected("series must be finite, got -Inf at index 3",
        new double[] { 1, NAN, 2, -inf, inf });
    assertRejected("series must be finite, got Inf at index 1", new double[] { NAN, inf, 0 });
    assertRejected("series must be finite, got -Inf at index 0", new double[] { -inf });
    // the check comes before the all-NaN check, and NaN alone passes it
    assertRejected("series must be finite, got Inf at index 2", new double[] { NAN, NAN, inf });
    double[] max = TSProcessor.interpolateNaN(new double[] { Double.MAX_VALUE, 1, NAN, 3 });
    assertEquals(2D, max[2], 0D);
    TSProcessor.interpolateNaN(new double[] { 1, NAN, Double.MAX_VALUE, -Double.MAX_VALUE });
  }

  /**
   * A filled value that overflows to an infinity is rejected with the same message, at the filled
   * position (ruling of 2026-12-06). Before, {MAX, NaN, -MAX} gave {MAX, -Infinity, -MAX}.
   */
  @Test
  public void testOverflowingFillIsRejected() throws Exception {
    double max = Double.MAX_VALUE;
    assertRejected("series must be finite, got -Inf at index 1", new double[] { max, NAN, -max });
    assertRejected("series must be finite, got Inf at index 2",
        new double[] { 7, -max, NAN, max });
    // x1 - x0 is finite, but multiplied by k - i0 = 2 it overflows before the division
    assertRejected("series must be finite, got Inf at index 2",
        new double[] { 0, NAN, NAN, NAN, 1.5e308 });
    // and so does every entry point that imputes
    double[] series = new double[40];
    for (int i = 0; i < series.length; i++) {
      series[i] = Math.sin(i);
    }
    series[20] = max;
    series[21] = NAN;
    series[22] = -max;
    try {
      new SAXProcessor().ts2saxViaWindow(series, 10, 4, new double[] { -0.67, 0, 0.67 },
          NumerosityReductionStrategy.NONE, 0.01);
      fail("accepted an overflowing fill");
    }
    catch (IllegalArgumentException e) {
      assertEquals("series must be finite, got -Inf at index 21", e.getMessage());
    }
  }

  private static void assertRejected(String message, double[] series) {
    try {
      TSProcessor.interpolateNaN(series);
      fail("accepted " + java.util.Arrays.toString(series));
    }
    catch (IllegalArgumentException e) {
      assertEquals(message, e.getMessage());
    }
  }
}
