package net.seninp.jmotif.sax.alphabet;

import static org.junit.Assert.assertEquals;
import java.util.Random;
import org.junit.Test;
import net.seninp.jmotif.distance.EuclideanDistance;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;

/**
 * The MINDIST tables are the gaps between the cuts (ruling of 2026-12-06). Up to 2.0.3 they were
 * 6-decimal literals: 1,084 of the 2,869 entries lay above the gap, by up to 5.0e-7, so
 * saxMinDist could exceed the distance it lower-bounds.
 */
public class TestNormalAlphabetDistances {

  private static final NormalAlphabet NA = new NormalAlphabet();

  /** Every entry: 0 for equal or adjacent letters, otherwise cuts[max - 1] - cuts[min]. */
  @Test
  public void testEveryEntryIsTheCutGap() throws Exception {
    int differ = 0;
    String first = null;
    for (int a = 2; a <= 20; a++) {
      double[] cuts = NA.getCuts(a);
      double[][] table = NA.getDistanceMatrix(a);
      assertEquals(a, table.length);
      for (int i = 0; i < a; i++) {
        assertEquals(a, table[i].length);
        for (int j = 0; j < a; j++) {
          int lo = Math.min(i, j);
          int hi = Math.max(i, j);
          double gap = hi - lo <= 1 ? 0D : cuts[hi - 1] - cuts[lo];
          if (Double.compare(gap, table[i][j]) != 0) {
            differ++;
            if (null == first) {
              first = "size " + a + " [" + i + "][" + j + "] = " + table[i][j] + ", gap " + gap;
            }
          }
        }
      }
    }
    assertEquals("entries that differ from the cut gap, first: " + first, 0, differ);
  }

  /** Entries as scripts/NormalCuts.py --distances prints them (scipy 1.18.1). */
  @Test
  public void testPinnedEntries() throws Exception {
    assertEquals(0.861454598590915, NA.getDistanceMatrix(3)[0][2], 0D);
    assertEquals(0.67448975019608171, NA.getDistanceMatrix(4)[0][2], 0D);
    assertEquals(1.3489795003921634, NA.getDistanceMatrix(4)[3][0], 0D);
    assertEquals(2.1231727991175147, NA.getDistanceMatrix(10)[1][9], 0D);
    assertEquals(0.34707556538832846, NA.getDistanceMatrix(15)[4][7], 0D);
    assertEquals(3.2897072539029448, NA.getDistanceMatrix(20)[0][19], 0D);
    assertEquals(0D, NA.getDistanceMatrix(20)[7][8], 0D);
  }

  /**
   * saxMinDist never exceeds the Euclidean distance between two series whose values sit at the
   * edges of their letters' intervals, where the bound is tightest. With n = w each value is its
   * own PAA segment, so the PAA distance is the true distance.
   */
  @Test
  public void testMinDistIsALowerBound() throws Exception {
    SAXProcessor sp = new SAXProcessor();
    TSProcessor tp = new TSProcessor();
    EuclideanDistance ed = new EuclideanDistance();
    Random rnd = new Random(20261206L);
    int trials = 20000;
    int violations = 0;
    String first = null;
    for (int t = 0; t < trials; t++) {
      int a = 3 + rnd.nextInt(18);
      int w = 1 + rnd.nextInt(8);
      double[] cuts = NA.getCuts(a);
      double[] p = new double[w];
      double[] q = new double[w];
      for (int k = 0; k < w; k++) {
        p[k] = edgeValue(cuts, rnd);
        q[k] = edgeValue(cuts, rnd);
      }
      char[] wp = tp.ts2String(p, cuts);
      char[] wq = tp.ts2String(q, cuts);
      double minDist = sp.saxMinDist(wp, wq, NA.getDistanceMatrix(a), w, w);
      double dist = ed.distance(p, q);
      if (minDist > dist) {
        violations++;
        if (null == first) {
          first = "size " + a + ", " + String.valueOf(wp) + " vs " + String.valueOf(wq)
              + ": saxMinDist " + minDist + " > distance " + dist;
        }
      }
    }
    assertEquals("saxMinDist above the distance in " + violations + " of " + trials
        + " trials, first: " + first, 0, violations);
  }

  /**
   * A value at an edge of a random letter's interval: its lower cut, or the largest double below
   * its upper cut.
   */
  private static double edgeValue(double[] cuts, Random rnd) {
    int letter = rnd.nextInt(cuts.length + 1);
    boolean lower = rnd.nextBoolean();
    if (0 == letter) {
      lower = false;
    }
    if (cuts.length == letter) {
      lower = true;
    }
    return lower ? cuts[letter - 1] : Math.nextDown(cuts[letter]);
  }

}
