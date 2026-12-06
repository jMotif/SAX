package net.seninp.jmotif.sax.discord;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXException;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.registry.LargeWindowAlgorithm;

/**
 * Brute-force discord search on short series (SAX-1) and on series with flat stretches (SAX-2),
 * checked against HOT-SAX with no numerosity reduction.
 */
public class TestDiscordEdgeCases {

  private static final int W = 100;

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

  private static DiscordRecords bruteForce(double[] s, int k) throws Exception {
    return BruteForceDiscordImplementation.series2BruteForceDiscords(s, W, k,
        new LargeWindowAlgorithm(), THRESHOLD);
  }

  private static DiscordRecords hotSax(double[] s, int k) throws Exception {
    return HOTSAXImplementation.series2Discords(s, k, W, 4, 4, NumerosityReductionStrategy.NONE,
        THRESHOLD, new Random(1));
  }

  private static void assertSameDiscords(String context, DiscordRecords expected,
      DiscordRecords actual) {
    assertEquals(context + ": discord count", expected.getSize(), actual.getSize());
    for (int i = 0; i < expected.getSize(); i++) {
      assertEquals(context + ": position #" + i, expected.get(i).getPosition(),
          actual.get(i).getPosition());
      assertEquals(context + ": distance #" + i, expected.get(i).getNNDistance(),
          actual.get(i).getNNDistance(), 0D);
    }
  }

  /**
   * For w &lt;= n &lt;= 3w-2 some windows have no non-overlapping neighbour. Brute force used to
   * report one of them as a discord at distance Double.MAX_VALUE.
   */
  @Test
  public void testShortSeriesHasNoMaxValueDiscord() throws Exception {
    for (int n : new int[] { 100, 150, 250, 298, 299, 300 }) {
      double[] s = randomWalk(n, 7);
      DiscordRecords bf = bruteForce(s, 1);
      for (DiscordRecord d : bf) {
        assertTrue("n=" + n + ": brute force reported " + d.getNNDistance() + " at "
            + d.getPosition(), d.getNNDistance() < Double.MAX_VALUE);
      }
      assertSameDiscords("n=" + n, hotSax(s, 1), bf);
    }
    assertEquals("n=w has no discord", 0, bruteForce(randomWalk(W, 7), 1).getSize());
  }

  /** A series shorter than the window is an error, for brute force as for HOT-SAX. */
  @Test
  public void testSeriesShorterThanWindow() throws Exception {
    for (int n : new int[] { 50, 98, 99 }) {
      double[] s = randomWalk(n, 7);
      try {
        bruteForce(s, 1);
        fail("n=" + n + " < w: brute force should throw SAXException");
      }
      catch (SAXException e) {
        assert true;
      }
      try {
        hotSax(s, 1);
        fail("n=" + n + " < w: HOT-SAX should throw SAXException");
      }
      catch (SAXException e) {
        assert true;
      }
    }
  }

  /**
   * A random walk with a flat stretch of 7.7: the flat windows used to get a NaN SD, and brute
   * force reported one of them as the top discord at distance Double.MAX_VALUE.
   */
  @Test
  public void testFlatStretchIsNotADiscord() throws Exception {
    double[] s = randomWalk(1000, 42);
    Arrays.fill(s, 400, 550, 7.7);
    DiscordRecords bf = bruteForce(s, 3);
    assertEquals(3, bf.getSize());
    for (DiscordRecord d : bf) {
      assertTrue("brute force reported " + d.getNNDistance() + " at " + d.getPosition(),
          d.getNNDistance() < Double.MAX_VALUE);
      boolean flat = d.getPosition() >= 400 && d.getPosition() + W <= 550;
      assertTrue("brute force reported the flat window at " + d.getPosition(), !flat);
    }
    // flat windows z-normalize to zeros and are valid nearest neighbours, at distance
    // sqrt(W) = 10 from any z-normalized window; excluding them gave 801 at 11.104 here
    assertEquals(797, bf.get(1).getPosition());
    assertEquals(10D, bf.get(1).getNNDistance(), 1e-9);
    assertSameDiscords("flat 7.7 stretch", hotSax(s, 3), bf);
  }

