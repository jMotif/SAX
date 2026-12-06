package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * Input checks in the library (SAX-12): a window longer than the series, a PAA size below 1 and
 * more cuts than letters give an error instead of an empty result or an index error, and chunking
 * a long series gives the right positions.
 */
public class TestInputChecks {

  private static final double THRESHOLD = 0.01;

  private static double[] randomSeries(int n, long seed) {
    Random r = new Random(seed);
    double[] ts = new double[n];
    for (int i = 0; i < n; i++) {
      ts[i] = r.nextGaussian();
    }
    return ts;
  }

  @Test
  public void testWindowLongerThanSeries() throws SAXException {
    // before, ts2saxViaWindowGlobalZNorm and ts2saxViaWindowSkipping returned 0 words here,
    // where ts2saxViaWindow threw SAXException
    SAXProcessor sp = new SAXProcessor();
    double[] cuts = new NormalAlphabet().getCuts(4);
    double[] ts = randomSeries(20, 1);
    NumerosityReductionStrategy nr = NumerosityReductionStrategy.NONE;
    assertThrows(SAXException.class, () -> sp.ts2saxViaWindow(ts, 25, 4, cuts, nr, THRESHOLD));
    assertThrows(SAXException.class,
        () -> sp.ts2saxViaWindowGlobalZNorm(ts, 25, 4, cuts, nr, THRESHOLD));
    assertThrows(SAXException.class,
        () -> sp.ts2saxViaWindowSkipping(ts, 25, 4, cuts, nr, THRESHOLD, new ArrayList<Integer>()));
    // a window as long as the series still gives one word
    assertEquals(1, sp.ts2saxViaWindowGlobalZNorm(ts, 20, 4, cuts, nr, THRESHOLD).size());
    assertEquals(1, sp
        .ts2saxViaWindowSkipping(ts, 20, 4, cuts, nr, THRESHOLD, new ArrayList<Integer>()).size());
  }

  @Test
  public void testPaaSizeBelowOne() throws SAXException {
    // before, paa(ts, 0) returned an empty array and paa(ts, -1) threw NegativeArraySizeException
    TSProcessor tp = new TSProcessor();
    double[] ts = randomSeries(20, 2);
    SAXException e = assertThrows(SAXException.class, () -> tp.paa(ts, 0));
    assertEquals("PAA size must be > 0, got 0", e.getMessage());
    e = assertThrows(SAXException.class, () -> tp.paa(ts, -1));
    assertEquals("PAA size must be > 0, got -1", e.getMessage());
    assertEquals(1, tp.paa(ts, 1).length);
  }

  @Test
  public void testMoreCutsThanLetters() {
    // before, a value above the 26th cut threw ArrayIndexOutOfBoundsException (index 26)
    TSProcessor tp = new TSProcessor();
    double[] cuts26 = new double[26];
    double[] cuts30 = new double[30];
    for (int i = 0; i < cuts30.length; i++) {
      cuts30[i] = i;
      if (i < cuts26.length) {
        cuts26[i] = i;
      }
    }
    double[] vals = { 0.5, 100 };
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> tp.ts2String(vals, cuts30));
    assertEquals("at most 25 cuts (26 letters) are supported, got 30", e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> tp.ts2String(vals, cuts26));
    assertThrows(IllegalArgumentException.class, () -> tp.num2char(100, cuts26));
    // ts2String checks the cuts itself: with no values, num2char never runs
    e = assertThrows(IllegalArgumentException.class, () -> tp.ts2String(new double[0], cuts30));
    assertEquals("at most 25 cuts (26 letters) are supported, got 30", e.getMessage());
    // 25 cuts use all 26 letters
    double[] cuts25 = Arrays.copyOf(cuts26, 25);
    assertEquals("bz", String.valueOf(tp.ts2String(vals, cuts25)));
    assertEquals('z', tp.num2char(100, cuts25));
  }

  @Test
  public void testChunkingPositionsOnALongSeries() throws SAXException {
    // before, i * ts.length overflowed int: n = 100000, PAA 30000 gave 8525 negative positions
    int n = 100000;
    int paa = 30000;
    SAXProcessor sp = new SAXProcessor();
    double[] cuts = new NormalAlphabet().getCuts(3);
    SAXRecords res = sp.ts2saxByChunking(randomSeries(n, 3), paa, cuts, THRESHOLD);
    Set<Integer> positions = res.getIndexes();
    assertEquals(paa, positions.size());
    for (int i = 0; i < paa; i++) {
      int expected = (int) ((long) i * n / paa);
      assertTrue("position of chunk " + i, positions.contains(expected));
    }
    for (int p : positions) {
      assertTrue("position " + p, p >= 0 && p < n);
    }
  }
}
