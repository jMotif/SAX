package net.seninp.jmotif.sax.motif;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import net.seninp.jmotif.SlowTests;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.util.StackTrace;

public class TestMotifDiscovery {

  private static final String TEST_DATA_FNAME = "src/resources/test-data/ecg0606_1.csv";

  private static final int MOTIF_SIZE = 100;

  private static final double MOTIF_RANGE = 1.5;

  private static final double ZNORM_THRESHOLD = 0.01;

  /** Prefix length keeps brute-force motif search fast in the default test suite. */
  private static final int SERIES_PREFIX = 800;

  private double[] series;

  @Before
  public void setUp() throws Exception {
    double[] full = TSProcessor.readFileColumn(TEST_DATA_FNAME, 0, 0);
    series = java.util.Arrays.copyOf(full, Math.min(SERIES_PREFIX, full.length));
  }

  @Test
  public void testEMMA() {
    MotifRecord motifsBF;
    MotifRecord motifsEMMA;
    try {
      motifsBF = BruteForceMotifImplementation.series2BruteForceMotifs(series, MOTIF_SIZE,
          MOTIF_RANGE, ZNORM_THRESHOLD);

      motifsEMMA = EMMAImplementation.series2EMMAMotifs(series, MOTIF_SIZE, MOTIF_RANGE, 6, 4,
          ZNORM_THRESHOLD);

      assertEquals("Asserting motif frequency", motifsBF.getFrequency(), motifsEMMA.getFrequency());

      for (Integer m : motifsBF.getOccurrences()) {
        assertTrue("Asserting motif locations", motifsEMMA.getOccurrences().contains(m));
      }

    }
    catch (Exception e) {
      fail("It shouldnt fail, but failed with " + StackTrace.toString(e));
    }
  }

  /**
   * EMMA sized its bucket map from pow(paa, alphabet) (the exponent swapped): PAA 8 and
   * alphabet 10 asked for a 2^30-slot table and threw OutOfMemoryError at the 1 GB test heap.
   * The map is now sized from the number of windows.
   */
  @Test
  public void testEMMALargeAlphabetAndPaa() throws Exception {
    java.util.Random r = new java.util.Random(3);
    double[] s = new double[300];
    for (int i = 0; i < s.length; i++) {
      s[i] = Math.sin(2 * Math.PI * i / 50) + 0.05 * r.nextGaussian();
    }
    MotifRecord emma = EMMAImplementation.series2EMMAMotifs(s, 50, 2.0, 8, 10, ZNORM_THRESHOLD);
    assertTrue("EMMA found no motif: " + emma, emma.getFrequency() >= 1);
  }

  /** A 400-point random walk, as in the comparison runs of ruling 27. */
  private static double[] walk(long seed) {
    java.util.Random r = new java.util.Random(seed);
    double[] s = new double[400];
    double acc = 0D;
    for (int i = 0; i < s.length; i++) {
      acc += r.nextGaussian();
      s[i] = acc;
    }
    return s;
  }

  /**
   * A tie between single matches goes to the lowest position (ruling 31). Here the windows with
   * one match each are tied, and the winner was the first one EMMA met, in the bucket map's
   * iteration order: 0 (match 43) with a capacity of 16, 66 (match 328) with 2^20, the capacity
   * master used (pow(4, 10)). Window 0 is the lowest window that has a match.
   */
  @Test
  public void testSingleMatchTieDoesNotDependOnMapCapacity() throws Exception {
    double[] s = walk(108);
    for (int capacity : new int[] { 16, 1 << 20 }) {
      MotifRecord m = EMMAImplementation.series2EMMAMotifs(s, 20, 1.0, 4, 10, ZNORM_THRESHOLD,
          capacity);
      assertEquals("capacity " + capacity, 0, m.getLocation());
      assertEquals("capacity " + capacity, java.util.Arrays.asList(43), m.getOccurrences());
    }
  }