  /**
   * A NaN in the series. It is replaced by linear interpolation before the search
   * (TSProcessor.interpolateNaN). Both searches must agree with no Double.MAX_VALUE distance.
   * A +Infinity is rejected (ruling 24); before it was kept and its windows z-normalized to
   * zeros.
   */
  @Test
  public void testNaNInSeriesAndInfinityRejected() throws Exception {
    int w = 50;
    double[] s = randomWalk(300, 5);
    double[] inf = s.clone();
    inf[200] = Double.POSITIVE_INFINITY;
    try {
      BruteForceDiscordImplementation.series2BruteForceDiscords(inf, w, 3,
          new LargeWindowAlgorithm(), THRESHOLD);
      fail("brute force accepted +Infinity");
    }
    catch (IllegalArgumentException e) {
      assertEquals("series must be finite, got Inf at index 200", e.getMessage());
    }
    try {
      HOTSAXImplementation.series2Discords(inf, 3, w, 4, 4, NumerosityReductionStrategy.NONE,
          THRESHOLD, new Random(1));
      fail("HOT-SAX accepted +Infinity");
    }
    catch (IllegalArgumentException e) {
      assertEquals("series must be finite, got Inf at index 200", e.getMessage());
    }
    s[100] = Double.NaN;
    DiscordRecords bf = BruteForceDiscordImplementation.series2BruteForceDiscords(s, w, 3,
        new LargeWindowAlgorithm(), THRESHOLD);
    DiscordRecords hs = HOTSAXImplementation.series2Discords(s, 3, w, 4, 4,
        NumerosityReductionStrategy.NONE, THRESHOLD, new Random(1));
    assertEquals(3, bf.getSize());
    for (DiscordRecord d : bf) {
      assertTrue("brute force reported " + d.getNNDistance() + " at " + d.getPosition(),
          d.getNNDistance() < Double.MAX_VALUE);
    }
    assertSameDiscords("NaN at 100", hs, bf);
  }

  /**
   * Asking HOT-SAX for every discord (SAXA2-2): the visit registry's capacity hint,
   * windowSize * k, overflowed int and threw "Illegal initial capacity". Brute force returns its
   * discords for the same k, and both agree.
   */
  @Test
  public void testAllDiscordsRequested() throws Exception {
    double[] s = randomWalk(300, 5);
    DiscordRecords bf = BruteForceDiscordImplementation.series2BruteForceDiscords(s, 10,
        Integer.MAX_VALUE, new LargeWindowAlgorithm(), THRESHOLD);
    DiscordRecords hs = HOTSAXImplementation.series2Discords(s, Integer.MAX_VALUE, 10, 4, 4,
        NumerosityReductionStrategy.NONE, THRESHOLD, new Random(1));
    assertTrue(hs.getSize() > 0);
    assertSameDiscords("k = Integer.MAX_VALUE", hs, bf);
  }

  /**
   * Finite values whose window sums overflow: with a stretch of 1e306 in a 600-point walk, 98
   * windows of 50 have a NaN standard deviation. HOT-SAX's own distance must treat them as flat,
   * as TSProcessor.znorm does, so that it agrees with brute force (SAXD2-3; with the test
   * {@code sd < threshold} instead, HOT-SAX gave 46, 301 and 504).
   */
  @Test
  public void testNaNStandardDeviationOnFiniteInput() throws Exception {
    double[] s = randomWalk(600, 7);
    Arrays.fill(s, 300, 400, 1e306);
    DiscordRecords bf = BruteForceDiscordImplementation.series2BruteForceDiscords(s, 50, 3,
        new LargeWindowAlgorithm(), THRESHOLD);
    DiscordRecords hs = HOTSAXImplementation.series2Discords(s, 3, 50, 4, 4,
        NumerosityReductionStrategy.NONE, THRESHOLD, new Random(1));
    assertEquals(3, bf.getSize());
    assertSameDiscords("1e306 stretch", bf, hs);
  }

  /** HOT-SAX's precomputed window statistics must equal TSProcessor's, bit for bit. */
  @Test
  public void testWindowStatsMatchTSProcessor() {
    TSProcessor tsp = new TSProcessor();
    double[] s = randomWalk(1000, 42);
    Arrays.fill(s, 400, 550, 7.7);
    HOTSAXImplementation.WindowStats stats = new HOTSAXImplementation.WindowStats(s, W);
    for (int i = 0; i + W <= s.length; i++) {
      double[] win = Arrays.copyOfRange(s, i, i + W);
      assertEquals("mean at " + i, tsp.mean(win), stats.mean[i], 0D);
      assertEquals("sd at " + i, tsp.stDev(win), stats.sd[i], 0D);
    }
  }

}
