package net.seninp.jmotif.sax.discord;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.registry.LargeWindowAlgorithm;

/**
 * The discord searches reject a window below 1 or longer than the series with one
 * IllegalArgumentException, before any other work but the threshold and discord-count checks
 * (ruling of 2026-12-06). In 2.0.3 brute force returned no discord for a window of 0 or of n + 1
 * and threw IndexOutOfBoundsException for -1; HOT-SAX threw SAXException for 0 and n + 1 and
 * IllegalArgumentException ("0 > -1") for -1.
 */
public class TestDiscordWindowSize {

  private static final int N = 200;

  private static final double THRESHOLD = 0.01;

  private interface Search {
    DiscordRecords run(double[] series, int window) throws Exception;
  }

  private static final String[] NAMES = { "brute force", "HOT-SAX", "HOT-SAX(Random)" };

  private static final Search[] SEARCHES = {
      (s, w) -> BruteForceDiscordImplementation.series2BruteForceDiscords(s, w, 1,
          new LargeWindowAlgorithm(), THRESHOLD),
      (s, w) -> HOTSAXImplementation.series2Discords(s, 1, w, 1, 4,
          NumerosityReductionStrategy.NONE, THRESHOLD),
      (s, w) -> HOTSAXImplementation.series2Discords(s, 1, w, 1, 4,
          NumerosityReductionStrategy.NONE, THRESHOLD, new Random(1)) };

  private static double[] randomWalk(int n, long seed) {
    Random r = new Random(seed);
    double[] s = new double[n];
    double acc = 0D;
    for (int i = 0; i < n; i++) {
      acc += r.nextGaussian();
      s[i] = acc;
    }
    return s;
  }

  private static void assertRejected(String what, Search search, double[] series, int window) {
    try {
      search.run(series, window);
      fail(what + " accepted window " + window);
    }
    catch (IllegalArgumentException e) {
      assertEquals(what + ", window " + window, "window size must be between 1 and the series"
          + " length (" + series.length + "), got " + window, e.getMessage());
    }
    catch (Exception e) { // NOPMD - any other exception is a wrong outcome
      throw new AssertionError(what + ", window " + window + " threw " + e, e);
    }
  }

  @Test
  public void testWindowOutOfRangeIsRejected() {
    double[] series = randomWalk(N, 1);
    int[] bad = { 0, -1, Integer.MIN_VALUE, N + 1, Integer.MAX_VALUE };
    for (int i = 0; i < SEARCHES.length; i++) {
      for (int w : bad) {
        assertRejected(NAMES[i], SEARCHES[i], series, w);
      }
    }
  }

  @Test
  public void testWindowIsCheckedBeforeTheSeriesIsRead() {
    // a series of NaN only is an error of its own, found while imputing; the window check comes
    // first, so a call with both errors names the window
    double[] nan = new double[N];
    Arrays.fill(nan, Double.NaN);
    for (int i = 0; i < SEARCHES.length; i++) {
      assertRejected(NAMES[i], SEARCHES[i], nan, 0);
      assertRejected(NAMES[i], SEARCHES[i], nan, N + 1);
    }
  }

  @Test
  public void testWindowsOneAndTheSeriesLengthAreAccepted() throws Exception {
    // both bounds are inclusive: a window of the series length is one window and no discord
    double[] series = randomWalk(N, 2);
    for (int i = 0; i < SEARCHES.length; i++) {
      assertEquals(NAMES[i] + ", window " + N, 0, SEARCHES[i].run(series, N).getSize());
      DiscordRecords one = SEARCHES[i].run(series, 1);
      assertTrue(NAMES[i] + ", window 1", one.getSize() <= 1);
    }
  }
}
