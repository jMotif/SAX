package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import org.junit.Before;
import org.junit.Test;

public class TestApproxDistance {

  private static final double[] series = { 1., 2., 3., 4., 5., 6., 7., 8., 9., 10., 11., 12., 13.,
      14., 15. };
  private static final double[] series2 = { 1., 2., 3., 4., 5., 6., 7., 8., 9., 10., 11., 12., 13.,
      14., 15., 16. };

  private SAXProcessor sp;
  private TSProcessor tsp;

  @Before
  public void setUp() throws Exception {
    sp = new SAXProcessor();
    tsp = new TSProcessor();
  }

  @Test
  public void test() {
    double dist, distZnorm;
    try {

      // SD 4.32 and 4.61 are below the threshold 5.0: znorm gives zeros, so the distance is 0.
      // Was 0.53333333, measured on the raw window.
      dist = sp.approximationDistancePAA(series, 15, 7, 5.0);
      assertEquals("testing approx distance", 0.0, dist, 1e-12);

      dist = sp.approximationDistancePAA(series2, 15, 7, 5.0);
      assertEquals("testing approx distance", 0.0, dist, 1e-12);

      distZnorm = sp.approximationDistancePAA(series, 15, 7, 0.01);
      distZnorm = sp.approximationDistancePAA(series2, 15, 7, 0.01);
      // population-std znorm (2.1.0); was 0.1192569 with sample std.
      assertEquals("testing approx distance", 0.12344268, distZnorm, 0.000001);

      double newApproximationDistance = sp.approximationDistanceAlphabet(series, 15, 7, 3, 0.01);
      // population-std znorm (2.1.0); was 0.2764062 with sample std. Tight 1e-6
      // delta: the old 0.01 tolerance was barely wider than the ~0.0115 znorm
      // shift it absorbed, so a smaller convention change could have slipped by.
      assertEquals("testing approx distance", 0.2879032, newApproximationDistance, 1e-6);
    }
    catch (Exception e) {
      fail("exception shall not be thrown!");
    }
  }

  /**
   * When stDev equals the z-norm threshold, znorm() normalizes; approximation
   * distance must apply the same rule (not skip normalization with {@code >}).
   */
  @Test
  public void testZnormThresholdBoundaryConsistency() throws Exception {
    double[] boundarySeries = { 0.0, 1.0 };
    double threshold = 0.5;

    assertEquals("population stDev at boundary", threshold, tsp.stDev(boundarySeries), 1e-12);
    assertEquals("znorm at boundary", -1.0, tsp.znorm(boundarySeries, threshold)[0], 1e-12);
    assertEquals("znorm at boundary", 1.0, tsp.znorm(boundarySeries, threshold)[1], 1e-12);

    // winSize=2, paaSize=1: z-normalized PAA mean is 0 vs raw 0.5 → distances 1.0 vs 0.5
    assertEquals("approx distance PAA at znorm threshold boundary", 1.0,
        sp.approximationDistancePAA(boundarySeries, 2, 1, threshold), 1e-12);

    assertEquals("approx distance alphabet at znorm threshold boundary", 0.03257843389829895,
        sp.approximationDistanceAlphabet(boundarySeries, 2, 2, 3, threshold), 1e-12);
  }

  // Central line of the outer letters at alphabet size 3 (NormalAlphabet center_case3); the
  // middle letter's central line is 0. A two-point window z-normalizes to {-1, 1} or {1, -1}, and
  // its letters a and c lie 1 - C3 from their central lines.
  private static final double C3 = 0.967421566101701;

  /**
   * Windows whose SD is below the threshold z-normalize to zeros, so their approximation distance
   * is 0 (PAA) and 0 (alphabet: zeros map to the middle letter, central line 0). With winSize 2
   * every other window z-normalizes to {-1, 1}: PAA distance 1, alphabet distance 1 - C3. Before
   * the fix a flat window was measured raw.
   */
  @Test
  public void testFlatStretchUsesZnormZeros() throws Exception {
    double t = 0.01;
    // windows {0,1}, {1,5}, then three flat {5,5}
    double[] constant = { 0., 1., 5., 5., 5., 5. };
    // the same with 1e-6 noise: the flat windows have SD 5e-7, below 0.01
    double[] noisy = { 0., 1., 5., 5.000001, 5., 5.000001 };

    // two of five windows at distance 1
    assertEquals(2. / 5., sp.approximationDistancePAA(constant, 2, 1, t), 1e-12);
    // was 0.4 + 3 * 5e-7 / 5 from the raw noise
    assertEquals(2. / 5., sp.approximationDistancePAA(noisy, 2, 1, t), 1e-12);

    // was (2 * (1 - C3) + 3 * (5 - C3)) / 5 = 2.43257843 from the raw value 5 (letter c)
    assertEquals(2. * (1. - C3) / 5., sp.approximationDistanceAlphabet(constant, 2, 2, 3, t),
        1e-12);
    assertEquals(2. * (1. - C3) / 5., sp.approximationDistanceAlphabet(noisy, 2, 2, 3, t), 1e-12);
  }

  /**
   * A NaN is imputed first, which here gives {0, 1, 1, 1, 0}: windows {0,1} and {1,0} are at
   * distance 1 and the two windows {1, 1} are flat, adding 0. An infinite value is rejected (it
   * made the SD NaN, so the window counted as zeros, until the ruling of 2026-12-05).
   */
  @Test
  public void testNaNWindowIsImputedAndInfinityRejected() throws Exception {
    double t = 0.01;
    double[] nan = { 0., 1., Double.NaN, 1., 0. };
    assertEquals("PAA", 2. / 4., sp.approximationDistancePAA(nan, 2, 1, t), 1e-12);
    assertEquals("alphabet", 2. * (1. - C3) / 4.,
        sp.approximationDistanceAlphabet(nan, 2, 2, 3, t), 1e-12);
    for (double bad : new double[] { Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY }) {
      double[] ts = { 0., 1., bad, 1., 0. };
      String message = "series must be finite, got " + (bad > 0 ? "Inf" : "-Inf") + " at index 2";
      try {
        sp.approximationDistancePAA(ts, 2, 1, t);
        fail("PAA accepted " + bad);
      }
      catch (IllegalArgumentException e) {
        assertEquals(message, e.getMessage());
      }
      try {
        sp.approximationDistanceAlphabet(ts, 2, 2, 3, t);
        fail("alphabet accepted " + bad);
      }
      catch (IllegalArgumentException e) {
        assertEquals(message, e.getMessage());
      }
    }
  }

}