  /**
   * The six comparison runs whose result changed when ruling 27 resized the bucket map: each
   * has motifs of one match only, and now gives the lowest window that has a match, as a brute
   * force search over all pairs does (before, the first one met in map order).
   */
  @Test
  public void testSingleMatchTiesGiveTheLowestPosition() throws Exception {
    double[] ecg = java.util.Arrays.copyOf(TSProcessor.readFileColumn(TEST_DATA_FNAME, 0, 0), 600);
    Object[][] cases = { // series, window, PAA, alphabet, range, location, its match
        { ecg, 120, 4, 20, 1.0, 11, 456 }, { walk(103), 40, 4, 10, 2.0, 253, 328 },
        { walk(108), 20, 4, 10, 1.0, 0, 43 }, { walk(120), 20, 3, 12, 1.0, 27, 165 },
        { walk(123), 20, 4, 10, 1.0, 74, 109 }, { walk(123), 20, 6, 7, 1.0, 74, 109 } };
    for (Object[] c : cases) {
      MotifRecord m = EMMAImplementation.series2EMMAMotifs((double[]) c[0], (Integer) c[1],
          (Double) c[4], (Integer) c[2], (Integer) c[3], ZNORM_THRESHOLD);
      String what = "w " + c[1] + ", PAA " + c[2] + ", alphabet " + c[3] + ", range " + c[4];
      assertEquals(what, c[5], m.getLocation());
      assertEquals(what, java.util.Arrays.asList(c[6]), m.getOccurrences());
    }
  }

  /**
   * No candidate has a non-trivial match: brute force must return an empty motif, as EMMA does,
   * not throw NullPointerException (SAX-3).
   */
  @Test
  public void testNoMatchIsEmpty() throws Exception {
    // 150 points with motif size 100: no two windows are at least 100 apart and both fit
    double[] tooShort = java.util.Arrays.copyOf(series, 150);
    MotifRecord bf = BruteForceMotifImplementation.series2BruteForceMotifs(tooShort, MOTIF_SIZE,
        MOTIF_RANGE, ZNORM_THRESHOLD);
    assertEquals(-1, bf.getLocation());
    assertEquals(0, bf.getFrequency());
    MotifRecord em = EMMAImplementation.series2EMMAMotifs(tooShort, MOTIF_SIZE, MOTIF_RANGE, 6, 4,
        ZNORM_THRESHOLD);
    assertEquals(em.getFrequency(), bf.getFrequency());
  }

  /**
   * Sweep several motif-size / range / PAA / alphabet combinations and assert
   * EMMA agrees with the brute-force oracle on every one. Excluded from default
   * {@code mvn test} ({@link SlowTests}); run with {@code mvn test -Pslow-tests}.
   */
  @Test
  @Category(SlowTests.class)
  public void testEMMAvsBruteForceSweep() {
    try {
      int[] motifSizes = { 60, 100 };
      double[] ranges = { 0.8, 1.5, 2.5, 3.5 };
      int[] paaSizes = { 4, 6 };
      int[] alphabetSizes = { 4, 5 };
      for (int ms : motifSizes) {
        for (double r : ranges) {
          for (int paa : paaSizes) {
            for (int alpha : alphabetSizes) {
              MotifRecord bf = BruteForceMotifImplementation.series2BruteForceMotifs(series, ms, r,
                  ZNORM_THRESHOLD);
              MotifRecord em = EMMAImplementation.series2EMMAMotifs(series, ms, r, paa, alpha,
                  ZNORM_THRESHOLD);
              String cfg = "ms=" + ms + " r=" + r + " paa=" + paa + " alpha=" + alpha;
              assertEquals("EMMA frequency must match brute force for " + cfg, bf.getFrequency(),
                  em.getFrequency());
              assertEquals("EMMA occurrences must match brute force for " + cfg, bf.getOccurrences(),
                  em.getOccurrences());
            }
          }
        }
      }
    }
    catch (Exception e) {
      fail("It shouldnt fail, but failed with " + StackTrace.toString(e));
    }
  }
}
