package net.seninp.jmotif.sax.discord;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import java.util.Random;
import org.junit.Test;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.registry.LargeWindowAlgorithm;

/**
 * A discord count of 0 or below is rejected with one message (ruling of 2026-12-06). Before,
 * brute force returned no discords, and HOT-SAX returned none for 0 and threw "Illegal initial
 * capacity" for a negative count.
 */
public class TestDiscordCount {

  private static final int W = 10;

  private static final double THRESHOLD = 0.01;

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

  private interface Search {
    DiscordRecords run(double[] series, int count, double threshold) throws Exception;
  }

  private static final Search BRUTE_FORCE = (s, k, t) -> BruteForceDiscordImplementation
      .series2BruteForceDiscords(s, W, k, new LargeWindowAlgorithm(), t);

  private static final Search HOTSAX = (s, k, t) -> HOTSAXImplementation.series2Discords(s, k, W,
      4, 4, NumerosityReductionStrategy.NONE, t);

  private static final Search HOTSAX_RANDOM = (s, k, t) -> HOTSAXImplementation.series2Discords(s,
      k, W, 4, 4, NumerosityReductionStrategy.NONE, t, new Random(1));

  private static void assertRejected(String name, Search search, double[] series, int count,
      double threshold, String message) throws Exception {
    try {
      search.run(series, count, threshold);
      fail(name + ", count " + count + ": expected IllegalArgumentException");
    }
    catch (IllegalArgumentException e) {
      assertEquals(name + ", count " + count, message, e.getMessage());
    }
  }

  @Test
  public void testZeroOrNegativeCountIsRejected() throws Exception {
    double[] series = randomWalk(300, 7);
    String[] names = { "brute force", "HOT-SAX", "HOT-SAX with Random" };
    Search[] searches = { BRUTE_FORCE, HOTSAX, HOTSAX_RANDOM };
    for (int s = 0; s < searches.length; s++) {
      for (int count : new int[] { 0, -1, Integer.MIN_VALUE }) {
        assertRejected(names[s], searches[s], series, count, THRESHOLD,
            "number of discords must be > 0, got " + count);
      }
      assertEquals(names[s], 1, searches[s].run(series, 1, THRESHOLD).getSize());
    }
  }

  /** The threshold is checked first; the count before the series. */
  @Test
  public void testCheckOrder() throws Exception {
    double[] series = randomWalk(300, 7);
    double[] infinite = series.clone();
    infinite[5] = Double.POSITIVE_INFINITY;
    for (Search search : new Search[] { BRUTE_FORCE, HOTSAX, HOTSAX_RANDOM }) {
      assertRejected("threshold first", search, series, 0, 0D,
          "normalization threshold must be finite and > 0, got 0.0");
      assertRejected("count before the series", search, infinite, 0, THRESHOLD,
          "number of discords must be > 0, got 0");
    }
  }

}
