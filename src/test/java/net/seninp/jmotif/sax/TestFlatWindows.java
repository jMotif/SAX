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

  @Test
  public void testNonFlatStDevUnchanged() {
    // population SD of {2, 4, 4, 4, 5, 5, 7, 9} is exactly 2
    assertEquals(2D, tsp.stDev(new double[] { 2, 4, 4, 4, 5, 5, 7, 9 }), 0D);
    assertTrue(Double.isNaN(tsp.stDev(new double[0])));
  }

}
