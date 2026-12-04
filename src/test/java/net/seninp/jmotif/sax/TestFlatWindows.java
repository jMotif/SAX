package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import org.junit.Test;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;

/**
 * Constant windows must z-normalize to the below-threshold result (zeros), not NaN (SAX-2). The
 * one-pass formula sqrt((n*sum(x^2) - sum(x)^2) / n^2) went negative for constants such as 7.7,
 * 3.3 and 30.4 at most lengths from 20 to 256.
 */
public class TestFlatWindows {

  private static final double THRESHOLD = 0.01;

  private final TSProcessor tsp = new TSProcessor();

  @Test
  public void testFlatStDevIsNotNaN() {
    for (double v : new double[] { 7.7, 3.3, 30.4, 10000.3 }) {
      for (int n = 20; n <= 256; n++) {
        double[] x = new double[n];
        Arrays.fill(x, v);
        double sd = tsp.stDev(x);
        assertFalse("stDev of " + n + " x " + v + " is NaN", Double.isNaN(sd));
        assertTrue("stDev of " + n + " x " + v + " is " + sd, sd >= 0D && sd < THRESHOLD);
        double[] z = tsp.znorm(x, THRESHOLD);
        for (int i = 0; i < n; i++) {
          assertEquals("znorm of " + n + " x " + v + " at " + i, 0D, z[i], 0D);
        }
      }
    }
  }

  @Test
  public void testFlatSAXWordIsMiddleLetter() throws SAXException {
    SAXProcessor sp = new SAXProcessor();
    double[] cuts = new NormalAlphabet().getCuts(4);
    for (double v : new double[] { 7.7, 3.3 }) {
      for (int n : new int[] { 20, 100, 128, 256 }) {
        double[] x = new double[n];
        Arrays.fill(x, v);
        assertEquals("SAX word of " + n + " x " + v, "cccc",
            String.valueOf(sp.ts2string(x, 4, cuts, THRESHOLD)));
      }
    }
  }

  /**
   * Constant windows of non-integer values at 1e12 and above: a plain two-pass SD equals the
   * rounding error of the mean, which reached the threshold here (words aaaa or dddd).
   */
  @Test
  public void testLargeConstantWindows() throws SAXException {
    SAXProcessor sp = new SAXProcessor();
    double[] cuts = new NormalAlphabet().getCuts(4);
    double[][] cases = { { 1e13 + 0.1, 100 }, { 1e12 + 0.3, 1000 }, { 3.3e12 + 0.7, 256 },
        { 1e14 + 0.3, 20 }, { 1e15 + 0.1, 20 } };
    for (double[] c : cases) {
      double[] x = new double[(int) c[1]];
      Arrays.fill(x, c[0]);
      double sd = tsp.stDev(x);
      assertTrue("stDev of " + x.length + " x " + c[0] + " is " + sd, sd >= 0D && sd < THRESHOLD);
      assertEquals("SAX word of " + x.length + " x " + c[0], "cccc",
          String.valueOf(sp.ts2string(x, 4, cuts, THRESHOLD)));
    }
  }

  /**
   * A non-flat series at an offset of 1e6, where the one-pass formula was off by about 2e-3
   * relative: the SD must match an exact BigDecimal reference.
   */
  @Test
  public void testNonFlatStDevExact() {
    java.util.Random r = new java.util.Random(3);
    double[] x = new double[1000];
    for (int i = 0; i < x.length; i++) {
      x[i] = 1e6 + r.nextGaussian();
    }
    java.math.MathContext mc = new java.math.MathContext(40);
    java.math.BigDecimal n = java.math.BigDecimal.valueOf(x.length);
    java.math.BigDecimal sum = java.math.BigDecimal.ZERO;
    for (double v : x) {
      sum = sum.add(new java.math.BigDecimal(v));
    }
    java.math.BigDecimal mean = sum.divide(n, mc);
    java.math.BigDecimal ss = java.math.BigDecimal.ZERO;
    for (double v : x) {
      java.math.BigDecimal d = new java.math.BigDecimal(v).subtract(mean);
      ss = ss.add(d.multiply(d));
    }
    double exact = ss.divide(n, mc).sqrt(mc).doubleValue();
    assertEquals(exact, tsp.stDev(x), exact * 1e-12);
    assertTrue(Double.isNaN(tsp.stDev(new double[0])));
  }

  /**
   * A window holding NaN or an infinite value has a NaN SD, which znorm treats as below the
   * threshold: it returns zeros, not all NaN.
   */
  @Test
  public void testNaNAndInfinityWindowsAreZeros() {
    double[][] windows = { { 1, 2, Double.NaN, 4 }, { 1, 2, Double.POSITIVE_INFINITY, 4 },
        { 1, 2, Double.NEGATIVE_INFINITY, 4 } };
    for (double[] x : windows) {
      double[] z = tsp.znorm(x, THRESHOLD);
      for (int i = 0; i < x.length; i++) {
        assertEquals("znorm of " + Arrays.toString(x) + " at " + i, 0D, z[i], 0D);
      }
    }
  }

}
