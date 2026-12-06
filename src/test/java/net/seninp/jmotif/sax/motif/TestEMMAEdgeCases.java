package net.seninp.jmotif.sax.motif;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import org.junit.Test;
import net.seninp.jmotif.distance.EuclideanDistance;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;

/**
 * EMMA at the edge of the range, and on series shorter than the motif.
 */
public class TestEMMAEdgeCases {

  private static final double THRESHOLD = 0.01;

  /**
   * Two windows whose words differ only by a swap of letters e and h (alphabet 15) in their first
   * two segments, with the values within 1e-9 of the cuts between them. Their distance,
   * 0.6941511348, is 4.0e-9 above the exact MINDIST (0.6941511308, from two cut gaps of
   * 0.3470755654) and below the MINDIST of the 6-decimal tables (0.694152). With the range
   * between the two, the window at 10 is a true match of the window at 0. The 6-decimal tables
   * pruned its bucket and EMMA found no motif; the exact tables keep it.
   */
  @Test
  public void testMatchAtTheRangeEdge() throws Exception {
    double[] cuts = new NormalAlphabet().getCuts(15);
    // segment values: e just below its upper cut, h just above its lower cut, then three values
    // that give the window mean 0 and standard deviation 1
    double[] a = { cuts[4] - 1e-9, cuts[6] + 1e-9, -1.3412969938154249, 1.729907834696304,
        0.12576819232170752 };
    double[] b = { a[1], a[0], a[2], a[3], a[4] };
    int segment = 2;
    int motifSize = a.length * segment;
    double[] series = new double[2 * motifSize];
    for (int s = 0; s < a.length; s++) {
      for (int k = 0; k < segment; k++) {
        series[s * segment + k] = a[s];
        series[motifSize + s * segment + k] = b[s];
      }
    }
    double range = 0.6941515673883285;

    TSProcessor tp = new TSProcessor();
    double dist = new EuclideanDistance().distance(
        tp.znorm(Arrays.copyOfRange(series, 0, motifSize), THRESHOLD),
        tp.znorm(Arrays.copyOfRange(series, motifSize, 2 * motifSize), THRESHOLD));
    assertTrue("the windows at 0 and 10 match: " + dist, dist <= range);

    MotifRecord motif = EMMAImplementation.series2EMMAMotifs(series, motifSize, range, a.length,
        15, THRESHOLD);
    assertEquals(0, motif.getLocation());
    assertEquals(Arrays.asList(10), motif.getOccurrences());
  }

  /** A series two or more points shorter than the motif has no window: the empty motif. */
  @Test
  public void testSeriesShorterThanTheMotif() throws Exception {
    double[] series = new double[49];
    for (int i = 0; i < series.length; i++) {
      series[i] = Math.sin(i / 3D) + i % 7;
    }
    for (int length : new int[] { 49, 48, 10, 0 }) {
      MotifRecord motif = EMMAImplementation.series2EMMAMotifs(Arrays.copyOf(series, length), 50,
          1.5, 4, 4, THRESHOLD);
      assertEquals("length " + length, -1, motif.getLocation());
      assertTrue("length " + length, motif.getOccurrences().isEmpty());
    }
  }

}
